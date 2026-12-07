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

(def ^:private races
  [{:race/slug "test-2027"
    :race/name "Test 24h"
    :race/country "NED"
    :race/started-at "2027-05-08T10:00:00Z"}])

(deftest page-data-test
  (is (= {:name "Anna de Vries"
          :flag "/flags/nl.svg"
          :race "Race A"
          :date "DATE"
          :stats [{:label "Position" :value "1"}
                  {:label "Laps" :value "24"}
                  {:label "Distance" :value "160.9 km"}
                  {:label "Time" :value "23:59:12"}
                  {:label "Avg pace" :value "4:29"}
                  {:label "Last lap" :value "12:38"}]}
         (model/page-data [] events "a" runner (constantly "DATE")))))

(deftest race-context-test
  (is (= {:name "Anna de Vries"
          :flag "/flags/nl.svg"
          :race "Test 24h"
          :date "DATE"
          :stats [{:label "Position" :value "1"}
                  {:label "Laps" :value "24"}
                  {:label "Distance" :value "160.9 km"}
                  {:label "Time" :value "23:59:12"}
                  {:label "Avg pace" :value "4:29"}
                  {:label "Last lap" :value "12:38"}]}
         (model/page-data races [] "test-2027" runner (constantly "DATE")))))

(deftest pace-chart-test
  (let [runner (assoc runner
                      :standing/lap-seconds [300 320 280]
                      :standing/lap-paces [300 320 280])
        page (model/page-data [] events "a" runner (constantly "DATE"))]
    (is (= {:points [[300 300] [620 320] [900 280]]
            :cum-points [[300 300] [620 310] [900 300]]
            :cum-runs [{:slow? false
                        :points [[300 300] [620 310] [900 300]]}]
            :pauses []
            :x-max 900
            :x-axis-max 1440
            :x-interval 120
            :pace-min 280
            :pace-max 320
            :pace-over []
            :cum-pace-min 300
            :cum-pace-max 310
            :fastest [900 280]}
           (:chart page))))
  (is (nil? (:chart (model/page-data [] events "a" runner (constantly "DATE"))))))

(deftest pace-chart-clamps-rest-laps-test
  (let [runner (assoc runner
                      :standing/lap-seconds [300 320 280 7000]
                      :standing/lap-paces [300 320 280 3500])
        chart (:chart (model/page-data [] events "a" runner (constantly "DATE")))]
    (is (= 320 (:pace-max chart)))
    (is (= [[7900 3500]] (:pace-over chart)))
    (is (= [280 3500] [(:pace-min chart) (last (last (:points chart)))]))
    (is (= [{:slow? false :points [[300 300] [620 310] [900 300]]}
            {:slow? true :points [[900 300] [7900 1580]]}]
           (:cum-runs chart)))
    (is (= [[900 7900]] (:pauses chart)))))

(deftest pace-chart-compare-test
  (let [primary (assoc runner
                       :standing/lap-seconds [300 320 280]
                       :standing/lap-paces [300 320 280])
        other {:runner/id "bert"
               :runner/name "Bert"
               :standing/lap-seconds [400 400]
               :standing/lap-paces [360 340]}
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") [other]))]
    (is (= [{:name "Bert"
             :points [[400 360] [800 340]]
             :cum-points [[400 360] [800 350]]
             :cum-runs [{:slow? false :points [[400 360] [800 350]]}]}]
           (:compares chart)))
    (is (= {:x-interval 120
            :x-axis-max 1440
            :pace-min 280
            :pace-max 360
            :cum-pace-min 300
            :cum-pace-max 360}
           (select-keys chart [:x-interval :x-axis-max :pace-min :pace-max
                               :cum-pace-min :cum-pace-max])))))

(deftest pace-chart-compare-without-laps-test
  (let [primary (assoc runner
                       :standing/lap-seconds [300 320 280]
                       :standing/lap-paces [300 320 280])
        other {:runner/id "bert" :runner/name "Bert"}
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") [other]))]
    (is (nil? (:compares chart)))
    (is (= 1440 (:x-axis-max chart)))))

(deftest pace-chart-multiple-compares-test
  (let [primary (assoc runner
                       :standing/lap-seconds [300 320 280]
                       :standing/lap-paces [300 320 280])
        bert {:runner/id "bert"
              :runner/name "Bert"
              :standing/lap-seconds [400 400]
              :standing/lap-paces [360 340]}
        cora {:runner/id "cora"
              :runner/name "Cora"
              :standing/lap-seconds [250 250 250]
              :standing/lap-paces [240 240 240]}
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") [bert cora]))]
    (is (= ["Bert" "Cora"] (mapv :name (:compares chart))))
    (is (= {:x-interval 120
            :x-axis-max 1440
            :pace-min 240
            :pace-max 360
            :cum-pace-min 240
            :cum-pace-max 360}
           (select-keys chart [:x-interval :x-axis-max :pace-min :pace-max
                               :cum-pace-min :cum-pace-max])))))

(deftest runner-options-test
  (is (= [{:id "1" :name "Anna" :bib "10" :position 1}
          {:id "2" :name "Bert" :bib "20" :position 2}]
         (model/runner-options
          [{:runner/id "2" :runner/name "Bert" :runner/bib "20"
            :standing/position 2}
           {:runner/id "1" :runner/name "Anna" :runner/bib "10"
            :standing/position 1}]))))

(deftest pace-chart-24h-axis-test
  (let [runner (assoc runner
                      :standing/lap-seconds [43200 43126]
                      :standing/lap-paces [300 310])
        chart (:chart (model/page-data [] events "a" runner (constantly "DATE")))]
    (is (= 86400 (:x-axis-max chart)))
    (is (= 7200 (:x-interval chart)))))

(deftest missing-test
  (is (nil? (model/page-data [] events "a" nil (constantly "DATE"))))
  (is (nil? (model/page-data [] events "z" runner (constantly "DATE")))))
