(ns uv2.units.admin.model
  (:require [clojure.string :as str]
            [uv2.model.country :as country]))

(defn- label [v]
  (when v (name v)))

(defn- ->ms [v]
  (cond
    (nil? v) nil
    (number? v) v
    (inst? v) (inst-ms v)
    (string? v) #?(:clj (try
                          (.toEpochMilli (java.time.Instant/parse v))
                          (catch Exception _ nil))
                   :cljs (let [n (js/Date.parse v)]
                           (when-not (js/isNaN n) n)))
    :else nil))

(defn race-status
  "Returns :not-started, :started, or :finished for a race at now-ms."
  [race now-ms]
  (let [start (->ms (:race/started-at race))
        finish (->ms (:race/finished-at race))]
    (cond
      (and finish now-ms (>= now-ms finish)) :finished
      (and start now-ms (>= now-ms start)) :started
      :else :not-started)))

(def ^:private status-labels
  {:not-started "not started"
   :started "started"
   :finished "finished"})

(defn- status-label [status]
  (get status-labels status))

(def ^:private activated-states #{:fetching :polling :archived})

(defn- ->kw [v]
  (when v (keyword (name v))))

(defn activation-status
  "Groups the finer activation state into :activated or :deactivated."
  [race]
  (if (activated-states (->kw (:race/activation-state race)))
    :activated
    :deactivated))

(defn- source-label [{:source/keys [type event-id page list contest]}]
  (when-let [parts (seq (remove str/blank?
                                (map str [(label type) event-id page list contest])))]
    (str/join " · " parts)))

(def ^:private raceresult-types #{:event/raceresult "event/raceresult"})
(def ^:private corredors-types #{:event/corredors "event/corredors"})
(def ^:private korido-types #{:event/korido "event/korido"})

(defn- source-url [{:source/keys [type event-id page list contest]}]
  (cond
    (and (contains? raceresult-types type)
         (not (str/blank? (str event-id))))
    (str "https://my.raceresult.com/"
         event-id "/" (if (str/blank? (str page)) "results" page)
         (when (and (not (str/blank? (str contest)))
                    (not (str/blank? (str list))))
           (str "#" contest "_" list)))

    (and (contains? corredors-types type)
         (not (str/blank? (str event-id))))
    (str "https://activitats.corredors.cat/24hores/live/?compe="
         event-id "&race=" (if (str/blank? (str page)) "01" page)
         "&lang=en_US")

    (and (contains? korido-types type)
         (not (str/blank? (str page))))
    (str "https://korido.hu/" page "_result")))

(defn page-data [races ->date now-ms]
  {:rows (mapv (fn [race]
                 (let [code (:race/country race)]
                   {:key (str (:race/id race))
                    :id (:race/id race)
                    :slug (:race/slug race)
                    :name (:race/name race)
                    :date (->date (:race/started-at race))
                    :flag (country/flag-src code)
                    :city (:race/city race)
                    :source (source-label (:race/source race))
                    :source-url (source-url (:race/source race))
                    :race-status (status-label (race-status race now-ms))
                    :activation-status (some-> (activation-status race) name)
                    :state (label (:race/activation-state race))}))
               races)})

(defn initial-form []
  {:race/slug ""
   :race/name ""
   :race/started-at ""
   :race/tz "Europe/Amsterdam"
   :race/country ""
   :race/city ""
   :rules/format "timed"
   :rules/duration-h "24"
   :source/type "event/raceresult"
   :source/event-id ""
   :source/page "results"
   :source/list ""
   :source/contest ""})

(defn- text [v]
  (let [s (some-> v str str/trim)]
    (when-not (str/blank? s) s)))

(def ^:private start-zone-re
  #"^(.+?)\s+([A-Za-z_]+(?:/[A-Za-z0-9_+\-]+)*|Z|[+-]\d{2}:?\d{2})$")

(defn- split-start
  "Splits an inline zone off a start value, e.g.
  \"2026-05-09T12:00 Europe/Amsterdam\" -> [\"2026-05-09T12:00\" \"Europe/Amsterdam\"];
  \"2026-05-09T12:00+02:00\" stays intact."
  [v]
  (when-let [s (text v)]
    (if-let [[_ datetime zone] (re-find start-zone-re s)]
      [datetime zone]
      [s nil])))

(defn- ->long [v]
  (when-let [s (text v)]
    (parse-long s)))

(defn source-form->dto
  "Turns the source fields into the request body used to edit a race source."
  [form]
  {:source/type (keyword (or (text (:source/type form)) "event/raceresult"))
   :source/event-id (->long (:source/event-id form))
   :source/page (text (:source/page form))
   :source/list (or (text (:source/list form)) "")
   :source/contest (or (text (:source/contest form)) "")})

(defn form->dto
  "Turns the onboarding form into the request body. Values are strings or nil,
  matching what the backend coerces."
  [form]
  (let [[start inline-tz] (split-start (:race/started-at form))
        format (keyword (or (text (:rules/format form)) "timed"))
        duration (->long (:rules/duration-h form))
        rules (cond-> {:rules/format format}
                (and (= :timed format) duration)
                (assoc :rules/duration-h duration))]
    (cond-> {:race/slug (text (:race/slug form))
             :race/name (text (:race/name form))
             :race/started-at start
             :race/tz (or inline-tz (text (:race/tz form)))
             :race/rules rules
             :race/source (source-form->dto form)}
      (text (:race/finished-at form)) (assoc :race/finished-at (text (:race/finished-at form)))
      (text (:race/country form)) (assoc :race/country (text (:race/country form)))
      (text (:race/city form)) (assoc :race/city (text (:race/city form))))))

(defn edit-form->dto
  "Like form->dto, but includes the optional fields even when blank so clearing
  them is sent explicitly."
  [form]
  (-> (form->dto form)
      (assoc :race/country (text (:race/country form))
             :race/city (text (:race/city form)))))

(defn- json-key [k]
  (if (keyword? k) (subs (str k) 1) (str k)))

(defn json-ready
  "Recursively converts namespaced keyword keys to strings, because
  `clj->js` drops a keyword's namespace when it makes JS object keys."
  [x]
  (cond
    (map? x) (into {} (map (fn [[k v]] [(json-key k) (json-ready v)]) x))
    (vector? x) (mapv json-ready x)
    (keyword? x) (subs (str x) 1)
    :else x))

(defn form-errors
  "Client-side checks so a bad form is not sent. Returns a map of field to
  message; empty means the form can be submitted."
  [form]
  (let [required [[:race/slug "Slug is required"]
                  [:race/name "Name is required"]
                  [:race/started-at "Start is required"]
                  [:race/tz "Timezone is required"]
                  [:source/event-id "Source event id is required"]
                  [:source/page "Source page is required"]]
        missing (for [[field message] required
                      :when (str/blank? (str (get form field)))]
                  [field message])]
    (cond-> (into {} missing)
      (and (not (str/blank? (str (:rules/duration-h form))))
           (nil? (->long (:rules/duration-h form))))
      (assoc :rules/duration-h "Duration must be a whole number")

      (and (not (str/blank? (str (:source/event-id form))))
           (nil? (->long (:source/event-id form))))
      (assoc :source/event-id "Source event id must be a number"))))

(defn valid? [form]
  (empty? (form-errors form)))

(def ^:private editable-states #{:onboarded :archived})

(defn editable-state?
  "True when a race's source may be edited without a reset first."
  [race]
  (contains? editable-states (->kw (:race/activation-state race))))

(defn source-form
  "The source fields of a race as strings, for the edit form."
  [race]
  (let [source (:race/source race)
        type (:source/type source)]
    {:source/type (cond
                    (keyword? type) (subs (str type) 1)
                    (some? type) (str type)
                    :else "")
     :source/event-id (some-> (:source/event-id source) str)
     :source/page (or (:source/page source) "")
     :source/list (or (:source/list source) "")
     :source/contest (or (:source/contest source) "")}))

#?(:clj
   (defn- ->form-instant [v]
     (cond
       (nil? v) ""
       (inst? v) (str (.toInstant ^java.util.Date v))
       :else (str v)))
   :cljs
   (defn- ->form-instant [v]
     (cond
       (nil? v) ""
       (string? v) v
       (inst? v) (.toISOString v)
       :else (str v))))

(defn race-form
  "The full admin form prefilled from a race. Only the source fields are
  editable; the rest give context."
  [race]
  (let [rules (:race/rules race)]
    (merge (source-form race)
           {:race/slug (or (:race/slug race) "")
            :race/name (or (:race/name race) "")
            :race/started-at (->form-instant (:race/started-at race))
            :race/tz (or (:race/tz race) "")
            :rules/format (or (some-> (:rules/format rules) name) "timed")
            :rules/duration-h (some-> (:rules/duration-h rules) str)
            :race/country (or (:race/country race) "")
            :race/city (or (:race/city race) "")})))

(defn source-form-errors
  "Client-side checks for the source edit form."
  [form]
  (let [required [[:source/event-id "Source event id is required"]
                  [:source/page "Source page is required"]]
        missing (for [[field message] required
                      :when (str/blank? (str (get form field)))]
                  [field message])]
    (cond-> (into {} missing)
      (and (not (str/blank? (str (:source/event-id form))))
           (nil? (->long (:source/event-id form))))
      (assoc :source/event-id "Source event id must be a number"))))

(defn valid-source? [form]
  (empty? (source-form-errors form)))

(def ^:private publish-url-re
  #"(?:https?://)?([^/]+)/(\d+)/([^/?#]+)")

(defn parse-publish-url
  "Parses a raceresult publish URL like
  https://my.raceresult.com/336870/results#1_5E0213.
  Returns {:host :event-id :page :contest :list} or nil."
  [s]
  (when-let [s (some-> s str str/trim not-empty)]
    (let [[base fragment] (str/split s #"#" 2)
          [_ host event-id page] (re-find publish-url-re (str/lower-case (or base "")))
          [_ contest list-id] (re-find #"^(\d+)_([A-Za-z0-9]+)$" (or fragment ""))]
      (when (and host event-id page)
        {:host host
         :event-id (parse-long event-id)
         :page page
         :contest contest
         :list list-id}))))

(def ^:private korido-url-re
  #"(?i)^(?:https?://)?(?:www\.)?korido\.hu/([A-Za-z0-9_-]+)_result/?$")

(defn parse-korido-url
  "Parses a korido.hu result URL like https://korido.hu/2026EMU6_result.
  Returns {:source :korido :host \"korido.hu\" :page \"2026EMU6\"} or nil."
  [s]
  (when-let [s (some-> s str str/trim not-empty)]
    (let [base (first (str/split s #"[?#]" 2))]
      (when-let [[_ page] (re-find korido-url-re base)]
        {:source :korido
         :host "korido.hu"
         :page page}))))

(def ^:private corredors-url-re
  #"(?i)^(?:https?://)?([^/]+)(/24hores/live/[^?#]*)(?:\?([^#]*))?")

(defn- query-map [query]
  (when query
    (into {}
          (keep (fn [pair]
                  (let [[k v] (str/split pair #"=" 2)]
                    (when-not (str/blank? k)
                      [(keyword (str/lower-case k)) v])))
                (str/split query #"&")))))

(defn parse-corredors-url
  "Parses a corredors.cat live-results URL like
  https://activitats.corredors.cat/24hores/live/2024.php?lang=en_US or
  https://activitats.corredors.cat/24hores/live/?compe=20261212&race=01.
  Returns {:source :corredors :host ... :path ...}, with optional :event-id
  from ?compe= and :page from ?race=; nil when the URL is not supported."
  [s]
  (when-let [s (some-> s str str/trim not-empty)]
    (let [base (first (str/split s #"#" 2))
          [_ host path query] (re-find corredors-url-re base)]
      (when (and host path
                 (= (str/lower-case host) "activitats.corredors.cat")
                 (re-matches #"(?i)^/24hores/live/(?:[A-Za-z0-9._-]+\.php)?$"
                             path))
        (let [params (query-map query)
              compe (some-> (:compe params) str str/trim not-empty)
              event-id (when (and compe (re-matches #"\d+" compe))
                         (parse-long compe))
              race (some-> (:race params) str str/trim not-empty)]
          (cond-> {:source :corredors
                   :host "activitats.corredors.cat"
                   :path path}
            event-id (assoc :event-id event-id)
            race (assoc :page race)))))))

(defn- slugify [s]
  (-> (str s)
      str/lower-case
      (str/replace #"[^a-z0-9]+" "-")
      (str/replace #"^-+|-+$" "")))

(defn- duration-hours [label]
  (when-let [[_ n] (re-find #"^\s*(\d+)\s*(?:u?hrs?|hours?|uur)"
                            (str/lower-case (str label)))]
    (parse-long n)))

(defn- backyard? [s]
  (boolean (re-find #"(?i)backyard|\bbyu\b" (str s))))

(defn- hours-label [h]
  (when (pos-int? h)
    (str h " " (if (= 1 h) "hour" "hours"))))

(defn- compe-date [compe-id]
  (let [s (some-> compe-id str)]
    (when (re-matches #"\d{8}" s)
      (str (subs s 0 4) "-" (subs s 4 6) "-" (subs s 6 8)))))

(defn- label-duration [label]
  (or (duration-hours label)
      (when-let [[_ n] (re-find #"(?i)^\s*(\d+)\s*h\b" (str label))]
        (parse-long n))
      (when-let [[_ n] (re-find #"(?i)^\s*equips\s+(\d+)" (str label))]
        (parse-long n))))

(defn- race-name
  "Builds the display name used in the race overview, e.g.
  \"24hrs Sittard 2025: 24 hours\"."
  [event-name year duration-h]
  (when event-name
    (let [with-year (cond
                      (nil? year) event-name
                      (str/ends-with? event-name year) event-name
                      :else (str event-name " " year))
          hours (hours-label duration-h)]
      (if hours (str with-year ": " hours) with-year))))

(defn- pad2 [n]
  (let [s (str n)]
    (if (= 1 (count s)) (str "0" s) s)))

(defn- info-start
  "Extracts a start from TabConfig.InfoText when it states one, e.g.
  \"START: 20-04-2024 @10:00\". Returns a datetime-local string or nil."
  [info]
  (when-let [[_ d m y hh mm]
             (re-find #"start:\s*(\d{1,2})[-./](\d{1,2})[-./](\d{4})\s*@?\s*(\d{1,2}):(\d{2})"
                      (str/lower-case (str info)))]
    (str y "-" (pad2 (parse-long m)) "-" (pad2 (parse-long d))
         "T" (pad2 (parse-long hh)) ":" (pad2 (parse-long mm)))))

(def ^:private country-tz
  {"NED" "Europe/Amsterdam" "BEL" "Europe/Brussels" "GER" "Europe/Berlin"
   "FRA" "Europe/Paris" "GBR" "Europe/London" "IRL" "Europe/Dublin"
   "ESP" "Europe/Madrid" "ITA" "Europe/Rome" "POR" "Europe/Lisbon"
   "SUI" "Europe/Zurich" "AUT" "Europe/Vienna" "POL" "Europe/Warsaw"
   "CZE" "Europe/Prague" "SVK" "Europe/Bratislava" "HUN" "Europe/Budapest"
   "SWE" "Europe/Stockholm" "NOR" "Europe/Oslo" "DEN" "Europe/Copenhagen"
   "FIN" "Europe/Helsinki"})

(def ^:private review-labels
  {:race/slug "slug"
   :race/started-at "start time"
   :race/tz "timezone"
   :rules/duration-h "duration"
   :source/page "source page"
   :source/list "list"
   :source/contest "contest"})

(defn- select-list [config parsed]
  (let [lists (get-in config ["TabConfig" "Lists"] [])
        contest (:contest parsed)]
    (or (some #(when (= (:list parsed) (get % "ID")) %) lists)
        (some #(when (and contest (= contest (get % "Contest"))) %) lists)
        (first lists))))

(def ^:private corredors-event-name "24 Hores de Barcelona")

(defn derive-corredors-form
  "Builds form updates from a parsed corredors.cat URL and page metadata
  {:compe-id <int> :default-race <id> :races <id -> label>}."
  [parsed metadata]
  (let [compe-id (or (:event-id parsed) (:compe-id metadata))
        date (compe-date compe-id)
        year (some-> date (subs 0 4))
        page (or (:page parsed) (:default-race metadata) "01")
        base-page (if (str/starts-with? page "P_") (subs page 2 4) page)
        label (or (get (:races metadata) page)
                  (get (:races metadata) base-page))
        duration (label-duration label)
        event-name corredors-event-name
        name (race-name event-name year duration)
        base-slug (slugify event-name)
        dated-slug (cond
                     (nil? base-slug) nil
                     (or (nil? year) (str/ends-with? base-slug year)) base-slug
                     :else (str base-slug "-" year))
        slug (when dated-slug
               (str dated-slug (when duration (str "-timed-" duration))))
        start (some-> date (str "T12:00"))
        review (cond-> [:race/slug :race/started-at :race/tz]
                 (nil? duration) (conj :rules/duration-h)
                 (nil? label) (conj :source/page))
        form (cond-> {:source/type "event/corredors"
                      :source/event-id (some-> compe-id str)
                      :source/page page
                      :source/list ""
                      :source/contest ""
                      :rules/format "timed"
                      :rules/duration-h (or (some-> duration str) "")
                      :race/country "ESP"
                      :race/city "Barcelona"
                      :race/tz (get country-tz "ESP")}
               name (assoc :race/name name)
               slug (assoc :race/slug slug)
               start (assoc :race/started-at start))
        message (if (seq review)
                  (str "Imported " (or name "event") ". Confirm "
                       (str/join ", " (map review-labels review)) ".")
                  (str "Imported " (or name "event") "."))]
    {:form form :review review :message message}))

(defn- korido-short-name
  "The page title often has a long championship subtitle after a slash; keep
  the first part and drop a leading roman-numeral edition like \"XV.\"."
  [event-name]
  (when-let [s (text event-name)]
    (let [head (-> s
                   (str/split #"\s+/\s+" 2)
                   first
                   str/trim)
          head (str/replace head #"(?i)^[IVXLC]+\.?\s+" "")]
      (text head))))

(defn derive-korido-form
  "Builds form updates from a parsed korido.hu URL and page metadata
  {:rc <int> :event-name ... :date \"YYYY-MM-DD\" :city ... :country ...
   :duration-h ...}."
  [parsed metadata]
  (let [rc (:rc metadata)
        page (:page parsed)
        date (:date metadata)
        year (some-> date (subs 0 4))
        event-name (or (korido-short-name (:event-name metadata))
                       (:event-name metadata))
        duration (:duration-h metadata)
        name (race-name event-name year duration)
        base-slug (some-> event-name slugify not-empty)
        dated-slug (cond
                     (nil? base-slug) nil
                     (or (nil? year) (str/ends-with? base-slug year)) base-slug
                     :else (str base-slug "-" year))
        slug (when dated-slug
               (str dated-slug (when duration (str "-timed-" duration))))
        start (when date (str date "T12:00"))
        country (or (:country metadata) "HUN")
        review (cond-> [:race/slug :race/started-at :race/tz]
                 (nil? duration) (conj :rules/duration-h))
        form (cond-> {:source/type "event/korido"
                      :source/event-id (some-> rc str)
                      :source/page page
                      :source/list ""
                      :source/contest ""
                      :rules/format "timed"
                      :rules/duration-h (or (some-> duration str) "")
                      :race/country country
                      :race/city (or (:city metadata) "")
                      :race/tz (get country-tz country)}
               name (assoc :race/name name)
               slug (assoc :race/slug slug)
               start (assoc :race/started-at start))
        message (if (seq review)
                  (str "Imported " (or name "event") ". Confirm "
                       (str/join ", " (map review-labels review)) ".")
                  (str "Imported " (or name "event") "."))]
    {:form form :review review :message message}))

(defn derive-form
  "Builds form updates from a parsed publish URL, the config JSON (string
  keys, as decoded from the wire) and the page's schema.org JSON-LD map.
  Returns {:form :review :message}; :review lists fields the admin should
  confirm because they were inferred or could not be derived."
  [parsed config ld]
  (let [list (select-list config parsed)
        contest (or (:contest parsed) (get list "Contest"))
        label (get-in config ["contests" contest])
        event-name (or (some-> (get config "eventname") str str/trim not-empty)
                       (some-> (get ld "name") str str/trim not-empty))
        start-date (some->> (get ld "startDate") (re-find #"^\d{4}-\d{2}-\d{2}"))
        year (some-> start-date (subs 0 4))
        info (get-in config ["TabConfig" "InfoText"])
        explicit-start (info-start info)
        start (or explicit-start (some-> start-date (str "T00:00")))
        country-code (some-> (get-in ld ["location" "address" "addressCountry"])
                             country/alpha3)
        city (get-in ld ["location" "address" "addressLocality"])
        byu? (or (backyard? label) (backyard? event-name))
        duration (when-not byu?
                   (or (duration-hours label) (duration-hours event-name)))
        rules-format (if byu? "byu" "timed")
        name (race-name event-name year duration)
        base-slug (some-> event-name slugify not-empty)
        dated-slug (cond
                     (nil? base-slug) nil
                     (or (nil? year) (str/ends-with? base-slug year)) base-slug
                     :else (str base-slug "-" year))
        slug (when dated-slug
               (str dated-slug
                    (when duration (str "-timed-" duration))))
        review (cond-> []
                 true (conj :race/slug)
                 (nil? explicit-start) (conj :race/started-at)
                 true (conj :race/tz)
                 (nil? list) (conj :source/list)
                 (str/blank? (str contest)) (conj :source/contest))
        form (cond-> {:source/type "event/raceresult"
                      :source/event-id (str (:event-id parsed))
                      :source/page (:page parsed)
                      :source/list (or (:list parsed) (get list "ID") "")
                      :source/contest (or contest "")
                      :rules/format rules-format
                      :rules/duration-h (or (some-> duration str) "")}
               name (assoc :race/name name)
               slug (assoc :race/slug slug)
               start (assoc :race/started-at start)
               country-code (assoc :race/country country-code)
               city (assoc :race/city city)
               (get country-tz country-code) (assoc :race/tz (get country-tz country-code)))
        message (if (seq review)
                  (str "Imported " (or name "event") ". Confirm "
                       (str/join ", " (map review-labels review)) ".")
                  (str "Imported " (or name "event") "."))]
    {:form form :review review :message message}))

;; (def parsed (parse-publish-url "https://my.raceresult.com/336870/results#2_65F4E1"))

;; (derive-form parsed )
