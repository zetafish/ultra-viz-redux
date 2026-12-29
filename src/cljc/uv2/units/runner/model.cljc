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

(defn- finite-number? [x]
  #?(:clj (and (number? x) (Double/isFinite (double x)))
     :cljs (and (number? x) (js/Number.isFinite x))))

(def ^:private time-min (* 20 60))
(def ^:private time-max (* 60 60))
(def ^:private time-interval (* 10 60))

(defn- clamp-lap-time [seconds]
  (when (finite-number? seconds)
    (min time-max (max time-min seconds))))

(defn- recorded-lap-km [runner seconds]
  (let [lap-km (:standing/lap-km runner)]
    (when (and (= (count lap-km) (count seconds))
               (every? finite-number? lap-km))
      (mapv double lap-km))))

(defn- implied-lap-km
  "Fixed loop length derived from the official total distance and lap count,
  for sources that publish lap times but no per-lap distance."
  [runner seconds]
  (let [total-km (:standing/km runner)
        laps (:standing/laps runner)]
    (when (and total-km (pos? total-km) laps (pos? laps) (seq seconds))
      (vec (repeat (count seconds) (/ (double total-km) (double laps)))))))

(defn- effective-paces [lap-seconds lap-paces loop-km total-km]
  (let [lap-paces (or lap-paces [])
        total-s (reduce + lap-seconds)
        avg-pace (when (and total-km (pos? total-km) (pos? total-s))
                   (/ total-s total-km))]
    (mapv (fn [i seconds]
            (let [pace (nth lap-paces i nil)
                  km (nth loop-km i nil)]
              (cond
                (finite-number? pace) pace
                (and (finite-number? km) (pos? km)) (/ seconds km)
                avg-pace avg-pace
                :else seconds)))
          (range (count lap-seconds))
          lap-seconds)))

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

(defn- round1 [x]
  (/ (double (round-int (* 10.0 x))) 10.0))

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
    (if (and (= (count lap-km) (count seconds))
             (every? finite-number? lap-km))
      (mapv double lap-km)
      (cumulative-distances (lap-distances seconds paces)))))

(defn- laps-rows [runner]
  (let [seconds (vec (or (:standing/lap-seconds runner) []))
        elapsed (:standing/lap-elapsed-s runner)
        aligned? (= (count elapsed) (count seconds))
        times (if aligned?
                (vec elapsed)
                (vec (rest (reductions + 0
                                       (map (fn [s]
                                              (if (finite-number? s) s 0))
                                            seconds)))))
        loop-km (or (recorded-lap-km runner seconds)
                    (implied-lap-km runner seconds))
        paces (effective-paces seconds (:standing/lap-paces runner)
                               loop-km (:standing/km runner))
        cumulative (lap-cumulative-distances runner seconds paces)]
    (vec (keep-indexed
          (fn [i s]
            (let [t (nth times i)
                  d (nth cumulative i)]
              (when (and (finite-number? s) (finite-number? t))
                (let [lap-dist (- d (if (= i 0) 0.0
                                       (nth cumulative (dec i))))
                      lap-pace (when (and (pos? lap-dist) (pos? s))
                                 (round-int (/ s lap-dist)))
                      lap-speed (when (and (pos? lap-dist) (pos? s))
                                  (round1 (* (/ lap-dist s) 3600)))
                      cum-pace (when (and (pos? d) (pos? t))
                                 (round-int (/ t d)))
                      cum-speed (when (and (pos? d) (pos? t))
                                  (round1 (* (/ d t) 3600)))]
                  {:lap (inc i)
                   :distance-km (round-km d)
                   :lap-seconds (round-int s)
                   :total-time-seconds (round-int t)
                   :pace-s-per-km lap-pace
                   :speed-km-h lap-speed
                   :cum-pace-s-per-km cum-pace
                   :cum-speed-km-h cum-speed}))))
          seconds))))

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

(defn- lap-rows [runner]
  (let [seconds (vec (or (:standing/lap-seconds runner) []))
        elapsed (:standing/lap-elapsed-s runner)
        aligned? (= (count elapsed) (count seconds))
        times (if aligned?
                (vec elapsed)
                (vec (rest (reductions + 0
                                      (map (fn [s]
                                             (if (finite-number? s) s 0))
                                           seconds)))))]
    (vec (keep-indexed (fn [i s]
                         (let [t (nth times i)]
                           (when (and (finite-number? s) (finite-number? t))
                             [t s])))
                       seconds))))

(defn- time-points [runner]
  (mapv (fn [[elapsed seconds]] [elapsed (clamp-lap-time seconds)])
        (lap-rows runner)))

(defn- pace-chart [runner pace-window projection-window]
  (when-let [rows (seq (lap-rows runner))]
    (let [rows (vec rows)
          times (mapv first rows)
          seconds (mapv second rows)
          window (max 1 (or pace-window 1))
          loop-km (or (recorded-lap-km runner seconds)
                      (implied-lap-km runner seconds))
          paces (effective-paces seconds (:standing/lap-paces runner)
                                 loop-km (:standing/km runner))
          rolling (rolling-paces seconds paces window)
          projection-window (when (pos-int? (or projection-window 0))
                              projection-window)
          projection-paces (when projection-window
                             (rolling-paces seconds paces projection-window))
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
               :time-points (time-points runner)
               :time-min time-min
               :time-max time-max
               :time-interval time-interval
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

(defn- time-at-distance [points target]
  (let [points (vec (into [[0 0.0]] points))
        n (count points)]
    (loop [i 1]
      (if (< i n)
        (let [[t0 d0] (nth points (dec i))
              [t1 d1] (nth points i)]
          (if (>= d1 target)
            (if (<= target d0)
              t0
              (if (= d1 d0)
                t1
                (+ t0 (* (- t1 t0) (/ (- target d0) (- d1 d0))))))
            (recur (inc i))))
        nil))))

(defn- lap-points [runner seconds]
  (let [times (lap-times runner seconds)
        loop-km (or (recorded-lap-km runner seconds)
                    (implied-lap-km runner seconds))
        distances (lap-cumulative-distances
                   runner seconds
                   (effective-paces seconds (:standing/lap-paces runner)
                                    loop-km (:standing/km runner)))]
    (mapv vector times distances)))

(def ^:private early-timed-splits
  [[21600 "6h"] [43200 "12h"] [64800 "18h"] [86400 "24h"]])

(def ^:private distance-split-thresholds
  [[42.195 "Marathon"]
   [50 "50km"]
   [80.4672 "50mi"]
   [100 "100km"]
   [160.9344 "100mi"]
   [200 "200km"]
   [250 "250km"]
   [300 "300km"]])

(defn- timed-split-specs [race runner]
  (let [duration-s (some-> race :race/rules :rules/duration-h (* 3600))
        max-s (or duration-s (:standing/time-seconds runner))
        days (when max-s
               (range 2 (inc (quot max-s 86400))))]
    (->> (concat early-timed-splits
                 (map (fn [d] [(* 86400 d) (str d "d")]) days))
         (filter (fn [[seconds _]] (and max-s (<= seconds max-s)))))))

(defn- distance-split-specs [max-km]
  (when (and max-km (pos? max-km))
    (let [extra (map (fn [km] [(double km) (str km "km")])
                     (range 400 (inc (long (floor-int max-km))) 100))]
      (filter (fn [[km _]] (<= km (+ max-km 1e-9)))
              (concat distance-split-thresholds extra)))))

(defn- split [kind label time-s km]
  (let [time-s (round-int time-s)
        km (round-km km)]
    (cond-> {:label label
             :kind kind
             :time-seconds time-s
             :km km}
      (pos? km) (assoc :pace-s-per-km (round-int (/ time-s km))))))

(defn- points-for-runner [runner]
  (when-let [seconds (seq (:standing/lap-seconds runner))]
    (lap-points runner (vec seconds))))

(defn- covered-at [points final-km t]
  (let [[last-t last-km] (peek points)]
    (if (<= t last-t)
      (distance-at points t)
      (or final-km last-km))))

(defn- timed-splits [race runner standings]
  (when-let [points (points-for-runner runner)]
    (let [primary-id (:runner/id runner)
          final-km (or (:standing/km runner) (second (peek points)))
          others (->> standings
                      (remove #(= (:runner/id %) primary-id))
                      (keep (fn [row]
                              (when-let [pts (points-for-runner row)]
                                {:points pts
                                 :final-km (or (:standing/km row)
                                               (second (peek pts)))}))))
          specs (timed-split-specs race runner)]
      (loop [specs specs
             prev-time 0
             prev-km 0.0
             acc []]
        (if-let [[t label] (first specs)]
          (let [my-km (covered-at points final-km t)
                other-kms (keep #(covered-at (:points %) (:final-km %) t)
                                others)
                leader-km (apply max my-km other-kms)
                position (inc (count (filter #(> % my-km) other-kms)))
                section-km (max 0.0 (- my-km prev-km))
                section-time (- t prev-time)
                section-pace (when (pos? section-km)
                               (round-int (/ section-time section-km)))]
            (recur (rest specs) t my-km
                   (conj acc
                         (cond-> {:label label
                                  :kind :timed
                                  :time-seconds t
                                  :km (round-km my-km)
                                  :section-km (round-km section-km)
                                  :section-time-seconds section-time
                                  :position position
                                  :behind-leader-km
                                  (round-km (max 0.0 (- leader-km my-km)))}
                           section-pace
                           (assoc :section-pace-s-per-km section-pace)))))
          acc)))))

(defn- distance-splits [runner standings]
  (when-let [points (points-for-runner runner)]
    (let [primary-id (:runner/id runner)
          max-km (max (or (:standing/km runner) 0)
                      (or (second (peek points)) 0))
          others (->> standings
                      (remove #(= (:runner/id %) primary-id))
                      (keep points-for-runner))
          specs (distance-split-specs max-km)]
      (loop [specs specs
             prev-km 0.0
             prev-time 0
             acc []]
        (if-let [[km label] (first specs)]
          (if-let [raw-time (time-at-distance points km)]
            (let [time-s (round-int raw-time)
                  other-times (keep #(some-> (time-at-distance % km) round-int)
                                    others)
                  leader-time (apply min time-s other-times)
                  position (inc (count (filter #(< % time-s) other-times)))
                  section-km (- km prev-km)
                  section-time (- time-s prev-time)
                  pace (when (pos? section-km)
                         (round-int (/ section-time section-km)))]
              (recur (rest specs) km time-s
                     (conj acc
                           (cond-> {:label label
                                    :kind :distance
                                    :km (round-km km)
                                    :time-seconds time-s
                                    :position position
                                    :behind-leader-s
                                    (max 0 (- time-s leader-time))
                                    :section-km (round-km section-km)
                                    :section-time-seconds section-time}
                             pace (assoc :section-pace-s-per-km pace)))))
            (recur (rest specs) prev-km prev-time acc))
          acc)))))

(defn splits
  "Splits for a runner's lap history and the race standings. Returns
  {:timed rows :distance rows}. Timed races use 6h, 12h, 18h, 24h, then daily
  splits for the race duration, with section pace, position, and gap to the
  leader. Distance splits use marathon, 50km, 50mi, 100km, 100mi, then
  200/250/300/400... km up to the runner's covered distance, with time,
  position, time behind the leader, section time, and section pace."
  ([race runner] (splits race runner nil))
  ([race runner standings]
   (let [format (some-> race :race/rules :rules/format keyword)]
     (cond
       (= format :distance)
       {:timed []
        :distance (or (distance-splits runner standings) [])}

       (= format :byu)
       {:timed [] :distance []}

       :else
       {:timed (or (timed-splits race runner standings) [])
        :distance (or (distance-splits runner standings) [])}))))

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
                                          :time-points (:time-points chart)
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
   (page-data races events slug runner ->date compare-runners pace-window
              projection-window nil))
  ([races events slug runner ->date compare-runners pace-window
    projection-window standings]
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
           window (if (= format :byu)
                    1
                    (max 1 (or pace-window 1)))
           projection-window (max 0 (or projection-window 0))]
       (when name
         (let [chart (with-compares (pace-chart runner window projection-window)
                                    compare-runners (race-seconds race) window
                                    projection-window)
               all-splits (when chart (splits race runner standings))
               laps (when (and chart (= format :timed))
                      (laps-rows runner))]
           (cond-> {:name (:runner/name runner)
                    :flag (country/flag-src code)
                    :race name
                    :date (->date start)
                    :format format
                    :stats (stats runner)}
             chart (assoc :chart chart
                          :splits (:timed all-splits)
                          :distance-splits (:distance all-splits))
             laps (assoc :laps laps))))))))
