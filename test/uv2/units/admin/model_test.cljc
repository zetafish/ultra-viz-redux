(ns uv2.units.admin.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.admin.model :as model]))

(deftest page-data-test
  (let [races [{:race/id "test-2027"
                :race/name "Test 24h"
                :race/started-at "2027-05-08T10:00:00Z"
                :race/country "NED"
                :race/city "Sittard"
                :race/activation-state :onboarded
                :race/source {:source/type :event/raceresult
                              :source/event-id 999999
                              :source/page "results"}}]
        data (model/page-data races (constantly "DATE"))]
    (is (= {:rows [{:key "test-2027"
                    :id "test-2027"
                    :name "Test 24h"
                    :date "DATE"
                    :flag "🇳🇱"
                    :city "Sittard"
                    :source "raceresult · 999999 · results"
                    :state "onboarded"}]}
           data))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity))))
