(ns uv2.app.standings
  (:require [clojure.java.io :as io]
            [jsonista.core :as json]))

(def ^:private fixture-slugs
  ["sittard-2022" "sittard-2023" "sittard-2024" "sittard-2025" "sittard-2026"])

(def ^:private mapper json/keyword-keys-object-mapper)

(defn- read-fixture [slug]
  (json/read-value (slurp (io/resource (str "fixtures/" slug ".json"))) mapper))

(defn- round1 [x]
  (/ (Math/round (* (double x) 10.0)) 10.0))

(defn- latest-passings [passings]
  (->> (group-by :passing/runner-id passings)
       (map (fn [[runner-id ps]]
              [runner-id (last (sort-by :passing/n ps))]))
       (into {})))

(defn- standing [runner p]
  (let [laps (:passing/n p)
        km (round1 (:passing/km p))
        time-s (:passing/elapsed-s p)]
    {:runner/id (:runner/id runner)
     :runner/name (:runner/name runner)
     :standing/laps laps
     :standing/km km
     :standing/time-seconds time-s
     :standing/avg-pace-s-per-km (long (Math/round (/ (double time-s) km)))
     :standing/last-lap-seconds (:passing/laps-s p)}))

(defn derive-standings [snapshot]
  (let [runners (into {} (map (juxt :runner/id identity) (:runners snapshot)))]
    (->> (latest-passings (:passings snapshot))
         (keep (fn [[runner-id p]]
                 (when-let [r (get runners runner-id)]
                   (standing r p))))
         (sort-by (juxt (comp - :standing/laps) :standing/time-seconds))
         (map-indexed (fn [i row] (assoc row :standing/position (inc i))))
         vec)))

(defn standings-from-snapshot [snapshot]
  (if snapshot (derive-standings snapshot) []))

(defn find-standing [standings runner-id]
  (first (filter #(= runner-id (:runner/id %)) standings)))

(def ^:private derived
  (into {}
        (map (fn [slug] [slug (delay (derive-standings (read-fixture slug)))]))
        fixture-slugs))

(defn fake-standings [slug]
  (or (some-> (get derived slug) deref) []))

(defn fake-runner [slug runner-id]
  (find-standing (fake-standings slug) runner-id))
