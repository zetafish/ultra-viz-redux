(ns uv2.app.onboarding
  (:require [clojure.string :as str]
            [uv2.units.admin.model :as admin]))

(defn- raceresult-host? [host]
  (let [host (str/lower-case (str host))]
    (or (= host "raceresult.com")
        (str/ends-with? host ".raceresult.com"))))

(defn prefill
  "Derives the onboarding form from a published raceresult URL.
  fetch-metadata is a function taking the parsed URL and returning
  {:config <string-keyed config map> :ld <JSON-LD map>}."
  [fetch-metadata url]
  (let [parsed (admin/parse-publish-url url)]
    (if (and parsed (raceresult-host? (:host parsed)))
      (let [{:keys [config ld]} (fetch-metadata parsed)]
        (admin/derive-form parsed config ld))
      (throw (ex-info "invalid raceresult URL"
                      {:type :invalid-url :url url})))))
