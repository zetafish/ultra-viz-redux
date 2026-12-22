(ns uv2.adapters.source.corredors
  (:require [clojure.string :as str]
            [jsonista.core :as json]
            [org.httpkit.client :as http]
            [uv2.model.country :as country]
            [uv2.ports.source :as source])
  (:import (java.nio.charset StandardCharsets)
           (java.security MessageDigest)
           (java.time Instant LocalDate Period)))

(def ^:private user-agent "ultra-viz")
(def ^:private default-host "activitats.corredors.cat")
(def ^:private default-base (str "https://" default-host "/24hores/live"))
(def ^:private mapper json/keyword-keys-object-mapper)
(def ^:private request-timeout-ms 30000)
(def ^:private lap-concurrency 1)
(def ^:private max-attempts 3)
(def ^:private retry-delay-ms 61000)
(def ^:private point-id "loop")

(def ^:private headers
  {"User-Agent" user-agent
   "Accept-Encoding" "identity"
   "Accept" "application/json"
   "Content-Type" "application/x-www-form-urlencoded"})

(defn- encode [s]
  (java.net.URLEncoder/encode (str s) "UTF-8"))

(defn- form-body [params]
  (->> params
       (remove (comp nil? val))
       (map (fn [[k v]] (str (name k) "=" (encode v))))
       (str/join "&")))

(defn- base-url [cfg]
  (str/replace (or (:base cfg) default-base) #"/$" ""))

(defn- referer-url [cfg]
  (str (base-url cfg)
       "/?race=" (encode (or (:page cfg) ""))
       "&compe=" (encode (or (:event-id cfg) ""))))

(defn- http-post
  "POSTs form params and returns the body, throwing on transport or HTTP
  errors. The Referer matches the live page; requests without it are capped at
  about ten per minute."
  [url referer params]
  (loop [attempt 1]
    (let [{:keys [status body error]}
          @(http/post url {:headers (assoc headers "Referer" referer)
                           :body (form-body params)
                           :timeout request-timeout-ms})]
      (cond
        error
        (throw (ex-info (str "corredors request failed: " url)
                        {:url url :error error}))

        (and (= 429 status) (< attempt max-attempts))
        (do
          (Thread/sleep retry-delay-ms)
          (recur (inc attempt)))

        (>= status 400)
        (throw (ex-info (str "corredors request failed: " url " (" status ")")
                        {:url url :status status :body body}))

        :else body))))

(defn- params [cfg extra]
  (merge {:compe_id (or (:event-id cfg)
                        (throw (ex-info "corredors source needs :event-id"
                                        {:config cfg})))
          :race_id (or (:page cfg)
                       (throw (ex-info "corredors source needs :page"
                                       {:config cfg})))}
         extra))

(defn- fetch-classification [cfg]
  (let [body (http-post (str (base-url cfg) "/api/api.get_classif.php")
                        (referer-url cfg)
                        (params cfg {:gender "" :user ""}))
        v (json/read-value body mapper)]
    (if (sequential? v) (vec v) [])))

(defn- fetch-laps [cfg bib]
  (let [body (http-post (str (base-url cfg) "/api/api.get_results_bib.php")
                        (referer-url cfg)
                        (params cfg {:bib bib :type "laps"}))
        v (json/read-value body mapper)]
    (cond
      (sequential? v) (vec v)
      (sequential? (:data v)) (vec (:data v))
      :else [])))

(defn- http-get [url]
  (let [{:keys [status body error]}
        @(http/get url {:headers {"User-Agent" user-agent
                                  "Accept" "text/html"
                                  "Accept-Encoding" "identity"
                                  "Referer" (str "https://" default-host
                                                 "/24hores/live/")}
                        :timeout request-timeout-ms})]
    (cond
      error
      (throw (ex-info (str "corredors request failed: " url)
                      {:url url :error error}))

      (>= status 400)
      (throw (ex-info (str "corredors request failed: " url " (" status ")")
                      {:url url :status status :body body}))

      :else body)))

(defn parse-prefill-metadata
  "Extracts the event id and race options from a corredors.cat results page."
  [html]
  (let [compe-id (when html
                   (some-> (re-find #"(?i)compe_id\s*=\s*[\"'](\d+)[\"']" html)
                           second
                           parse-long))
        race-block (when html
                     (second (re-find #"(?is)<select[^>]*id=[\"']form_race[\"'][^>]*>(.*?)</select>" html)))
        options (->> (re-seq #"(?is)<option([^>]*)>(.*?)</option>" (or race-block ""))
                     (keep (fn [[_ attrs label]]
                             (let [value (some-> (re-find #"(?i)value=[\"']([^\"']*)[\"']" attrs)
                                                 second)]
                               (when-not (str/blank? value)
                                 {:id value
                                  :label (str/trim (str/replace label #"<[^>]+>" ""))
                                  :selected? (boolean (re-find #"(?i)\bselected\b" attrs))}))))
                     vec)
        default-race (or (some #(when (:selected? %) (:id %)) options)
                         (some-> options first :id))]
    {:compe-id compe-id
     :default-race default-race
     :races (into {} (keep (fn [{:keys [id label]}]
                             (when-not (str/blank? id)
                               [id label])))
                  options)}))

(defn fetch-prefill-metadata
  "Fetches a corredors.cat results page and returns its parsed prefill
  metadata."
  [{:keys [path]}]
  (let [metadata (parse-prefill-metadata
                  (http-get (str "https://" default-host path)))]
    (when-not (:compe-id metadata)
      (throw (ex-info "corredors page has no event id" {:path path})))
    metadata))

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

(defn- text [v]
  (some-> v str str/trim not-empty))

(defn- bibs [classif]
  (vec (distinct (keep #(text (:bib %)) classif))))

(defn- fingerprint
  "Digest of the progress fields that change when a runner adds distance.
  Omitted time fields stay out so a live race is not refetched every poll."
  [classif]
  (let [payload (pr-str
                 (mapv (juxt :bib :lap :total_distance :last_lap_distance
                             :total_total_distance :total_total_distance_unf)
                       (sort-by (comp str :bib) classif)))
        digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes ^String payload StandardCharsets/UTF_8))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) digest))))

(defn- lap-signature [row]
  (mapv #(get row %) [:lap :total_distance :last_lap_distance
                      :total_total_distance :total_total_distance_unf]))

(defn- previous-state [previous]
  (let [m (try
            (when previous (json/read-value previous mapper))
            (catch Exception _ nil))]
    {:fingerprint (:fingerprint m)
     :laps (into {} (map (fn [[k v]] [(name k) (if (sequential? v) v [])]))
                 (:laps m))
     :signatures (into {} (keep (fn [row]
                                  (when-let [bib (text (:bib row))]
                                    [bib (lap-signature row)])))
                       (:classification m))}))

(defn fetch
  "Current corredors.cat state for the event in cfg, as a JSON string, or nil
  when the classification is unchanged since the previous fetch.

  Lap payloads for unchanged runners are reused from the previous fetch and
  only runners whose classification row changed are refetched.

  cfg keys: :event-id (compe_id), :page (race_id), optional :base."
  [cfg previous]
  (let [{prev-fp :fingerprint :keys [laps signatures]} (previous-state previous)
        classif (fetch-classification cfg)
        fp (fingerprint classif)
        bibs (bibs classif)]
    (when-not (and (= fp prev-fp)
                   (every? #(contains? laps %) bibs))
      (let [to-fetch (->> classif
                          (keep (fn [row]
                                  (when-let [bib (text (:bib row))]
                                    (when (or (not (contains? laps bib))
                                              (not= (get signatures bib)
                                                    (lap-signature row)))
                                      bib))))
                          distinct
                          vec)
            fetched (map-bounded (fn [bib] [bib (fetch-laps cfg bib)])
                                 lap-concurrency to-fetch)
            merged (into laps fetched)]
        (json/write-value-as-string
         {:fingerprint fp
          :classification classif
          :laps (select-keys merged bibs)})))))

(defn- ->long [v]
  (cond
    (number? v) (long v)
    (string? v) (try (Long/parseLong (str/trim v))
                     (catch Exception _ nil))
    :else nil))

(defn- parse-km [v]
  (when-let [s (text v)]
    (try
      (Double/parseDouble (str/replace s "," "."))
      (catch Exception _ nil))))

(defn- sex-kw [v]
  (case (some-> v text str/upper-case)
    "M" :m
    "F" :f
    "W" :f
    "X" :x
    nil))

(defn- country-code [v]
  (when-let [c (some-> v text str/upper-case)]
    (when (re-matches #"[A-Z]{2,3}" c)
      (or (country/iso2 c) c))))

(defn- age [birthdate race-date]
  (when (and (text birthdate) race-date)
    (try
      (let [years (.getYears (Period/between (LocalDate/parse (text birthdate))
                                             race-date))]
        (when (<= 12 years 120) years))
      (catch Exception _ nil))))

(defn- rest-m [row]
  (when-let [km (parse-km (:last_lap_distance row))]
    (Math/round (* 1000.0 km))))

(defn- total-km [row]
  (if-let [m (->long (:total_total_distance_unf row))]
    (/ m 1000.0)
    (parse-km (:total_total_distance row))))

(defn- race-date [laps]
  (some (fn [rows]
          (some (fn [row]
                  (when-let [t (text (:time row))]
                    (try (LocalDate/parse (subs t 0 10))
                         (catch Exception _ nil))))
                rows))
        (vals laps)))

(defn- ->runner [race-date row]
  (when-let [bib (text (:bib row))]
    (let [name (->> [(text (:first_name row)) (text (:last_name row))]
                    (remove nil?)
                    (str/join " "))
          sex (sex-kw (:gender row))
          country (country-code (:country_iso row))
          runner-age (age (:birthdate row) race-date)
          laps (->long (:lap row))
          rest (rest-m row)
          km (total-km row)]
      (cond-> {:runner/id bib
               :runner/name name
               :runner/bib bib}
        sex (assoc :runner/sex sex)
        runner-age (assoc :runner/age runner-age)
        country (assoc :runner/country country)
        laps (assoc :runner/total-laps laps)
        (some? rest) (assoc :runner/rest-m rest)
        km (assoc :runner/total-km km)))))

(defn- passings-for [bib rows]
  (loop [rows (sort-by #(or (->long (:lap %)) 0) (filter map? rows))
         prev-at nil
         prev-elapsed nil
         acc []]
    (if-let [row (first rows)]
      (let [n (->long (:lap row))
            elapsed-ms (->long (:total_time_ms row))
            lap-ms (->long (:lap_time_ms row))
            tms (->long (:time_ms row))
            at (cond
                 tms (Instant/ofEpochMilli tms)
                 (and prev-at lap-ms)
                 (Instant/ofEpochMilli (+ (.toEpochMilli ^Instant prev-at) lap-ms))
                 :else nil)
            elapsed-s (when elapsed-ms (quot elapsed-ms 1000))
            laps-s (cond
                     lap-ms (quot lap-ms 1000)
                     (and elapsed-s prev-elapsed) (- elapsed-s prev-elapsed)
                     :else nil)
            km (when-let [m (->long (:total_distance row))]
                 (/ m 1000.0))
            p (when (and (pos-int? n) at elapsed-s (some? laps-s))
                (cond-> {:passing/point-id point-id
                         :passing/runner-id bib
                         :passing/n n
                         :passing/at at
                         :passing/elapsed-s elapsed-s
                         :passing/laps-s laps-s}
                  (some? km) (assoc :passing/km km)))]
        (recur (next rows)
               (or at prev-at)
               (or elapsed-s prev-elapsed)
               (if p (conj acc p) acc)))
      acc)))

(defn parse [_cfg raw]
  (let [m (try (json/read-value raw mapper) (catch Exception _ nil))
        classif (vec (:classification m))
        laps (into {} (map (fn [[k v]] [(name k) (if (sequential? v) v [])]))
                   (:laps m))
        race-date (race-date laps)
        runners (vec (keep #(->runner race-date %) classif))
        passings (vec (mapcat #(passings-for (:runner/id %)
                                             (get laps (:runner/id %)))
                              runners))]
    {:runners runners
     :passings passings
     :event-over false}))

(defrecord CorredorsSource [cfg]
  source/Source
  (fetch [_ previous] (fetch cfg previous))
  (parse [_ raw] (parse cfg raw)))

(defmethod source/create :event/corredors [cfg]
  (->CorredorsSource cfg))
