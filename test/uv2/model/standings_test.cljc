(ns uv2.model.standings-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.standings :as standings]))

(def ^:private rows
  [{:runner/id "a" :runner/name "A"
    :standing/laps 3 :standing/km 20.1 :standing/time-seconds 3300
    :standing/avg-pace-s-per-km 164 :standing/last-lap-seconds 1100
    :standing/rest-m 500
    :standing/lap-seconds [1000 900 1100]
    :standing/lap-paces [149 134 164]
    :standing/lap-elapsed-s [1300 2400 3300]
    :standing/lap-km [6.7 13.4 20.1]}
   {:runner/id "b" :runner/name "B"
    :standing/laps 2 :standing/km 13.4 :standing/time-seconds 2300
    :standing/avg-pace-s-per-km 172 :standing/last-lap-seconds 900
    :standing/rest-m 600
    :standing/lap-seconds [1000 900]
    :standing/lap-paces [149 134]
    :standing/lap-elapsed-s [1400 2300]
    :standing/lap-km [6.7 13.4]}])

(defn- ids [folded] (mapv :runner/id folded))
(defn- positions [folded] (mapv :standing/position folded))
(defn- by-id [folded id] (some #(when (= id (:runner/id %)) %) folded))

(deftest before-any-lap-test
  (is (= [] (standings/standings-at rows 1000 nil)))
  (is (= [] (standings/standings-at rows 1299 nil))))

(deftest first-lap-only-test
  (let [folded (standings/standings-at rows 1300 nil)]
    (is (= ["a"] (ids folded)))
    (is (= [1] (positions folded)))))

(deftest unique-positions-test
  (let [folded (standings/standings-at rows 1400 nil)]
    (is (= ["a" "b"] (ids folded)))
    (is (= [1 2] (positions folded)))))

(deftest mid-race-fold-test
  (let [folded (standings/standings-at rows 2400 nil)
        a (by-id folded "a")]
    (is (= ["b" "a"] (ids folded)))
    (is (= [1 2] (positions folded)))
    (is (= 2 (:standing/laps a)))
    (is (= 13.4 (:standing/km a)))
    (is (= 2400 (:standing/time-seconds a)))
    (is (= 900 (:standing/last-lap-seconds a)))
    (is (= 179 (:standing/avg-pace-s-per-km a)))
    (is (= [1000 900] (:standing/lap-seconds a)))
    (is (= [6.7 13.4] (:standing/lap-km a)))
    (is (= [1300 2400] (:standing/lap-elapsed-s a)))
    (is (nil? (:standing/rest-m a)))))

(deftest final-lap-test
  (let [folded (standings/standings-at rows 3300 nil)
        a (by-id folded "a")
        b (by-id folded "b")]
    (is (= [1 2] (positions folded)))
    (is (= 3 (:standing/laps a)))
    (is (= 500 (:standing/rest-m a)))
    (is (= 600 (:standing/rest-m b)))))

(deftest after-finish-test
  (let [folded (standings/standings-at rows 99999 nil)]
    (is (= [1 2] (positions folded)))
    (is (= 500 (:standing/rest-m (by-id folded "a"))))
    (is (= 600 (:standing/rest-m (by-id folded "b"))))))

(deftest shared-positions-test
  (let [folded (standings/standings-at rows 2400 {:shared-positions? true})]
    (is (= [1 1] (positions folded)))))

(deftest short-paces-test
  (let [rows [{:runner/id "x" :runner/name "X"
               :standing/lap-seconds [1000 900]
               :standing/lap-paces [149]
               :standing/lap-elapsed-s [1300 2200]
               :standing/lap-km [6.7 13.4]}]
        x (first (standings/standings-at rows 2200 nil))]
    (is (= [1000 900] (:standing/lap-seconds x)))
    (is (= [149] (:standing/lap-paces x)))
    (is (= 2200 (:standing/time-seconds x)))))
