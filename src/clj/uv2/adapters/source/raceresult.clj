(ns uv2.adapters.source.raceresult
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [jsonista.core :as json]
            [org.httpkit.client :as http]
            [uv2.ports.source :as source]))

(def ^:private user-agent "ultra-viz")
(def ^:private default-host "my.raceresult.com")
(def ^:private mapper json/keyword-keys-object-mapper)
(def ^:private request-timeout-ms 30000)
(def ^:private event-timeout-ms 15000)
(def ^:private detail-concurrency 8)

(def ^:private headers
  {"User-Agent" user-agent
   "Accept-Encoding" "identity"
   "Accept" "application/json"})

(defn- encode [s]
  (java.net.URLEncoder/encode (str s) "UTF-8"))

(defn- query [params]
  (->> params
       (remove (comp nil? val))
       (map (fn [[k v]] (str (name k) "=" (encode v))))
       (str/join "&")))

(defn- http-get
  "Fetches url and returns the body, throwing on transport or HTTP errors."
  [url accept]
  (let [{:keys [status body error]} @(http/get url {:headers (assoc headers
                                                                    "Accept" accept)
                                                    :timeout request-timeout-ms})]
    (cond
      error
      (throw (ex-info (str "raceresult request failed: " url)
                      {:url url :error error}))

      (>= status 400)
      (throw (ex-info (str "raceresult request failed: " url " (" status ")")
                      {:url url :status status :body body}))

      :else body)))

(defn- http-json [url]
  (let [body (http-get url "application/json")]
    {:json (when (and body (not (str/blank? body)))
             (json/read-value body mapper))}))

(defn- page-ld-json [html]
  (when-let [[_ body] (and html
                           (re-find #"<script[^>]*type=\"application/ld\+json\"[^>]*>([\s\S]*?)</script>"
                                    html))]
    (try
      (json/read-value body)
      (catch Exception _ nil))))

(defn- config-url [cfg]
  (str "https://" (or (:host cfg) default-host)
       "/" (:event-id cfg)
       "/" (or (:page cfg)
               (throw (ex-info "raceresult source needs :page" {:config cfg})))
       "/config?"
       (query {:lang (or (:lang cfg) "en")
               :sanitize "true"})))

(defn- fetch-config [cfg]
  (let [{:keys [json]} (http-json (config-url cfg))]
    (when-not (:server json)
      (throw (ex-info "raceresult config has no server"
                      {:config cfg :response json})))
    json))

(defn fetch-prefill-metadata
  "Fetches the raceresult config and the page's schema.org JSON-LD for a
  parsed publish URL. Config keeps string keys because the prefill form
  derivation reads the raw wire shape."
  [{:keys [host event-id page] :as parsed}]
  (let [cfg {:host host :event-id event-id :page page}
        config-body (http-get (config-url cfg) "application/json")
        config (when-not (str/blank? (str config-body))
                 (json/read-value config-body))
        base (str "https://" (or host default-host) "/" event-id "/" page)
        ld (try
             (page-ld-json (http-get base "text/html"))
             (catch Exception _ nil))]
    {:config config :ld ld :parsed parsed}))

(defn- select-list [cfg config]
  (let [lists (get-in config [:TabConfig :Lists])
        wanted (:list cfg)
        match #(when (or (= wanted (:Name %)) (= wanted (:ID %))) %)
        picked (if wanted
                 (or (some match lists)
                     (throw (ex-info "raceresult list not found"
                                     {:wanted wanted
                                      :available (mapv :Name lists)})))
                 (first lists))]
    (or picked
        (throw (ex-info "raceresult config has no lists" {:config config})))))

(defn- api-page [cfg config]
  (or (:page cfg) (get-in config [:Tab :URLName])))

(defn- list-url [cfg base config list mid]
  (let [page (api-page cfg config)]
    (str base "/" (:event-id cfg) "/" page "/list?"
         (query {:key (or (:key cfg) (:key config))
                 :listname (:Name list)
                 :page page
                 :contest (or (:contest cfg) (:Contest list) "0")
                 :r "all"
                 :l "0"
                 :openedGroups "{}"
                 :term ""
                 :selectorResult ""
                 :f ""
                 :mid mid}))))

(defn- view-url [cfg base list pid]
  (let [details (:Details list)]
    (when-not details
      (throw (ex-info "raceresult list has no :Details tab"
                      {:list (:Name list)})))
    (str base "/" (:event-id cfg) "/" details "/view?"
         (query {:lang (or (:lang cfg) "en")
                 :mid "0"
                 :pid pid
                 :contest (or (:contest cfg) (:Contest list))
                 :embedded "1"}))))

(defn- row-vector? [x]
  (and (vector? x)
       (seq x)
       (every? (fn [v] (or (string? v) (number? v))) (take 2 x))))

(defn- flatten-rows [data]
  (cond
    (map? data)
    (mapcat flatten-rows (vals data))

    (vector? data)
    (if (row-vector? data)
      [data]
      (mapcat flatten-rows data))

    :else []))

(defn- rows [list-response]
  "Collects the per-runner row vectors from list data. The live API nests rows
  under a hierarchy of group dicts (contest → gender → age group → rows) while
  the fixtures store a flat row vector; both flatten the same way."
  (flatten-rows (:data list-response)))

(defn- id-index [list-response]
  (first (keep-indexed (fn [i field] (when (= "ID" field) i))
                       (:DataFields list-response))))

(defn- participant-ids [list-response]
  (when-let [i (id-index list-response)]
    (->> (rows list-response)
         (keep #(nth % i nil))
         distinct)))

(defn- field-index-by-label [list-response label]
  (let [fields (:DataFields list-response)
        expression (some (fn [field]
                           (when (and (map? field) (= label (:Label field)))
                             (:Expression field)))
                         (get-in list-response [:list :Fields]))]
    (when expression
      (first (keep-indexed (fn [i field]
                             (when (= (str expression) (str field)) i))
                           fields)))))

(defn- map-bounded [f n coll]
  (let [pool (java.util.concurrent.Executors/newFixedThreadPool (int n))]
    (try
      (->> coll
           (mapv (fn [x]
                   (.submit pool
                            ^java.util.concurrent.Callable
                            (fn [] (f x)))))
           (mapv (fn [^java.util.concurrent.Future task] (.get task))))
      (finally
        (.shutdownNow pool)))))

(defn- first-event [stream]
  (with-open [rdr (io/reader stream)]
    (let [line (future
                 (try
                   (loop []
                     (when-let [l (.readLine rdr)]
                       (if (str/starts-with? l "data:")
                         l
                         (recur))))
                   (catch java.io.IOException _ nil)))]
      (when-let [l (deref line event-timeout-ms nil)]
        (json/read-value (str/trim (subs l 5)) mapper)))))

(defn- fetch-view [url]
  (let [{:keys [status body error]}
        @(http/get url {:as :stream
                        :timeout request-timeout-ms
                        :headers (assoc headers "Accept" "text/event-stream")})]
    (cond
      error
      (throw (ex-info (str "raceresult view failed: " url)
                      {:url url :error error}))

      (>= status 400)
      (throw (ex-info (str "raceresult view failed: " url " (" status ")")
                      {:url url :status status}))

      :else
      (first-event body))))

(defn fetch
  "Current raceresult state for the event in cfg, as a JSON string, or nil
  when the list is unchanged since the previous fetch.

  cfg keys: :event-id, :page (tab URL name), optional :list (name or ID,
  defaults to the first list), :contest, :lang, :host, :server, :key."
  [cfg previous]
  (let [prev (try
               (when previous (json/read-value previous mapper))
               (catch Exception _ nil))
        config (or (:config prev) (fetch-config cfg))
        started-at (or (:started-at prev)
                       (when-let [t (:Time config)]
                         (- (System/currentTimeMillis) (* 1000 (long t)))))
        base (str "https://" (or (:server cfg) (:server config)))
        list (select-list cfg config)
        {:keys [status json]}
        (http-json (list-url cfg base config list (or (:mid prev) (:MID prev))))]
    (when-not (or (= status 304) (= 304 (:status json)))
      (let [details (map-bounded (fn [pid]
                                   (fetch-view (view-url cfg base list pid)))
                                 detail-concurrency
                                 (participant-ids json))]
        (json/write-value-as-string
         {:mid (or (:mid json) (:MID json))
          :interval (or (:LiveUpdateInterval json) 10)
          :event-over (boolean (:EventOver config))
          :started-at started-at
          :config config
          :list json
          :details (vec details)})))))

(defn- field-index [fields pred]
  (first (keep-indexed (fn [i field] (when (pred (str field)) i)) fields)))

(defn- cell [row i]
  (when (and i (< i (count row))) (nth row i)))

(defn- text [v]
  (some-> v str str/trim not-empty))

(defn- ->long [v]
  (cond
    (number? v) (long v)
    (string? v) (try (Long/parseLong (str/trim v))
                     (catch Exception _ nil))
    :else nil))

(defn- duration-seconds [v]
  (when-let [s (text v)]
    (when (re-matches #"\d+(?::\d{1,2}){1,2}" s)
      (reduce (fn [acc part] (+ (* acc 60) (Long/parseLong part)))
              0
              (str/split s #":")))))

(defn- sex-kw [v]
  (case (some-> v text str/upper-case)
    "M" :m
    "F" :f
    "X" :x
    nil))

(defn- runner-sex [fields row]
  (or (sex-kw (cell row (field-index fields #(= "GenderMF" %))))
      (some (fn [i]
              (when (str/includes? (str (nth fields i)) "[SEX]")
                (sex-kw (cell row i))))
            (range (count fields)))))

(defn- runner-age [fields row]
  (let [v (cell row (field-index fields #(= "AGE" %)))
        n (try (long (if (number? v) v (Long/parseLong (str/trim (str v)))))
               (catch Exception _ nil))]
    (when (and n (<= 12 n 120)) n)))

(defn- country-code [v]
  (or (some->> v str (re-find #"flags/([A-Za-z]{2,3})\.") second str/upper-case)
      (let [t (text v)]
        (when (and t (re-matches #"[A-Za-z]{2,3}" t))
          (str/upper-case t)))))

(defn- runner-country [fields row]
  (country-code (cell row (field-index fields
                                       #(re-matches #"(NATION|COUNTRY)\.(FLAG|CODE)" %)))))

(defn- ->runner [fields row]
  (let [id (text (cell row (field-index fields #(= "ID" %))))
        bib (text (cell row (field-index fields #(= "BIB" %))))
        name (text (cell row (field-index fields
                                          #(contains? #{"DisplayName" "FLNAME" "Name"} %))))
        sex (runner-sex fields row)
        age (runner-age fields row)
        country (runner-country fields row)]
    (when (and id bib)
      (cond-> {:runner/id id
               :runner/name (or name "")
               :runner/bib bib}
        sex (assoc :runner/sex sex)
        age (assoc :runner/age age)
        country (assoc :runner/country country)))))

(defn- lap-duration-expr? [field]
  (let [e (str field)]
    (or (str/includes? e "Hour{n}")
        (str/starts-with? e "choose([{n}]")
        (and (str/includes? e "Lap{n}")
             (not (str/includes? e "Read{n}")))
        (and (str/includes? e "TimeXXX")
             (not (str/includes? e "Time1XXX"))))))

(defn- lap-distance-expr? [field]
  (let [e (str field)]
    (or (str/includes? e "[Track_Length]")
        (str/includes? e "[LapDistance]")
        (str/includes? e "*6.704"))))

(defn- distance-km [v]
  (when-let [s (text v)]
    (let [s (-> s
                (str/replace #"(?i)\s*km$" "")
                (str/replace "," "."))]
      (try
        (Double/parseDouble (str/trim s))
        (catch Exception _ nil)))))

(defn- field-index-by-expression [list-response expr-pred]
  (let [fields (:DataFields list-response)
        expression (some (fn [field]
                           (when (and (map? field) (expr-pred (:Expression field)))
                             (:Expression field)))
                         (get-in list-response [:list :Fields]))]
    (when expression
      (first (keep-indexed (fn [i field]
                             (when (= (str expression) (str field)) i))
                           fields)))))

(defn- official-results
  "Official per-runner results from the list row, keyed by participant id.

  Reads the list columns by label (Tot. laps, Rest meters, Tot. distance)
  rather than by position, so it tolerates expression changes across events.
  The detail laps only describe completed laps, so these columns carry the
  official total distance including the partial lap in progress."
  [list-response]
  (let [id-i (id-index list-response)
        laps-i (or (field-index-by-label list-response "Tot. laps")
                   (field-index-by-expression list-response
                                              #(= "NumberOfLaps" %)))
        rest-i (field-index-by-label list-response "Rest meters")
        dist-i (or (field-index-by-label list-response "Tot. distance")
                   (field-index-by-expression list-response
                                              #(str/includes? (str %) "TotalDistance")))]
    (when (and id-i (or laps-i rest-i dist-i))
      (into {}
            (keep (fn [row]
                    (when-let [id (text (cell row id-i))]
                      [id (cond-> {}
                            laps-i (assoc :laps (->long (cell row laps-i)))
                            rest-i (assoc :rest-m
                                          (or (->long (cell row rest-i)) 0))
                            dist-i (assoc :total-km
                                          (distance-km (cell row dist-i))))])))
            (rows list-response)))))

(defn- detail-passings [started-at point-id detail]
  (when-let [pid (some-> (get-in detail [:Data :PID]) str)]
    (mapcat
     (fn [[_ list]]
       (let [fields (:DataFields list)
             lap-i (field-index fields #(= "{n}" %))
             dur-i (field-index fields lap-duration-expr?)
             cum-i (field-index fields (fn [f]
                                          (let [e (str f)]
                                            (or (str/includes? e "Time1XXX")
                                                (str/includes? e "Read{n}")))))
             dist-i (field-index fields lap-distance-expr?)
             laps (when lap-i
                    (->> (:Data list)
                         (keep (fn [row]
                                 (let [n (->long (cell row lap-i))
                                       dur (duration-seconds (cell row dur-i))
                                       cum (duration-seconds (cell row cum-i))
                                       km (distance-km (cell row dist-i))]
                                   (when (and (pos-int? n) dur)
                                     {:n n :dur dur :cum cum :km km}))))
                         (sort-by :n)))]
         (when (seq laps)
           (loop [laps laps
                  elapsed 0
                  acc []]
             (if-let [{:keys [n dur cum km]} (first laps)]
               (let [e (or cum (+ elapsed dur))]
                 (recur (rest laps)
                        e
                        (conj acc {:passing/point-id point-id
                                   :passing/runner-id pid
                                   :passing/n n
                                   :passing/at (java.time.Instant/ofEpochMilli
                                                (+ started-at (* 1000 e)))
                                   :passing/elapsed-s e
                                   :passing/laps-s dur
                                   :passing/km km})))
               acc)))))
     (get-in detail [:Data :Data :Lists]))))

(defn- race-start-ms [{:keys [started-at config]}]
  (or started-at
      (when-let [t (:Time config)]
        (- (System/currentTimeMillis) (* 1000 (long t))))
      0))

(defn parse [_cfg raw]
  (let [m (try (json/read-value raw mapper) (catch Exception _ nil))
        list (:list m)
        fields (:DataFields list)
        started-at (race-start-ms m)
        officials (official-results list)
        runners (->> (rows list)
                     (keep #(->runner fields %))
                     (map (fn [runner]
                            (let [official (get officials (:runner/id runner))]
                              (cond-> runner
                                (contains? official :laps)
                                (assoc :runner/total-laps (:laps official))

                                (contains? official :rest-m)
                                (assoc :runner/rest-m (:rest-m official))

                                (contains? official :total-km)
                                (assoc :runner/total-km (:total-km official))))))
                     (reduce (fn [acc r] (assoc acc (:runner/id r) r)) {})
                     vals
                     vec)
        passings (->> (:details m)
                      (mapcat #(detail-passings started-at "loop" %))
                      vec)]
    {:runners runners
     :passings passings
     :event-over (boolean (:event-over m))}))

(defrecord RaceResultSource [cfg]
  source/Source
  (fetch [_ previous] (fetch cfg previous))
  (parse [_ raw] (parse cfg raw)))

(defmethod source/create :event/raceresult [cfg]
  (->RaceResultSource cfg))

(comment
  (def legends-byu-2026 (fetch {:event-id 387219 :page "live"} nil))
  (def sittard-2024 (fetch {:event-id 272873 :page "results"} nil))
  (def sittard-2025 (fetch {:event-id 336870 :page "results"} nil))
  (def sittard-2026 (fetch {:event-id 383470 :page "results"} nil))

  (defn to-json [m]
    (json/write-value-as-string m (json/object-mapper {:pretty true})))

  (defn parse-json [s]
    (json/read-value s))

  (def s (fetch {:event-id 272873 :page "results"} nil))
  (spit "resources/fixtures/sittard-2024-raw.json" (to-json (parse-json s)))

  (def d (parse nil sittard-2024))

  (spit "resources/fixtures/sittard-2024.json" (to-json d))

  (count (:passings d))
  (count (:runners d)))

