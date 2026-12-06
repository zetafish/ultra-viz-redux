(ns uv2.app.races
  (:require [clojure.string :as str]
            [malli.core :as m]
            [uv2.app.race-store :as store]
            [uv2.schema :as schema])
  (:import (java.time Instant LocalDate LocalDateTime OffsetDateTime
                      ZoneId ZoneOffset)
           (java.util Date)))

(defn- zone-id [tz]
  (when tz
    (try
      (ZoneId/of (str tz))
      (catch Exception e
        (throw (ex-info "invalid timezone" {:type :invalid :value tz} e))))))

(defn- ->date
  "Parses an ISO instant, an offset date-time, or a local date/time in tz."
  [v tz]
  (cond
    (nil? v) nil
    (inst? v) v
    (string? v)
    (let [v (str/trim v)
          zone (or (zone-id tz) ZoneOffset/UTC)]
      (try
        (Date/from (Instant/parse v))
        (catch Exception _
          (try
            (Date/from (.toInstant (OffsetDateTime/parse v)))
            (catch Exception _
              (try
                (Date/from (.toInstant (.atZone (LocalDateTime/parse v) zone)))
                (catch Exception _
                  (try
                    (Date/from (.toInstant (.atStartOfDay (LocalDate/parse v) zone)))
                    (catch Exception e
                      (throw (ex-info "invalid date"
                                      {:type :invalid :value v} e)))))))))))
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
  (let [tz (:race/tz dto)]
    (zone-id tz)
    (-> dto
        (update :race/started-at ->date tz)
        (update :race/finished-at ->date tz)
        (update :race/rules coerce-rules)
        (update-in [:race/source :source/type] ->keyword)
        without-nils)))

(defn- timed-finished-at [race]
  (let [{:rules/keys [format duration-h]} (:race/rules race)
        start (:race/started-at race)]
    (when (and (= :timed format) (pos-int? duration-h) (inst? start))
      (Date. (+ (.getTime ^Date start) (* 3600000 (long duration-h)))))))

(defn- fill-finished-at [race]
  (if-let [finished-at (or (:race/finished-at race) (timed-finished-at race))]
    (assoc race :race/finished-at finished-at)
    race))

(defn onboard! [race-store dto]
  (let [race (-> (coerce dto)
                 fill-finished-at
                 (assoc :race/activation-state :onboarded
                        :race/epoch 1))]
    (if-let [explain (m/explain schema/Onboarding race)]
      (throw (ex-info "invalid race" {:type :invalid :explain explain}))
      (store/create-race! race-store race))))

(defn list! [race-store]
  (store/list-races race-store))
