(ns uv2.units.home.view
  (:require [clojure.string :as str]
            [uv2.view.flag :as flag]))

(def ^:private cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid var(--border)"
   :text-align "left"})

(def ^:private head-cell
  (assoc cell :border-bottom "2px solid var(--border-strong)"))

(defn- race-row [{:keys [name city country-name href date format-label]
                  flag-src :flag}]
  (let [place (str/join " · " (remove str/blank? [country-name city]))]
    [:tr
     [:td {:style (assoc cell :white-space "nowrap"
                         :color "var(--muted)"
                         :font-variant-numeric "tabular-nums")} date]
     [:td {:style cell}
      [:a {:href href
           :style {:font-weight 600 :color "var(--link)" :text-decoration "none"}}
       name]]
     [:td {:style (assoc cell :white-space "nowrap"
                         :color "var(--muted)")} format-label]
     [:td {:style (assoc cell :color "var(--muted)")}
      (flag/icon flag-src) (when (seq place) (str " " place))]]))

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

(defn- filter-bar [{:keys [filter types on-type]}]
  (when (seq types)
    (let [current {:format (:format filter) :length (:length filter)}
          all? (and (nil? (:format filter)) (nil? (:length filter)))]
      (into [:div {:role "group"
                   :aria-label "Race filters"
                   :style {:display "flex"
                           :flex-wrap "wrap"
                           :gap "0.35rem"
                           :margin "1rem 0"}}]
            (concat [(filter-button all? "All" #(on-type nil))]
                    (for [{:keys [value label]} types]
                      ^{:key label}
                      (filter-button (= value current) label
                                     #(on-type value))))))))

(defn home-view [{:keys [rows loading? error filter types on-type]}]
  [:<>
   [:h1 "UV2"]
   (filter-bar {:filter filter :types types :on-type on-type})
   (cond
     error [:p {:style {:color "var(--danger)"}} (str "Failed to load races: " error)]
     loading? [:p "Loading races..."]
     (and (empty? rows) (or (:format filter) (:length filter)))
     [:p "No races match these filters."]
     (empty? rows) [:p "No races."]
     :else
     [:table {:style {:width "100%"
                      :border-collapse "collapse"
                      :margin-top "1rem"
                      :font-size "0.95rem"}}
      [:thead
       [:tr
        [:th {:style head-cell} "Date"]
        [:th {:style head-cell} "Name"]
        [:th {:style head-cell} "Format"]
        [:th {:style head-cell} "Location"]]]
      (into [:tbody]
            (for [row rows]
              (with-meta (race-row row) {:key (:key row)})))])])
