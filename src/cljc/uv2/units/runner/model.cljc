(ns uv2.units.runner.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]
            [uv2.model.time :as time]))

(defn- stats [runner]
  [{:label "Position" :value (str (:standing/position runner))}
   {:label "Laps" :value (str (:standing/laps runner))}
   {:label "Distance" :value (str (:standing/km runner) " km")}
   {:label "Time" :value (time/hms (:standing/time-seconds runner))}
   {:label "Avg pace" :value (time/pace (:standing/avg-pace-s-per-km runner))}
   {:label "Last lap" :value (time/minutes-seconds (:standing/last-lap-seconds runner))}])

(defn- effective-paces [lap-seconds lap-paces]
  (mapv (fn [i seconds] (nth lap-paces i seconds))
        (range (count lap-seconds))
        lap-seconds))

(def ^:private nice-intervals
  [60 120 300 600 900 1800 3600 7200 10800 14400 21600 28800 32400 43200 86400])

(defn- chunky-interval [x-max]
  (let [target (/ x-max 12.0)]
    (or (some (fn [step] (when (>= step target) step)) nice-intervals)
        (loop [step 86400]
          (if (>= step target) step (recur (* 2 step)))))))

(defn- pace-chart [runner]
  (when-let [seconds (seq (:standing/lap-seconds runner))]
    (let [seconds (vec seconds)
          paces (effective-paces seconds (:standing/lap-paces runner))
          times (vec (rest (reductions + 0 seconds)))
          interval (chunky-interval (peek times))]
      {:points (mapv vector times paces)
       :x-max (peek times)
       :x-axis-max (* interval 12)
       :x-interval interval
       :pace-min (reduce min paces)
       :pace-max (reduce max paces)
       :fastest (reduce (fn [a b] (if (< (second b) (second a)) b a))
                        (mapv vector times paces))})))

(defn- find-race [races slug]
  (some (fn [race] (when (= slug (:race/slug race)) race)) races))

(defn page-data [races events slug runner ->date]
  (when runner
    (let [race (find-race races slug)
          e (event/find-event events slug)
          name (or (:race/name race) (:event/name e))
          code (or (:race/country race) (:event/country e))
          start (or (:race/started-at race) (:event/start e))]
      (when name
        (let [chart (pace-chart runner)]
          (cond-> {:name (:runner/name runner)
                   :flag (country/flag-src code)
                   :race name
                   :date (->date start)
                   :stats (stats runner)}
            chart (assoc :chart chart)))))))
