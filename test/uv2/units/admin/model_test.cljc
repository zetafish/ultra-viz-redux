(ns uv2.units.admin.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.admin.model :as model]))

(deftest page-data-test
  (let [races [{:race/id 1
                :race/slug "test-2027"
                :race/name "Test 24h"
                :race/started-at "2027-05-08T10:00:00Z"
                :race/country "NED"
                :race/city "Sittard"
                :race/activation-state :onboarded
                :race/source {:source/type :event/raceresult
                              :source/event-id 999999
                              :source/page "results"}}]
        data (model/page-data races (constantly "DATE"))]
    (is (= {:rows [{:key "1"
                    :id 1
                    :slug "test-2027"
                    :name "Test 24h"
                    :date "DATE"
                    :flag "🇳🇱"
                    :city "Sittard"
                    :source "raceresult · 999999 · results"
                    :state "onboarded"}]}
           data))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity))))

(def ^:private filled-form
  {:race/slug "sittard-2027"
   :race/name "24hrs Sittard 2027"
   :race/started-at "2027-05-08T10:00"
   :race/finished-at ""
   :race/tz "Europe/Amsterdam"
   :race/country "NED"
   :race/city "Sittard"
   :rules/format "timed"
   :rules/duration-h "24"
   :source/type "event/raceresult"
   :source/event-id "999999"
   :source/page "results"})

(deftest form->dto-test
  (is (= {:race/slug "sittard-2027"
          :race/name "24hrs Sittard 2027"
          :race/started-at "2027-05-08T10:00:00Z"
          :race/tz "Europe/Amsterdam"
          :race/rules {:rules/format :timed :rules/duration-h 24}
          :race/country "NED"
          :race/city "Sittard"
          :race/source {:source/type :event/raceresult
                        :source/event-id 999999
                        :source/page "results"}}
         (model/form->dto filled-form))))

(deftest form->dto-drops-empty-optionals
  (let [dto (model/form->dto (-> filled-form
                                 (dissoc :race/country :race/city :race/finished-at)))]
    (is (not (contains? dto :race/country)))
    (is (not (contains? dto :race/city)))
    (is (not (contains? dto :race/finished-at)))))

(deftest form->dto-finished-at-test
  (is (= "2027-05-09T10:00:00Z"
         (:race/finished-at (model/form->dto (assoc filled-form
                                                    :race/finished-at "2027-05-09T10:00"))))))

(deftest json-ready-test
  (is (= {"race/slug" "sittard-2027"
          "race/rules" {"rules/format" "timed" "rules/duration-h" 24}
          "race/source" {"source/type" "event/raceresult"
                         "source/event-id" 999999
                         "source/page" "results"}}
         (model/json-ready
          (select-keys (model/form->dto filled-form)
                       [:race/slug :race/rules :race/source])))))

(deftest form-errors-test
  (is (= {} (model/form-errors filled-form)))
  (is (model/valid? filled-form))
  (is (= #{:race/slug :race/name}
         (set (keys (model/form-errors (assoc filled-form
                                              :race/slug " "
                                              :race/name ""))))))
  (is (= "Source event id must be a number"
         (:source/event-id (model/form-errors (assoc filled-form :source/event-id "abc")))))
  (is (= "Duration must be a whole number"
         (:rules/duration-h (model/form-errors (assoc filled-form :rules/duration-h "x"))))))

(deftest initial-form-is-invalid
  (is (not (model/valid? (model/initial-form)))))
