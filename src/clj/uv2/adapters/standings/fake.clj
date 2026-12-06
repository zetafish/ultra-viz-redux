(ns uv2.adapters.standings.fake
  (:require [clojure.java.io :as io]
            [jsonista.core :as json]
            [uv2.app.standings :as standings]))

(def ^:private fixture-slugs
  ["sittard-2022" "sittard-2023" "sittard-2024" "sittard-2025" "sittard-2026"])

(def ^:private mapper json/keyword-keys-object-mapper)

(defn- read-fixture [slug]
  (json/read-value (slurp (io/resource (str "fixtures/" slug ".json"))) mapper))

(def ^:private derived
  (into {}
        (map (fn [slug]
               [slug (delay (standings/derive-standings (read-fixture slug)))]))
        fixture-slugs))

(defn fake-standings [slug]
  (or (some-> (get derived slug) deref) []))

(defn fake-runner [slug runner-id]
  (standings/find-standing (fake-standings slug) runner-id))
