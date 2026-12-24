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
             :country "NED"
             :country-name "Netherlands"
             :flag "/flags/nl.svg"
             :href "/race/test-2027"
             :date "DATE"
             :format :timed
             :format-label "24h"
             :length 24}
            {:key "2"
             :name "B"
             :city nil
             :country nil
             :country-name ""
             :flag nil
             :href "/race/byu-2027"
             :date "DATE"
             :format :byu
             :format-label "byu"
             :length nil}]
           (:rows data)))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity identity))))

(def ^:private rows
  [{:key "1" :format :timed :length 24}
   {:key "2" :format :timed :length 6}
   {:key "3" :format :timed :length 24}
   {:key "4" :format :byu :length nil}])

(deftest type-options-test
  (is (= [{:value {:format :byu :length nil} :label "byu"}
          {:value {:format :timed :length 6} :label "6h"}
          {:value {:format :timed :length 24} :label "24h"}]
         (model/type-options rows)))
  (is (= [] (model/type-options []))))

(def ^:private country-rows
  [{:key "1" :format :timed :length 24 :country "ESP"}
   {:key "2" :format :timed :length 24 :country "NED"}
   {:key "3" :format :timed :length 24 :country "HUN"}
   {:key "4" :format :byu :length nil :country "ESP"}])

(deftest country-options-test
  (is (= [{:value "NED" :label "Netherlands" :flag "/flags/nl.svg"}
          {:value "ESP" :label "Spain" :flag "/flags/es.svg"}]
         (model/country-options
          [{:country "ESP" :country-name "Spain" :flag "/flags/es.svg"}
           {:country "NED" :country-name "Netherlands" :flag "/flags/nl.svg"}
           {:country "ESP" :country-name "Spain" :flag "/flags/es.svg"}
           {:country nil :country-name "" :flag nil}])))
  (is (= [] (model/country-options []))))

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
         (mapv :key (model/filter-rows rows {:format :timed :length nil}))))
  (is (= ["1" "4"]
         (mapv :key (model/filter-rows country-rows {:countries ["ESP"]}))))
  (is (= ["1" "2" "4"]
         (mapv :key (model/filter-rows country-rows
                                       {:countries ["ESP" "NED"]}))))
  (is (= ["1"]
         (mapv :key (model/filter-rows country-rows
                                       {:format :timed :length 24
                                        :countries ["ESP"]})))))
