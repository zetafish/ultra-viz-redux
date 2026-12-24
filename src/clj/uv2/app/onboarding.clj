(ns uv2.app.onboarding
  (:require [clojure.string :as str]
            [uv2.units.admin.model :as admin]))

(defn- raceresult-host? [host]
  (let [host (str/lower-case (str host))]
    (or (= host "raceresult.com")
        (str/ends-with? host ".raceresult.com"))))

(defn prefill
  "Derives the onboarding form from a published results URL.
  fetch-metadata takes a parsed URL and returns the source metadata:
  raceresult {:config ... :ld ...}; corredors.cat {:compe-id ... :races ...
  :default-race ...}; korido.hu {:rc ... :event-name ... :date ... :city ...
  :country ... :duration-h ...}."
  [fetch-metadata url]
  (let [rr (admin/parse-publish-url url)
        cr (admin/parse-corredors-url url)
        kr (admin/parse-korido-url url)]
    (cond
      (and rr (raceresult-host? (:host rr)))
      (let [{:keys [config ld]} (fetch-metadata rr)]
        (admin/derive-form rr config ld))

      cr
      (admin/derive-corredors-form cr (fetch-metadata cr))

      kr
      (admin/derive-korido-form kr (fetch-metadata kr))

      :else
      (throw (ex-info "invalid source URL"
                      {:type :invalid-url :url url})))))
