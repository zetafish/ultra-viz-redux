(ns uv2.source.korido-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [jsonista.core :as json]
            [uv2.adapters.source.korido :as korido]
            [uv2.app.standings :as standings])
  (:import (java.time Instant)))

(defn- parse-fixture []
  (korido/parse {:tz "Europe/Budapest"}
                (slurp (io/resource "fixtures/korido-2026-raw.json"))))

(deftest runners-from-result-and-laps
  (let [{:keys [runners event-over]} (parse-fixture)
        by-id (into {} (map (juxt :runner/id identity) runners))]
    (is (= 108 (count runners)))
    (is (true? event-over))
    (is (= {:runner/id "24"
            :runner/bib "24"
            :runner/name "Megan Eckert"
            :runner/sex :f
            :runner/country "US"
            :runner/total-laps 1140
            :runner/rest-m 371
            :runner/total-km 1024.319}
           (get by-id "24")))
    (is (= {:runner/id "65"
            :runner/bib "65"
            :runner/name "Rex Brillantes"
            :runner/sex :m
            :runner/country "PH"
            :runner/total-laps 125
            :runner/rest-m 0
            :runner/total-km 112.275}
           (get by-id "65")))))

(deftest passings-from-laps
  (let [{:keys [passings]} (parse-fixture)
        p24 (filterv #(= "24" (:passing/runner-id %)) passings)
        p65 (filterv #(= "65" (:passing/runner-id %)) passings)
        first24 (first p24)
        last24 (last p24)
        last65 (last p65)]
    (is (= 1266 (count passings)))
    (is (= 1141 (count p24)))
    (is (= 125 (count p65)))
    (is (= {:passing/point-id "loop"
            :passing/runner-id "24"
            :passing/n 1
            :passing/at (Instant/parse "2026-09-03T10:05:16Z")
            :passing/elapsed-s 316
            :passing/laps-s 316
            :passing/km 0.898}
           first24))
    (is (= 1141 (:passing/n last24)))
    (is (= (Instant/parse "2026-09-09T10:00:00Z") (:passing/at last24)))
    (is (= 518400 (:passing/elapsed-s last24)))
    (is (= 152 (:passing/laps-s last24)))
    (is (= 1024.319 (:passing/km last24)))
    (is (= 125 (:passing/n last65)))
    (is (= (Instant/parse "2026-09-04T06:23:00Z") (:passing/at last65)))
    (is (= 73380 (:passing/elapsed-s last65)))
    (is (= 591 (:passing/laps-s last65)))))

(deftest partial-raw-keeps-only-fetched-runner-passings
  (let [m (json/read-value (slurp (io/resource "fixtures/korido-2026-raw.json"))
                           json/keyword-keys-object-mapper)
        [k v] (first (filter (fn [[k _]] (= "24" (name k))) (:laps m)))
        snapshot (korido/parse {:tz "Europe/Budapest"}
                               (json/write-value-as-string
                                (assoc m :laps {k v})))]
    (is (= 108 (count (:runners snapshot))))
    (is (= {"24" 1141}
           (frequencies (map :passing/runner-id (:passings snapshot)))))
    (is (= ["24"] (mapv :runner/id (standings/derive-standings snapshot))))))

(deftest standings-from-korido
  (let [[leader second-runner] (standings/derive-standings (parse-fixture))]
    (is (= "24" (:runner/id leader)))
    (is (= 1 (:standing/position leader)))
    (is (= 1140 (:standing/laps leader)))
    (is (= 1024.319 (:standing/km leader)))
    (is (= 371 (:standing/rest-m leader)))
    (is (= 518400 (:standing/time-seconds leader)))
    (is (= 507 (:standing/avg-pace-s-per-km leader)))
    (is (= 152 (:standing/last-lap-seconds leader)))
    (is (= "65" (:runner/id second-runner)))
    (is (= 2 (:standing/position second-runner)))
    (is (= 125 (:standing/laps second-runner)))
    (is (= 112.275 (:standing/km second-runner)))))

(deftest parse-result-table-locates-columns-by-header
  (let [html (str "<table><tr>"
                  "<th>Pos</th><th>Category pos</th><th>Bibnumber</th><th>Name</th>"
                  "<th>Category</th><th>Country</th><th>Km</th><th>Certificate</th>"
                  "</tr><tr class=\"\" height=\"35\">"
                  "<td>1</td><td>1</td><td>19</td>"
                  "<td><a href=\"events/resultTableLaps.php?rc=2600&bib=19\">Luke Ivory</a></td>"
                  "<td>M40</td><td>GBR_M</td><td>805.735</td>"
                  "<td><a href=\"index.php?2025EMU6_cert\">Certificate</a></td>"
                  "</tr></table>")]
    (is (= [{:bib "19"
             :pos 1
             :category-pos 1
             :name "Luke Ivory"
             :category "M40"
             :country "GBR_M"
             :km 805.735}]
           (korido/parse-result-table html)))))

(deftest parse-prefill-metadata-test
  (let [html (str "<title>Köridő | EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025"
                  "</title>"
                  "<h1>EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025 - 144H</h1>"
                  "<p>Balatonfüred, 2025.09.04-10.</p>"
                  "<script>var queryString = \"?2025EMU6&rc=2600&age=\"</script>")]
    (is (= {:rc 2600
            :event-name "EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025"
            :date "2025-09-04"
            :city "Balatonfüred"
            :country "HUN"
            :duration-h 144
            :event-over false}
           (korido/parse-prefill-metadata html)))))
