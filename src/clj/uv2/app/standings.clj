(ns uv2.app.standings)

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
