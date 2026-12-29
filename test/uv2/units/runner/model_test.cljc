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
          :format :timed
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
          :format :timed
          :stats [{:label "Position" :value "1"}
                  {:label "Laps" :value "24"}
                  {:label "Distance" :value "160.9 km"}
                  {:label "Time" :value "23:59:12"}
                  {:label "Avg pace" :value "4:29"}
                  {:label "Last lap" :value "12:38"}]}
         (model/page-data races [] "test-2027" runner (constantly "DATE")))))

(deftest byu-format-test
  (let [race (assoc (first races) :race/rules {:rules/format "byu"})]
    (is (= :byu (:format (model/page-data [race] [] "test-2027" runner
                                          (constantly "DATE")))))))

(deftest pace-chart-test
  (let [runner (assoc runner
                      :standing/lap-seconds [300 320 280]
                      :standing/lap-paces [300 320 280])
        page (model/page-data [] events "a" runner (constantly "DATE"))]
    (is (= {:points [[300 300] [620 320] [900 280]]
            :pace-window 1
            :time-points [[300 1200] [620 1200] [900 1200]]
            :time-min 1200
            :time-max 3600
            :time-interval 600
            :slow-indices []
            :pauses []
            :x-max 900
            :x-axis-max 1440
            :x-interval 120
            :pace-min 280
            :pace-max 320
            :pace-over []
            :fastest [900 280]
            :race-seconds 900
            :distance-points [[300 1.0] [620 2.0] [900 3.0]]
            :distance-runs [{:slow? false
                             :points [[300 1.0] [620 2.0] [900 3.0]]}]
            :distance-min 0.0
            :distance-max 3.0
            :distance-interval 1
            :gap-times [300 620 900]
            :gap-min 0.0
            :gap-max 1.0
            :gap-interval 1
            :projected-points [[300 3.0] [620 2.903] [900 3.0]]
            :projected-runs [{:slow? false
                              :points [[300 3.0] [620 2.903] [900 3.0]]}]
            :projected-min 2.0
            :projected-max 3.0
            :projected-interval 1}
           (:chart page))))
  (is (nil? (:chart (model/page-data [] events "a" runner (constantly "DATE"))))))

(deftest distance-chart-uses-recorded-laps-test
  (let [runner (assoc runner
                      :standing/lap-seconds [98 101]
                      :standing/lap-paces [245 253]
                      :standing/lap-elapsed-s [98 205]
                      :standing/lap-km [0.4 0.81])
        chart (:chart (model/page-data [] events "a" runner
                                       (constantly "DATE")))]
    (is (= [[98 0.4] [205 0.81]] (:distance-points chart)))
    (is (= [{:slow? false :points [[98 0.4] [205 0.81]]}]
           (:distance-runs chart)))
    (is (= [0.0 1.0 1] ((juxt :distance-min :distance-max
                             :distance-interval) chart)))))

(deftest pace-chart-clamps-rest-laps-test
  (let [runner (assoc runner
                      :standing/lap-seconds [300 320 280 7000]
                      :standing/lap-paces [300 320 280 3500])
        chart (:chart (model/page-data [] events "a" runner (constantly "DATE")))]
    (is (= 320 (:pace-max chart)))
    (is (= [[7900 3500]] (:pace-over chart)))
    (is (= [280 3500] [(:pace-min chart) (last (last (:points chart)))]))
    (is (= [[300 26.333] [620 25.484] [900 26.333] [7900 5.0]]
           (:projected-points chart)))
    (is (= [7900 5.0 30.0 5] ((juxt :race-seconds :projected-min
                                    :projected-max :projected-interval)
                              chart)))
    (is (= [{:slow? false
             :points [[300 26.333] [620 25.484] [900 26.333]]}
            {:slow? true :points [[900 26.333] [7900 5.0]]}]
           (:projected-runs chart)))
    (is (= [[900 7900]] (:pauses chart)))))

(deftest pace-chart-rolling-window-test
  (let [primary (assoc runner
                       :standing/lap-seconds [120 140 100 160 130]
                       :standing/lap-paces [300 350 250 400 325])
        other {:runner/id "bert"
               :runner/name "Bert"
               :standing/lap-seconds [120 120 120]
               :standing/lap-paces [300 300 300]}
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") [other] 2))]
    (is (= 2 (:pace-window chart)))
    (is (= [[120 300.0] [260 325.0] [360 300.0] [520 325.0] [650 362.5]]
           (:points chart)))
    (is (= [300.0 362.5 120] ((juxt :pace-min :pace-max (comp first :fastest))
                              chart)))
    (is (= [[120 300.0] [240 300.0] [360 300.0]]
           (:points (first (:compares chart)))))
    (is (= [[120 0.4] [260 0.8] [360 1.2] [520 1.6] [650 2.0]]
           (:distance-points chart)))
    (is (= 1 (:pace-window (:chart
                             (model/page-data [] events "a" primary
                                              (constantly "DATE") nil 0)))))))

(deftest byu-ignores-pace-window-test
  (let [race (assoc (first races) :race/rules {:rules/format "byu"})
        primary (assoc runner
                        :standing/lap-seconds [120 140 100]
                        :standing/lap-paces [300 350 250])
        other {:runner/id "bert"
               :runner/name "Bert"
               :standing/lap-seconds [120 120 120]
               :standing/lap-paces [300 300 300]}
        chart (:chart (model/page-data [race] [] "test-2027" primary
                                       (constantly "DATE") [other] 2))]
    (is (= 1 (:pace-window chart)))
    (is (= [[120 300] [260 350] [360 250]] (:points chart)))
    (is (= [[120 300] [240 300] [360 300]]
           (:points (first (:compares chart)))))))

(deftest byu-time-points-test
  (let [race (assoc (first races) :race/rules {:rules/format "byu"})
        primary (assoc runner
                        :standing/lap-seconds [1199 1200 3600 3601 3000]
                        :standing/lap-paces [300 320 280 350 300]
                        :standing/lap-elapsed-s [1199 2399 5999 9600 12600])
        chart (:chart (model/page-data [race] [] "test-2027" primary
                                       (constantly "DATE")))]
    (is (= [[1199 1200] [2399 1200] [5999 3600]
            [9600 3600] [12600 3000]]
           (:time-points chart)))
    (is (= [1200 3600 600]
           ((juxt :time-min :time-max :time-interval) chart)))))

(deftest byu-time-points-missing-test
  (let [race (assoc (first races) :race/rules {:rules/format "byu"})
        page (fn [row]
               (model/page-data [race] [] "test-2027" row
                                (constantly "DATE")))
        chart (fn [row] (:chart (page row)))]
    (is (= [[1500 1500] [4000 2500] [4900 1200]]
           (:time-points
            (chart (assoc runner
                          :standing/lap-seconds [1500 2500 900]
                          :standing/lap-paces [300 320 280])))))
    (is (= [[3000 1500] [6601 3600]]
           (:time-points
            (chart (assoc runner
                          :standing/lap-seconds [nil 1500 3601 nil]
                          :standing/lap-paces [300 320 280 300]
                          :standing/lap-elapsed-s [nil 3000 6601 nil])))))
    (is (= [[4000 2500]]
           (:time-points
            (chart (assoc runner
                          :standing/lap-seconds [1500 2500]
                          :standing/lap-paces [300 320]
                          :standing/lap-elapsed-s [nil 4000])))))
    (is (nil? (chart (assoc runner
                            :standing/lap-seconds [nil nil]
                            :standing/lap-paces [nil nil]))))
    (is (nil? (chart (dissoc runner :standing/lap-seconds))))))

(deftest byu-time-points-compare-test
  (let [race (assoc (first races) :race/rules {:rules/format "byu"})
        primary (assoc runner
                       :standing/lap-seconds [1500 3700]
                       :standing/lap-paces [300 320]
                       :standing/lap-elapsed-s [1500 5200])
        other {:runner/id "bert"
               :runner/name "Bert"
               :standing/lap-seconds [1199 3000]
               :standing/lap-paces [280 300]
               :standing/lap-elapsed-s [1199 4199]}
        chart (:chart (model/page-data [race] [] "test-2027" primary
                                       (constantly "DATE") [other]))]
    (is (= [[1500 1500] [5200 3600]] (:time-points chart)))
    (is (= [[1199 1200] [4199 3000]]
           (:time-points (first (:compares chart)))))))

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
             :time-points [[400 1200] [800 1200]]
             :distance-points [[400 1.111] [800 2.288]]
             :distance-runs [{:slow? false
                              :points [[400 1.111] [800 2.288]]}]
             :gap-points [[300 0.167] [400 0.202] [620 0.242] [800 0.355]
                          [900 0.712]]
             :projected-points [[400 2.5] [800 2.574]]
             :projected-runs [{:slow? false
                               :points [[400 2.5] [800 2.574]]}]}]
           (:compares chart)))
    (is (= {:x-interval 120
            :x-axis-max 1440
            :pace-min 280
            :pace-max 360
            :race-seconds 900
            :projected-min 2.0
            :projected-max 3.0
            :projected-interval 1}
           (select-keys chart [:x-interval :x-axis-max :pace-min :pace-max
                               :race-seconds :projected-min :projected-max
                               :projected-interval])))))

(deftest pace-chart-gap-test
  (let [primary (assoc runner
                       :standing/lap-seconds [300 320 280]
                       :standing/lap-paces [300 320 280])
        others [{:runner/id "bert"
                 :runner/name "Bert"
                 :standing/lap-seconds [400 400]
                 :standing/lap-paces [360 340]}
                {:runner/id "cora"
                 :runner/name "Cora"
                 :standing/lap-seconds [200 200]
                 :standing/lap-paces [200 200]}]
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") others))]
    (is (= [[200 -0.333] [300 -0.5] [400 -0.687] [620 0.0] [900 1.0]]
           (:gap-points (second (:compares chart)))))
    (is (= [200 300 400 620 800 900] (:gap-times chart)))
    (is (= [-1.0 1.0 1]
           ((juxt :gap-min :gap-max :gap-interval) chart)))))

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
            :race-seconds 900
            :projected-min 2.0
            :projected-max 4.0
            :projected-interval 1}
           (select-keys chart [:x-interval :x-axis-max :pace-min :pace-max
                               :race-seconds :projected-min :projected-max
                               :projected-interval])))))

(deftest projection-window-test
  (let [race (assoc (first races)
                    :race/rules {:rules/format :timed :rules/duration-h 48})
        runner (assoc runner
                      :standing/lap-seconds [40000 40000 40000]
                      :standing/lap-paces [300 400 300])
        chart (fn [projection-window]
                (:chart (model/page-data [race] events "test-2027" runner
                                         (constantly "DATE") nil 1
                                         projection-window)))]
    (is (= [[40000 575.999] [80000 503.999] [120000 528.0]]
           (:projected-points (chart 0))))
    (is (nil? (:projection-window (chart 0))))
    (is (= [[40000 576.0] [80000 465.333] [120000 542.667]]
           (:projected-points (chart 1))))
    (is (= [[40000 576.0] [80000 504.0] [120000 520.667]]
           (:projected-points (chart 2))))
    (is (= 2 (:projection-window (chart 2))))
    (is (= 1 (:pace-window (chart 2))))
    (is (= [300.0 342.857 342.857]
           (:projection-paces (chart 2))))
    (is (= [[40000 576.0] [80000 504.0] [120000 528.0]]
           (:projected-points (chart 3))))
    (is (= [[40000 576.0] [80000 504.0] [120000 528.0]]
           (:projected-points (chart 5))))))

(deftest projection-window-compare-test
  (let [primary (assoc runner
                       :standing/lap-seconds [300 320 280]
                       :standing/lap-paces [300 280 320])
        other {:runner/id "bert"
               :runner/name "Bert"
               :standing/lap-seconds [400 200 300]
               :standing/lap-paces [400 200 300]}
        chart (:chart (model/page-data [] events "a" primary
                                       (constantly "DATE") [other] 1 2))]
    (is (= [[300 3.0] [620 3.111] [900 3.018]]
           (:projected-points chart)))
    (is (= [[400 2.25] [600 3.0] [900 3.0]]
           (:projected-points (first (:compares chart)))))
    (is (= [300.0 289.333 297.345] (:projection-paces chart)))
    (is (= [400.0 300.0 250.0]
           (:projection-paces (first (:compares chart)))))))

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

(deftest pace-chart-projects-to-race-duration-test
  (let [race (assoc (first races)
                    :race/rules {:rules/format :timed :rules/duration-h 24})
        runner (assoc runner
                      :standing/lap-seconds [43200 86326]
                      :standing/lap-paces [300 310])
        chart (:chart (model/page-data [race] [] "test-2027" runner
                                       (constantly "DATE")))]
    (is (= 86400 (:race-seconds chart)))
    (is (= [43200 288.0] (first (:projected-points chart))))))

(deftest runner-splits-test
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/time-seconds 86400
                   :standing/lap-seconds (vec (repeat 8 10800))
                   :standing/lap-paces (vec (repeat 8 432))
                   :standing/lap-elapsed-s [10800 21600 32400 43200
                                            54000 64800 75600 86400]
                   :standing/lap-km [25 50 75 100 125 150 175 200])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= [{:label "6h" :kind :timed :time-seconds 21600
             :km 50.0 :section-km 50.0 :section-time-seconds 21600
             :section-pace-s-per-km 432 :position 1
             :behind-leader-km 0.0}
            {:label "12h" :kind :timed :time-seconds 43200
             :km 100.0 :section-km 50.0 :section-time-seconds 21600
             :section-pace-s-per-km 432 :position 1
             :behind-leader-km 0.0}
            {:label "18h" :kind :timed :time-seconds 64800
             :km 150.0 :section-km 50.0 :section-time-seconds 21600
             :section-pace-s-per-km 432 :position 1
             :behind-leader-km 0.0}
            {:label "24h" :kind :timed :time-seconds 86400
             :km 200.0 :section-km 50.0 :section-time-seconds 21600
             :section-pace-s-per-km 432 :position 1
             :behind-leader-km 0.0}]
           (:splits page))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 144h"
              :race/rules {:rules/format "timed" :rules/duration-h 144}}
        row (assoc runner
                   :standing/time-seconds (* 144 3600)
                   :standing/lap-seconds [(* 144 3600)]
                   :standing/lap-paces [720]
                   :standing/lap-elapsed-s [(* 144 3600)]
                   :standing/lap-km [720])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= ["6h" "12h" "18h" "24h" "2d" "3d" "4d" "5d" "6d"]
           (mapv :label (:splits page)))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/time-seconds 72000
                   :standing/km 120
                   :standing/lap-seconds [7200 7200 7200 7200 7200
                                          7200 7200 7200 7200 7200]
                   :standing/lap-paces [600 600 600 600 600
                                        600 600 600 600 600]
                   :standing/lap-elapsed-s [7200 14400 21600 28800 36000
                                            43200 50400 57600 64800 72000]
                   :standing/lap-km (mapv #(* 12 %) (range 1 11)))
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= ["6h" "12h" "18h" "24h"] (mapv :label (:splits page))))
    (is (= {:label "24h" :kind :timed :time-seconds 86400
            :km 120.0 :section-km 12.0 :section-time-seconds 21600
            :section-pace-s-per-km 1800 :position 1
            :behind-leader-km 0.0}
           (last (:splits page))))))

(deftest timed-splits-position-and-leader-test
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (fn [id time km]
              (let [n (count km)
                    lap (/ time n)]
                (assoc runner
                       :runner/id id
                       :runner/name id
                       :standing/time-seconds time
                       :standing/km (last km)
                       :standing/lap-seconds (vec (repeat n lap))
                       :standing/lap-paces (vec (repeat n 360))
                       :standing/lap-elapsed-s
                       (mapv #(* lap %) (range 1 (inc n)))
                       :standing/lap-km km)))
        primary (row "a" 43200 [60 120])
        stopped (row "b" 21600 [66])
        passing (row "c" 43200 [63 123])
        page (model/page-data [race] [] "test-2027" primary
                              (constantly "DATE") nil 1 0
                              [primary stopped passing])
        splits (:splits page)]
    (is (= [["6h" 60.0 60.0 360 3 6.0]
            ["12h" 120.0 60.0 360 2 3.0]
            ["18h" 120.0 0.0 nil 2 3.0]
            ["24h" 120.0 0.0 nil 2 3.0]]
           (mapv (juxt :label :km :section-km :section-pace-s-per-km
                       :position :behind-leader-km)
                 splits))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/time-seconds 21600
                   :standing/km 60
                   :standing/lap-seconds [21600]
                   :standing/lap-paces [360]
                   :standing/lap-elapsed-s [21600]
                   :standing/lap-km [60])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))
        splits (:splits page)]
    (is (= [["6h" 60.0 360]
            ["12h" 0.0 nil]
            ["18h" 0.0 nil]
            ["24h" 0.0 nil]]
           (mapv (juxt :label :section-km :section-pace-s-per-km) splits)))))

(deftest distance-splits-test
  (let [race {:race/slug "test-2027"
              :race/name "Test 200km"
              :race/rules {:rules/format "distance" :rules/limit 200}}
        row (assoc runner
                   :standing/time-seconds (* 20 3600)
                   :standing/lap-seconds (vec (repeat 20 3600))
                   :standing/lap-paces (vec (repeat 20 360))
                   :standing/lap-elapsed-s (mapv #(* 3600 %) (range 1 21))
                   :standing/lap-km (mapv #(* 10.0 %) (range 1 21)))
        leader (assoc row
                      :runner/id "leader"
                      :runner/name "Leader"
                      :standing/time-seconds 60000
                      :standing/lap-seconds (vec (repeat 20 3000))
                      :standing/lap-paces (vec (repeat 20 300))
                      :standing/lap-elapsed-s (mapv #(* 3000 %) (range 1 21)))
        page (model/page-data [race] [] "test-2027" row (constantly "DATE")
                              nil 1 0 [row leader])
        splits (:distance-splits page)
        by-label (into {} (map (juxt :label identity)) splits)]
    (is (= [] (:splits page)))
    (is (= ["Marathon" "50km" "50mi" "100km" "100mi" "200km"]
           (mapv :label splits)))
    (is (= {:label "Marathon" :kind :distance
            :km 42.195 :time-seconds 15190 :position 2
            :behind-leader-s 2531 :section-km 42.195
            :section-time-seconds 15190 :section-pace-s-per-km 360}
           (get by-label "Marathon")))
    (is (= {:label "50mi" :kind :distance
            :km 80.467 :time-seconds 28968 :position 2
            :behind-leader-s 4828 :section-km 30.467
            :section-time-seconds 10968 :section-pace-s-per-km 360}
           (get by-label "50mi")))
    (is (= {:label "100mi" :kind :distance
            :km 160.934 :time-seconds 57936 :position 2
            :behind-leader-s 9656 :section-km 60.934
            :section-time-seconds 21936 :section-pace-s-per-km 360}
           (get by-label "100mi")))
    (is (= "200km" (:label (last splits)))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 600km"
              :race/rules {:rules/format "distance" :rules/limit 600}}
        row (assoc runner
                   :standing/time-seconds (* 60 3600)
                   :standing/lap-seconds (vec (repeat 60 3600))
                   :standing/lap-paces (vec (repeat 60 360))
                   :standing/lap-elapsed-s (mapv #(* 3600 %) (range 1 61))
                   :standing/lap-km (mapv #(* 10.0 %) (range 1 61)))
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= ["Marathon" "50km" "50mi" "100km" "100mi" "200km" "250km"
            "300km" "400km" "500km" "600km"]
           (mapv :label (:distance-splits page))))))

(deftest timed-race-has-distance-splits-test
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/time-seconds (* 12 3600)
                   :standing/km 120
                   :standing/lap-seconds (vec (repeat 12 3600))
                   :standing/lap-paces (vec (repeat 12 360))
                   :standing/lap-elapsed-s (mapv #(* 3600 %) (range 1 13))
                   :standing/lap-km (mapv #(* 10.0 %) (range 1 13)))
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= ["6h" "12h" "18h" "24h"] (mapv :label (:splits page))))
    (is (= ["Marathon" "50km" "50mi" "100km"]
           (mapv :label (:distance-splits page))))))

(deftest laps-view-test
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/lap-seconds [300 360]
                   :standing/lap-elapsed-s [300 660]
                   :standing/lap-paces [300 360]
                   :standing/lap-km [1.0 2.0])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= [{:lap 1
             :distance-km 1.0
             :lap-seconds 300
             :total-time-seconds 300
             :pace-s-per-km 300
             :speed-km-h 12.0
             :cum-pace-s-per-km 300
             :cum-speed-km-h 12.0}
            {:lap 2
             :distance-km 2.0
             :lap-seconds 360
             :total-time-seconds 660
             :pace-s-per-km 360
             :speed-km-h 10.0
             :cum-pace-s-per-km 330
             :cum-speed-km-h 10.9}]
           (:laps page))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 24h"
              :race/rules {:rules/format "timed" :rules/duration-h 24}}
        row (assoc runner
                   :standing/lap-seconds [300 360]
                   :standing/lap-paces [300 360]
                   :standing/lap-km [1.0 2.0])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (= [300 660] (mapv :total-time-seconds (:laps page)))))
  (let [race {:race/slug "test-2027"
              :race/name "Test 200km"
              :race/rules {:rules/format "distance" :rules/limit 200}}
        row (assoc runner
                   :standing/lap-seconds [300 360]
                   :standing/lap-elapsed-s [300 660]
                   :standing/lap-paces [300 360]
                   :standing/lap-km [1.0 2.0])
        page (model/page-data [race] [] "test-2027" row (constantly "DATE"))]
    (is (not (contains? page :laps)))))

(deftest missing-test
  (is (nil? (model/page-data [] events "a" nil (constantly "DATE"))))
  (is (nil? (model/page-data [] events "z" runner (constantly "DATE")))))
