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

(defn- ceil-int [x]
  #?(:clj (Math/ceil (double x))
     :cljs (js/Math.ceil (double x))))

(defn- floor-int [x]
  #?(:clj (Math/floor (double x))
     :cljs (js/Math.floor (double x))))

(defn- round-km [x]
  (/ (double (round-int (* 1000.0 x))) 1000.0))

(defn- round-pace [x]
  (/ (double (round-int (* 1000.0 x))) 1000.0))

(defn- lap-distances [seconds paces]
  (mapv (fn [s p] (if (pos? p) (/ s p) 0.0)) seconds paces))

(defn- cumulative-distances [distances]
  (mapv round-km (vec (rest (reductions + 0.0 distances)))))

(defn- chunky-interval [x-max]
  (let [target (/ x-max 12.0)]
    (or (some (fn [step] (when (>= step target) step)) nice-intervals)
        (loop [step 86400]
          (if (>= step target) step (recur (* 2 step)))))))

(def ^:private distance-steps
  [1 2 5 10 20 25 50 100 200 250 500 1000 2000 5000])

(defn- km-axis-bounds [minimum maximum]
  (let [span (max 1.0 (- maximum minimum))
        target (/ span 6.0)
        step (or (some (fn [step]
                         (when (>= step target) step))
                       distance-steps)
                 (loop [step 5000]
                   (if (>= step target) step (recur (* 2 step)))))
        low (* step (floor-int (/ minimum step)))
        high (* step (ceil-int (/ maximum step)))]
    [low (if (<= high low) (+ low step) high) step]))

(defn- line-runs
  "Splits a point sequence into contiguous runs of same-paced segments.
  Segment k joins point k-1 to point k, so a lap at point index k is slow when
  k is in slow-indices."
  [points slow-indices]
  (let [points (vec points)
        n (count points)
        slow-set (set slow-indices)
        seg-slow? (fn [k] (contains? slow-set k))]
    (if (< n 2)
      [{:slow? false :points points}]
      (loop [k 1
             start 1
             run-slow (seg-slow? 1)
             runs []]
        (if (>= k n)
          (conj runs {:slow? run-slow
                      :points (subvec points (dec start) n)})
          (let [slow? (seg-slow? k)]
            (if (= slow? run-slow)
              (recur (inc k) start run-slow runs)
              (recur k k slow?
                     (conj runs {:slow? run-slow
                                 :points (subvec points (dec start) k)})))))))))

(defn- lap-times [runner seconds]
  (let [elapsed (:standing/lap-elapsed-s runner)]
    (if (= (count elapsed) (count seconds))
      (vec elapsed)
      (vec (rest (reductions + 0 seconds))))))

(defn- lap-cumulative-distances [runner seconds paces]
  (let [lap-km (:standing/lap-km runner)]
    (if (= (count lap-km) (count seconds))
      (mapv double lap-km)
      (cumulative-distances (lap-distances seconds paces)))))

(defn- rolling-paces [seconds paces window]
  (let [window (max 1 (or window 1))]
    (if (<= window 1)
      (vec paces)
      (let [distances (lap-distances seconds paces)
            sec-prefix (vec (reductions + 0.0 seconds))
            dist-prefix (vec (reductions + 0.0 distances))]
        (mapv (fn [i]
                (let [start (max 0 (- (inc i) window))
                      secs (- (nth sec-prefix (inc i)) (nth sec-prefix start))
                      dist (- (nth dist-prefix (inc i)) (nth dist-prefix start))]
                  (if (pos? dist) (round-pace (/ secs dist)) 0.0)))
              (range (count seconds)))))))

(defn- pace-chart [runner pace-window projection-window]
  (when-let [seconds (seq (:standing/lap-seconds runner))]
    (let [seconds (vec seconds)
          window (max 1 (or pace-window 1))
          paces (effective-paces seconds (:standing/lap-paces runner))
          rolling (rolling-paces seconds paces window)
          projection-window (when (pos-int? (or projection-window 0))
                              projection-window)
          projection-paces (when projection-window
                             (rolling-paces seconds paces projection-window))
          times (lap-times runner seconds)
          interval (chunky-interval (peek times))
          cum-distances (lap-cumulative-distances runner seconds paces)
          distance-points (mapv vector times cum-distances)
          points (mapv vector times rolling)
          cap (* rest-factor (median paces))
          over? (some (fn [[_ pace]] (> pace cap)) points)
          inliers (if over? (filterv (fn [[_ pace]] (<= pace cap)) points) points)
          pace-over (if over? (filterv (fn [[_ pace]] (> pace cap)) points) [])
          slow-indices (if over?
                         (vec (keep-indexed (fn [i pace]
                                              (when (> pace cap) i))
                                            paces))
                         [])
          pauses (->> slow-indices
                      (filter pos?)
                      (mapv (fn [i] [(nth times (dec i)) (nth times i)])))]
      (cond-> {:points points
               :pace-window window
               :distance-points distance-points
               :slow-indices slow-indices
               :pauses pauses
               :x-max (peek times)
               :x-axis-max (* interval 12)
               :x-interval interval
               :pace-min (reduce min rolling)
               :pace-max (reduce max (map second inliers))
               :pace-over pace-over
               :fastest (reduce (fn [a b]
                                  (if (< (second b) (second a)) b a))
                                points)}
        projection-paces
        (assoc :projection-window projection-window
               :projection-paces projection-paces)))))

(defn- projected-points [distance-points race-seconds]
  (mapv (fn [[elapsed distance]]
          [elapsed (round-km (* race-seconds (/ distance elapsed)))])
        distance-points))

(defn- chart-projected-points [chart race-seconds]
  (if-let [paces (:projection-paces chart)]
    (mapv (fn [[elapsed distance] pace]
            (let [remaining (max 0 (- race-seconds elapsed))]
              [elapsed (round-km (+ distance
                                    (if (pos? pace)
                                      (/ remaining pace)
                                      0.0)))]))
          (:distance-points chart) paces)
    (projected-points (:distance-points chart) race-seconds)))

(defn- distance-at [points elapsed]
  (let [points (into [[0 0.0]] points)]
    (loop [[[t0 d0] & more] points]
      (if (empty? more)
        d0
        (let [[t1 d1] (first more)]
          (if (<= elapsed t1)
            (if (= t1 t0)
              d1
              (+ d0 (* (- d1 d0) (/ (- elapsed t0) (- t1 t0)))))
            (recur more)))))))

(defn- union-times [a b]
  (vec (sort (distinct (concat (map first a) (map first b))))))

(defn- gap-points [primary-points compare-points]
  (mapv (fn [elapsed]
          [elapsed (round-km (- (distance-at primary-points elapsed)
                                (distance-at compare-points elapsed)))])
        (union-times primary-points compare-points)))

(defn- with-compares [chart compare-runners race-seconds pace-window
                      projection-window]
  (when chart
    (let [others (vec (keep (fn [r]
                              (when-let [c (pace-chart r pace-window
                                                       projection-window)]
                                {:runner r :chart c}))
                            compare-runners))
          charts (into [chart] (map :chart others))
          x-max (apply max (map :x-max charts))
          interval (chunky-interval x-max)
          race-seconds (or race-seconds (apply max (map :x-max charts)))
          projected (mapv (fn [c]
                            (let [points (chart-projected-points c race-seconds)]
                              {:points points
                               :runs (line-runs points (:slow-indices c))}))
                          charts)
          distances (mapv (fn [c]
                            (let [points (:distance-points c)]
                              {:points points
                               :runs (line-runs points (:slow-indices c))}))
                          charts)
          points (apply concat (map :points projected))
          [projected-min projected-max projected-interval]
          (km-axis-bounds (reduce min (map second points))
                          (reduce max (map second points)))
          [distance-min distance-max distance-interval]
          (km-axis-bounds 0 (reduce max (map second (mapcat :points distances))))
          primary-distance (:distance-points chart)
          gaps (mapv (fn [c] (gap-points primary-distance
                                         (:distance-points c)))
                     (rest charts))
          gap-times (vec (sort (distinct (mapcat (fn [c]
                                                   (map first (:distance-points c)))
                                                 charts))))
          gap-values (mapcat (fn [points] (map second points)) gaps)
          [gap-min gap-max gap-interval]
          (km-axis-bounds (reduce min 0 gap-values)
                          (reduce max 0 gap-values))]
      (cond-> (-> chart
                  (assoc :x-axis-max (* interval 12)
                         :x-interval interval
                         :pace-min (apply min (map :pace-min charts))
                         :pace-max (apply max (map :pace-max charts))
                         :race-seconds race-seconds
                         :distance-runs (:runs (first distances))
                         :distance-min distance-min
                         :distance-max distance-max
                         :distance-interval distance-interval
                         :gap-times gap-times
                         :gap-min gap-min
                         :gap-max gap-max
                         :gap-interval gap-interval
                         :projected-points (:points (first projected))
                         :projected-runs (:runs (first projected))
                         :projected-min projected-min
                         :projected-max projected-max
                         :projected-interval projected-interval))
        (seq others)
        (assoc :compares (mapv (fn [{:keys [runner chart]} projected distance
                                    gap-points]
                                 (cond-> {:name (:runner/name runner)
                                          :points (:points chart)
                                          :distance-points (:points distance)
                                          :distance-runs (:runs distance)
                                          :gap-points gap-points
                                          :projected-points (:points projected)
                                          :projected-runs (:runs projected)}
                                   (:projection-paces chart)
                                   (assoc :projection-paces
                                          (:projection-paces chart))))
                               others (rest projected) (rest distances) gaps))))))

(defn- race-seconds [race]
  (let [rules (:race/rules race)
        format (some-> (:rules/format rules) keyword)
        hours (:rules/duration-h rules)]
    (when (and (= :timed format) (pos-int? hours))
      (* hours 3600))))

(defn- find-race [races slug]
  (some (fn [race] (when (= slug (:race/slug race)) race)) races))

(defn runner-options [standings]
  (->> standings
       (sort-by (fn [r] (or (:standing/position r) 0)))
       (mapv (fn [r] {:id (:runner/id r)
                      :name (:runner/name r)
                      :bib (:runner/bib r)
                      :position (:standing/position r)}))))

(defn page-data
  ([races events slug runner ->date]
   (page-data races events slug runner ->date nil 1 0))
  ([races events slug runner ->date compare-runners]
   (page-data races events slug runner ->date compare-runners 1 0))
  ([races events slug runner ->date compare-runners pace-window]
   (page-data races events slug runner ->date compare-runners pace-window 0))
  ([races events slug runner ->date compare-runners pace-window
    projection-window]
   (when runner
     (let [race (find-race races slug)
           e (event/find-event events slug)
           name (or (:race/name race) (:event/name e))
           code (or (:race/country race) (:event/country e))
           start (or (:race/started-at race) (:event/start e))
           format (or (some-> (get-in race [:race/rules :rules/format])
                              clojure.core/name
                              keyword)
                      :timed)
           window (max 1 (or pace-window 1))
          projection-window (max 0 (or projection-window 0))]
       (when name
         (let [chart (with-compares (pace-chart runner window projection-window)
                                    compare-runners (race-seconds race) window
                                    projection-window)]
           (cond-> {:name (:runner/name runner)
                    :flag (country/flag-src code)
                    :race name
                    :date (->date start)
                    :format format
                    :stats (stats runner)}
             chart (assoc :chart chart))))))))
