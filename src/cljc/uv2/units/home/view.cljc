(ns uv2.units.home.view
  (:require [uv2.view.flag :as flag]))

(defn- race-row [{:keys [name city href date] flag-src :flag}]
  [:li {:style {:display "flex"
                :align-items "baseline"
                :gap "0.75rem"
                :padding "0.4rem 0"
                :border-bottom "1px solid var(--border)"}}
   [:a {:href href
        :style {:font-weight 600 :color "var(--link)" :text-decoration "none"}}
    name]
   [:span {:style {:color "var(--muted)" :flex 1}}
    (flag/icon flag-src) " " city]
   [:span {:style {:color "var(--faint)" :font-variant-numeric "tabular-nums"}} date]])

(defn- filter-button [active? label on-click]
  [:button {:type "button"
            :aria-pressed (boolean active?)
            :on-click on-click
            :style {:padding "0.3rem 0.7rem"
                    :font-size "0.85rem"
                    :cursor "pointer"
                    :border "1px solid var(--link)"
                    :border-radius "4px"
                    :background (if active? "var(--primary)" "var(--surface)")
                    :color (if active? "var(--on-primary)" "var(--link)")}}
   label])

(defn- filter-group [label options selected on-select]
  [:div {:style {:display "inline-flex"
                 :align-items "center"
                 :gap "0.35rem"}}
   [:span {:style {:color "var(--muted)" :font-size "0.85rem"}} label]
   (into [:div {:style {:display "inline-flex" :gap "0.35rem"}}]
         (for [{:keys [value label]} options]
           ^{:key label}
           (filter-button (= value selected) label #(on-select value))))])

(defn- filter-bar [{:keys [filter formats lengths on-format on-length]}]
  (when (or (seq formats) (seq lengths))
    [:div {:role "group"
           :aria-label "Race filters"
           :style {:display "flex"
                   :flex-wrap "wrap"
                   :gap "1.25rem"
                   :margin "1rem 0"}}
     (when (seq formats)
       (filter-group "Type"
                     (into [{:value nil :label "All"}] formats)
                     (:format filter)
                     on-format))
     (when (seq lengths)
       (filter-group "Length"
                     (into [{:value nil :label "All"}] lengths)
                     (:length filter)
                     on-length))]))

(defn home-view [{:keys [rows loading? error filter formats lengths
                         on-format on-length]}]
  [:<>
   [:h1 "UV2"]
   (filter-bar {:filter filter :formats formats :lengths lengths
                :on-format on-format :on-length on-length})
   (cond
     error [:p {:style {:color "var(--danger)"}} (str "Failed to load races: " error)]
     loading? [:p "Loading races..."]
     (and (empty? rows) (or (:format filter) (:length filter)))
     [:p "No races match these filters."]
     (empty? rows) [:p "No races."]
     :else
     [:ul {:style {:list-style "none" :padding 0}}
      (for [row rows]
        (with-meta (race-row row) {:key (:key row)}))])])
