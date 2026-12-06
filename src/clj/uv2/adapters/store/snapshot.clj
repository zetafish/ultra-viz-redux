(ns uv2.adapters.store.snapshot
  (:require [jsonista.core :as json]
            [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]
            [uv2.ports.snapshot-store :as store])
  (:import (java.time Instant)
           (java.util Date)))

(def ^:private mapper json/keyword-keys-object-mapper)
(def ^:private opts {:builder-fn rs/as-unqualified-lower-maps})

(defn- json-ready [v]
  (cond
    (instance? Instant v) (.toString ^Instant v)
    (instance? Date v) (.toString (.toInstant ^Date v))
    (map? v) (into {} (map (fn [[k x]] [k (json-ready x)]) v))
    (vector? v) (mapv json-ready v)
    (sequential? v) (mapv json-ready v)
    :else v))

(defn- read-json [v]
  (cond
    (nil? v) nil
    (map? v) v
    :else (json/read-value (str v) mapper)))

(defrecord PgSnapshotStore [datasource]
  store/SnapshotStore
  (put-snapshot! [_ race-id epoch snapshot]
    (jdbc/execute-one!
     datasource
     ["INSERT INTO snapshot (race_id, epoch, snapshot)
         VALUES (?, ?, CAST(? AS jsonb))
       ON CONFLICT (race_id, epoch)
       DO UPDATE SET snapshot = EXCLUDED.snapshot, fetched_at = now()"
      race-id epoch (json/write-value-as-string (json-ready snapshot))]
     opts)
    snapshot)
  (get-snapshot [_ race-id epoch]
    (some-> (jdbc/execute-one! datasource
                               ["SELECT snapshot FROM snapshot
                                  WHERE race_id = ? AND epoch = ?"
                                race-id epoch]
                               opts)
            :snapshot
            read-json))
  (delete-snapshots! [_ race-id]
    (jdbc/execute-one! datasource
                       ["DELETE FROM snapshot WHERE race_id = ?" race-id]
                       opts)
    nil))

(defrecord MemorySnapshotStore [state]
  store/SnapshotStore
  (put-snapshot! [_ race-id epoch snapshot]
    (swap! state assoc [race-id epoch] snapshot)
    snapshot)
  (get-snapshot [_ race-id epoch]
    (get @state [race-id epoch]))
  (delete-snapshots! [_ race-id]
    (swap! state (fn [snapshots]
                   (into {}
                         (remove (fn [[[id _] _]] (= id race-id))
                                 snapshots))))
    nil))

(defn pg [datasource]
  (->PgSnapshotStore datasource))

(defn memory []
  (->MemorySnapshotStore (atom {})))
