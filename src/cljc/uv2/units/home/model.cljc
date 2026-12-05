(ns uv2.units.home.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]))

(defn page-data [events ->href ->date]
  {:rows (mapv (fn [e]
                 (let [id (:event/id e)
                       code (:event/country e)]
                   {:key (str id)
                    :name (:event/name e)
                    :city (:event/city e)
                    :flag (country/flag code)
                    :href (->href (event/id-slug id))
                    :date (->date (:event/start e))}))
               events)})
