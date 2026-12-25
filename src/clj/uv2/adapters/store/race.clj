(ns uv2.adapters.store.race
  (:require [clojure.string :as str]
            [jsonista.core :as json]
            [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]
            [uv2.ports.race-store :as store])
  (:import (java.sql SQLException Timestamp)
           (java.time Instant OffsetDateTime)
           (java.util Date)))

(def ^:private mapper json/keyword-keys-object-mapper)
(def ^:private opts {:builder-fn rs/as-unqualified-lower-maps})

(defn- ->date [v]
  (cond
    (nil? v) nil
    (inst? v) v
    (instance? Timestamp v) (Date. (.getTime ^Timestamp v))
    (instance? OffsetDateTime v) (Date/from (.toInstant ^OffsetDateTime v))
    (instance? Instant v) (Date/from ^Instant v)
    (string? v) (Date/from (Instant/parse v))
    :else v))

(defn- ->ts [v]
  (when v (Timestamp. (.getTime ^Date v))))

(defn- ->json [v]
  (json/write-value-as-string v))

(defn- source-type-str [t]
  (if (keyword? t) (subs (str t) 1) (str t)))

(defn- duplicate-reason [^SQLException e]
  (let [message (str (.getMessage e))]
    (cond
      (str/includes? message "race_slug_key") :duplicate-slug
      (str/includes? message "race_source_unique") :duplicate-source
      :else :duplicate)))

(defn- state-str [t]
  (if (keyword? t) (name t) (str t)))

(defn- read-json [v]
  (cond
    (nil? v) nil
    (map? v) v
    :else (json/read-value (str v) mapper)))

(defn- row->race [row]
  {:race/id (:id row)
   :race/slug (:slug row)
   :race/name (:name row)
   :race/started-at (->date (:started_at row))
   :race/finished-at (->date (:finished_at row))
   :race/tz (:tz row)
   :race/rules (read-json (:rules row))
   :race/country (:country row)
   :race/city (:city row)
   :race/source {:source/type (keyword (:source_type row))
                 :source/event-id (:source_event_id row)
                 :source/page (:source_page row)
                 :source/list (:source_list row)
                 :source/contest (:source_contest row)}
   :race/activation-state (keyword (:activation_state row))
   :race/epoch (:epoch row)
   :race/fetched-at (->date (:fetched_at row))
   :race/sync (when (some? (:sync_total row))
                {:completed (or (:sync_completed row) 0)
                 :total (:sync_total row)})
   :race/last-error (:last_error row)
   :race/created-at (->date (:created_at row))
   :race/updated-at (->date (:updated_at row))})

(defrecord PgRaceStore [datasource]
  store/RaceStore
  (create-race! [_ race]
    (try
      (-> (jdbc/execute-one!
           datasource
           ["INSERT INTO race
               (slug, name, started_at, finished_at, tz, rules, country, city,
                source_type, source_event_id, source_page, source_list,
                source_contest)
             VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, ?)
             RETURNING *"
            (:race/slug race)
            (:race/name race)
            (->ts (:race/started-at race))
            (->ts (:race/finished-at race))
            (:race/tz race)
            (->json (:race/rules race))
            (:race/country race)
            (:race/city race)
            (source-type-str (get-in race [:race/source :source/type]))
            (get-in race [:race/source :source/event-id])
            (get-in race [:race/source :source/page])
            (or (get-in race [:race/source :source/list]) "")
            (or (get-in race [:race/source :source/contest]) "")]
           opts)
          row->race)
      (catch SQLException e
        (if (= "23505" (.getSQLState e))
          (throw (ex-info "race already exists" {:type :conflict} e))
          (throw e)))))
  (list-races [_]
    (->> (jdbc/execute! datasource
                        ["SELECT * FROM race ORDER BY started_at DESC, id ASC"]
                        opts)
         (mapv row->race)))
  (get-race [_ id]
    (some-> (jdbc/execute-one! datasource ["SELECT * FROM race WHERE id = ?" id] opts)
            row->race))
  (set-activation-state! [_ id state]
    (-> (jdbc/execute-one!
         datasource
         ["UPDATE race
             SET activation_state = ?, updated_at = now()
           WHERE id = ?
           RETURNING *"
          (state-str state) id]
         opts)
        row->race))
  (set-sync-progress! [_ id progress]
    (-> (jdbc/execute-one!
         datasource
         ["UPDATE race
             SET sync_completed = ?, sync_total = ?, updated_at = now()
           WHERE id = ?
           RETURNING *"
          (:completed progress) (:total progress) id]
         opts)
        row->race))
  (mark-fetched! [_ id]
    (-> (jdbc/execute-one!
         datasource
         ["UPDATE race
             SET fetched_at = now(), sync_completed = NULL, sync_total = NULL,
                 updated_at = now()
           WHERE id = ?
           RETURNING *"
          id]
         opts)
        row->race))
  (mark-error! [_ id message]
    (-> (jdbc/execute-one!
         datasource
         ["UPDATE race
             SET activation_state = 'error', last_error = ?,
                 sync_completed = NULL, sync_total = NULL, updated_at = now()
           WHERE id = ?
           RETURNING *"
          message id]
         opts)
        row->race))
  (reset-race! [_ id]
    (-> (jdbc/execute-one!
         datasource
         ["UPDATE race
             SET activation_state = 'onboarded', epoch = epoch + 1,
                 fetched_at = NULL, last_error = NULL,
                 sync_completed = NULL, sync_total = NULL, updated_at = now()
           WHERE id = ?
           RETURNING *"
          id]
         opts)
        row->race))
  (delete-race! [_ id]
    (some-> (jdbc/execute-one!
             datasource
             ["DELETE FROM race WHERE id = ? RETURNING *" id]
             opts)
            row->race))
  (update-race! [_ id race]
    (try
      (-> (jdbc/execute-one!
           datasource
           ["UPDATE race
               SET slug = ?, name = ?, started_at = ?, finished_at = ?, tz = ?,
                   rules = CAST(? AS jsonb), country = ?, city = ?,
                   source_type = ?, source_event_id = ?, source_page = ?,
                   source_list = ?, source_contest = ?,
                   activation_state = 'onboarded', epoch = epoch + 1,
                   fetched_at = NULL, last_error = NULL,
                   sync_completed = NULL, sync_total = NULL, updated_at = now()
             WHERE id = ?
             RETURNING *"
            (:race/slug race)
            (:race/name race)
            (->ts (:race/started-at race))
            (->ts (:race/finished-at race))
            (:race/tz race)
            (->json (:race/rules race))
            (:race/country race)
            (:race/city race)
            (source-type-str (get-in race [:race/source :source/type]))
            (get-in race [:race/source :source/event-id])
            (get-in race [:race/source :source/page])
            (or (get-in race [:race/source :source/list]) "")
            (or (get-in race [:race/source :source/contest]) "")
            id]
           opts)
          row->race)
      (catch SQLException e
        (if (= "23505" (.getSQLState e))
          (throw (ex-info "race already exists"
                          {:type :conflict :reason (duplicate-reason e)} e))
          (throw e))))))

(defn- update-race [state id f]
  (locking state
    (when-let [race (get-in @state [:races id])]
      (let [race' (f race)]
        (swap! state assoc-in [:races id] race')
        race'))))

(defrecord MemoryRaceStore [state]
  store/RaceStore
  (create-race! [_ race]
    (let [now (Date.)]
      (locking state
        (let [races (:races @state)]
          (when (or (some #(= (:race/slug %) (:race/slug race)) (vals races))
                    (some #(= (:race/source %) (:race/source race)) (vals races)))
            (throw (ex-info "race already exists" {:type :conflict})))
          (let [id (inc (:next-id @state))
                race (assoc race
                            :race/id id
                            :race/created-at now
                            :race/updated-at now)]
            (swap! state (fn [s]
                           (-> s
                               (update :next-id inc)
                               (assoc-in [:races id] race))))
            race)))))
  (list-races [_]
    (->> (vals (:races @state))
         (sort-by (juxt :race/started-at :race/id))
         reverse
         vec))
  (get-race [_ id]
    (get-in @state [:races id]))
  (set-activation-state! [_ id activation-state]
    (update-race state id
                 #(assoc % :race/activation-state activation-state
                         :race/updated-at (Date.))))
  (set-sync-progress! [_ id progress]
    (update-race state id
                 #(if progress
                    (assoc % :race/sync progress
                           :race/updated-at (Date.))
                    (-> %
                        (dissoc :race/sync)
                        (assoc :race/updated-at (Date.))))))
  (mark-fetched! [_ id]
    (update-race state id
                 #(-> %
                      (assoc :race/fetched-at (Date.)
                             :race/updated-at (Date.))
                      (dissoc :race/sync))))
  (mark-error! [_ id message]
    (update-race state id
                 #(-> %
                      (assoc :race/activation-state :error
                             :race/last-error message
                             :race/updated-at (Date.))
                      (dissoc :race/sync))))
  (reset-race! [_ id]
    (update-race state id
                 #(-> %
                      (assoc :race/activation-state :onboarded
                             :race/epoch (inc (:race/epoch %))
                             :race/fetched-at nil
                             :race/last-error nil
                             :race/updated-at (Date.))
                      (dissoc :race/sync))))
  (delete-race! [_ id]
    (locking state
      (let [race (get-in @state [:races id])]
        (swap! state update :races dissoc id)
        race)))
  (update-race! [_ id race]
    (locking state
      (let [races (:races @state)
            source (-> (:race/source race)
                       (update :source/list #(or % ""))
                       (update :source/contest #(or % "")))
            race (assoc race :race/source source)]
        (when (some (fn [other]
                      (and (not= id (:race/id other))
                           (= (:race/slug race) (:race/slug other))))
                    (vals races))
          (throw (ex-info "race already exists"
                          {:type :conflict :reason :duplicate-slug})))
        (when (some (fn [other]
                      (and (not= id (:race/id other))
                           (= source (:race/source other))))
                    (vals races))
          (throw (ex-info "race already exists"
                          {:type :conflict :reason :duplicate-source})))
        (update-race state id
                     #(-> (merge % race)
                          (assoc :race/activation-state :onboarded
                                 :race/epoch (inc (:race/epoch %))
                                 :race/fetched-at nil
                                 :race/last-error nil
                                 :race/updated-at (Date.))
                          (dissoc :race/sync)))))))

(defn pg [datasource]
  (->PgRaceStore datasource))

(defn memory []
  (->MemoryRaceStore (atom {:next-id 0 :races {}})))
