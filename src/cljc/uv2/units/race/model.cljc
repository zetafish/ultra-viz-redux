(ns uv2.units.race.model
  (:require [uv2.model.country :as country]
            [uv2.model.event :as event]
            [uv2.model.time :as time]))

(defn find-race [races slug]
  (some (fn [race] (when (= slug (:race/slug race)) race)) races))

(def ^:private raceresult-types #{:event/raceresult "event/raceresult"})

(defn- race-format [race]
  (or (some-> (get-in race [:race/rules :rules/format]) name keyword)
      :timed))

(defn- race-header [race ->date]
  (let [code (:race/country race)
        source (:race/source race)
        duration-h (get-in race [:race/rules :rules/duration-h])]
    (cond-> {:name (:race/name race)
             :date (->date (:race/started-at race))
             :flag (country/flag-src code)
             :place (str (:race/city race) ", " (country/country-name code))
             :format (race-format race)
             :results-url (when (and source
                                     (contains? raceresult-types (:source/type source))
                                     (:source/event-id source))
                            (str "https://my.raceresult.com/"
                                 (:source/event-id source) "/results"))}
      duration-h (assoc :duration-h duration-h))))

(defn- event-header [e ->date]
  (let [code (:event/country e)]
    {:name (:event/name e)
     :date (->date (:event/start e))
     :flag (country/flag-src code)
     :place (str (:event/city e) ", " (country/country-name code))
     :format :timed
     :results-url (event/results-url e)}))

(defn page-data [races events slug ->date]
  (if-let [race (find-race races slug)]
    (race-header race ->date)
    (when-let [e (event/find-event events slug)]
      (event-header e ->date))))

(defn- round-int [x]
  #?(:clj (Math/round (double x))
     :cljs (js/Math.round (double x))))

(defn- pad3 [n]
  (let [s (str n)]
    (str (apply str (repeat (- 3 (count s)) "0")) s)))

(defn- km-thousandths [km]
  (round-int (* 1000 (double km))))

(defn- km-text [km]
  (let [t (km-thousandths km)]
    (str (quot t 1000) "." (pad3 (mod t 1000)))))

(def byu-hour-leagues
  "The hour leagues a backyard ultra timeline snaps up to: 24, 48, then 72 and
  every 24 after. Laps are hours."
  (vec (range 24 100000 24)))

(defn byu-league-hours
  "Smallest league hour at or above observed-hours, with a minimum of 24."
  [observed-hours]
  (or (first (drop-while #(< % observed-hours) byu-hour-leagues))
      observed-hours))

(defn race-max
  "Latest elapsed second the time cursor can reach. A timed race uses its
  declared duration. A backyard ultra starts every yard on the hour, so its
  elapsed time is its lap count in hours: the maximum snaps up to an hour league
  (12, 24, 48, then 72 and every 24) to simulate the whole window. Other formats
  use the latest lap or elapsed time seen."
  [header rows]
  (let [laps (keep #(peek (:standing/lap-elapsed-s %)) rows)
        times (keep :standing/time-seconds rows)
        observed (apply max 0 (concat laps times))
        byu-laps (apply max 0
                        (map #(max (count (:standing/lap-seconds %))
                                   (count (:standing/lap-elapsed-s %)))
                             rows))]
    (cond
      (:duration-h header) (max observed (* 3600 (:duration-h header)))
      (= :byu (:format header))
      (if (pos? byu-laps) (* 3600 (byu-league-hours byu-laps)) 0)
      :else observed)))

(defn table-rows [standings]
  (mapv (fn [r]
          (cond-> {:id (:runner/id r)
                   :position (:standing/position r)
                   :name (:runner/name r)
                   :laps (:standing/laps r)
                   :km (km-text (:standing/km r))
                   :rest-m (:standing/rest-m r)
                   :time-seconds (:standing/time-seconds r)
                   :time (time/hms (:standing/time-seconds r))
                   :avg-pace (time/pace (:standing/avg-pace-s-per-km r))
                   :last-lap (time/minutes-seconds (:standing/last-lap-seconds r))
                   :last-lap-seconds (:standing/last-lap-seconds r)}
            (seq (:standing/lap-seconds r))
            (assoc :lap-seconds (:standing/lap-seconds r))
            (seq (:standing/lap-paces r))
            (assoc :lap-paces (:standing/lap-paces r))))
        standings))
