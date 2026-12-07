(ns uv2.model.standings
  "Shared ranking and time fold for standings rows.

  The backend ranks live rows with these functions and the client folds the same
  rows back to an earlier lap with `standings-at`, so there is one ranking rule
  (ADR 0023, ADR 0024). Rows use the `:standing/*` keys produced by
  `uv2.app.standings`.")

(defn- round-int [x]
  #?(:clj (Math/round (double x))
     :cljs (js/Math.round (double x))))

(defn sort-rows
  "Sorts rows by laps (descending) then elapsed time (ascending)."
  [rows]
  (vec (sort-by (juxt (comp - :standing/laps) :standing/time-seconds) rows)))

(defn rank-rows
  "Assigns `:standing/position`. When `shared?`, runners on the same lap share a
  position and the next distinct lap count skips ahead (standard competition
  ranking). Expects the rows already sorted with `sort-rows`."
  [rows shared?]
  (if-not shared?
    (vec (map-indexed (fn [i row] (assoc row :standing/position (inc i))) rows))
    (loop [rows rows
           i 0
           prev-laps ::none
           prev-position 1
           acc []]
      (if-let [row (first rows)]
        (let [laps (:standing/laps row)
              position (if (and (not= ::none prev-laps) (= laps prev-laps))
                         prev-position
                         (inc i))]
          (recur (rest rows) (inc i) laps position
                 (conj acc (assoc row :standing/position position))))
        acc))))

(defn rank
  "Sorts and positions rows in one step."
  [rows shared?]
  (rank-rows (sort-rows rows) shared?))

(defn- count-le
  "Number of elements at or below `t` in an ascending vector."
  [xs t]
  (let [xs (vec xs)]
    (loop [lo 0
           hi (count xs)]
      (if (< lo hi)
        (let [mid (quot (+ lo hi) 2)]
          (if (<= (nth xs mid) t)
            (recur (inc mid) hi)
            (recur lo mid)))
        lo))))

(defn- truncate [xs n]
  (let [xs (vec xs)]
    (subvec xs 0 (min n (count xs)))))

(defn- pace-per-km [time-s km]
  (when (and time-s km (pos? km))
    (round-int (/ (double time-s) km))))

(defn standings-at
  "Folds server standings rows back to `t` seconds elapsed.

  Each runner's lap arrays are truncated to the laps finished at or before `t`,
  and the row is rebuilt from the last such lap. Runners with no finished lap are
  dropped. `rest-m` only applies at the end of the race. Returns rows ranked with
  the same rule as the backend (ADR 0024)."
  [rows t {:keys [shared-positions?]}]
  (let [folded (->> rows
       (keep (fn [row]
               (let [elapsed (vec (:standing/lap-elapsed-s row))
                     n (count-le elapsed t)]
                 (when (pos? n)
                   (let [lap-seconds (truncate (:standing/lap-seconds row) n)
                         lap-paces (truncate (:standing/lap-paces row) n)
                         lap-km (truncate (:standing/lap-km row) n)
                         lap-elapsed (truncate elapsed n)
                         km (peek lap-km)
                         time-s (peek lap-elapsed)
                         last-lap (peek lap-seconds)
                         finished? (= n (count elapsed))]
                     (cond-> (assoc row
                                    :standing/laps n
                                    :standing/km km
                                    :standing/time-seconds time-s
                                    :standing/avg-pace-s-per-km
                                    (pace-per-km time-s km)
                                    :standing/last-lap-seconds last-lap
                                    :standing/lap-seconds lap-seconds
                                    :standing/lap-paces lap-paces
                                    :standing/lap-km lap-km
                                    :standing/lap-elapsed-s lap-elapsed)
                       (not finished?) (assoc :standing/rest-m nil)))))))
       vec)]
    (rank folded shared-positions?)))
