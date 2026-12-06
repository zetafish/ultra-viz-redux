(ns uv2.app.standings)

(defn- round3 [x]
  (/ (Math/round (* (double x) 1000.0)) 1000.0))

(defn- latest-passings [passings]
  (->> (group-by :passing/runner-id passings)
       (map (fn [[runner-id ps]]
              [runner-id (last (sort-by :passing/n ps))]))
       (into {})))

(defn- lap-stats-by-runner [passings]
  (->> (group-by :passing/runner-id passings)
       (map (fn [[runner-id ps]]
              (let [ps (sort-by :passing/n ps)
                    seconds (mapv :passing/laps-s ps)
                    paces (loop [ps ps prev 0 acc []]
                            (if-let [{:passing/keys [km laps-s]} (first ps)]
                              (let [delta (when km (- km prev))]
                                (recur (rest ps)
                                       (or km prev)
                                       (if (and delta (pos? delta) laps-s)
                                         (conj acc (long (Math/round (/ (double laps-s) delta))))
                                         acc)))
                              acc))]
                [runner-id {:seconds seconds :paces paces}])))
       (into {})))

(defn- standing [runner p {:keys [seconds paces]}]
  (let [laps (or (:runner/total-laps runner) (:passing/n p))
        km (or (:runner/total-km runner) (round3 (:passing/km p)))
        time-s (:passing/elapsed-s p)]
    (cond-> {:runner/id (:runner/id runner)
             :runner/name (:runner/name runner)
             :runner/bib (:runner/bib runner)
             :standing/laps laps
             :standing/km km
             :standing/time-seconds time-s
             :standing/avg-pace-s-per-km (long (Math/round (/ (double time-s) km)))
             :standing/last-lap-seconds (:passing/laps-s p)}
      (seq seconds)
      (assoc :standing/lap-seconds seconds)
      (seq paces)
      (assoc :standing/lap-paces paces)
      (contains? runner :runner/rest-m)
      (assoc :standing/rest-m (:runner/rest-m runner)))))

(defn derive-standings [snapshot]
  (let [runners (into {} (map (juxt :runner/id identity) (:runners snapshot)))
        lap-stats (lap-stats-by-runner (:passings snapshot))]
    (->> (latest-passings (:passings snapshot))
         (keep (fn [[runner-id p]]
                 (when-let [r (get runners runner-id)]
                   (standing r p (get lap-stats runner-id)))))
         (sort-by (juxt (comp - :standing/laps) :standing/time-seconds))
         (map-indexed (fn [i row] (assoc row :standing/position (inc i))))
         vec)))

(defn standings-from-snapshot [snapshot]
  (if snapshot (derive-standings snapshot) []))

(defn find-standing [standings runner-id]
  (first (filter #(= runner-id (:runner/id %)) standings)))
