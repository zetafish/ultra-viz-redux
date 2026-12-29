(ns uv2.model.format-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.format :as fmt]))

(deftest default-views-test
  (doseq [format [:timed "timed"]]
    (is (= ["Ranking" "Laps"] (mapv :label (fmt/race-views format))))
    (is (= ["Splits" "Laps" "Pace" "Projection" "Distance" "Gap"]
           (mapv :label (fmt/runner-views format))))
    (is (= :default (fmt/race-ranking format)))
    (is (= :timeline (fmt/race-pace format)))
    (is (false? (fmt/shared-positions? format))))
  (doseq [format [:distance nil :unknown]]
    (is (= ["Ranking" "Laps"] (mapv :label (fmt/race-views format))))
    (is (= ["Splits" "Pace" "Projection" "Distance" "Gap"]
           (mapv :label (fmt/runner-views format))))
    (is (= :default (fmt/race-ranking format)))
    (is (= :timeline (fmt/race-pace format)))
    (is (false? (fmt/shared-positions? format)))))

(deftest byu-views-test
  (doseq [format [:byu "byu"]]
    (is (= [{:id :ranking :label "Ranking"} {:id :pace :label "Laps"}]
           (fmt/race-views format)))
    (is (= [{:id :pace :label "Pace"} {:id :time :label "Time"}]
           (fmt/runner-views format)))
    (is (= :byu (fmt/race-ranking format)))
    (is (= :hourly (fmt/race-pace format)))
    (is (true? (fmt/shared-positions? format)))))

(deftest resolve-view-test
  (let [views (fmt/race-views :byu)]
    (is (= :pace (fmt/resolve-view views :pace)))
    (is (= :ranking (fmt/resolve-view views :ranking)))
    (is (= :ranking (fmt/resolve-view views :missing)))
    (is (= :ranking (fmt/resolve-view views nil)))
    (is (= :ranking (fmt/first-view views))))
  (let [byu-views (fmt/runner-views :byu)
        timed-views (fmt/runner-views :timed)]
    (is (= :pace (fmt/resolve-view byu-views :pace)))
    (is (= :time (fmt/resolve-view byu-views :time)))
    (is (= :pace (fmt/resolve-view byu-views :missing)))
    (is (= :pace (fmt/resolve-view byu-views nil)))
    (is (= :splits (fmt/resolve-view timed-views :time)))))
