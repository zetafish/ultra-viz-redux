(ns uv2.model.format-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.format :as fmt]))

(deftest default-views-test
  (doseq [format [:timed :distance "timed" nil :unknown]]
    (is (= ["Ranking" "Pace"] (mapv :label (fmt/race-views format))))
    (is (= ["Pace" "Projection"] (mapv :label (fmt/runner-views format))))
    (is (= :default (fmt/race-ranking format)))
    (is (= :timeline (fmt/race-pace format)))
    (is (false? (fmt/shared-positions? format)))))

(deftest byu-views-test
  (doseq [format [:byu "byu"]]
    (is (= [{:id :ranking :label "Ranking"} {:id :pace :label "Yards"}]
           (fmt/race-views format)))
    (is (= [{:id :pace :label "Yards"} {:id :projection :label "Projection"}]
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
    (is (= :ranking (fmt/first-view views)))))
