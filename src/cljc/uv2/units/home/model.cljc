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
                       length (race-length race)
                       code (:race/country race)
                       country-name (or (not-empty (country/country-name code))
                                        (not-empty (str code))
                                        "")]
                   {:key (str (:race/id race))
                    :name (:race/name race)
                    :city (:race/city race)
                    :country (country/alpha3 code)
                    :country-name country-name
                    :flag (country/flag-src code)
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

(defn country-options
  "Distinct countries present in the rows, sorted by display name."
  [rows]
  (->> rows
       (keep (fn [{:keys [country country-name flag]}]
               (when (seq country)
                 {:value country
                  :label (if (seq country-name) country-name country)
                  :flag flag})))
       (reduce (fn [acc option]
                 (if (some #(= (:value %) (:value option)) acc)
                   acc
                   (conj acc option)))
               [])
       (sort-by :label)
       vec))

(defn filter-rows [rows {:keys [format length countries]}]
  (let [selected-countries (set (remove nil? countries))]
    (vec
     (cond->> rows
       format (filter #(= format (:format %)))
       (and (= :timed format) (some? length))
       (filter #(= length (:length %)))
       (seq selected-countries)
       (filter #(contains? selected-countries (:country %)))))))
