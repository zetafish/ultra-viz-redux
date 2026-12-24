(ns uv2.units.home.model
  (:require [uv2.model.country :as country]
            [uv2.model.format :as fmt]))

(defn- race-format [race]
  (fmt/normalize (get-in race [:race/rules :rules/format])))

(defn- race-length [race]
  (let [hours (get-in race [:race/rules :rules/duration-h])]
    (when (pos-int? hours) hours)))

(defn- format-label [format length]
  (case format
    :timed (if (pos-int? length) (str length "h") "Timed")
    :byu "byu"
    :distance "Distance"
    ""))

(defn page-data [races ->href ->date]
  {:rows (mapv (fn [race]
                 (let [format (race-format race)
                       length (race-length race)]
                   {:key (str (:race/id race))
                    :name (:race/name race)
                    :city (:race/city race)
                    :country-name (country/country-name (:race/country race))
                    :flag (country/flag-src (:race/country race))
                    :href (->href (:race/slug race))
                    :date (->date (:race/started-at race))
                    :format format
                    :format-label (format-label format length)
                    :length length}))
               races)})

(defn type-options
  "Distinct race types present in the rows as single filter buttons: byu,
  timed durations in hours ascending, then any untimed timed/distance races."
  [rows]
  (let [byu? (some #(= :byu (:format %)) rows)
        timed-rows (filter #(= :timed (:format %)) rows)
        hours (->> timed-rows (keep :length) distinct sort)
        untimed? (some #(nil? (:length %)) timed-rows)
        distance? (some #(= :distance (:format %)) rows)
        option (fn [format length]
                 {:value {:format format :length length}
                  :label (format-label format length)})]
    (vec (concat
          (when byu? [(option :byu nil)])
          (map #(option :timed %) hours)
          (when untimed? [(option :timed nil)])
          (when distance? [(option :distance nil)])))))

(defn filter-rows [rows {:keys [format length]}]
  (vec
   (cond->> rows
     format (filter #(= format (:format %)))
     (and (= :timed format) (some? length))
     (filter #(= length (:length %))))))
