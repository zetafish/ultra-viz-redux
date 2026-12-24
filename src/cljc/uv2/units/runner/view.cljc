(ns uv2.units.runner.view
  (:require [clojure.string :as str]
            [uv2.model.format :as fmt]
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

(defn runner-view [{:keys [race-href page state chart chart-mode on-chart-mode
                           runner-select compare-select legend pace-window
                           on-pace-window projection-window
                           on-projection-window]}]
  (let [views (fmt/runner-views (:format page))
        mode (fmt/resolve-view views (or chart-mode :pace))]
    [:<>
     (cond
       page (header page runner-select compare-select race-href)
       (:error state) [:h1 "Runner not found"]
       :else [:p "Loading runner..."])
     (when (and page chart)
       [:section {:style {:margin-top "1.5rem"}}
        (when (next views)
          (chart-switch views mode on-chart-mode))
        (when (seq legend)
          (series-legend legend))
        (when (= :pace mode)
          (pace-window-control pace-window on-pace-window))
        (when (= :projection mode)
          (projection-window-control projection-window on-projection-window))
        chart])
     (when page
       (stats (:stats page)))]))
