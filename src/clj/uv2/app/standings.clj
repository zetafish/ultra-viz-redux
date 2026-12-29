(ns uv2.app.standings
  (:require [uv2.model.standings :as ranking]))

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
                [runner-id {:seconds seconds
                            :paces paces
                            :elapsed (mapv :passing/elapsed-s ps)
                            :km (mapv :passing/km ps)}])))
       (into {})))

(defn- standing [runner p {:keys [seconds paces elapsed km]}]
  (let [laps (or (:runner/total-laps runner) (:passing/n p))
        total-km (or (:runner/total-km runner)
                     (when-let [k (:passing/km p)] (round3 k)))
        time-s (:passing/elapsed-s p)]
    (cond-> {:runner/id (:runner/id runner)
             :runner/name (:runner/name runner)
             :runner/bib (:runner/bib runner)
             :standing/laps laps
             :standing/km total-km
             :standing/time-seconds time-s
             :standing/last-lap-seconds (:passing/laps-s p)}
      (and time-s total-km)
      (assoc :standing/avg-pace-s-per-km (long (Math/round (/ (double time-s) total-km))))
      (seq seconds)
      (assoc :standing/lap-seconds seconds)
      (seq paces)
      (assoc :standing/lap-paces paces)
      (seq elapsed)
      (assoc :standing/lap-elapsed-s elapsed)
      (seq km)
      (assoc :standing/lap-km km)
      (contains? runner :runner/rest-m)
      (assoc :standing/rest-m (:runner/rest-m runner)))))

(defn derive-standings
  ([snapshot] (derive-standings snapshot nil))
  ([snapshot {:keys [shared-positions?]}]
   (let [runners (into {} (map (juxt :runner/id identity) (:runners snapshot)))
         lap-stats (lap-stats-by-runner (:passings snapshot))
         rows (->> (latest-passings (:passings snapshot))
                   (keep (fn [[runner-id p]]
                           (when-let [r (get runners runner-id)]
                             (standing r p (get lap-stats runner-id))))))]
     (ranking/rank rows shared-positions?))))

(defn standings-from-snapshot
  ([snapshot] (standings-from-snapshot snapshot nil))
  ([snapshot opts]
   (if snapshot (derive-standings snapshot opts) [])))

(defn find-standing [standings runner-id]
  (first (filter #(= runner-id (:runner/id %)) standings)))
