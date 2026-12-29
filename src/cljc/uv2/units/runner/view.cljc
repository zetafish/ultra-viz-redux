(ns uv2.units.runner.view
  (:require [clojure.string :as str]
            [uv2.model.format :as fmt]
            [uv2.model.time :as time]
            [uv2.view.flag :as flag]))

(defn- header [{:keys [name race date] flag-src :flag}
               runner-select compare-select race-href]
  [:<>
   [:a {:href race-href
        :class "runner-race-link"}
    [:span (flag/icon flag-src)]
    [:span (str race " · " date)]]
   (if (and runner-select compare-select)
     [:div {:class "runner-controls"} runner-select compare-select]
     (if runner-select
       runner-select
       [:h1 name]))])

(def ^:private stat-box
  {:border "1px solid var(--border)"
   :border-radius "6px"
   :padding "0.75rem"})

(def ^:private stat-label
  {:color "var(--muted)"
   :font-size "0.8rem"
   :text-transform "uppercase"})

(def ^:private stat-value
  {:margin "0.25rem 0 0"
   :font-size "1.25rem"
   :font-variant-numeric "tabular-nums"})

(defn- stat [{:keys [label value]}]
  [:div {:style stat-box}
   [:dt {:style stat-label} label]
   [:dd {:style stat-value} value]])

(defn- stats [items]
  [:dl {:style {:display "grid"
                :grid-template-columns "repeat(3, 1fr)"
                :gap "1rem"
                :margin-top "1.5rem"}}
   (for [item items]
     (with-meta (stat item) {:key (:label item)}))])

(defn- chart-button [value label mode on-mode]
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

(defn- chart-switch [views mode on-mode]
  (into [:div {:role "group"
               :aria-label "Chart"
               :style {:display "inline-flex"
                       :gap "0.35rem"
                       :margin-bottom "0.5rem"}}]
        (for [{:keys [id label]} views]
          ^{:key id}
          (chart-button id label mode on-mode))))

(defn- series-legend [legend]
  (into [:div {:class "chart-legend" :aria-label "Chart series"}]
        (for [{:keys [name color]} legend]
          ^{:key (str name color)}
          [:span {:class "chart-legend-item"}
           [:span {:class "chart-swatch"
                   :style {:background color}
                   :aria-hidden "true"}]
           [:span name]])))

(defn- parse-window [value]
  #?(:clj (try (Long/parseLong (str value))
               (catch Exception _ nil))
     :cljs (let [n (js/parseInt value 10)]
             (when-not (js/isNaN n) n))))

(defn- parse-projection-window [value]
  (if (and (string? value) (str/blank? value))
    0
    (parse-window value)))

(defn- pace-window-control [pace-window on-pace-window]
  (let [current (max 1 (or pace-window 1))]
    [:div {:style {:display "flex"
                   :align-items "center"
                   :gap "0.4rem"
                   :margin-bottom "0.5rem"
                   :font-size "0.9rem"
                   :color "var(--muted)"}}
     [:label {:for "pace-window"} "Rolling window"]
     [:input {:id "pace-window"
              :type "number"
              :min 1
              :step 1
              :value current
              :on-change (fn [e]
                           (let [n (parse-window (.. e -target -value))]
                             (when (and on-pace-window n (pos? n))
                               (on-pace-window n))))}]
     [:span (if (= current 1) "lap" "laps")]]))

(defn- projection-window-control [projection-window on-projection-window]
  (let [current (max 0 (or projection-window 0))]
    [:div {:style {:display "flex"
                   :align-items "center"
                   :gap "0.4rem"
                   :margin-bottom "0.5rem"
                   :font-size "0.9rem"
                   :color "var(--muted)"}}
     [:label {:for "projection-window"} "Average pace over last"]
     [:input {:id "projection-window"
              :type "number"
              :min 1
              :step 1
              :placeholder "all"
              :aria-label "Laps in projection average, blank for all laps"
              :value (if (pos? current) current "")
              :on-change (fn [e]
                           (let [n (parse-projection-window
                                    (.. e -target -value))]
                             (when (and on-projection-window n (not (neg? n)))
                               (on-projection-window n))))}]
     [:span "laps"]]))

(defn- km-text [km]
  #?(:clj (format "%.3f" (double km))
     :cljs (.toFixed (double km) 3)))

(defn- speed-text [speed]
  (if (number? speed)
    #?(:clj (format "%.1f" (double speed))
       :cljs (.toFixed (double speed) 1))
    "—"))

(defn- laps-table [laps]
  (let [headers ["Lap" "Distance" "Lap time" "Total Time"
                 "Pace (min/km)" "Speed (km/u)" "Cum Pace" "Cum Speed"]
        cell-style {:padding "0.35rem 0.6rem"
                    :border-bottom "1px solid var(--border)"}
        num-cell (assoc cell-style :text-align "right")
        head-cell {:scope "col"
                   :style {:padding "0.35rem 0.6rem"
                           :text-align "right"}}
        opt-time (fn [s] (if (number? s) (time/duration s) "—"))
        opt-pace (fn [s] (if (number? s) (time/pace s) "—"))
        opt-km (fn [km] (if (number? km) (km-text km) "—"))]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :font-size "0.95rem"
                     :font-variant-numeric "tabular-nums"}}
     [:thead
      (into [:tr]
            (for [header headers]
              ^{:key header}
              [:th head-cell header]))]
     (into [:tbody]
           (for [{:keys [lap distance-km lap-seconds total-time-seconds
                         pace-s-per-km speed-km-h cum-pace-s-per-km
                         cum-speed-km-h]} laps]
             ^{:key lap}
             [:tr
              [:td {:style num-cell} lap]
              [:td {:style num-cell} (opt-km distance-km)]
              [:td {:style num-cell} (opt-time lap-seconds)]
              [:td {:style num-cell} (opt-time total-time-seconds)]
              [:td {:style num-cell} (opt-pace pace-s-per-km)]
              [:td {:style num-cell} (speed-text speed-km-h)]
              [:td {:style num-cell} (opt-pace cum-pace-s-per-km)]
              [:td {:style num-cell} (speed-text cum-speed-km-h)]]))]))

(defn- splits-table [kind splits]
  (let [timed? (= kind :timed)
        headers (if timed?
                  ["Time" "Distance (km)" "Position" "Behind leader (km)"
                   "Section (km)" "Pace"]
                  ["Distance" "Time" "Position" "Behind leader"
                   "Section time" "Pace"])
        cell-style {:padding "0.35rem 0.6rem"
                    :border-bottom "1px solid var(--border)"}
        num-cell (assoc cell-style :text-align "right")
        head-cell (fn [align]
                    {:scope "col"
                     :style {:padding "0.35rem 0.6rem"
                             :text-align align}})
        head-align ["left" "right" "right" "right" "right" "right"]
        rows (if timed?
               (for [{:keys [label km section-km section-pace-s-per-km
                             position behind-leader-km]} splits]
                 ^{:key label}
                 [:tr
                  [:td {:style cell-style} label]
                  [:td {:style num-cell} (km-text km)]
                  [:td {:style num-cell} position]
                  [:td {:style num-cell} (km-text behind-leader-km)]
                  [:td {:style num-cell} (km-text section-km)]
                  [:td {:style num-cell}
                   (if section-pace-s-per-km
                     (time/pace section-pace-s-per-km)
                     "—")]])
               (for [{:keys [label time-seconds position behind-leader-s
                             section-time-seconds section-pace-s-per-km]} splits]
                 ^{:key label}
                 [:tr
                  [:td {:style cell-style} label]
                  [:td {:style num-cell} (time/hms time-seconds)]
                  [:td {:style num-cell} position]
                  [:td {:style num-cell}
                   (if (number? behind-leader-s)
                     (time/pace behind-leader-s)
                     "—")]
                  [:td {:style num-cell} (time/hms section-time-seconds)]
                  [:td {:style num-cell}
                   (if section-pace-s-per-km
                     (time/pace section-pace-s-per-km)
                     "—")]]))]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :font-size "0.95rem"
                     :font-variant-numeric "tabular-nums"}}
     [:thead
      (into [:tr]
            (for [[header align] (map vector headers head-align)]
              ^{:key header}
              [:th (head-cell align) header]))]
     (into [:tbody] rows)]))

(defn runner-view [{:keys [race-href page state chart chart-mode on-chart-mode
                           runner-select compare-select legend pace-window
                           on-pace-window projection-window splits
                           distance-splits laps on-projection-window]}]
  (let [views (fmt/runner-views (:format page))
        mode (fmt/resolve-view views (or chart-mode :pace))
        splits? (= :splits mode)
        laps? (= :laps mode)
        byu? (= :byu (fmt/normalize (:format page)))]
    [:<>
     (cond
       page (header page runner-select compare-select race-href)
       (:error state) [:h1 "Runner not found"]
       :else [:p "Loading runner..."])
     (when (and page (or chart splits distance-splits laps))
       [:section {:style {:margin-top "1.5rem"}}
        (when (next views)
          (chart-switch views mode on-chart-mode))
        (when (and (seq legend) (not splits?) (not laps?))
          (series-legend legend))
        (when (and (= :pace mode) (not byu?))
          (pace-window-control pace-window on-pace-window))
        (when (= :projection mode)
          (projection-window-control projection-window on-projection-window))
        (cond
          splits?
          (if (or (seq splits) (seq distance-splits))
            [:<>
             (when (seq splits)
               [:<>
                [:h2 {:style {:font-size "1rem"
                              :margin "0.75rem 0 0.5rem"}}
                 "Timed splits"]
                (splits-table :timed splits)])
             (when (seq distance-splits)
               [:<>
                [:h2 {:style {:font-size "1rem"
                              :margin "0.75rem 0 0.5rem"}}
                 "Distance splits"]
                (splits-table :distance distance-splits)])]
            [:p {:style {:color "var(--muted)"}} "No splits."])

          laps?
          (if (seq laps)
            (laps-table laps)
            [:p {:style {:color "var(--muted)"}} "No laps."])

          :else chart)])
     (when page
       (stats (:stats page)))]))
