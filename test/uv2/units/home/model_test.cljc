(ns uv2.units.home.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.home.model :as model]))

(deftest page-data-test
  (let [events [{:event/id "event/a"
                 :event/name "A"
                 :event/city "Sittard"
                 :event/country "NED"
                 :event/start "2024-03-23T16:00:00.000+01:00"}]
        data (model/page-data events #(str "/race/" %) (constantly "DATE"))]
    (is (= [{:key "event/a"
             :name "A"
             :city "Sittard"
             :flag "🇳🇱"
             :href "/race/a"
             :date "DATE"}]
           (:rows data)))))

(deftest empty-events-test
  (is (= {:rows []} (model/page-data [] identity identity))))
