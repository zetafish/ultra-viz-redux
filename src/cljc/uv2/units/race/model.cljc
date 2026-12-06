(ns uv2.units.race.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]
            [uv2.model.time :as time]))

(defn find-race [races slug]
  (some (fn [race] (when (= slug (:race/slug race)) race)) races))

(def ^:private raceresult-types #{:event/raceresult "event/raceresult"})

(defn- race-header [race ->date]
  (let [code (:race/country race)
        source (:race/source race)]
    {:name (:race/name race)
     :date (->date (:race/started-at race))
     :flag (country/flag code)
     :place (str (:race/city race) ", " (country/country-name code))
     :results-url (when (and source
                             (contains? raceresult-types (:source/type source))
                             (:source/event-id source))
                    (str "https://my.raceresult.com/"
                         (:source/event-id source) "/results"))}))

(defn- event-header [e ->date]
  (let [code (:event/country e)]
    {:name (:event/name e)
     :date (->date (:event/start e))
     :flag (country/flag code)
     :place (str (:event/city e) ", " (country/country-name code))
     :results-url (event/results-url e)}))

(defn page-data [races events slug ->date]
  (if-let [race (find-race races slug)]
    (race-header race ->date)
    (when-let [e (event/find-event events slug)]
      (event-header e ->date))))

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
