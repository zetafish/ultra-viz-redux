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
          :flag "/flags/nl.svg"
          :place "Sittard, Netherlands"
          :format :timed
          :results-url "https://my.raceresult.com/272873/results"}
         (model/page-data [] events "a" (constantly "DATE"))))
  (is (= {:name "Race B"
          :date "DATE"
          :flag "/flags/be.svg"
          :place "Elsewhere, Belgium"
          :format :timed
          :results-url nil}
         (model/page-data [] events "b" (constantly "DATE")))))

(def ^:private races
  [{:race/id 1
    :race/slug "test-2027"
    :race/name "Test 24h"
    :race/city "Sittard"
    :race/country "NED"
    :race/started-at "2027-05-08T10:00:00Z"
    :race/source {:source/type :event/raceresult :source/event-id 999999}}])

(deftest race-page-data-test
  (is (= {:name "Test 24h"
          :date "DATE"
          :flag "/flags/nl.svg"
          :place "Sittard, Netherlands"
          :format :timed
          :results-url "https://my.raceresult.com/999999/results"}
         (model/page-data races [] "test-2027" (constantly "DATE"))))
  (is (= "Test 24h"
         (:name (model/page-data races events "test-2027" (constantly "DATE")))))
  (is (= :byu
         (:format
          (model/page-data
           [(assoc (first races) :race/rules {:rules/format "byu"})]
           [] "test-2027" (constantly "DATE"))))))

(deftest not-found-test
  (is (nil? (model/page-data [] events "z" identity)))
  (is (nil? (model/page-data [] [] "a" identity))))

(deftest sync-status-test
  (is (nil? (model/sync-status nil false)))
  (is (nil? (model/sync-status nil true)))
  (is (nil? (model/sync-status {:race/activation-state "paused"} false)))
  (is (= {:syncing? true}
         (model/sync-status {:race/activation-state "fetching"} false)))
  (is (= {:syncing? true :completed 2 :total 37}
         (model/sync-status {:race/activation-state "fetching"
                             :race/sync {:completed 2 :total 37}} false)))
  (is (= {:syncing? true :completed 0 :total 37}
         (model/sync-status {:race/activation-state :fetching
                             :race/sync {:completed 0 :total 37}} false)))
  (is (= {:incomplete? true}
         (model/sync-status {:race/activation-state :error} true)))
  (is (= {:incomplete? true}
         (model/sync-status {:race/activation-state :paused
                             :race/fetched-at nil} true)))
  (is (nil? (model/sync-status {:race/activation-state :error} false)))
  (is (nil? (model/sync-status {:race/activation-state :error
                                :race/fetched-at "2027-05-08T10:00:00Z"} true)))
  (is (= {:syncing? true}
         (model/sync-status {:race/activation-state :fetching
                             :race/fetched-at nil} true))))

(deftest pace-format-test
  (let [row (fn [pace]
              {:standing/position 1
               :runner/name "X"
               :standing/laps 1
               :standing/km 1.0
               :standing/time-seconds 3600
               :standing/avg-pace-s-per-km pace
               :standing/last-lap-seconds 300})]
    (is (= "4:29" (:avg-pace (first (model/table-rows [(row 269)])))))
    (is (= "1:01:40" (:avg-pace (first (model/table-rows [(row 3700)])))))))

(deftest table-rows-test
  (is (= [{:id "r1"
           :position 1
           :name "Anna de Vries"
           :laps 24
           :km "160.900"
           :rest-m 900
           :time-seconds 86352
           :lap-seconds [300 320 280]
           :lap-paces [300 320 280]
           :time "23:59:12"
           :avg-pace "4:29"
           :last-lap "12:38"
           :last-lap-seconds 758}
          {:id "r2"
           :position 2
           :name "Marco Janssen"
           :laps 23
           :km "154.200"
           :rest-m 200
           :time-seconds 86420
           :time "24:00:20"
           :avg-pace "4:40"
           :last-lap "12:42"
           :last-lap-seconds 762}]
         (model/table-rows
          [{:runner/id "r1"
            :standing/position 1
            :runner/name "Anna de Vries"
            :standing/laps 24
            :standing/km 160.9
            :standing/rest-m 900
            :standing/lap-seconds [300 320 280]
            :standing/lap-paces [300 320 280]
            :standing/time-seconds 86352
            :standing/avg-pace-s-per-km 269
            :standing/last-lap-seconds 758}
           {:runner/id "r2"
            :standing/position 2
            :runner/name "Marco Janssen"
            :standing/laps 23
            :standing/km 154.2
            :standing/rest-m 200
            :standing/time-seconds 86420
            :standing/avg-pace-s-per-km 280
            :standing/last-lap-seconds 762}])))
  (is (= [] (model/table-rows nil))))

(deftest official-distance-test
  (is (= {:km "251.802" :rest-m 206}
         (select-keys
          (first (model/table-rows
                  [{:runner/id "r1"
                    :standing/position 1
                    :runner/name "Moritz Ehm"
                    :standing/laps 124
                    :standing/km 251.802
                    :standing/rest-m 206
                    :standing/time-seconds 86352
                    :standing/avg-pace-s-per-km 269
                    :standing/last-lap-seconds 758}]))
          [:km :rest-m]))))

(deftest race-max-test
  (let [rows [{:standing/lap-elapsed-s [1300 2400]
               :standing/time-seconds 2400}
              {:standing/lap-elapsed-s [1400]
               :standing/time-seconds 1400}]]
    (is (= 2400 (model/race-max {:format :timed} rows)))
    (is (= 86400 (model/race-max {:format :timed :duration-h 24} rows)))
    (is (= 86400 (model/race-max {:format :byu} rows)))))

(deftest race-max-byu-league-test
  (let [at-laps (fn [laps] [{:standing/lap-seconds (vec (repeat laps 3000))}])]
    (is (= 0 (model/race-max {:format :byu} [])))
    (is (= 86400 (model/race-max {:format :byu} (at-laps 5))))
    (is (= 86400 (model/race-max {:format :byu} (at-laps 24))))
    (is (= 172800 (model/race-max {:format :byu} (at-laps 25))))
    (is (= 172800 (model/race-max {:format :byu} (at-laps 48))))
    (is (= 259200 (model/race-max {:format :byu} (at-laps 49))))))

(deftest byu-league-hours-test
  (is (= 24 (model/byu-league-hours 0)))
  (is (= 24 (model/byu-league-hours 12)))
  (is (= 24 (model/byu-league-hours 24)))
  (is (= 48 (model/byu-league-hours 25)))
  (is (= 72 (model/byu-league-hours 49)))
  (is (= 96 (model/byu-league-hours 73))))

(deftest duration-h-test
  (is (= 24 (:duration-h (model/page-data
                          [(assoc (first races)
                                  :race/rules {:rules/format :timed
                                               :rules/duration-h 24})]
                          [] "test-2027" identity))))
  (is (nil? (:duration-h (model/page-data races [] "test-2027" identity))))
  (is (= "Europe/Madrid"
         (:tz (model/page-data
               [(assoc (first races) :race/tz "Europe/Madrid")]
               [] "test-2027" identity)))))

(deftest lap-distance-km-test
  (let [row (fn [& km] {:standing/lap-km (vec km)})]
    (is (= 0.4 (model/lap-distance-km
                [(row 0.4 0.8 1.2)
                 (row 0.4 0.8)])))
    (is (= 1.479 (model/lap-distance-km
                  [(row 1.479 2.958 4.437)])))
    (is (= 6.7 (model/lap-distance-km
                [(row 6.7 13.41 20.11)
                 (row 6.7 13.41)])))
    (is (nil? (model/lap-distance-km [])))
    (is (nil? (model/lap-distance-km [{:standing/lap-km []}])))
    (is (nil? (model/lap-distance-km nil)))))

(deftest race-facts-test
  (let [rows [{:standing/lap-km [0.4 0.8 1.2]}
              {:standing/lap-km [0.4 0.8]}]
        event {:format :timed :duration-h 24 :tz "Europe/Madrid"}]
    (is (= [{:label "Format" :value "Timed · 24 hours"}
            {:label "Lap distance" :value "0.4 km"}
            {:label "Runners" :value "2"}
            {:label "Timezone" :value "Europe/Madrid"}]
           (model/race-facts event rows)))
    (is (= [{:label "Format" :value "Backyard ultra"}]
           (model/race-facts {:format :byu} nil)))
    (is (= [{:label "Format" :value "Timed"}]
           (model/race-facts {:format :timed} nil)))))
