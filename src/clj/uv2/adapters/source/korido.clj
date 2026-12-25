(ns uv2.adapters.source.korido
  (:require [clojure.string :as str]
            [jsonista.core :as json]
            [org.httpkit.client :as http]
            [uv2.model.country :as country]
            [uv2.ports.source :as source])
  (:import (java.nio.charset StandardCharsets)
           (java.security MessageDigest)
           (java.time LocalDateTime ZoneId)
           (java.time.format DateTimeFormatter)))

(def ^:private user-agent
  "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
(def ^:private default-host "korido.hu")
(def ^:private mapper json/keyword-keys-object-mapper)
(def ^:private request-timeout-ms 30000)
(def ^:private max-attempts 6)
(def ^:private retry-delay-ms 15000)
(def ^:private gate-delay-ms 1500)
(def ^:private lap-concurrency 1)
(def ^:private lap-delay-ms 500)
(def ^:private default-tz "Europe/Budapest")
(def ^:private point-id "loop")
(def ^:private read-time-format (DateTimeFormatter/ofPattern "yyyy.MM.dd HH:mm:ss"))

(def ^:private headers
  {"User-Agent" user-agent
   "Accept" "text/html"
   "Accept-Encoding" "identity"})

(defn- encode [s]
  (java.net.URLEncoder/encode (str s) "UTF-8"))

(defn- base-url [cfg]
  (str "https://" (or (:host cfg) default-host)))

(defn- result-url [cfg]
  (str (base-url cfg) "/" (:page cfg) "_result"))

(defn- result-table-url [cfg]
  (str (base-url cfg) "/events/getResultTable.php?"
       (encode (:page cfg))
       "&rc=" (encode (:event-id cfg))
       "&age=&gender=&hour=&km=&mi=&team=0&online=1"))

(defn- laps-url [cfg bib]
  (str (base-url cfg) "/events/resultTableLaps.php?rc="
       (encode (:event-id cfg)) "&bib=" (encode bib)))

(defn- lower-headers [headers]
  (into {} (map (fn [[k v]] [(str/lower-case (name k)) v])) headers))

(defn- response-header [resp name]
  (get (lower-headers (:headers resp)) name))

(defn- cookie-pair [set-cookie]
  (when set-cookie
    (let [s (if (sequential? set-cookie) (str/join "; " set-cookie) (str set-cookie))]
      (second (re-find #"(PHPSESSID=[^;\s]+)" s)))))

(defn- rate-limited? [status body]
  (or (#{429 503} status)
      (and body
           (or (str/includes? body "Túl gyors művelet")
               (str/includes? body "Too Many Requests")))))

(defn- http-request
  "Performs one HTTP request, retrying rate limits with a backoff and throwing
  on transport or HTTP errors. Korido sometimes returns the rate-limit notice
  with HTTP 200 and a short Hungarian text body, so inspect the body too."
  [method url {:keys [cookie body]}]
  (loop [attempt 1]
    (let [opts {:headers (cond-> headers
                           cookie (assoc "Cookie" cookie)
                           body (assoc "Content-Type"
                                       "application/x-www-form-urlencoded"))
                :timeout request-timeout-ms
                :follow-redirects false}
          opts (if body (assoc opts :body body) opts)
          resp (case method
                 :get @(http/get url opts)
                 :post @(http/post url opts))
          {:keys [status error]} resp
          resp-body (str (:body resp))]
      (cond
        error
        (throw (ex-info (str "korido request failed: " url)
                        {:url url :error error}))

        (and (rate-limited? status resp-body) (< attempt max-attempts))
        (do
          (Thread/sleep retry-delay-ms)
          (recur (inc attempt)))

        (rate-limited? status resp-body)
        (throw (ex-info (str "korido request rate limited: " url)
                        {:url url :status status :body resp-body}))

        (>= status 400)
        (throw (ex-info (str "korido request failed: " url " (" status ")")
                        {:url url :status status :body resp-body}))

        :else resp))))

(defn- verify-page? [html]
  (boolean (or (str/includes? (str html) "name=\"verify\"")
               (str/includes? (str html) "Ellenőrzés"))))

(defn- redirect? [resp]
  (contains? #{301 302 303 307 308} (:status resp)))

(defn- absolute-url [host location]
  (if (re-matches #"^https?://.*" (str location))
    (str location)
    (str "https://" host location)))

(defn- follow-get [host url cookie]
  (let [resp (http-request :get url {:cookie cookie})
        cookie (or (cookie-pair (response-header resp "set-cookie")) cookie)]
    (if-let [location (when (redirect? resp)
                        (response-header resp "location"))]
      [cookie (http-request :get (absolute-url host location)
                            {:cookie cookie})]
      [cookie resp])))

(defn- fetch-verified-page
  "Gets a korido.hu result page and its PHPSESSID cookie, passing the site's
  confirmation form when present."
  [url]
  (let [host (or (some-> (re-find #"^https?://([^/]+)" url) second)
                 default-host)
        first-resp (http-request :get url {})
        cookie (cookie-pair (response-header first-resp "set-cookie"))
        [cookie page-resp]
        (if-let [location (when (redirect? first-resp)
                            (response-header first-resp "location"))]
          (let [resp (http-request :get (absolute-url host location)
                                   {:cookie cookie})
                cookie (or (cookie-pair
                            (response-header resp "set-cookie"))
                           cookie)]
            [cookie resp])
          [cookie first-resp])
        body (str (:body page-resp))]
    (if (or (verify-page? body) (str/blank? body))
      (let [_ (Thread/sleep gate-delay-ms)
            post-resp (http-request :post (str "https://" host "/VH")
                                    {:cookie cookie :body "verify="})
            post-cookie (or (cookie-pair
                             (response-header post-resp "set-cookie"))
                            cookie)
            [verified-cookie final-resp]
            (if-let [location (when (redirect? post-resp)
                                (response-header post-resp "location"))]
              (let [resp (http-request :get (absolute-url host location)
                                       {:cookie post-cookie})]
                [(or (cookie-pair (response-header resp "set-cookie"))
                     post-cookie)
                 resp])
              [post-cookie post-resp])
            final-body (str (:body final-resp))]
        (if (verify-page? final-body)
          (let [[resolved-cookie resp] (follow-get host url verified-cookie)]
            {:body (str (:body resp)) :cookie resolved-cookie})
          {:body final-body :cookie verified-cookie}))
      {:body body :cookie cookie})))

(defn- decode-entities [s]
  (-> (or s "")
      (str/replace #"&nbsp;" " ")
      (str/replace #"&lt;" "<")
      (str/replace #"&gt;" ">")
      (str/replace #"&quot;" "\"")
      (str/replace #"&#39;|&apos;" "'")
      (str/replace #"&amp;" "&")))

(defn- strip-tags [s]
  (-> (str/replace (or s "") #"<[^>]*>" "")
      decode-entities
      (str/replace #"\s+" " ")
      str/trim))

(defn- parse-decimal [v]
  (when-let [s (some-> v str str/trim not-empty)]
    (try
      (Double/parseDouble (str/replace s "," "."))
      (catch Exception _ nil))))

(defn- parse-long* [v]
  (when-let [s (some-> v str str/trim not-empty)]
    (try
      (Long/parseLong s)
      (catch Exception _ nil))))

(defn- cell-text [cell]
  (strip-tags (second cell)))

(defn- header-index [headers label]
  (first (keep-indexed (fn [i h]
                         (when (= label (str/lower-case (str/trim h)))
                           i))
                       headers)))

(defn parse-result-table
  "Parses the HTML fragment returned by getResultTable.php into row maps.
  Columns are located by header name because the set varies between events
  (2025 has no Gender column and has a Certificate column; 2026 has Gender)."
  [html]
  (let [raw-rows (->> (re-seq #"(?is)<tr[^>]*>(.*?)</tr>" html)
                      (mapv (fn [[_ row]] row)))
        ;; A header row has th cells, data rows have td cells.
        header-html (first (filter #(re-find #"(?is)<th[^>]*>" %) raw-rows))
        data-htmls (remove #(re-find #"(?is)<th[^>]*>" %) raw-rows)
        headers (when header-html
                  (mapv cell-text (re-seq #"(?is)<t[hd][^>]*>(.*?)</t[hd]>" header-html)))
        pos-i (when headers (header-index headers "pos"))
        cat-pos-i (when headers (header-index headers "category pos"))
        bib-i (when headers (header-index headers "bibnumber"))
        name-i (when headers (header-index headers "name"))
        cat-i (when headers (header-index headers "category"))
        country-i (when headers (header-index headers "country"))
        gender-i (when headers (header-index headers "gender"))
        km-i (when headers (header-index headers "km"))]
    (when headers
      (->> data-htmls
           (map (fn [row-html]
                  (let [cells (mapv cell-text
                                    (re-seq #"(?is)<t[dh][^>]*>(.*?)</t[hd]>"
                                            row-html))]
                    (when (and bib-i (< bib-i (count cells)))
                      (let [v (fn [i] (when (and i (< i (count cells)))
                                        (let [s (nth cells i)]
                                          (when-not (str/blank? s) s))))]
                        (cond-> {:bib (get cells bib-i)}
                          (some? (parse-long* (v pos-i)))
                          (assoc :pos (parse-long* (v pos-i)))
                          (some? (parse-long* (v cat-pos-i)))
                          (assoc :category-pos (parse-long* (v cat-pos-i)))
                          (v name-i) (assoc :name (v name-i))
                          (v cat-i) (assoc :category (v cat-i))
                          (v country-i) (assoc :country (v country-i))
                          (v gender-i) (assoc :gender (v gender-i))
                          (some? (parse-decimal (v km-i)))
                          (assoc :km (parse-decimal (v km-i)))))))))
           (remove nil?)
           vec))))

(defn parse-laps-page
  "Parses a resultTableLaps.php page into metadata and lap rows."
  [html]
  (let [laps-html (or (second (re-find #"(?is)<div id=\"laps\">(.*?)</div>" html))
                      (str html))
        name (some-> (re-find #"(?is)<b>Name:</b>\s*(.*?)<br" laps-html)
                     second strip-tags)
        bib (some-> (re-find #"(?is)<b>Bib:</b>\s*(.*?)<br" laps-html)
                    second strip-tags)
        laps-count (parse-long* (some-> (re-find #"(?is)<b>Laps:</b>\s*(\d+)"
                                                laps-html)
                                        second))
        raw-rows (mapv second (re-seq #"(?is)<tr[^>]*>(.*?)</tr>" laps-html))
        header-html (first (filter #(re-find #"(?is)<th[^>]*>" %) raw-rows))
        data-htmls (remove #(re-find #"(?is)<th[^>]*>" %) raw-rows)
        headers (mapv cell-text (re-seq #"(?is)<t[hd][^>]*>(.*?)</t[hd]>"
                                        header-html))
        lap-i (header-index headers "lap")
        km-i (header-index headers "km")
        lap-time-i (header-index headers "lap time")
        lap-length-i (header-index headers "lap length")
        full-time-i (header-index headers "full time")
        read-time-i (header-index headers "readtime")
        rows (->> data-htmls
                  (keep (fn [row-html]
                          (let [cells (mapv cell-text
                                            (re-seq #"(?is)<t[dh][^>]*>(.*?)</t[hd]>"
                                                    row-html))
                                v (fn [i] (when (and i (< i (count cells)))
                                            (nth cells i)))
                                n (parse-long* (v lap-i))
                                km (parse-decimal (v km-i))
                                length (parse-decimal (v lap-length-i))]
                            (when (and (pos-int? n) (some? km))
                              {:n n
                               :km km
                               :lap-time (v lap-time-i)
                               :lap-length-m length
                               :full-time (v full-time-i)
                               :read-time (v read-time-i)}))))
                  (sort-by :n)
                  vec)]
    {:name name :bib bib :laps laps-count :rows rows}))

(defn parse-prefill-metadata
  "Extracts event details from a korido.hu result page shell."
  [html]
  (let [raw-title (some-> (re-find #"(?is)<title>(.*?)</title>" html)
                          second strip-tags)
        title (some-> raw-title
                      (str/split #"\|" 2)
                      last
                      str/trim
                      not-empty)
        h1 (some-> (re-find #"(?is)<h1>(.*?)</h1>" html)
                   second strip-tags)
        location (some-> (re-find #"(?is)<p>([^<]*)</p>" html)
                         second strip-tags)
        date (when-let [[_ y m d] (and location
                                      (re-find #"(\d{4})\.(\d{1,2})\.(\d{1,2})"
                                               location))]
               (str y "-" (if (= 1 (count m)) (str "0" m) m)
                    "-" (if (= 1 (count d)) (str "0" d) d)))
        duration-h (or (some-> (re-find #"(?i)(\d+)\s*H\b" (str h1))
                               second parse-long)
                       (some-> (re-find #"(?i)(\d+)-?Day" (str title))
                               second parse-long
                               (* 24)))
        loc (some-> location (str/split #"," 2) first str/trim)
        [_ city] (if (and loc (str/includes? loc "/"))
                   (str/split loc #"/" 2)
                   [nil loc])
        rc (some-> (re-find #"rc=(\d+)" (str html)) second parse-long)]
    {:rc rc
     :event-name (or title h1)
     :date date
     :city (some-> city str/trim not-empty)
     :country "HUN"
     :duration-h duration-h
     :event-over (boolean (or (str/includes? (str html) "A futam befejeződött")
                              (str/includes? (str html) "befeződött")))}))

(defn fetch-prefill-metadata
  "Fetches a korido.hu result page and returns its parsed prefill metadata."
  [{:keys [host page]}]
  (let [url (str "https://" (or host default-host) "/" page "_result")
        {:keys [body]} (fetch-verified-page url)
        metadata (parse-prefill-metadata body)]
    (when-not (:rc metadata)
      (throw (ex-info "korido page has no race id" {:page page})))
    metadata))

(defn- map-bounded-progress
  "Runs f over coll with at most n workers. Calls on-done with each result as
  soon as it finishes and returns all results."
  [f n coll on-done]
  (if (empty? coll)
    []
    (let [pool (java.util.concurrent.Executors/newFixedThreadPool (int n))
          completion (java.util.concurrent.ExecutorCompletionService. pool)]
      (try
        (doseq [x coll]
          (.submit completion
                   ^java.util.concurrent.Callable
                   (fn [] (f x))))
        (loop [i 0
               acc []]
          (if (< i (count coll))
            (let [result (.get (.take completion))]
              (when on-done (on-done result))
              (recur (inc i) (conj acc result)))
            acc))
        (finally
          (.shutdownNow pool))))))

(defn- fetch-laps [session cfg bib]
  (Thread/sleep lap-delay-ms)
  (let [resp (http-request :get (laps-url cfg bib)
                           {:cookie (:cookie session)})]
    (parse-laps-page (str (:body resp)))))

(defn- fetch-result-table [session cfg]
  (let [resp (http-request :get (result-table-url cfg)
                           {:cookie (:cookie session)})]
    (parse-result-table (str (:body resp)))))

(defn- fingerprint [event-over rows]
  (let [payload (pr-str
                 {:event-over event-over
                  :rows (mapv (juxt :pos :category-pos :bib :name :category
                                    :country :gender :km)
                              (sort-by :bib rows))})
        digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes payload StandardCharsets/UTF_8))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) digest))))

(defn- previous-state [previous]
  (let [m (try
            (when previous (json/read-value previous mapper))
            (catch Exception _ nil))]
    {:fingerprint (:fingerprint m)
     :result (vec (:result m))
     :laps (into {} (map (fn [[k v]] [(name k) v])) (:laps m))}))

(defn- raw-payload [fp event-over rows laps bibs]
  (json/write-value-as-string
   {:fingerprint fp
    :event-over event-over
    :result rows
    :laps (select-keys laps bibs)}))

(defn fetch
  "Current korido.hu state for the event in cfg, as a JSON string, or nil
  when the result table and laps are unchanged since the previous fetch.

  When on-progress is given, calls it with [raw progress] after the result
  table is read and after each completed runner lap fetch, so callers can
  store intermediate snapshots.

  cfg keys: :event-id (rc, e.g. 3600), :page (event slug, e.g. \"2026EMU6\"),
  optional :host and :tz."
  ([cfg previous] (fetch cfg previous nil))
  ([cfg previous on-progress]
   (let [{prev-fp :fingerprint :keys [result laps]} (previous-state previous)
         {:keys [body cookie]} (fetch-verified-page (result-url cfg))
         event-over (boolean (or (str/includes? body "A futam befejeződött")
                                 (str/includes? body "befeződött")))
         session {:cookie cookie}
         rows (fetch-result-table session cfg)
         fp (fingerprint event-over rows)
         bibs (mapv :bib rows)]
     (when-not (and (= fp prev-fp)
                    (every? #(contains? laps %) bibs))
       (let [prev-km (into {} (map (juxt :bib :km)) result)
             to-fetch (->> rows
                           (filter (fn [row]
                                     (or (not (contains? laps (:bib row)))
                                         (not= (get prev-km (:bib row))
                                               (:km row)))))
                           (map :bib)
                           distinct
                           vec)
             total (count bibs)
             already-done (- total (count to-fetch))
             emit (fn [merged completed]
                    (when on-progress
                      (on-progress
                       (raw-payload fp event-over rows merged bibs)
                       {:completed completed :total total})))]
         (when (seq to-fetch)
           (emit laps already-done)
           (let [merged (atom laps)
                 done (atom already-done)]
             (map-bounded-progress
              (fn [bib] [bib (fetch-laps session cfg bib)])
              lap-concurrency
              to-fetch
              (fn [[bib lap-data]]
                (swap! merged assoc bib lap-data)
                (let [completed (swap! done inc)]
                  (when (< completed total)
                    (emit @merged completed)))))
             (raw-payload fp event-over rows @merged bibs))))))))

(defn- sex-kw [v]
  (case (some-> v str str/upper-case)
    "M" :m
    "W" :f
    "F" :f
    "X" :x
    nil))

(defn- runner-sex [row]
  (or (sex-kw (:gender row))
      (some-> (:category row) first str sex-kw)
      (some-> (:country row) (str/split #"_" 2) second sex-kw)))

(defn- country-code [v]
  (when-let [code (some-> v str str/upper-case (str/split #"_" 2) first)]
    (when (re-matches #"[A-Z]{2,3}" code)
      (or (country/iso2 code) code))))

(defn- clock-seconds [v]
  (when-let [s (some-> v str str/trim not-empty)]
    (when (re-matches #"\d+(?::\d{1,2}){1,2}" s)
      (let [parts (mapv parse-long (str/split s #":"))]
        (when (every? some? parts)
          (case (count parts)
            2 (+ (* 60 (first parts)) (second parts))
            3 (+ (* 3600 (first parts)) (* 60 (second parts)) (nth parts 2))))))))

(defn- parse-read-time [tz v]
  (when-let [s (some-> v str str/trim not-empty)]
    (try
      (-> (LocalDateTime/parse s read-time-format)
          (.atZone (ZoneId/of (or tz default-tz)))
          (.toInstant))
      (catch Exception _ nil))))

(defn- partial-rest-m [rows]
  (when-let [rows (seq rows)]
    (let [lens (keep :lap-length-m rows)
          last-len (:lap-length-m (last rows))]
      (if (and last-len (seq lens))
        (let [full (apply max lens)]
          (if (< last-len (- full 0.01))
            (Math/round (double last-len))
            0))
        0))))

(defn- ->runner [laps-by-bib row]
  (when-let [bib (some-> (:bib row) str str/trim not-empty)]
    (let [lap-data (get laps-by-bib bib)
          lap-rows (:rows lap-data)
          sex (runner-sex row)
          country-code (country-code (:country row))
          total-laps (:laps lap-data)
          rest-m (partial-rest-m lap-rows)
          total-km (or (:km row) (:km (last lap-rows)))]
      (cond-> {:runner/id bib
               :runner/name (or (:name row) "")
               :runner/bib bib}
        sex (assoc :runner/sex sex)
        country-code (assoc :runner/country country-code)
        (some? total-laps) (assoc :runner/total-laps total-laps)
        (some? rest-m) (assoc :runner/rest-m rest-m)
        (some? total-km) (assoc :runner/total-km total-km)))))

(defn- passings-for [bib rows tz]
  (->> (sort-by :n (filter #(pos-int? (:n %)) rows))
       (keep (fn [{:keys [n km lap-time full-time read-time]}]
               (let [elapsed (clock-seconds full-time)
                     laps (clock-seconds lap-time)
                     at (parse-read-time tz read-time)]
                 (when (and elapsed laps at (some? km))
                   {:passing/point-id point-id
                    :passing/runner-id bib
                    :passing/n n
                    :passing/at at
                    :passing/elapsed-s elapsed
                    :passing/laps-s laps
                    :passing/km km}))))
       vec))

(defn parse
  "Turns a raw korido fetch payload into the snapshot shape."
  [cfg raw]
  (let [m (try (json/read-value raw mapper) (catch Exception _ nil))
        laps (into {} (map (fn [[k v]] [(name k) v])) (:laps m))
        rows (vec (:result m))
        tz (:tz cfg)
        runners (vec (keep #(->runner laps %) rows))
        passings (vec (mapcat #(passings-for (:runner/id %)
                                             (get-in laps [(:runner/id %) :rows])
                                             tz)
                              runners))]
    {:runners runners
     :passings passings
     :event-over (boolean (:event-over m))}))

(defrecord KoridoSource [cfg]
  source/Source
  (fetch [_ previous] (fetch cfg previous))
  (parse [_ raw] (parse cfg raw))
  source/ProgressSource
  (fetch-with-progress [_ previous on-progress]
    (fetch cfg previous on-progress)))

(defmethod source/create :event/korido [cfg]
  (->KoridoSource cfg))
