(ns uv2.app.races
  (:require [malli.core :as m]
            [uv2.app.race-store :as store]
            [uv2.schema :as schema])
  (:import (java.time Instant OffsetDateTime)
           (java.util Date)))

(defn- ->date [v]
  (cond
    (nil? v) nil
    (inst? v) v
    (string? v) (try
                  (Date/from (Instant/parse v))
                  (catch Exception e
                    (throw (ex-info "invalid date" {:type :invalid
                                                    :value v} e))))
    (instance? OffsetDateTime v) (Date/from (.toInstant ^OffsetDateTime v))
    (instance? Instant v) (Date/from ^Instant v)
    :else v))

(defn- ->keyword [v]
  (if (keyword? v) v (keyword (str v))))

(defn- coerce-rules [rules]
  (cond-> rules
    (string? (:rules/format rules)) (update :rules/format ->keyword)
    (string? (:rules/duration-h rules)) (update :rules/duration-h parse-long)))

(defn- without-nils [m]
  (into {} (remove (fn [[_ v]] (nil? v)) m)))

(defn- coerce [dto]
  (-> dto
      (update :race/started-at ->date)
      (update :race/finished-at ->date)
      (update :race/rules coerce-rules)
      (update-in [:race/source :source/type] ->keyword)
      without-nils))

(defn onboard! [race-store dto]
  (let [race (-> (coerce dto)
                 (assoc :race/activation-state :onboarded
                        :race/epoch 1))]
    (if-let [explain (m/explain schema/Onboarding race)]
      (throw (ex-info "invalid race" {:type :invalid :explain explain}))
      (store/create-race! race-store race))))

(defn list! [race-store]
  (store/list-races race-store))
