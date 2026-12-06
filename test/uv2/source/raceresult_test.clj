(ns uv2.source.raceresult-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [uv2.adapters.source.raceresult :as raceresult]
            [uv2.app.standings :as standings]))

(defn- parse-2024 []
  (raceresult/parse nil (slurp (io/resource "fixtures/sittard-2024-raw.json"))))

(deftest official-results-attach-to-runners
  (let [runner (->> (:runners (parse-2024))
                    (filter #(= "119" (:runner/id %)))
                    first)]
    (is (= 128 (:runner/total-laps runner)))
    (is (= 823 (:runner/rest-m runner)))
    (is (= 260.535 (:runner/total-km runner)))))

(deftest standings-use-official-distance
  (let [leader (first (standings/derive-standings (parse-2024)))]
    (is (= 128 (:standing/laps leader)))
    (is (= 823 (:standing/rest-m leader)))
    (is (= 260.535 (:standing/km leader)))))
