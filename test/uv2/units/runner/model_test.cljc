(ns uv2.units.runner.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.runner.model :as model]))

(def ^:private events
  [{:event/id "event/a"
    :event/name "Race A"
    :event/city "Sittard"
    :event/country "NED"
    :event/start "2024-03-23T16:00:00.000+01:00"}])

(def ^:private runner
  {:runner/id "anna-de-vries"
   :runner/name "Anna de Vries"
   :standing/position 1
   :standing/laps 24
   :standing/km 160.9
   :standing/time-seconds 86352
   :standing/avg-pace-s-per-km 269
   :standing/last-lap-seconds 758})

(deftest page-data-test
  (is (= {:name "Anna de Vries"
          :flag "🇳🇱"
          :race "Race A"
          :date "DATE"
          :stats [{:label "Position" :value "1"}
                  {:label "Laps" :value "24"}
                  {:label "Distance" :value "160.9 km"}
                  {:label "Time" :value "23:59:12"}
                  {:label "Avg pace" :value "4:29/km"}
                  {:label "Last lap" :value "12:38"}]}
         (model/page-data events "a" runner (constantly "DATE")))))

(deftest missing-test
  (is (nil? (model/page-data events "a" nil (constantly "DATE"))))
  (is (nil? (model/page-data events "z" runner (constantly "DATE")))))
