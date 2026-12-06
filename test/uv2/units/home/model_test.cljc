(ns uv2.units.home.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.home.model :as model]))

(deftest page-data-test
  (let [races [{:race/id 1
                :race/slug "test-2027"
                :race/name "A"
                :race/city "Sittard"
                :race/country "NED"
                :race/started-at "2024-03-23T16:00:00.000+01:00"}]
        data (model/page-data races #(str "/race/" %) (constantly "DATE"))]
    (is (= [{:key "1"
             :name "A"
             :city "Sittard"
             :flag "/flags/nl.svg"
             :href "/race/test-2027"
             :date "DATE"}]
           (:rows data)))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity identity))))
