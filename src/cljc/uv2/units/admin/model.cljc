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
                   {:key (str (:race/id race))
                    :id (:race/id race)
                    :slug (:race/slug race)
                    :name (:race/name race)
                    :date (->date (:race/started-at race))
                    :flag (country/flag code)
                    :city (:race/city race)
                    :source (source-label (:race/source race))
                    :state (label (:race/activation-state race))}))
               races)})

(defn initial-form []
  {:race/slug ""
   :race/name ""
   :race/started-at ""
   :race/finished-at ""
   :race/tz "Europe/Amsterdam"
   :race/country ""
   :race/city ""
   :rules/format "timed"
   :rules/duration-h "24"
   :source/type "event/raceresult"
   :source/event-id ""
   :source/page "results"})

(defn- text [v]
  (let [s (some-> v str str/trim)]
    (when-not (str/blank? s) s)))

(defn- ->instant [v]
  (when-let [s (text v)]
    (cond
      (re-matches #"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}" s) (str s ":00Z")
      (re-matches #"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}" s) (str s "Z")
      :else s)))

(defn- ->long [v]
  (when-let [s (text v)]
    (parse-long s)))

(defn form->dto
  "Turns the onboarding form into the request body. Values are strings or nil,
  matching what the backend coerces."
  [form]
  (cond-> {:race/slug (text (:race/slug form))
           :race/name (text (:race/name form))
           :race/started-at (->instant (:race/started-at form))
           :race/tz (text (:race/tz form))
           :race/rules {:rules/format (keyword (or (text (:rules/format form)) "timed"))
                        :rules/duration-h (->long (:rules/duration-h form))}
           :race/source {:source/type (keyword (or (text (:source/type form)) "event/raceresult"))
                         :source/event-id (->long (:source/event-id form))
                         :source/page (text (:source/page form))}}
    (text (:race/finished-at form)) (assoc :race/finished-at (->instant (:race/finished-at form)))
    (text (:race/country form)) (assoc :race/country (text (:race/country form)))
    (text (:race/city form)) (assoc :race/city (text (:race/city form)))))

(defn- json-key [k]
  (if (keyword? k) (subs (str k) 1) (str k)))

(defn json-ready
  "Recursively converts namespaced keyword keys to strings, because
  `clj->js` drops a keyword's namespace when it makes JS object keys."
  [x]
  (cond
    (map? x) (into {} (map (fn [[k v]] [(json-key k) (json-ready v)]) x))
    (vector? x) (mapv json-ready x)
    (keyword? x) (subs (str x) 1)
    :else x))

(defn form-errors
  "Client-side checks so a bad form is not sent. Returns a map of field to
  message; empty means the form can be submitted."
  [form]
  (let [required [[:race/slug "Slug is required"]
                  [:race/name "Name is required"]
                  [:race/started-at "Start is required"]
                  [:race/tz "Timezone is required"]
                  [:rules/duration-h "Duration is required"]
                  [:source/event-id "Source event id is required"]
                  [:source/page "Source page is required"]]
        missing (for [[field message] required
                      :when (str/blank? (str (get form field)))]
                  [field message])]
    (cond-> (into {} missing)
      (and (not (str/blank? (str (:rules/duration-h form))))
           (nil? (->long (:rules/duration-h form))))
      (assoc :rules/duration-h "Duration must be a whole number")

      (and (not (str/blank? (str (:source/event-id form))))
           (nil? (->long (:source/event-id form))))
      (assoc :source/event-id "Source event id must be a number"))))

(defn valid? [form]
  (empty? (form-errors form)))
