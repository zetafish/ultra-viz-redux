(ns uv2.units.race.view
  (:require [uv2.model.time :as time]
            [uv2.view.flag :as flag]))

(defn- header [{:keys [name date place results-url] flag-src :flag}]
  [:<>
   [:h1 name]
   [:div {:style {:display "flex"
                  :flex-wrap "wrap"
                  :align-items "baseline"
                  :gap "0.75rem"
                  :color "var(--muted)"}}
    [:span date]
    [:span (flag/icon flag-src) " " place]
    (when-let [url results-url]
      [:a {:href url
           :target "_blank"
           :rel "noopener noreferrer"
           :style {:color "var(--link)" :text-decoration "underline"}}
       "Official results ↗"])]])

(def ^:private cell
  {:padding "0.1rem 0.6rem"
   :border-bottom "0px solid var(--border)"
   :text-align "left"})

(def ^:private num-cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid var(--border)"
   :text-align "right"
   :font-variant-numeric "tabular-nums"})

(def ^:private ranking-columns
  [{:label "Pos" :num? true}
   {:label "Name" :num? false}
   {:label "Laps" :num? true}
   {:label "Distance (km)" :num? true}
   {:label "Rest (m)" :num? true}
   {:label "Time" :num? true}
   {:label "Avg pace" :num? true}
   {:label "Last lap" :num? true}])

(defn- name-cell
  ([href name] (name-cell href name nil))
  ([href name {:keys [truncate?]}]
   [:td {:style (cond-> (assoc cell :title name)
                  truncate? (assoc :overflow "hidden"
                                   :text-overflow "ellipsis"
                                   :white-space "nowrap"))
         :aria-label name}
    (if href
      [:a {:href href
           :style {:color "var(--link)" :text-decoration "none"}}
       name]
      name)]))

(defn- lap-color [pace-s-per-km]
  (cond
    (< pace-s-per-km 330) "var(--lap-pace-1)"
    (< pace-s-per-km 360) "var(--lap-pace-2)"
    (< pace-s-per-km 420) "var(--lap-pace-3)"
    (< pace-s-per-km 540) "var(--lap-pace-4)"
    (< pace-s-per-km 690) "var(--lap-pace-5)"
    :else "var(--lap-pace-6)"))

(defn- axis-max-seconds [rows]
  (let [max-s (apply max 0 (map :time-seconds rows))
        steps (max 1 #?(:clj (long (Math/ceil (/ (double max-s) 7200.0)))
                        :cljs (js/Math.ceil (/ max-s 7200))))]
    (* steps 7200)))

(defn- timeline-head [axis]
  [:thead
   [:tr
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "2.5rem")} ""]
    [:th {:style (assoc cell :border-bottom "2px solid var(--border-strong)"
                        :width "10rem")} ""]
    [:th {:aria-label "Lap timeline"
          :style {:padding 0
                  :border-bottom "2px solid var(--border-strong)"
                  :font-weight "normal"}}
     [:div {:style {:position "relative"
                    :height "1.5rem"
                    :margin "0 0.6rem"}}
      (for [t (range 0 axis 7200)]
        ^{:key t}
        [:span {:style {:position "absolute"
                        :left (str (* 100.0 (/ t axis)) "%")
                        :transform (when (pos? t) "translateX(-50%)")
                        :font-size "0.8rem"
                        :color "var(--muted)"
                        :font-variant-numeric "tabular-nums"}}
         (str (quot t 3600) "h")])]]]])

(defn- lap-bars [name lap-seconds lap-paces axis]
  (if (seq lap-seconds)
    (let [total (reduce + 0 lap-seconds)]
      [:div {:style {:height "1.35rem" :width "100%" :position "relative"}}
       (into [:div {:style {:display "flex"
                            :gap "1px"
                            :height "100%"
                            :width (str (* 100.0 (/ total axis)) "%")}}]
             (map-indexed
              (fn [i seconds]
                ^{:key i}
                (let [pace (nth lap-paces i seconds)]
                  [:div {:class "lap-bar"
                         :data-tip (str name " · Lap " (inc i) " · "
                                        (time/pace seconds) " · "
                                        (time/pace pace) "/km")
                         :style {:flex (str seconds " 1 0")
                                 :min-width "1px"
                                 :background (lap-color pace)}}]))
              lap-seconds))])
    [:span {:style {:color "var(--faint)"}} "—"]))

(defn- table-head [columns]
  [:thead
   [:tr
    (for [{:keys [label num?]} columns]
      ^{:key label}
      [:th {:style (assoc (if num? num-cell cell) :border-bottom "2px solid var(--border-strong)")} label])]])

(defn- ranking-table [rows]
  [:table {:style {:width "100%"
                   :border-collapse "collapse"
                   :margin-top "1.5rem"
                   :font-size "0.95rem"}}
   (table-head ranking-columns)
   [:tbody
    (for [{:keys [position name href laps km rest-m time avg-pace last-lap]} rows]
      ^{:key position}
      [:tr
       [:td {:style num-cell} position]
       (name-cell href name)
       [:td {:style num-cell} laps]
       [:td {:style num-cell} km]
       [:td {:style num-cell} rest-m]
       [:td {:style num-cell} time]
       [:td {:style num-cell} avg-pace]
       [:td {:style num-cell} last-lap]])]])

(defn- pace-table [rows]
  (let [axis (axis-max-seconds rows)]
    [:table {:style {:width "100%"
                     :border-collapse "collapse"
                     :table-layout "fixed"
                     :margin-top "1.5rem"
                     :font-size "0.95rem"}}
     (timeline-head axis)
     [:tbody
      (for [{:keys [position name href lap-seconds lap-paces]} rows]
        ^{:key position}
        [:tr
         [:td {:style num-cell} position]
         (name-cell href name {:truncate? true})
         [:td {:style cell} (lap-bars name lap-seconds lap-paces axis)]])]]))

(defn- standings-table [{:keys [loading? error rows]} mode]
  (cond
    error
    [:p {:style {:color "var(--danger)"}} (str "Failed to load standings: " error)]

    loading?
    [:p "Loading standings..."]

    (empty? rows)
    [:p "No standings."]

    (= :pace mode)
    (pace-table rows)

    :else
    (ranking-table rows)))

(def ^:private modes
  [[:ranking "Ranking"]
   [:pace "Pace"]])

(defn- mode-button [value label mode on-mode]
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

(defn- mode-switch [mode on-mode]
  (into [:div {:role "group"
               :aria-label "Table view"
               :style {:display "inline-flex"
                       :gap "0.35rem"
                       :margin-top "1.5rem"}}]
        (for [[value label] modes]
          ^{:key value}
          (mode-button value label mode on-mode))))

(defn race-view [{:keys [home-href event loading? standings mode on-mode]}]
  [:<>
   [:a {:href home-href
        :style {:color "var(--link)" :text-decoration "none"}}
    "← All events"]
   (cond
     event (header event)
     loading? [:p "Loading event..."]
     :else [:h1 "Event not found"])
   (when event
     (mode-switch (or mode :ranking) on-mode))
   (when event
     (standings-table standings (or mode :ranking)))])
