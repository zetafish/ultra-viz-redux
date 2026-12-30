(ns uv2.units.race.view
  (:require [uv2.model.format :as fmt]
            [uv2.model.time :as time]
            [uv2.units.race.model :as model]
            [uv2.view.flag :as flag]))

(defn- race-facts [facts]
  (when (seq facts)
    (into [:dl {:aria-label "Race details"
                :style {:display "flex"
                        :flex-wrap "wrap"
                        :align-items "baseline"
                        :gap "0.25rem 1.25rem"
                        :margin "0.5rem 0 0"
                        :font-size "0.9rem"}}]
          (for [{:keys [label value]} facts]
            ^{:key label}
            [:div {:style {:display "flex"
                           :align-items "baseline"
                           :gap "0.35rem"}}
             [:dt {:style {:color "var(--faint)"}} label]
             [:dd {:style {:margin 0}} value]]))))

(defn- header [{:keys [name date place results-url facts] flag-src :flag}]
  [:<>
   [:h1 name]
   [:div {:style {:display "flex"
                  :flex-wrap "wrap"
                  :align-items "baseline"
                  :gap "0.75rem"
                  :color "var(--muted)"}}
    [:span date]
    [:span (flag/icon flag-src) " " place]
    (when-let [url results-url]
      [:a {:href url
           :target "_blank"
           :rel "noopener noreferrer"
           :style {:color "var(--link)" :text-decoration "underline"}}
       "Official results ↗"])]
   (race-facts facts)])

(def ^:private cell
  {:padding "0.1rem 0.6rem"
   :border-bottom "0px solid var(--border)"
   :text-align "left"})

(def ^:private num-cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid var(--border)"
   :text-align "right"
   :font-variant-numeric "tabular-nums"})

(def ^:private ranking-columns
  [{:label "Pos" :num? true}
   {:label "Name" :num? false}
   {:label "Laps" :num? true}
   {:label "Distance (km)" :num? true}
   {:label "Rest (m)" :num? true}
   {:label "Time" :num? true}
   {:label "Avg pace" :num? true}
   {:label "Last lap" :num? true}])

(def ^:private byu-ranking-columns
  [{:label "Pos" :num? true}
   {:label "Name" :num? false}
   {:label "Laps" :num? true}
   {:label "Distance (km)" :num? true}
   {:label "Time" :num? true}
   {:label "Avg pace" :num? true}
   {:label "Last lap" :num? true}
   {:label "To spare" :num? true}])

(def ^:private hour-seconds 3600)

(defn- strip-gaps?
  "Whether every lap fits as a 1px bar plus a 1px gap in the elapsed part
  of the timeline. Falls back to dense bars until the width is measured."
  [lap-count total axis strip-width]
  (and (number? strip-width)
       (pos? axis)
       (>= (* strip-width (/ total axis)) (dec (* 2 lap-count)))))

(defn- spare [lap-seconds]
  (when lap-seconds
    (max 0 (- hour-seconds lap-seconds))))

(defn- name-cell
  ([href name] (name-cell href name nil))
  ([href name {:keys [truncate?]}]
   [:td {:style (cond-> (assoc cell :title name)
                  truncate? (assoc :overflow "hidden"
                                   :text-overflow "ellipsis"
                                   :white-space "nowrap"))
         :aria-label name}
    (if href
      [:a {:href href
           :style {:color "var(--link)" :text-decoration "none"}}
       name]
      name)]))

(defn- median [xs]
  (let [xs (vec (sort xs))
        n (count xs)
        mid (quot n 2)]
    (if (zero? n)
      0
      (if (odd? n)
        (nth xs mid)
        (/ (+ (nth xs (dec mid)) (nth xs mid)) 2.0)))))

(defn- lap-pace-list [{:keys [lap-seconds lap-paces]}]
  (mapv (fn [i seconds] (nth lap-paces i seconds))
        (range (count lap-seconds))
        lap-seconds))

(defn- medians-by-index
  "Median value of the whole field for each index."
  [lists]
  (let [max-laps (apply max 0 (map count lists))]
    (mapv (fn [i]
            (let [values (keep #(nth % i nil) lists)]
              (when (seq values) (median values))))
          (range max-laps))))

(defn- field-lap-medians [rows]
  (medians-by-index (mapv lap-pace-list rows)))

(defn- lap-distance-km [seconds pace]
  (let [p (if (and (number? pace) (pos? pace)) pace seconds)]
    (if (pos? p) (/ seconds p) 0)))

(defn- pace-blocks
  "Collapse consecutive laps into blocks of laps-per-block laps. Each block
  carries the summed duration and its duration-weighted average pace."
  [lap-seconds lap-paces laps-per-block]
  (let [secs (vec lap-seconds)
        paces (mapv (fn [i seconds] (nth lap-paces i seconds))
                    (range (count secs))
                    secs)
        n (max 1 (or laps-per-block 1))]
    (mapv (fn [start]
            (let [end (min (+ start n) (count secs))
                  block-secs (subvec secs start end)
                  block-paces (subvec paces start end)
                  seconds (reduce + 0 block-secs)
                  km (reduce + 0 (map lap-distance-km block-secs block-paces))
                  pace (if (pos? km) (/ seconds km) seconds)]
              {:start-lap (inc start)
               :end-lap end
               :lap-count (- end start)
               :seconds seconds
               :pace pace}))
          (range 0 (count secs) n))))

(defn- block-label [{:keys [start-lap end-lap lap-count]}]
  (if (= 1 lap-count)
    (str "Lap " start-lap)
    (str "Laps " start-lap "–" end-lap)))

(defn- block-tip [name {:keys [seconds pace] :as block}]
  (str name " · " (block-label block) " · "
       (time/pace seconds) " · " (time/pace pace) "/km"))

(defn- css-var [token]
  (str "var(--" (name token) ")"))

(def ^:private slow-marker-gradient
  (str "linear-gradient(to top, " (css-var :slow-marker) " 50%, transparent 50%)"))

(def ^:private pace-bands
  "Relative lap-pace bands, fastest first. A ratio is the lap's pace divided
  by the reference pace. `:below` is exclusive, `:at-most` inclusive; the
  last band has no bound."
  [{:below 0.80 :token :lap-pace-1 :label "over 20% faster"}
   {:at-most 0.90 :token :lap-pace-2 :label "10–20% faster"}
   {:at-most 1.00 :token :lap-pace-3 :label "0–10% faster"}
   {:at-most 1.10 :token :lap-pace-4 :label "0–10% slower"}
   {:at-most 1.25 :token :lap-pace-5 :label "+10–25%"}
   {:at-most 1.50 :token :lap-pace-6 :label "+25–50%"}
   {:at-most 1.75 :token :lap-pace-7 :label "+50–75%"}
   {:token :lap-pace-8 :label "over 1.75×"}])

(def ^:private margin-bands
  "BYU time-to-spare bands in seconds, most margin first."
  [{:at-least 1080 :token :margin-0 :label "18:00 or more"}
   {:at-least 900 :token :margin-1 :label "15–18 min"}
   {:at-least 720 :token :margin-2 :label "12–15 min"}
   {:at-least 600 :token :margin-3 :label "10–12 min"}
   {:at-least 480 :token :margin-4 :label "8–10 min"}
   {:at-least 360 :token :margin-5 :label "6–8 min"}
   {:at-least 240 :token :margin-6 :label "4–6 min"}
   {:at-least 120 :token :margin-7 :label "2–4 min"}
   {:at-least 0 :token :margin-8 :label "under 2:00"}])

(defn- band-matches? [{:keys [below at-most at-least]} value]
  (cond
    (some? below) (< value below)
    (some? at-most) (<= value at-most)
    (some? at-least) (>= value at-least)
    :else true))

(defn- band-color [bands value]
  (some (fn [band]
          (when (band-matches? band value)
            (css-var (:token band))))
        bands))

(defn- band-legend [bands]
  (mapv (fn [{:keys [token label]}]
          [(css-var token) label])
        bands))

(defn- relative-lap-color [pace-s-per-km reference]
  (let [ratio (if (pos? reference) (/ pace-s-per-km reference) 1.0)]
    (band-color pace-bands ratio)))

(def ^:private absolute-band-config
  "Absolute pace bands split non-zero block paces from the 5th to the 95th
  percentile with geometric steps. Eight bands use seven thresholds, from the
  lower percentile to the upper one, matching the eight lap-pace colors."
  {:low-quantile 0.05
   :high-quantile 0.95
   :bands 8})

(defn- pow [x y]
  #?(:clj (Math/pow (double x) (double y))
     :cljs (js/Math.pow x y)))

(defn- quantile [sorted p]
  (let [n (count sorted)]
    (if (= n 1)
      (first sorted)
      (let [pos (* (double p) (dec n))
            lo #?(:clj (long (Math/floor pos))
                  :cljs (js/Math.floor pos))
            hi #?(:clj (long (Math/ceil pos))
                  :cljs (js/Math.ceil pos))
            a (nth sorted lo)
            b (nth sorted hi)
            frac (- pos lo)]
        (+ a (* frac (- b a)))))))

(defn- absolute-thresholds
  "Five increasing pace thresholds defining six absolute pace bands. Returns
  nil when there is no usable range to split."
  [paces]
  (let [xs (vec (sort (filter #(and (number? %) (pos? %)) paces)))]
    (when (> (count xs) 1)
      (let [{:keys [low-quantile high-quantile bands]} absolute-band-config
            lo (quantile xs low-quantile)
            hi (quantile xs high-quantile)]
        (when (> hi lo)
          (let [thresholds (dec bands)
                intervals (dec thresholds)
                ratio (pow (/ hi lo) (/ 1.0 intervals))]
            (mapv (fn [i] (* lo (pow ratio i))) (range thresholds))))))))

(defn- absolute-lap-color [pace thresholds]
  (if (and (number? pace) (seq thresholds))
    (let [index (count (take-while #(<= % pace) thresholds))]
      (css-var (keyword (str "lap-pace-" (inc index)))))
    (css-var :lap-pace-3)))

(defn- absolute-legend [thresholds]
  (when (seq thresholds)
    (let [paces (mapv time/pace thresholds)
          n (count paces)
          labels (vec (concat
                       [(str "< " (nth paces 0) " /km")]
                       (map (fn [i]
                              (str (nth paces i) "–" (nth paces (inc i))
                                   " /km"))
                            (range (dec n)))
                       [(str "≥ " (nth paces (dec n)) " /km")]))]
      (mapv (fn [i label]
              [(css-var (keyword (str "lap-pace-" (inc i)))) label])
            (range (count labels))
            labels))))

(defn- margin-color [margin]
  (when margin
    (band-color margin-bands margin)))

(def ^:private margin-window-laps 3)

(defn- rolling-margins
  "Average time to spare over the last `margin-window-laps` yards, indexed by
  lap."
  [lap-seconds]
  (let [secs (vec lap-seconds)]
    (mapv (fn [i]
            (let [window (keep #(spare (nth secs % nil))
                               (range (max 0 (- i (dec margin-window-laps)))
                                      (inc i)))]
              (when (seq window)
                (/ (reduce + window) (count window)))))
          (range (count secs)))))

(def ^:private slowing-window
  "A slowing window flags the last `:recent` laps when their average is at
  least `:slower-seconds` slower than the `:baseline` laps before them."
  {:baseline 6 :recent 2 :slower-seconds 180})

(defn- slowing-laps
  "Flags for each lap that belongs to a slowing window."
  [lap-seconds]
  (let [secs (vec lap-seconds)
        n (count secs)
        {:keys [baseline recent slower-seconds]} slowing-window
        total (+ baseline recent)
        marks (loop [e total
                     marks #{}]
                (if (> e n)
                  marks
                  (let [recent-avg (/ (reduce + (subvec secs (- e recent) e))
                                      recent)
                        prior-avg (/ (reduce + (subvec secs (- e total)
                                                       (- e recent)))
                                     baseline)]
                    (recur (inc e)
                           (if (>= (- recent-avg prior-avg) slower-seconds)
                             (into marks (range (- e recent) e))
                             marks)))))]
    (mapv #(contains? marks %) (range n))))

(defn- axis-max-seconds [rows]
  (let [max-s (apply max 0 (map :time-seconds rows))
        steps (max 1 #?(:clj (long (Math/ceil (/ (double max-s) 7200.0)))
                        :cljs (js/Math.ceil (/ max-s 7200))))]
    (* steps 7200)))

(defn- timeline-head [axis timeline-ref]
  [:thead
   [:tr
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "2.5rem")} ""]
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "10rem")} ""]
    [:th {:style (assoc num-cell :border-bottom "2px solid var(--border-strong)"
                        :width "4rem")} "Laps"]
    [:th {:style (assoc num-cell :border-bottom "2px solid var(--border-strong)"
                        :width "7rem")} "Distance (km)"]
    [:th {:aria-label "Lap timeline"
          :style {:padding 0
                  :border-bottom "2px solid var(--border-strong)"
                  :font-weight "normal"}}
     [:div (cond-> {:style {:position "relative"
                            :height "1.5rem"
                            :margin "0 0.6rem"}}
             timeline-ref (assoc :ref timeline-ref))
      (for [t (range 0 axis 7200)]
        ^{:key t}
        [:span {:style {:position "absolute"
                        :left (str (* 100.0 (/ t axis)) "%")
                        :transform (when (pos? t) "translateX(-50%)")
                        :font-size "0.8rem"
                        :color "var(--muted)"
                        :font-variant-numeric "tabular-nums"}}
         (str (quot t 3600) "h")])]]]])

(defn- lap-bars [name blocks axis bucket-mode field absolute strip-width]
  (if (seq blocks)
    (let [total (reduce + 0 (map :seconds blocks))
          sparse? (strip-gaps? (count blocks) total axis strip-width)
          own (median (map :pace blocks))]
      [:div {:style {:height "1.35rem" :width "100%" :position "relative"}}
       (into [:div {:style (cond-> {:display "flex"
                                    :height "100%"
                                    :width (str (* 100.0 (/ total axis)) "%")}
                             sparse? (assoc :gap "1px"))}]
             (map-indexed
              (fn [i {:keys [seconds pace] :as block}]
                ^{:key i}
                (let [reference (if (= :field-median bucket-mode)
                                  (nth field i nil)
                                  own)
                      color (if (= :absolute bucket-mode)
                              (absolute-lap-color pace absolute)
                              (relative-lap-color pace reference))]
                  [:div {:class "lap-bar"
                         :data-tip (block-tip name block)
                         :style (cond-> {:flex (str seconds " 1 0")
                                         :background color}
                                  sparse? (assoc :min-width "1px"))}]))
              blocks))])
    [:span {:style {:color "var(--faint)"}} "—"]))

(defn- table-head [columns]
  [:thead
   [:tr
    (for [{:keys [label num?]} columns]
      ^{:key label}
      [:th {:style (assoc (if num? num-cell cell) :border-bottom "2px solid var(--border-strong)")} label])]])

(defn- ranking-table [rows ranking]
  (let [byu? (= :byu ranking)]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (table-head (if byu? byu-ranking-columns ranking-columns))
     [:tbody
      (for [{:keys [id position name href laps km rest-m time avg-pace last-lap
                    last-lap-seconds]} rows]
        ^{:key (or id position)}
        [:tr
         [:td {:style num-cell} position]
         (name-cell href name)
         [:td {:style num-cell} laps]
         [:td {:style num-cell} km]
         (when-not byu? [:td {:style num-cell} rest-m])
         [:td {:style num-cell} time]
         [:td {:style num-cell} avg-pace]
         [:td {:style num-cell} last-lap]
         (when byu?
           [:td {:style num-cell}
            (if-let [s (spare last-lap-seconds)]
              (time/minutes-seconds s)
              "—")])])]]))

(defn- pace-table [rows bucket-mode axis timeline-ref strip-width
                   laps-per-block absolute]
  (let [blocks-by-row (mapv #(pace-blocks (:lap-seconds %)
                                          (:lap-paces %)
                                          laps-per-block)
                            rows)
        field (medians-by-index (mapv #(mapv :pace %) blocks-by-row))]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :table-layout "fixed"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (timeline-head axis timeline-ref)
     [:tbody
      (for [[{:keys [id position name href laps km]} blocks]
            (map vector rows blocks-by-row)]
        ^{:key (or id position)}
        [:tr
         [:td {:style num-cell} position]
         (name-cell href name {:truncate? true})
         [:td {:style num-cell} laps]
         [:td {:style num-cell} km]
         [:td {:style cell}
          (lap-bars name blocks axis bucket-mode field absolute
                    strip-width)]])]]))

(defn- byu-axis-laps [observed]
  (model/byu-league-hours observed))

(defn- byu-timeline-head [max-laps]
  [:thead
   [:tr
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "2.5rem")} ""]
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "10rem")} ""]
    [:th {:style (assoc num-cell :border-bottom "2px solid var(--border-strong)"
                        :width "4rem")} "Laps"]
    [:th {:style (assoc num-cell :border-bottom "2px solid var(--border-strong)"
                        :width "7rem")} "Distance (km)"]
    [:th {:aria-label "Lap timeline"
          :style {:padding 0
                  :border-bottom "2px solid var(--border-strong)"
                  :font-weight "normal"}}
     [:div {:style {:position "relative"
                    :height "1.5rem"
                    :margin "0 0.6rem"}}
      (for [lap (range 1 (inc max-laps))
            :when (or (= lap 1) (zero? (mod lap 6)))]
        ^{:key lap}
        [:span {:style {:position "absolute"
                        :left (str (* 100.0 (/ (- lap 0.5) max-laps)) "%")
                        :transform "translateX(-50%)"
                        :font-size "0.7rem"
                        :color "var(--muted)"
                        :font-variant-numeric "tabular-nums"}}
         (str lap)])]]]])

(defn- byu-lap-bar [name lap seconds pace color slowing?]
  [:div {:class "lap-bar byu-lap-bar"
         :data-tip (when seconds
                     (str name " · Lap " lap " · "
                          (time/pace seconds) " · "
                          (time/pace pace) "/km · "
                          (time/minutes-seconds (spare seconds)) " to spare"))
         :style (cond-> {:flex "1 1 0"
                         :min-width "1px"
                         :height "100%"
                         :background-color color}
                  slowing?
                  (assoc :background-image slow-marker-gradient))}])

(defn- byu-pace-row [row max-laps bucket-mode field absolute]
  (let [{:keys [position name href laps km lap-seconds lap-paces]} row
        own (median (lap-pace-list row))
        margins (rolling-margins lap-seconds)
        n-laps (count lap-seconds)
        slow-flags (slowing-laps lap-seconds)
        bars (for [i (range n-laps)]
               (let [seconds (nth lap-seconds i nil)
                     pace (when seconds (nth lap-paces i seconds))
                     reference (if (= :field-median bucket-mode)
                                 (nth field i nil)
                                 own)
                     color (when seconds
                             (cond
                               (= :margin bucket-mode)
                               (margin-color (nth margins i nil))

                               (= :absolute bucket-mode)
                               (absolute-lap-color pace absolute)

                               :else
                               (relative-lap-color pace reference)))]
                 (with-meta (byu-lap-bar name (inc i) seconds pace color
                                         (and (= :margin bucket-mode)
                                              (nth slow-flags i false)))
                   {:key i})))
        filler (when (< n-laps max-laps)
                 (with-meta
                   [:div {:style {:flex-grow (- max-laps n-laps)
                                  :flex-basis "0"}}]
                   {:key :stopped}))]
    (with-meta
      [:tr
       [:td {:style num-cell} position]
       (name-cell href name {:truncate? true})
       [:td {:style num-cell} laps]
       [:td {:style num-cell} km]
       [:td {:style {:padding "0.1rem 0.6rem" :border-bottom "0"}}
        (if (seq lap-seconds)
          (into [:div {:style {:display "flex"
                               :gap "1px"
                               :height "1.35rem"}}]
                (if filler (concat bars [filler]) bars))
          [:span {:style {:color "var(--faint)"}} "—"])]]
      {:key (or (:id row) position)})))

(defn- byu-pace-table [rows bucket-mode full-laps absolute]
  (let [observed (apply max 0 (map (comp count :lap-seconds) rows))
        max-laps (byu-axis-laps (max observed (or full-laps 0)))
        field (field-lap-medians rows)]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :table-layout "fixed"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (byu-timeline-head max-laps)
     [:tbody
      (for [row rows]
        (byu-pace-row row max-laps bucket-mode field absolute))]]))

(defn- standings-table [{:keys [loading? error rows syncing?]} mode bucket-mode
                        format axis-max full-laps timeline-ref strip-width
                        laps-per-block absolute]
  (cond
    error
    [:p {:style {:color "var(--danger)"}} (str "Failed to load standings: " error)]

    loading?
    [:p "Loading standings..."]

    (empty? rows)
    [:p (if syncing?
          "Standings will appear as runners are synced."
          "No standings.")]

    (= :pace mode)
    (if (= :hourly (fmt/race-pace format))
      (byu-pace-table rows bucket-mode full-laps absolute)
      (pace-table rows bucket-mode (or axis-max (axis-max-seconds rows))
                  timeline-ref strip-width laps-per-block absolute))

    :else
    (ranking-table rows (fmt/race-ranking format))))

(def ^:private bucket-modes
  [[:absolute "Absolute"]
   [:own-median "Own median"]
   [:field-median "Field median"]])

(def ^:private byu-bucket-modes
  [[:own-median "Own median"]
   [:field-median "Field median"]
   [:margin "Margin"]])

(defn- bucket-modes-for [format]
  (if (= :byu format) byu-bucket-modes bucket-modes))

(defn- mode-button [value label mode on-mode]
  (let [active? (= value mode)]
    [:button {:type "button"
              :aria-pressed active?
              :on-click (when on-mode #(on-mode value))
              :style {:padding "0.35rem 0.9rem"
                      :font-size "0.9rem"
                      :cursor (if on-mode "pointer" "default")
                      :border "1px solid var(--link)"
                      :border-radius "4px"
                      :background (if active? "var(--primary)" "var(--surface)")
                      :color (if active? "var(--on-primary)" "var(--link)")}}
     label]))

(defn- mode-switch [views mode on-mode]
  (into [:div {:role "group"
               :aria-label "Table view"
               :style {:display "inline-flex"
                       :gap "0.35rem"
                       :margin-top "1.5rem"}}]
        (for [{:keys [id label]} views]
          ^{:key id}
          (mode-button id label mode on-mode))))

(defn- bucket-legend [bucket-mode format absolute]
  (let [byu? (= :byu format)
        items (cond
                (and (= :margin bucket-mode) byu?)
                (band-legend margin-bands)

                (= :absolute bucket-mode)
                (or (absolute-legend absolute)
                    (band-legend pace-bands))

                :else
                (band-legend pace-bands))
        item-style {:display "inline-flex" :align-items "center" :gap "0.3rem"}
        swatch-style {:display "inline-block"
                      :width "0.9rem"
                      :height "0.9rem"
                      :border-radius "2px"
                      :border "1px solid var(--border)"}
        extras (when (and byu? (= :margin bucket-mode))
                 [^{:key "slowing-lap"}
                  [:span {:style item-style}
                   [:span {:aria-hidden "true"
                           :style (assoc swatch-style
                                         :background (css-var :margin-4)
                                         :background-image slow-marker-gradient)}]
                   [:span {:style {:color "var(--muted)"}} "slowing lap"]]])]
    (into [:div {:aria-label "Lap color legend"
                 :style {:display "flex"
                         :flex-wrap "wrap"
                         :align-items "center"
                         :gap "0.75rem"
                         :margin-top "0.75rem"
                         :font-size "0.8rem"}}]
          (concat
           (for [[color label] items]
             ^{:key label}
             [:span {:style item-style}
              [:span {:aria-hidden "true"
                      :style (assoc swatch-style :background color)}]
              [:span {:style {:color "var(--muted)"}} label]])
           extras))))

(defn- bucket-switch [format bucket-mode on-bucket-mode]
  [:div {:style {:display "flex"
                 :align-items "center"
                 :gap "0.5rem"
                 :margin-top "0.75rem"}}
   [:span {:style {:font-size "0.9rem" :color "var(--muted)"}}
    "Lap color by"]
   (into [:div {:role "group"
                :aria-label "Lap color buckets"
                :style {:display "inline-flex"
                        :gap "0.35rem"}}]
         (for [[value label] (bucket-modes-for format)]
           ^{:key value}
           (mode-button value label bucket-mode on-bucket-mode)))])

(def ^:private block-sizes [1 2 3 4 5 10 20 50])

(defn- block-size-label [n]
  (if (= n 1) "1 lap" (str n " laps")))

(defn- block-switch [laps-per-block on-laps-per-block]
  (let [current (max 1 (or laps-per-block 1))
        sizes (if (some #{current} block-sizes)
                block-sizes
                (vec (sort (conj block-sizes current))))]
    [:div {:style {:display "flex"
                   :align-items "center"
                   :gap "0.5rem"
                   :margin-top "0.75rem"}}
     [:label {:for "laps-per-block"
              :style {:font-size "0.9rem" :color "var(--muted)"}}
      "Laps per block"]
     (into [:select {:id "laps-per-block"
                     :style {:font "inherit"
                             :font-size "0.9rem"
                             :padding "0.25rem 0.4rem"}
                     :value (str current)
                     :on-change (fn [e]
                                  (let [v (.. e -target -value)]
                                    (when-let [n (some #(when (= (str %) v) %)
                                                       sizes)]
                                      (when on-laps-per-block
                                        (on-laps-per-block n)))))}]
           (for [n sizes]
             ^{:key n}
             [:option {:value (str n)} (block-size-label n)]))]))

(defn- timeline-control [race-max t on-t]
  (let [value (or t race-max)
        pin! (fn [v] (when on-t (on-t v)))]
    [:div {:role "group"
           :aria-label "Time travel"
           :style {:display "flex"
                   :align-items "center"
                   :gap "0.75rem"
                   :margin-top "1rem"
                   :font-size "0.9rem"}}
     [:label {:for "race-time"} "Time"]
     [:input {:id "race-time"
              :type "range"
              :min 0
              :max (max 1 race-max)
              :step 1
              :value value
              :aria-valuetext (if t (str "Pinned at " (time/hms t)) "Live")
              :style {:flex "1 1 auto"}
              :on-change (fn [e]
                           (let [v (.. e -target -valueAsNumber)]
                             (when-not #?(:clj (Double/isNaN v)
                                          :cljs (js/isNaN v))
                               (pin! v))))
              :on-key-down
              (fn [e]
                (let [k (.-key e)
                      shift? (.-shiftKey e)
                      base (or t race-max)
                      delta (case k
                              "ArrowLeft" (if shift? -3600 -60)
                              "ArrowRight" (if shift? 3600 60)
                              nil)
                      target (cond
                               (= k "Home") 0
                               (= k "End") nil
                               delta (max 0 (min race-max (+ base delta)))
                               :else ::none)]
                  (when (not= ::none target)
                    (.preventDefault e)
                    (pin! target))))}]
     [:span {:aria-live "polite"
             :style {:min-width "9rem"
                     :font-variant-numeric "tabular-nums"}}
      (if t (str "Pinned at " (time/hms t)) "Live")]
     [:button {:type "button"
               :disabled (nil? t)
               :on-click (when on-t #(on-t nil))}
      "Live"]]))

(defn- sync-banner [{:keys [completed total]}]
  [:p {:role "status"
       :style {:margin "0.75rem 0 0"
               :padding "0.5rem 0.75rem"
               :border "1px solid var(--border-strong)"
               :border-radius "4px"
               :background "var(--surface)"
               :color "var(--muted)"
               :font-size "0.9rem"}}
   (if (and (integer? completed) (pos-int? total))
     (str "Syncing race data: " completed " of " total " runners fetched")
     "Syncing race data...")])

(defn- incomplete-banner []
  [:p {:role "status"
       :style {:margin "0.75rem 0 0"
               :padding "0.5rem 0.75rem"
               :border "1px solid var(--border-strong)"
               :border-radius "4px"
               :background "var(--surface)"
               :color "var(--muted)"
               :font-size "0.9rem"}}
   "Race data is incomplete: the first sync did not finish, so these standings are partial."])

(defn race-view [{:keys [home-href event loading? standings mode on-mode
                         bucket-mode on-bucket-mode t race-max full-laps on-t
                         strip-width timeline-ref laps-per-block
                         on-laps-per-block sync]}]
  (let [format (:format event)
        syncing? (boolean (:syncing? sync))
        incomplete? (boolean (:incomplete? sync))
        views (fmt/race-views format)
        mode (fmt/resolve-view views (or mode :ranking))
        pace? (= :pace mode)
        allowed-buckets (set (map first (bucket-modes-for format)))
        bucket-mode (if (contains? allowed-buckets bucket-mode)
                      bucket-mode
                      :own-median)
        laps-per-block (max 1 (or laps-per-block 1))
        rows (get standings :rows)
        absolute (when (and pace? (= :absolute bucket-mode))
                   (let [paces (if (= :byu format)
                                 (mapcat lap-pace-list rows)
                                 (mapcat (fn [row]
                                           (map :pace
                                                (pace-blocks (:lap-seconds row)
                                                             (:lap-paces row)
                                                             laps-per-block)))
                                         rows))]
                     (absolute-thresholds paces)))
        axis-max (when (and (number? race-max) (pos? race-max))
                   (axis-max-seconds [{:time-seconds race-max}]))
        children (cond-> [[:a {:href home-href
                               :style {:color "var(--link)"
                                       :text-decoration "none"}}
                           "← All events"]
                          (cond
                            event (header event)
                            loading? [:p "Loading event..."]
                            :else [:h1 "Event not found"])]
                   (and event syncing?)
                   (conj (sync-banner sync))

                   (and event incomplete?)
                   (conj (incomplete-banner))

                   (and event (some? race-max))
                   (conj (timeline-control race-max t on-t))

                   event
                   (conj (mode-switch views mode on-mode))

                   (and event pace?)
                   (conj (bucket-switch format bucket-mode on-bucket-mode))

                   (and event pace? (not= :byu format))
                   (conj (block-switch laps-per-block on-laps-per-block))

                   (and event pace?)
                   (conj (bucket-legend bucket-mode format absolute))

                   event
                   (conj (standings-table standings mode bucket-mode format
                                          axis-max full-laps timeline-ref
                                          strip-width laps-per-block
                                          absolute)))]
    (into [:<>] children)))
