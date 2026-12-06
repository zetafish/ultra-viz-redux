(ns uv2.units.home.model
  (:require [uv2.model.country :as country]))

(defn page-data [races ->href ->date]
  {:rows (mapv (fn [race]
                 {:key (str (:race/id race))
                  :name (:race/name race)
                  :city (:race/city race)
                  :flag (country/flag-src (:race/country race))
                  :href (->href (:race/slug race))
                  :date (->date (:race/started-at race))})
               races)})
