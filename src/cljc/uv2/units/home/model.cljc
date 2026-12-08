(ns uv2.units.home.model
  (:require [uv2.model.country :as country]
            [uv2.model.format :as fmt]))

(def ^:private format-labels
  {:timed "Timed"
   :byu "Backyard"
   :distance "Distance"})

(defn- race-format [race]
  (fmt/normalize (get-in race [:race/rules :rules/format])))

(defn- race-length [race]
  (let [hours (get-in race [:race/rules :rules/duration-h])]
    (when (pos-int? hours) hours)))

(defn page-data [races ->href ->date]
  {:rows (mapv (fn [race]
                 {:key (str (:race/id race))
                  :name (:race/name race)
                  :city (:race/city race)
                  :flag (country/flag-src (:race/country race))
                  :href (->href (:race/slug race))
                  :date (->date (:race/started-at race))
                  :format (race-format race)
                  :length (race-length race)})
               races)})

(defn format-options
  "Formats present in the rows, in a fixed display order."
  [rows]
  (let [present (set (keep :format rows))]
    (->> [:timed :byu :distance]
         (filter present)
         (mapv (fn [format] {:value format :label (format-labels format)})))))

(defn length-options
  "Distinct timed-race durations in hours, ascending; only when timed is
  selected. Returns nil otherwise so the length filter stays hidden."
  [rows format]
  (when (= :timed format)
    (->> rows
         (filter #(= :timed (:format %)))
         (keep :length)
         distinct
         sort
         (mapv (fn [hours] {:value hours :label (str hours "h")})))))

(defn filter-rows [rows {:keys [format length]}]
  (vec
   (cond->> rows
     format (filter #(= format (:format %)))
     (and (= :timed format) (some? length))
     (filter #(= length (:length %))))))
