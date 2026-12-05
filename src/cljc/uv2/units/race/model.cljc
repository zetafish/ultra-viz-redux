(ns uv2.units.race.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]))

(defn page-data [events slug ->date]
  (when-let [e (event/find-event events slug)]
    (let [code (:event/country e)]
      {:name (:event/name e)
       :date (->date (:event/start e))
       :flag (country/flag code)
       :place (str (:event/city e) ", " (country/country-name code))
       :results-url (event/results-url e)})))
