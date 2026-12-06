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

(def ^:private cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid #e5e5e5"
   :text-align "left"})

(def ^:private num-cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid #e5e5e5"
   :text-align "right"
   :font-variant-numeric "tabular-nums"})

(def ^:private columns
  [{:label "Pos" :num? true}
   {:label "Name" :num? false}
   {:label "Laps" :num? true}
   {:label "Distance (km)" :num? true}
   {:label "Rest (m)" :num? true}
   {:label "Time" :num? true}
   {:label "Avg pace" :num? true}
   {:label "Last lap" :num? true}])

(defn- standings-table [{:keys [loading? error rows]}]
  (cond
    error
    [:p {:style {:color "crimson"}} (str "Failed to load standings: " error)]

    loading?
    [:p "Loading standings..."]

    (empty? rows)
    [:p "No standings."]

    :else
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     [:thead
      [:tr
       (for [{:keys [label num?]} columns]
         ^{:key label}
         [:th {:style (assoc (if num? num-cell cell) :border-bottom "2px solid #ccc")} label])]]
     [:tbody
      (for [{:keys [position name href laps km rest-m time avg-pace last-lap]} rows]
        ^{:key position}
        [:tr
         [:td {:style num-cell} position]
         [:td {:style cell}
          (if href
            [:a {:href href
                 :style {:color "#1a0dab" :text-decoration "none"}}
             name]
            name)]
         [:td {:style num-cell} laps]
         [:td {:style num-cell} km]
         [:td {:style num-cell} rest-m]
         [:td {:style num-cell} time]
         [:td {:style num-cell} avg-pace]
         [:td {:style num-cell} last-lap]])]]))

(defn race-view [{:keys [home-href event loading? standings]}]
  [:<>
   [:a {:href home-href
        :style {:color "#1a0dab" :text-decoration "none"}}
    "← All events"]
   (cond
     event (header event)
     loading? [:p "Loading event..."]
     :else [:h1 "Event not found"])
   (when event
     (standings-table standings))])
