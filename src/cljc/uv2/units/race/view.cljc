(ns uv2.units.race.view
  (:require [uv2.model.time :as time]
            [uv2.view.flag :as flag]))

(defn- header [{:keys [name date place results-url] flag-src :flag}]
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
       "Official results ↗"])]])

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

(defn- absolute-lap-color [pace-s-per-km]
  (cond
    (< pace-s-per-km 330) "var(--lap-pace-1)"
    (< pace-s-per-km 360) "var(--lap-pace-2)"
    (< pace-s-per-km 420) "var(--lap-pace-3)"
    (< pace-s-per-km 540) "var(--lap-pace-4)"
    (< pace-s-per-km 690) "var(--lap-pace-5)"
    :else "var(--lap-pace-6)"))

(defn- median [xs]
  (let [xs (vec (sort xs))
        n (count xs)
        mid (quot n 2)]
    (if (zero? n)
      0
      (if (odd? n)
        (nth xs mid)
        (/ (+ (nth xs (dec mid)) (nth xs mid)) 2.0)))))

(defn- own-median-lap-color [pace-s-per-km median-pace]
  (let [ratio (if (pos? median-pace) (/ pace-s-per-km median-pace) 1.0)]
    (cond
      (<= ratio 1.02) "var(--lap-pace-1)"
      (<= ratio 1.10) "var(--lap-pace-2)"
      (<= ratio 1.25) "var(--lap-pace-3)"
      (<= ratio 1.50) "var(--lap-pace-4)"
      (<= ratio 2.0) "var(--lap-pace-5)"
      :else "var(--lap-pace-6)")))

(defn- axis-max-seconds [rows]
  (let [max-s (apply max 0 (map :time-seconds rows))
        steps (max 1 #?(:clj (long (Math/ceil (/ (double max-s) 7200.0)))
                        :cljs (js/Math.ceil (/ max-s 7200))))]
    (* steps 7200)))

(defn- timeline-head [axis]
  [:thead
   [:tr
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "2.5rem")} ""]
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "10rem")} ""]
    [:th {:aria-label "Lap timeline"
          :style {:padding 0
                  :border-bottom "2px solid var(--border-strong)"
                  :font-weight "normal"}}
     [:div {:style {:position "relative"
                    :height "1.5rem"
                    :margin "0 0.6rem"}}
      (for [t (range 0 axis 7200)]
        ^{:key t}
        [:span {:style {:position "absolute"
                        :left (str (* 100.0 (/ t axis)) "%")
                        :transform (when (pos? t) "translateX(-50%)")
                        :font-size "0.8rem"
                        :color "var(--muted)"
                        :font-variant-numeric "tabular-nums"}}
         (str (quot t 3600) "h")])]]]])

(defn- lap-bars [name lap-seconds lap-paces axis bucket-mode]
  (if (seq lap-seconds)
    (let [total (reduce + 0 lap-seconds)
          paces (mapv (fn [i seconds] (nth lap-paces i seconds))
                      (range (count lap-seconds))
                      lap-seconds)
          median-pace (when (= :own-median bucket-mode) (median paces))]
      [:div {:style {:height "1.35rem" :width "100%" :position "relative"}}
       (into [:div {:style {:display "flex"
                            :gap "1px"
                            :height "100%"
                            :width (str (* 100.0 (/ total axis)) "%")}}]
             (map-indexed
              (fn [i seconds]
                ^{:key i}
                (let [pace (nth paces i)]
                  [:div {:class "lap-bar"
                         :data-tip (str name " · Lap " (inc i) " · "
                                        (time/pace seconds) " · "
                                        (time/pace pace) "/km")
                         :style {:flex (str seconds " 1 0")
                                 :min-width "1px"
                                 :background (if median-pace
                                               (own-median-lap-color pace median-pace)
                                               (absolute-lap-color pace))}}]))
              lap-seconds))])
    [:span {:style {:color "var(--faint)"}} "—"]))

(defn- table-head [columns]
  [:thead
   [:tr
    (for [{:keys [label num?]} columns]
      ^{:key label}
      [:th {:style (assoc (if num? num-cell cell) :border-bottom "2px solid var(--border-strong)")} label])]])

(defn- ranking-table [rows byu?]
  [:table {:style {:width "100%"
                   :border-collapse "collapse"
                   :margin-top "1.5rem"
                   :font-size "0.95rem"}}
   (table-head (if byu? byu-ranking-columns ranking-columns))
   [:tbody
    (for [{:keys [position name href laps km rest-m time avg-pace last-lap
                  last-lap-seconds]} rows]
      ^{:key position}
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
            "—")])])]])

(defn- pace-table [rows bucket-mode]
  (let [axis (axis-max-seconds rows)]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :table-layout "fixed"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (timeline-head axis)
     [:tbody
      (for [{:keys [position name href lap-seconds lap-paces]} rows]
        ^{:key position}
        [:tr
         [:td {:style num-cell} position]
         (name-cell href name {:truncate? true})
         [:td {:style cell} (lap-bars name lap-seconds lap-paces axis bucket-mode)]])]]))

(defn- byu-timeline-head [max-laps]
  [:thead
   [:tr
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "2.5rem")} ""]
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "10rem")} ""]
    (for [lap (range 1 (inc max-laps))]
      ^{:key lap}
      [:th {:aria-label (str "Lap " lap)
            :style {:padding 0
                    :border-bottom "2px solid var(--border-strong)"
                    :font-weight "normal"}}
       [:div {:style {:height "1.5rem"
                      :display "flex"
                      :align-items "center"
                      :justify-content "center"
                      :font-size "0.7rem"
                      :color "var(--muted)"
                      :font-variant-numeric "tabular-nums"}}
        (cond
          (= 1 lap) "1"
          (zero? (mod lap 6)) (str lap)
          :else "")]])]])

(defn- byu-lap-cell [name lap seconds pace color]
  (let [tip (when seconds
              (str name " · Lap " lap " · "
                   (time/pace seconds) " · "
                   (time/pace pace) "/km · "
                   (time/minutes-seconds (spare seconds)) " to spare"))]
    [:td {:style {:padding "0.1rem 1px" :border-bottom "0"}}
     (if seconds
       (let [frac (min 1.0 (/ (double seconds) hour-seconds))]
         [:div {:class "lap-bar"
                :data-tip tip
                :style {:height "1.1rem"
                        :position "relative"
                        :background "var(--border)"}}
          [:div {:style {:height "100%"
                         :width (str (* 100 frac) "%")
                         :background color}}]])
       [:div {:style {:height "1.1rem"}}])]))

(defn- byu-pace-row [{:keys [position name href lap-seconds lap-paces]}
                     max-laps bucket-mode]
  (let [paces (mapv (fn [i seconds] (nth lap-paces i seconds))
                    (range (count lap-seconds))
                    lap-seconds)
        median-pace (when (= :own-median bucket-mode) (median paces))
        cells (if (seq lap-seconds)
                (for [i (range max-laps)]
                  (let [seconds (nth lap-seconds i nil)
                        pace (when seconds (nth lap-paces i seconds))
                        color (when seconds
                                (if median-pace
                                  (own-median-lap-color pace median-pace)
                                  (absolute-lap-color pace)))]
                    (with-meta (byu-lap-cell name (inc i) seconds pace color)
                      {:key i})))
                [[:td {:style (assoc cell :colspan max-laps)}
                  [:span {:style {:color "var(--faint)"}} "—"]]])]
    (with-meta
      (into [:tr
             [:td {:style num-cell} position]
             (name-cell href name {:truncate? true})]
            cells)
      {:key position})))

(defn- byu-pace-table [rows bucket-mode]
  (let [max-laps (apply max 0 (map (comp count :lap-seconds) rows))]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :table-layout "fixed"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (byu-timeline-head max-laps)
     [:tbody
      (for [row rows]
        (byu-pace-row row max-laps bucket-mode))]]))

(defn- standings-table [{:keys [loading? error rows]} mode bucket-mode byu?]
  (cond
    error
    [:p {:style {:color "var(--danger)"}} (str "Failed to load standings: " error)]

    loading?
    [:p "Loading standings..."]

    (empty? rows)
    [:p "No standings."]

    (= :pace mode)
    (if byu?
      (byu-pace-table rows bucket-mode)
      (pace-table rows bucket-mode))

    :else
    (ranking-table rows byu?)))

(def ^:private modes
  [[:ranking "Ranking"]
   [:pace "Pace"]])

(def ^:private bucket-modes
  [[:own-median "Own median"]
   [:absolute "Absolute"]])

(def ^:private own-median-legend
  [["var(--lap-pace-1)" "up to +2%"]
   ["var(--lap-pace-2)" "+2-10%"]
   ["var(--lap-pace-3)" "+10-25%"]
   ["var(--lap-pace-4)" "+25-50%"]
   ["var(--lap-pace-5)" "+50-100%"]
   ["var(--lap-pace-6)" "over 2x"]])

(def ^:private absolute-legend
  [["var(--lap-pace-1)" "under 5:30"]
   ["var(--lap-pace-2)" "5:30-6:00"]
   ["var(--lap-pace-3)" "6:00-7:00"]
   ["var(--lap-pace-4)" "7:00-9:00"]
   ["var(--lap-pace-5)" "9:00-11:30"]
   ["var(--lap-pace-6)" "over 11:30"]])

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

(defn- mode-switch [mode on-mode]
  (into [:div {:role "group"
               :aria-label "Table view"
               :style {:display "inline-flex"
                       :gap "0.35rem"
                       :margin-top "1.5rem"}}]
        (for [[value label] modes]
          ^{:key value}
          (mode-button value label mode on-mode))))

(defn- bucket-legend [bucket-mode]
  (let [items (if (= :own-median bucket-mode) own-median-legend absolute-legend)]
    (into [:div {:aria-label "Lap color legend"
                 :style {:display "flex"
                         :flex-wrap "wrap"
                         :align-items "center"
                         :gap "0.75rem"
                         :margin-top "0.75rem"
                         :font-size "0.8rem"}}]
          (for [[color label] items]
            ^{:key label}
            [:span {:style {:display "inline-flex"
                            :align-items "center"
                            :gap "0.3rem"}}
             [:span {:aria-hidden "true"
                     :style {:display "inline-block"
                             :width "0.9rem"
                             :height "0.9rem"
                             :border-radius "2px"
                             :background color
                             :border "1px solid var(--border)"}}]
             [:span {:style {:color "var(--muted)"}} label]]))))

(defn- bucket-switch [bucket-mode on-bucket-mode]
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
         (for [[value label] bucket-modes]
           ^{:key value}
           (mode-button value label bucket-mode on-bucket-mode)))])

(defn race-view [{:keys [home-href event loading? standings mode on-mode
                         bucket-mode on-bucket-mode]}]
  [:<>
   [:a {:href home-href
        :style {:color "var(--link)" :text-decoration "none"}}
    "← All events"]
   (cond
     event (header event)
     loading? [:p "Loading event..."]
     :else [:h1 "Event not found"])
   (when event
     (mode-switch (or mode :ranking) on-mode))
   (when (and event (= :pace mode))
     (bucket-switch (or bucket-mode :own-median) on-bucket-mode))
   (when (and event (= :pace mode))
     (bucket-legend (or bucket-mode :own-median)))
   (when event
     (standings-table standings (or mode :ranking)
                      (or bucket-mode :own-median)
                      (= :byu (:format event))))])
