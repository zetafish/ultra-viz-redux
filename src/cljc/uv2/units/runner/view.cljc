(ns uv2.units.runner.view
  (:require [uv2.view.flag :as flag]))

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

(def ^:private chart-modes
  [[:pace "Pace"]
   [:cum-pace "Cum Pace"]])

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

(defn- chart-switch [mode on-mode]
  (into [:div {:role "group"
               :aria-label "Chart"
               :style {:display "inline-flex"
                       :gap "0.35rem"
                       :margin-bottom "0.5rem"}}]
        (for [[value label] chart-modes]
          ^{:key value}
          (chart-button value label mode on-mode))))

(defn- compare-legend [name compare]
  [:div {:class "chart-legend" :aria-label "Chart series"}
   [:span {:class "chart-legend-item"}
    [:span {:class "chart-swatch"
            :style {:background "var(--link)"}
            :aria-hidden "true"}]
    [:span name]]
   [:span {:class "chart-legend-item"}
    [:span {:class "chart-swatch"
            :style {:background "var(--chart-compare)"}
            :aria-hidden "true"}]
    [:span (:name compare)]]])

(defn runner-view [{:keys [race-href page state chart chart-mode on-chart-mode
                           runner-select compare-select]}]
  [:<>
   (cond
     page (header page runner-select compare-select race-href)
     (:error state) [:h1 "Runner not found"]
     :else [:p "Loading runner..."])
   (when (and page chart)
     [:section {:style {:margin-top "1.5rem"}}
      (chart-switch (or chart-mode :pace) on-chart-mode)
      (when-let [compare (:compare (:chart page))]
        (compare-legend (:name page) compare))
      chart])
   (when page
     (stats (:stats page)))])
