(ns uv2.units.race.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.race.model :as model]))

(def ^:private events
  [{:event/id "event/a"
    :event/name "Race A"
    :event/city "Sittard"
    :event/country "NED"
    :event/start "2024-03-23T16:00:00.000+01:00"
    :event/source {:source/type "event/raceresult"
                   :source/event-id 272873}}
   {:event/id "event/b"
    :event/name "Race B"
    :event/city "Elsewhere"
    :event/country "BEL"
    :event/start "2025-05-03T12:00:00.000+01:00"
    :event/source {:source/type "other"}}])

(deftest page-data-test
  (is (= {:name "Race A"
          :date "DATE"
          :flag "🇳🇱"
          :place "Sittard, Netherlands"
          :results-url "https://my.raceresult.com/272873/results"}
         (model/page-data events "a" (constantly "DATE"))))
  (is (= {:name "Race B"
          :date "DATE"
          :flag "🇧🇪"
          :place "Elsewhere, Belgium"
          :results-url nil}
         (model/page-data events "b" (constantly "DATE")))))

(deftest not-found-test
  (is (nil? (model/page-data events "z" identity)))
  (is (nil? (model/page-data [] "a" identity))))
