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

(def ^:private rest-factor 3)

(defn- median [xs]
  (let [xs (vec (sort xs))
        n (count xs)
        mid (quot n 2)]
    (if (odd? n)
      (nth xs mid)
      (/ (+ (nth xs (dec mid)) (nth xs mid)) 2))))

(defn- round-int [x]
  #?(:clj (Math/round (double x))
     :cljs (js/Math.round (double x))))

(defn- cumulative-paces [times seconds paces]
  (let [distances (mapv (fn [s p] (if (pos? p) (/ s p) 0.0)) seconds paces)
        cum-distance (vec (rest (reductions + 0.0 distances)))]
    (mapv (fn [elapsed distance]
            (if (pos? distance) (round-int (/ elapsed distance)) elapsed))
          times cum-distance)))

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
          interval (chunky-interval (peek times))
          cum-paces (cumulative-paces times seconds paces)
          points (mapv vector times paces)
          cap (* rest-factor (median paces))
          over? (some (fn [[_ pace]] (> pace cap)) points)
          inliers (if over? (filterv (fn [[_ pace]] (<= pace cap)) points) points)
          pace-over (if over? (filterv (fn [[_ pace]] (> pace cap)) points) [])]
      {:points points
       :cum-points (mapv vector times cum-paces)
       :x-max (peek times)
       :x-axis-max (* interval 12)
       :x-interval interval
       :pace-min (reduce min paces)
       :pace-max (reduce max (map second inliers))
       :pace-over pace-over
       :cum-pace-min (reduce min cum-paces)
       :cum-pace-max (reduce max cum-paces)
       :fastest (reduce (fn [a b] (if (< (second b) (second a)) b a)) points)})))

(defn- find-race [races slug]
  (some (fn [race] (when (= slug (:race/slug race)) race)) races))

(defn runner-options [standings]
  (->> standings
       (sort-by (fn [r] (or (:standing/position r) 0)))
       (mapv (fn [r] {:id (:runner/id r)
                      :name (:runner/name r)
                      :bib (:runner/bib r)
                      :position (:standing/position r)}))))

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
