(ns uv2.units.race.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]
            [uv2.model.time :as time]))

(defn page-data [events slug ->date]
  (when-let [e (event/find-event events slug)]
    (let [code (:event/country e)]
      {:name (:event/name e)
       :date (->date (:event/start e))
       :flag (country/flag code)
       :place (str (:event/city e) ", " (country/country-name code))
       :results-url (event/results-url e)})))

(defn table-rows [standings]
  (mapv (fn [r]
          {:id (:runner/id r)
           :position (:standing/position r)
           :name (:runner/name r)
           :laps (:standing/laps r)
           :km (:standing/km r)
           :time (time/hms (:standing/time-seconds r))
           :avg-pace (time/pace (:standing/avg-pace-s-per-km r))
           :last-lap (time/minutes-seconds (:standing/last-lap-seconds r))})
        standings))
