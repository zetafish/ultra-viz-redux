(ns uv2.units.admin.model-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.admin.model :as model]))

(deftest page-data-test
  (let [races [{:race/id 1
                :race/slug "test-2027"
                :race/name "Test 24h"
                :race/started-at "2027-05-08T10:00:00Z"
                :race/finished-at "2027-05-09T10:00:00Z"
                :race/country "NED"
                :race/city "Sittard"
                :race/activation-state :onboarded
                :race/source {:source/type :event/raceresult
                              :source/event-id 999999
                              :source/page "results"}}]
        data (model/page-data races (constantly "DATE")
                              (inst-ms #inst "2027-05-08T12:00:00Z"))]
    (is (= {:rows [{:key "1"
                    :id 1
                    :slug "test-2027"
                    :name "Test 24h"
                    :date "DATE"
                    :flag "🇳🇱"
                    :city "Sittard"
                    :source "raceresult · 999999 · results"
                    :race-status "started"
                    :activation-status "deactivated"
                    :state "onboarded"}]}
           data))))

(deftest activation-status-test
  (doseq [[state expected] [[:onboarded :deactivated]
                            [:fetching :activated]
                            [:polling :activated]
                            [:paused :deactivated]
                            [:archived :activated]
                            [:error :deactivated]]]
    (is (= expected (model/activation-status {:race/activation-state state}))
        (str state)))
  (is (= :activated (model/activation-status {:race/activation-state "polling"})))
  (is (= :deactivated (model/activation-status {}))))

(deftest race-status-test
  (let [race {:race/started-at "2027-05-08T10:00:00Z"
              :race/finished-at "2027-05-09T10:00:00Z"}]
    (is (= :not-started
           (model/race-status race (inst-ms #inst "2027-05-08T09:00:00Z"))))
    (is (= :started
           (model/race-status race (inst-ms #inst "2027-05-08T12:00:00Z"))))
    (is (= :finished
           (model/race-status race (inst-ms #inst "2027-05-09T11:00:00Z"))))))

(deftest race-status-without-finish-test
  (let [race {:race/started-at "2027-05-08T10:00:00Z"}]
    (is (= :started
           (model/race-status race (inst-ms #inst "2028-01-01T00:00:00Z"))))))

(deftest empty-races-test
  (is (= {:rows []} (model/page-data [] identity 0))))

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
   :source/page "results"
   :source/list "5E0213"
   :source/contest "1"})

(deftest form->dto-test
  (is (= {:race/slug "sittard-2027"
          :race/name "24hrs Sittard 2027"
          :race/started-at "2027-05-08T10:00"
          :race/tz "Europe/Amsterdam"
          :race/rules {:rules/format :timed :rules/duration-h 24}
          :race/country "NED"
          :race/city "Sittard"
          :race/source {:source/type :event/raceresult
                        :source/event-id 999999
                        :source/page "results"
                        :source/list "5E0213"
                        :source/contest "1"}}
         (model/form->dto filled-form))))

(deftest form->dto-drops-empty-optionals
  (let [dto (model/form->dto (-> filled-form
                                 (dissoc :race/country :race/city :race/finished-at)))]
    (is (not (contains? dto :race/country)))
    (is (not (contains? dto :race/city)))
    (is (not (contains? dto :race/finished-at)))))

(deftest form->dto-finished-at-test
  (is (= "2027-05-09T10:00"
         (:race/finished-at (model/form->dto (assoc filled-form
                                                    :race/finished-at "2027-05-09T10:00"))))))

(deftest json-ready-test
  (is (= {"race/slug" "sittard-2027"
          "race/rules" {"rules/format" "timed" "rules/duration-h" 24}
          "race/source" {"source/type" "event/raceresult"
                         "source/event-id" 999999
                         "source/page" "results"
                         "source/list" "5E0213"
                         "source/contest" "1"}}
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

(deftest parse-publish-url-test
  (is (= {:host "my.raceresult.com"
          :event-id 336870
          :page "results"
          :contest "1"
          :list "5E0213"}
         (model/parse-publish-url
          "https://my.raceresult.com/336870/results#1_5E0213")))
  (is (= {:host "my.raceresult.com" :event-id 336870
          :page "results" :contest nil :list nil}
         (model/parse-publish-url "https://my.raceresult.com/336870/results")))
  (is (nil? (model/parse-publish-url "not a url")))
  (is (nil? (model/parse-publish-url "https://example.com/foo"))))

(def ^:private sample-config
  {"eventname" "24hrs Sittard"
   "contests" {"1" "24hrs" "2" "12hrs"}
   "TabConfig" {"InfoText" "<p>CLICK ON THE PARTICIPANT</p>"
                "Lists" [{"ID" "5E0213" "Contest" "1" "Details" "details1"}]}})

(def ^:private sample-ld
  {"name" "24hrs Sittard"
   "startDate" "2025-05-03"
   "endDate" "2025-05-04"
   "location" {"address" {"addressLocality" "Sittard"
                          "addressCountry" "NL"}}})

(deftest derive-form-test
  (let [derived (model/derive-form
                 (model/parse-publish-url
                  "https://my.raceresult.com/336870/results#1_5E0213")
                 sample-config
                 sample-ld)]
    (is (= {:source/type "event/raceresult"
            :source/event-id "336870"
            :source/page "results"
            :source/list "5E0213"
            :source/contest "1"
            :rules/format "timed"
            :rules/duration-h "24"
            :race/name "24hrs Sittard"
            :race/slug "24hrs-sittard-2025"
            :race/started-at "2025-05-03T00:00"
            :race/country "NED"
            :race/city "Sittard"
            :race/tz "Europe/Amsterdam"}
           (:form derived)))
    (is (= [:race/slug :race/started-at :race/tz] (:review derived)))
    (is (= "Imported 24hrs Sittard. Confirm slug, start time, timezone."
           (:message derived)))))

(deftest derive-form-uses-explicit-start
  (let [config (assoc sample-config
                      "eventname" "Legends Backyard Ultra"
                      "contests" {"1" "Legends Backyard Ultra"})
        ld (assoc sample-ld
                  "name" "Legends Backyard Ultra"
                  "startDate" "2024-04-20")
        derived (model/derive-form
                 (model/parse-publish-url
                  "https://my.raceresult.com/286349/results#1_8AF0E5")
                 (assoc-in config ["TabConfig" "InfoText"]
                           "START: 20-04-2024 @10:00")
                 ld)]
    (is (= "2024-04-20T10:00" (get-in derived [:form :race/started-at])))
    (is (not (some #{:race/started-at} (:review derived))))
    (is (some #{:rules/duration-h} (:review derived)))))

(deftest form->dto-inline-zone-test
  (let [dto (model/form->dto (assoc filled-form
                                    :race/started-at "2026-05-09T12:00 Europe/Amsterdam"))]
    (is (= "2026-05-09T12:00" (:race/started-at dto)))
    (is (= "Europe/Amsterdam" (:race/tz dto))))
  (let [dto (model/form->dto (assoc filled-form
                                    :race/tz "UTC"
                                    :race/started-at "2026-05-09T12:00 Europe/Amsterdam"))]
    (is (= "Europe/Amsterdam" (:race/tz dto)))))

(deftest form->dto-offset-test
  (let [dto (model/form->dto (assoc filled-form
                                    :race/started-at "2026-05-09T12:00+02:00"))]
    (is (= "2026-05-09T12:00+02:00" (:race/started-at dto)))
    (is (= "Europe/Amsterdam" (:race/tz dto)))))
