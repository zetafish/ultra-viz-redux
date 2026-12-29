(ns uv2.source.corredors-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [uv2.adapters.source.corredors :as corredors]
            [uv2.app.standings :as standings])
  (:import (java.time Instant)))

(defn- parse-fixture []
  (corredors/parse nil (slurp (io/resource "fixtures/corredors-20261212-raw.json"))))

(deftest runners-from-classification
  (let [{:keys [runners]} (parse-fixture)
        by-id (into {} (map (juxt :runner/id identity) runners))]
    (is (= ["70" "125"] (mapv :runner/id runners)))
    (is (= {:runner/id "70"
            :runner/bib "70"
            :runner/name "Endymion Kasanardjo"
            :runner/sex :m
            :runner/age 57
            :runner/country "NL"
            :runner/total-laps 404
            :runner/rest-m 29
            :runner/total-km 161.629}
           (get by-id "70")))
    (is (= 15 (get-in by-id ["125" :runner/total-laps])))
    (is (not (contains? (get by-id "125") :runner/rest-m))
        "a null last_lap_distance means unknown, not 0")
    (is (= 6.0 (get-in by-id ["125" :runner/total-km])))))

(deftest passings-from-laps
  (let [{:keys [passings]} (parse-fixture)
        p70 (filterv #(= "70" (:passing/runner-id %)) passings)
        p125 (filterv #(= "125" (:passing/runner-id %)) passings)
        first70 (first p70)
        last70 (last p70)]
    (is (= 420 (count passings)))
    (is (= 405 (count p70)))
    (is (= 15 (count p125)))
    (is (= {:passing/point-id "loop"
            :passing/runner-id "70"
            :passing/n 1
            :passing/at (Instant/ofEpochMilli 1797073386860)
            :passing/elapsed-s 179
            :passing/laps-s 179
            :passing/km 0.4}
           first70))
    (is (= 405 (:passing/n last70)))
    (is (= (Instant/ofEpochMilli 1797159607000) (:passing/at last70)))
    (is (= 86400 (:passing/elapsed-s last70)))
    (is (= 10 (:passing/laps-s last70)))
    (is (= 161.629 (:passing/km last70)))))

(deftest parse-prefill-metadata-test
  (let [html (str "<script>d.compe_id = \"20241214\";</script>"
                  "<select id=\"form_race\">"
                  "<option value='01' selected>24h</option>"
                  "<option value='02'>12h</option>"
                  "</select>")]
    (is (= {:compe-id 20241214
            :default-race "01"
            :races {"01" "24h" "02" "12h"}}
           (corredors/parse-prefill-metadata html)))))

(deftest standings-from-corredors
  (let [[leader second-runner] (standings/derive-standings (parse-fixture))]
    (is (= "70" (:runner/id leader)))
    (is (= 1 (:standing/position leader)))
    (is (= 404 (:standing/laps leader)))
    (is (= 161.629 (:standing/km leader)))
    (is (= 29 (:standing/rest-m leader)))
    (is (= 86400 (:standing/time-seconds leader)))
    (is (= 535 (:standing/avg-pace-s-per-km leader)))
    (is (= 10 (:standing/last-lap-seconds leader)))
    (is (= "125" (:runner/id second-runner)))
    (is (= 2 (:standing/position second-runner)))
    (is (= 15 (:standing/laps second-runner)))
    (is (= 6.0 (:standing/km second-runner)))
    (is (= 5348 (:standing/time-seconds second-runner)))))
