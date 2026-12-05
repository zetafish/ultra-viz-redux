(ns uv2.units.home.view)

(defn- event-row [{:keys [name city flag href date]}]
  [:li {:style {:display "flex"
                :align-items "baseline"
                :gap "0.75rem"
                :padding "0.4rem 0"
                :border-bottom "1px solid #e5e5e5"}}
   [:a {:href href
        :style {:font-weight 600 :color "#1a0dab" :text-decoration "none"}}
    name]
   [:span {:style {:color "#555" :flex 1}} flag " " city]
   [:span {:style {:color "#777" :font-variant-numeric "tabular-nums"}} date]])

(defn home-view [{:keys [rows loading? error]}]
  [:<> 
   [:h1 "UV2"]
   (cond
     error [:p {:style {:color "crimson"}} (str "Failed to load events: " error)]
     loading? [:p "Loading events..."]
     (empty? rows) [:p "No events."]
     :else
     [:ul {:style {:list-style "none" :padding 0}}
      (for [row rows]
        (with-meta (event-row row) {:key (:key row)}))])])
