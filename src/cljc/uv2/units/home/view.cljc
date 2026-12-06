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

(defn home-view [{:keys [rows loading? error]}]
  [:<>
   [:h1 "UV2"]
   (cond
     error [:p {:style {:color "var(--danger)"}} (str "Failed to load races: " error)]
     loading? [:p "Loading races..."]
     (empty? rows) [:p "No races."]
     :else
     [:ul {:style {:list-style "none" :padding 0}}
      (for [row rows]
        (with-meta (race-row row) {:key (:key row)}))])])
