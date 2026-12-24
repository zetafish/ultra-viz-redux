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

(defn- country-filter [{:keys [countries selected open? on-toggle-open
                               on-close on-toggle on-clear]}]
  (when (seq countries)
    (let [active? (seq selected)]
      [:div {:style {:position "relative"}}
       (when open?
         [:div {:aria-hidden "true"
                :on-click (when on-close #(on-close))
                :style {:position "fixed"
                        :inset 0
                        :z-index 9}}])
       [:button {:type "button"
                 :aria-haspopup "true"
                 :aria-expanded (str (boolean open?))
                 :on-click (when on-toggle-open #(on-toggle-open))
                 :style {:padding "0.3rem 0.7rem"
                         :font-size "0.85rem"
                         :cursor "pointer"
                         :border "1px solid var(--link)"
                         :border-radius "4px"
                         :background (if active? "var(--primary)" "var(--surface)")
                         :color (if active? "var(--on-primary)" "var(--link)")}}
        (if active?
          (str "Countries (" (count selected) ")")
          "Countries")]
       (when open?
         (into [:div {:role "group"
                      :aria-label "Country filter"
                      :style {:position "absolute"
                              :top "100%"
                              :left 0
                              :z-index 10
                              :min-width "12rem"
                              :max-height "18rem"
                              :overflow-y "auto"
                              :margin-top "0.25rem"
                              :padding "0.35rem"
                              :border "1px solid var(--border-strong)"
                              :border-radius "4px"
                              :background "var(--surface)"
                              :box-shadow "0 8px 20px rgba(0, 0, 0, 0.2)"}}]
               (concat
                [[:button {:type "button"
                           :disabled (not active?)
                           :on-click (when on-clear #(on-clear))
                           :style {:display "block"
                                   :width "100%"
                                   :padding "0.25rem 0.35rem"
                                   :margin-bottom "0.25rem"
                                   :border "none"
                                   :border-bottom "1px solid var(--border)"
                                   :background "transparent"
                                   :color (if active? "var(--link)" "var(--faint)")
                                   :font "inherit"
                                   :font-size "0.85rem"
                                   :text-align "left"
                                   :cursor (if active? "pointer" "default")}}
                  "All countries"]]
                (for [{:keys [value label flag]} countries]
                  ^{:key value}
                  [:label {:style {:display "flex"
                                   :align-items "center"
                                   :gap "0.4rem"
                                   :padding "0.25rem 0.35rem"
                                   :cursor "pointer"
                                   :font-size "0.9rem"}}
                   [:input {:type "checkbox"
                            :checked (boolean (some #(= value %) selected))
                            :on-change (when on-toggle #(on-toggle value))}]
                   (flag/icon flag)
                   [:span label]]))))])))

(defn- filter-bar [{:keys [filter types countries on-type on-toggle-country
                           on-clear-countries country-open? on-toggle-countries
                           on-close-countries]}]
  (when (seq types)
    (let [current {:format (:format filter) :length (:length filter)}
          all? (and (nil? (:format filter)) (nil? (:length filter)))]
      (into [:div {:role "group"
                   :aria-label "Race filters"
                   :style {:display "flex"
                           :flex-wrap "wrap"
                           :align-items "flex-start"
                           :gap "0.35rem"
                           :margin "1rem 0"}}]
            (concat [(filter-button all? "All" #(on-type nil))]
                    (for [{:keys [value label]} types]
                      ^{:key label}
                      (filter-button (= value current) label
                                     #(on-type value)))
                    (when (seq countries)
                      [(country-filter {:countries countries
                                        :selected (:countries filter)
                                        :open? country-open?
                                        :on-toggle-open on-toggle-countries
                                        :on-close on-close-countries
                                        :on-toggle on-toggle-country
                                        :on-clear on-clear-countries})]))))))

(defn home-view [{:keys [rows loading? error filter types countries on-type
                         on-toggle-country on-clear-countries country-open?
                         on-toggle-countries on-close-countries]}]
  [:<>
   [:h1 "UV2"]
   (filter-bar {:filter filter :types types :countries countries
                :on-type on-type :on-toggle-country on-toggle-country
                :on-clear-countries on-clear-countries
                :country-open? country-open?
                :on-toggle-countries on-toggle-countries
                :on-close-countries on-close-countries})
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
