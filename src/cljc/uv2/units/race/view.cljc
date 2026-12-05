(ns uv2.units.race.view)

(defn- header [{:keys [name date flag place results-url]}]
  [:<> 
   [:h1 name]
   [:div {:style {:display "flex"
                  :flex-wrap "wrap"
                  :align-items "baseline"
                  :gap "0.75rem"
                  :color "#555"}}
    [:span date]
    [:span flag " " place]
    (when-let [url results-url]
      [:a {:href url
           :target "_blank"
           :rel "noopener noreferrer"
           :style {:color "#1a0dab" :text-decoration "underline"}}
       "Official results ↗"])]])

(defn race-view [home-href data loading?]
  [:<> 
   [:a {:href home-href
        :style {:color "#1a0dab" :text-decoration "none"}}
    "← All events"]
   (cond
     data (header data)
     loading? [:p "Loading event..."]
     :else [:h1 "Event not found"])])
