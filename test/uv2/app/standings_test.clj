(ns uv2.app.standings-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.app.standings :as standings]))

(defn- snapshot []
  {:runners [{:runner/id "a" :runner/name "A" :runner/bib "1"}
             {:runner/id "b" :runner/name "B" :runner/bib "2"}
             {:runner/id "c" :runner/name "C" :runner/bib "3"}]
   :passings (vec
              (mapcat (fn [[id laps offset]]
                        (for [lap (range 1 (inc laps))]
                          {:passing/runner-id id
                           :passing/point-id "loop"
                           :passing/n lap
                           :passing/at (java.util.Date. 0)
                           :passing/elapsed-s (+ (* 1000 lap) offset)
                           :passing/laps-s 1000
                           :passing/km (* 6.7 lap)}))
                      [["a" 3 300] ["b" 3 400] ["c" 2 500]]))})

(deftest unique-positions-test
  (is (= ["a" "b" "c"]
         (mapv :runner/id (standings/derive-standings (snapshot)))))
  (is (= [1 2 3]
         (mapv :standing/position (standings/derive-standings (snapshot))))))

(deftest shared-positions-test
  (let [rows (standings/derive-standings (snapshot) {:shared-positions? true})]
    (is (= ["a" "b" "c"] (mapv :runner/id rows)))
    (is (= [1 1 3] (mapv :standing/position rows)))))

(deftest lap-arrays-test
  (let [a (standings/find-standing (standings/derive-standings (snapshot)) "a")]
    (is (= [1300 2300 3300] (:standing/lap-elapsed-s a)))
    (is (= (:standing/km a) (peek (:standing/lap-km a))))
    (is (= [1000 1000 1000] (:standing/lap-seconds a)))))
