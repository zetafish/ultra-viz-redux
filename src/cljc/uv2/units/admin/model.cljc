(ns uv2.units.admin.model
  (:require [clojure.string :as str]
            [uv2.model.country :as country]))

(defn- label [v]
  (when v (name v)))

(defn- source-label [{:source/keys [type event-id page]}]
  (when-let [parts (seq (remove nil? [(label type) event-id page]))]
    (str/join " · " (map str parts))))

(defn page-data [races ->date]
  {:rows (mapv (fn [race]
                 (let [code (:race/country race)]
                   {:key (:race/id race)
                    :id (:race/id race)
                    :name (:race/name race)
                    :date (->date (:race/started-at race))
                    :flag (country/flag code)
                    :city (:race/city race)
                    :source (source-label (:race/source race))
                    :state (label (:race/activation-state race))}))
               races)})
