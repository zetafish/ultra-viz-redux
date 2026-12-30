(ns uv2.app.races
  (:require [clojure.string :as str]
            [malli.core :as m]
            [uv2.ports.race-store :as store]
            [uv2.ports.snapshot-store :as snapshots]
            [uv2.ports.source :as source]
            [uv2.schema :as schema])
  (:import (java.time Instant LocalDate LocalDateTime OffsetDateTime
                      ZoneId ZoneOffset)
           (java.util Date)
           (java.util.concurrent ConcurrentHashMap)
           (java.util.concurrent.locks ReentrantLock)))

(defn- zone-id [tz]
  (when tz
    (try
      (ZoneId/of (str tz))
      (catch Exception e
        (throw (ex-info "invalid timezone" {:type :invalid :value tz} e))))))

(defn- ->date
  "Parses an ISO instant, an offset date-time, or a local date/time in tz."
  [v tz]
  (cond
    (nil? v) nil
    (inst? v) v
    (string? v)
    (let [v (str/trim v)
          zone (or (zone-id tz) ZoneOffset/UTC)]
      (try
        (Date/from (Instant/parse v))
        (catch Exception _
          (try
            (Date/from (.toInstant (OffsetDateTime/parse v)))
            (catch Exception _
              (try
                (Date/from (.toInstant (.atZone (LocalDateTime/parse v) zone)))
                (catch Exception _
                  (try
                    (Date/from (.toInstant (.atStartOfDay (LocalDate/parse v) zone)))
                    (catch Exception e
                      (throw (ex-info "invalid date"
                                      {:type :invalid :value v} e)))))))))))
    (instance? OffsetDateTime v) (Date/from (.toInstant ^OffsetDateTime v))
    (instance? Instant v) (Date/from ^Instant v)
    :else v))

(defn- ->keyword [v]
  (if (keyword? v) v (keyword (str v))))

(defn- coerce-rules [rules]
  (cond-> rules
    (string? (:rules/format rules)) (update :rules/format ->keyword)
    (string? (:rules/duration-h rules)) (update :rules/duration-h parse-long)))

(defn- without-nils [m]
  (into {} (remove (fn [[_ v]] (nil? v)) m)))

(defn- coerce-source [source]
  (-> source
      (update :source/type ->keyword)
      (update :source/list #(or % ""))
      (update :source/contest #(or % ""))
      without-nils))

(defn- coerce [dto]
  (let [tz (:race/tz dto)]
    (zone-id tz)
    (-> dto
        (update :race/started-at ->date tz)
        (update :race/finished-at ->date tz)
        (update :race/rules #(some-> % coerce-rules without-nils))
        (update :race/source coerce-source)
        without-nils)))

(defn- timed-finished-at [race]
  (let [{:rules/keys [format duration-h]} (:race/rules race)
        start (:race/started-at race)]
    (when (and (= :timed format) (pos-int? duration-h) (inst? start))
      (Date. (+ (.getTime ^Date start) (* 3600000 (long duration-h)))))))

(defn- fill-finished-at [race]
  (if-let [finished-at (or (:race/finished-at race) (timed-finished-at race))]
    (assoc race :race/finished-at finished-at)
    race))

(defn onboard! [race-store dto]
  (let [race (-> (coerce dto)
                 fill-finished-at
                 (assoc :race/activation-state :onboarded
                        :race/epoch 1))]
    (if-let [explain (m/explain schema/Onboarding race)]
      (throw (ex-info "invalid race" {:type :invalid :explain explain}))
      (store/create-race! race-store race))))

(defn list! [race-store]
  (store/list-races race-store))

(defn find-by-slug [race-store slug]
  (some #(when (= slug (:race/slug %)) %) (store/list-races race-store)))

(defn- require-race [race-store race-id]
  (or (store/get-race race-store race-id)
      (throw (ex-info "race not found" {:type :not-found}))))

(defn- source-config [race]
  (let [s (:race/source race)]
    (cond-> {:source/type (:source/type s)
             :event-id (:source/event-id s)
             :page (:source/page s)
             :tz (:race/tz race)}
      (not (str/blank? (:source/list s))) (assoc :list (:source/list s))
      (not (str/blank? (:source/contest s))) (assoc :contest (:source/contest s)))))

(defn- finished? [race now]
  (let [finished-at (:race/finished-at race)]
    (and finished-at
         (<= (.getTime ^Date finished-at) (.getTime ^Date now)))))

(defn- result [outcome race & {:as extra}]
  (merge {:outcome outcome :race race} extra))

(def ^:private activation-locks (ConcurrentHashMap.))

(defn- activation-lock [race-id]
  (let [id (long race-id)]
    (or (.get activation-locks id)
        (let [lock (ReentrantLock.)]
          (or (.putIfAbsent activation-locks id lock) lock)))))

(defn activate!
  "Fetches the race's full source once and stores the fold. A finished race is
  archived; a live race is left paused until the poller exists. A second
  activation while one is in flight is rejected instead of fetching again."
  ([race-store snapshot-store race-id now]
   (activate! race-store snapshot-store source/create race-id now))
  ([race-store snapshot-store make-source race-id now]
   (let [race (require-race race-store race-id)
         lock (activation-lock race-id)]
     (if-not (.tryLock lock)
       (result :already-activating (require-race race-store race-id))
       (try
         (let [race (require-race race-store race-id)
               epoch (:race/epoch race)
               stored (snapshots/get-snapshot snapshot-store race-id epoch)
               complete? (and stored (:race/fetched-at race))]
           (cond
             complete?
             (if (finished? race now)
               (result :already-finished race)
               (result :already-fetched
                       (store/set-activation-state! race-store race-id :paused)))

             :else
             (do
               (store/set-activation-state! race-store race-id :fetching)
               (store/set-sync-progress! race-store race-id nil)
               (try
                 (let [src (make-source (source-config race))
                       on-progress
                       (fn [raw progress]
                         (when raw
                           (let [partial (source/parse src raw)
                                 fold (dissoc partial :event-over)]
                             (snapshots/put-snapshot!
                              snapshot-store race-id epoch fold)
                             (store/set-sync-progress! race-store race-id
                                                       progress))))
                       raw (source/fetch-reporting src nil on-progress)
                       snapshot (source/parse src raw)
                       over? (or (:event-over snapshot) (finished? race now))
                       fold (dissoc snapshot :event-over)
                       final (if over? :archived :paused)]
                   (snapshots/put-snapshot! snapshot-store race-id epoch fold)
                   (store/mark-fetched! race-store race-id)
                   (result (if over? :archived :fetched)
                           (store/set-activation-state! race-store race-id final)
                           :runners (count (:runners fold))
                           :passings (count (:passings fold))))
                 (catch Exception e
                   (result :error
                           (store/mark-error! race-store race-id (ex-message e))
                           :message (ex-message e)))))))
         (finally
           (.unlock lock)))))))

(defn stop! [race-store race-id]
  (let [race (require-race race-store race-id)]
    (if (#{:fetching :polling :paused} (:race/activation-state race))
      (result :stopped (store/set-activation-state! race-store race-id :paused))
      (result :noop race :message "Race is not active."))))

(defn reset-race! [race-store race-id]
  (require-race race-store race-id)
  (result :reset (store/reset-race! race-store race-id)))

(defn delete-race! [race-store snapshot-store race-id]
  (let [race (require-race race-store race-id)]
    (snapshots/delete-snapshots! snapshot-store race-id)
    (store/delete-race! race-store race-id)
    (result :deleted race)))

(def ^:private editable-states #{:onboarded :archived})

(defn- edit-dto
  "Accepts either a full race dto or a bare source map."
  [dto]
  (if (or (contains? dto :race/source)
          (some #(contains? dto %) [:race/slug :race/name :race/started-at
                                    :race/tz :race/rules :race/country
                                    :race/city]))
    dto
    {:race/source dto}))

(defn- refresh-finished-at
  "Recomputes a timed race's finish from its start and duration when the edit
  touches timing, unless the caller supplied a finish explicitly."
  [race dto]
  (if (or (contains? dto :race/finished-at)
          (not (some #(contains? dto %)
                     [:race/started-at :race/rules])))
    race
    (if-let [finished-at (timed-finished-at race)]
      (assoc race :race/finished-at finished-at)
      race)))

(defn edit-race!
  "Changes an onboarded or archived race's fields, returns it to onboarded,
  and bumps the epoch so any previous snapshot is no longer served. A race with
  live data must be reset first."
  [race-store race-id dto]
  (let [race (require-race race-store race-id)]
    (when-not (editable-states (:race/activation-state race))
      (throw (ex-info "reset the race before editing it"
                      {:type :conflict :reason :live-data})))
    (let [edited (-> (merge race (edit-dto dto))
                     coerce
                     (refresh-finished-at dto))]
      (if-let [explain (m/explain schema/Onboarding edited)]
        (throw (ex-info "invalid race" {:type :invalid :explain explain}))
        (result :edited (store/update-race! race-store race-id edited))))))
