(ns uv2.units.home.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.home.model :as model]))

(deftest page-data-test
  (let [races [{:race/id 1
                :race/slug "test-2027"
                :race/name "A"
                :race/city "Sittard"
                :race/country "NED"
                :race/rules {:rules/format :timed :rules/duration-h 24}
                :race/started-at "2024-03-23T16:00:00.000+01:00"}
               {:race/id 2
                :race/slug "byu-2027"
                :race/name "B"
                :race/rules {:rules/format "byu"}}]
        data (model/page-data races #(str "/race/" %) (constantly "DATE"))]
    (is (= [{:key "1"
             :name "A"
             :city "Sittard"
             :flag "/flags/nl.svg"
             :href "/race/test-2027"
             :date "DATE"
             :format :timed
             :length 24}
            {:key "2"
             :name "B"
             :city nil
             :flag nil
             :href "/race/byu-2027"
             :date "DATE"
             :format :byu
             :length nil}]
           (:rows data)))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity identity))))

(def ^:private rows
  [{:key "1" :format :timed :length 24}
   {:key "2" :format :timed :length 6}
   {:key "3" :format :timed :length 24}
   {:key "4" :format :byu :length nil}])

(deftest format-options-test
  (is (= [{:value :timed :label "Timed"}
          {:value :byu :label "Backyard"}]
         (model/format-options rows)))
  (is (= [] (model/format-options []))))

(deftest length-options-test
  (is (= [{:value 6 :label "6h"} {:value 24 :label "24h"}]
         (model/length-options rows :timed)))
  (is (nil? (model/length-options rows :byu)))
  (is (nil? (model/length-options rows nil))))

(deftest filter-rows-test
  (is (= ["1" "2" "3" "4"]
         (mapv :key (model/filter-rows rows {}))))
  (is (= ["1" "2" "3"]
         (mapv :key (model/filter-rows rows {:format :timed}))))
  (is (= ["1" "3"]
         (mapv :key (model/filter-rows rows {:format :timed :length 24}))))
  (is (= ["4"]
         (mapv :key (model/filter-rows rows {:format :byu}))))
  (is (= ["1" "2" "3"]
         (mapv :key (model/filter-rows rows {:format :timed :length nil})))))
