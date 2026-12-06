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

(defn- pad2 [n]
  (if (< n 10) (str "0" n) (str n)))

(defn- hms [s]
  (str (quot s 3600) ":"
       (pad2 (mod (quot s 60) 60)) ":"
       (pad2 (mod s 60))))

(defn- minutes-seconds [s]
  (str (quot s 60) ":" (pad2 (mod s 60))))

(defn- pace [s]
  (str (if (>= s 3600) (hms s) (minutes-seconds s)) "/km"))

(defn table-rows [standings]
  (mapv (fn [r]
          {:position (:standing/position r)
           :name (:runner/name r)
           :laps (:standing/laps r)
           :km (:standing/km r)
           :time (hms (:standing/time-seconds r))
           :avg-pace (pace (:standing/avg-pace-s-per-km r))
           :last-lap (minutes-seconds (:standing/last-lap-seconds r))})
        standings))
