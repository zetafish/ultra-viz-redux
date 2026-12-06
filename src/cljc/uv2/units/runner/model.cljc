(ns uv2.units.runner.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]
            [uv2.model.time :as time]))

(defn- stats [runner]
  [{:label "Position" :value (str (:standing/position runner))}
   {:label "Laps" :value (str (:standing/laps runner))}
   {:label "Distance" :value (str (:standing/km runner) " km")}
   {:label "Time" :value (time/hms (:standing/time-seconds runner))}
   {:label "Avg pace" :value (time/pace (:standing/avg-pace-s-per-km runner))}
   {:label "Last lap" :value (time/minutes-seconds (:standing/last-lap-seconds runner))}])

(defn page-data [events slug runner ->date]
  (when-let [e (event/find-event events slug)]
    (when runner
      (let [code (:event/country e)]
        {:name (:runner/name runner)
         :flag (country/flag code)
         :race (:event/name e)
         :date (->date (:event/start e))
         :stats (stats runner)}))))
