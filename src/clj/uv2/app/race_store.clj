(ns uv2.app.race-store
  (:require [jsonista.core :as json]
            [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs])
  (:import (java.sql SQLException Timestamp)
           (java.time Instant OffsetDateTime)
           (java.util Date)))

(defprotocol RaceStore
  (create-race! [store race])
  (list-races [store])
  (get-race [store id]))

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
   :race/last-error (:last_error row)
   :race/created-at (->date (:created_at row))
   :race/updated-at (->date (:updated_at row))})

(defrecord PgRaceStore [datasource]
  RaceStore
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
            row->race)))

(defrecord MemoryRaceStore [state]
  RaceStore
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
    (get-in @state [:races id])))

(defn pg [datasource]
  (->PgRaceStore datasource))

(defn memory []
  (->MemoryRaceStore (atom {:next-id 0 :races {}})))
