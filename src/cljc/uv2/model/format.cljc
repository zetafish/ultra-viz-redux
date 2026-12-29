(ns uv2.model.format
  "Per-format presentation: which views and buttons a page offers, and how the
  ranking and pace behave. Keep format-specific choices here so the race and
  runner units stay about rendering. Adding a format or a view is a data change
  plus one render branch for a new view id.")

(defn normalize [format]
  (some-> format name keyword))

(def ^:private default-config
  {:race/views [{:id :ranking :label "Ranking"}
                {:id :pace :label "Laps"}]
   :runner/views [{:id :splits :label "Splits"}
                  {:id :pace :label "Pace"}
                  {:id :projection :label "Projection"}
                  {:id :distance :label "Distance"}
                  {:id :gap :label "Gap"}]
   :race/ranking :default
   :race/pace :timeline
   :race/shared-positions? false})

(def ^:private configs
  {:timed {:runner/views [{:id :splits :label "Splits"}
                          {:id :laps :label "Laps"}
                          {:id :pace :label "Pace"}
                          {:id :projection :label "Projection"}
                          {:id :distance :label "Distance"}
                          {:id :gap :label "Gap"}]}
   :distance default-config
   :byu {:race/views [{:id :ranking :label "Ranking"}
                      {:id :pace :label "Laps"}]
         :runner/views [{:id :pace :label "Pace"}
                        {:id :time :label "Time"}]
         :race/ranking :byu
         :race/pace :hourly
         :race/shared-positions? true}})

(defn config [format]
  (merge default-config (get configs (normalize format))))

(defn race-views [format]
  (:race/views (config format)))

(defn runner-views [format]
  (:runner/views (config format)))

(defn race-ranking [format]
  (:race/ranking (config format)))

(defn race-pace [format]
  (:race/pace (config format)))

(defn shared-positions? [format]
  (boolean (:race/shared-positions? (config format))))

(defn resolve-view
  "Returns view when the views include it, otherwise the first view id."
  [views view]
  (if (some #(= view (:id %)) views)
    view
    (:id (first views))))

(defn first-view [views]
  (resolve-view views nil))
