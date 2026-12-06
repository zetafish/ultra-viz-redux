(ns uv2.units.admin.view)

(def ^:private cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid #e5e5e5"
   :text-align "left"})

(def ^:private columns
  ["Name" "Date" "Location" "Source" "State"])

(defn- races-table [rows]
  [:table {:style {:width "100%"
                   :border-collapse "collapse"
                   :margin-top "1.5rem"
                   :font-size "0.95rem"}}
   [:thead
    [:tr
     (for [column columns]
       ^{:key column}
       [:th {:style (assoc cell :border-bottom "2px solid #ccc")} column])]]
   [:tbody
    (for [{:keys [id name date flag city source state]} rows]
      ^{:key id}
      [:tr
       [:td {:style cell} name]
       [:td {:style cell} date]
       [:td {:style cell} (str flag " " city)]
       [:td {:style cell} source]
       [:td {:style cell} state]])]])

(defn admin-view [{:keys [rows loading? error]}]
  [:<> 
   [:h1 "Admin · Races"]
   [:p {:style {:color "#555"}}
    "Races staged for the dashboard. Activation is not available yet."]
   (cond
     error
     [:p {:style {:color "crimson"}} (str "Failed to load races: " error)]

     loading?
     [:p "Loading races..."]

     (empty? rows)
     [:p "No races yet."]

     :else
     (races-table rows))])
