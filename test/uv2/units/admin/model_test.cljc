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
                    :flag "/flags/nl.svg"
                    :city "Sittard"
                    :source "raceresult · 999999 · results"
                    :source-url "https://my.raceresult.com/999999/results"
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

(deftest source-url-test
  (is (= "https://my.raceresult.com/999999/results#1_5E0213"
         (:source-url
          (first (:rows (model/page-data
                         [{:race/id 1
                           :race/source {:source/type :event/raceresult
                                         :source/event-id 999999
                                         :source/page "results"
                                         :source/list "5E0213"
                                         :source/contest "1"}}]
                         identity 0))))))
  (is (= "https://korido.hu/2026EMU6_result"
         (:source-url
          (first (:rows (model/page-data
                         [{:race/id 1
                           :race/source {:source/type :event/korido
                                         :source/event-id 3600
                                         :source/page "2026EMU6"}}]
                         identity 0))))))
  (is (nil? (:source-url
             (first (:rows (model/page-data
                            [{:race/id 1
                              :race/source {:source/type :event/other
                                            :source/event-id 1
                                            :source/page "results"}}]
                            identity 0)))))))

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

(deftest form->dto-byu-drops-duration
  (let [dto (model/form->dto (assoc filled-form :rules/format "byu"))]
    (is (= {:rules/format :byu} (:race/rules dto)))))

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
         (:rules/duration-h (model/form-errors (assoc filled-form :rules/duration-h "x")))))
  (is (= {} (model/form-errors (assoc filled-form :rules/duration-h "")))))

(deftest initial-form-is-invalid
  (is (not (model/valid? (model/initial-form)))))

(deftest editable-state-test
  (is (model/editable-state? {:race/activation-state :onboarded}))
  (is (model/editable-state? {:race/activation-state "archived"}))
  (doseq [state [:fetching :polling :paused :error]]
    (is (not (model/editable-state? {:race/activation-state state})) (str state))))

(def ^:private race-with-source
  {:race/activation-state :archived
   :race/source {:source/type :event/raceresult
                 :source/event-id 888888
                 :source/page "results"
                 :source/list "5E0213"
                 :source/contest "2"}})

(deftest source-form-test
  (is (= {:source/type "event/raceresult"
          :source/event-id "888888"
          :source/page "results"
          :source/list "5E0213"
          :source/contest "2"}
         (model/source-form race-with-source))))

(deftest race-form-test
  (is (= {:source/type "event/raceresult"
          :source/event-id "888888"
          :source/page "results"
          :source/list "5E0213"
          :source/contest "2"
          :race/slug "test-2027"
          :race/name "Test 24h"
          :race/started-at "2027-05-08T10:00:00Z"
          :race/tz "Europe/Amsterdam"
          :rules/format "timed"
          :rules/duration-h "24"
          :race/country "NED"
          :race/city "Sittard"}
         (model/race-form
          (assoc race-with-source
                 :race/slug "test-2027"
                 :race/name "Test 24h"
                 :race/started-at #inst "2027-05-08T10:00:00.000-00:00"
                 :race/tz "Europe/Amsterdam"
                 :race/rules {:rules/format :timed :rules/duration-h 24}
                 :race/country "NED"
                 :race/city "Sittard")))))

(deftest source-form->dto-test
  (is (= {:source/type :event/raceresult
          :source/event-id 123456
          :source/page "results"
          :source/list "ABC"
          :source/contest ""}
         (model/source-form->dto {:source/type "event/raceresult"
                                  :source/event-id "123456"
                                  :source/page "results"
                                  :source/list " ABC "
                                  :source/contest ""}))))

(deftest source-form-errors-test
  (is (= {} (model/source-form-errors
             {:source/event-id "123" :source/page "results"})))
  (is (model/valid-source? {:source/event-id "123" :source/page "results"}))
  (is (= #{:source/event-id :source/page}
         (set (keys (model/source-form-errors {})))))
  (is (= "Source event id must be a number"
         (:source/event-id (model/source-form-errors
                            {:source/event-id "abc" :source/page "results"})))))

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

(deftest parse-corredors-url-test
  (is (= {:source :corredors
          :host "activitats.corredors.cat"
          :path "/24hores/live/2024.php"}
         (model/parse-corredors-url
          "https://activitats.corredors.cat/24hores/live/2024.php?lang=en_US")))
  (is (= {:source :corredors
          :host "activitats.corredors.cat"
          :path "/24hores/live/"
          :event-id 20261212
          :page "01"}
         (model/parse-corredors-url
          "https://activitats.corredors.cat/24hores/live/?compe=20261212&race=01&lang=en_US")))
  (is (nil? (model/parse-corredors-url
             "https://example.com/24hores/live/2024.php")))
  (is (nil? (model/parse-corredors-url
             "https://activitats.corredors.cat/other"))))

(deftest parse-korido-url-test
  (is (= {:source :korido
          :host "korido.hu"
          :page "2026EMU6"}
         (model/parse-korido-url "https://korido.hu/2026EMU6_result")))
  (is (= {:source :korido
          :host "korido.hu"
          :page "2025EMU6"}
         (model/parse-korido-url "https://korido.hu/2025EMU6_result?team=1")))
  (is (nil? (model/parse-korido-url "https://korido.hu/2026EMU6")))
  (is (nil? (model/parse-korido-url "https://example.com/2026EMU6_result"))))

(def ^:private korido-metadata
  {:rc 2600
   :event-name "EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025"
   :date "2025-09-04"
   :city "Balatonfüred"
   :country "HUN"
   :duration-h 144})

(deftest derive-korido-form-test
  (let [derived (model/derive-korido-form
                 (model/parse-korido-url "https://korido.hu/2025EMU6_result")
                 korido-metadata)]
    (is (= {:source/type "event/korido"
            :source/event-id "2600"
            :source/page "2025EMU6"
            :source/list ""
            :source/contest ""
            :rules/format "timed"
            :rules/duration-h "144"
            :race/name "EMU 6-DAY RACE 2025: 144 hours"
            :race/slug "emu-6-day-race-2025-timed-144"
            :race/started-at "2025-09-04T12:00"
            :race/country "HUN"
            :race/city "Balatonfüred"
            :race/tz "Europe/Budapest"}
           (:form derived)))
    (is (= [:race/slug :race/started-at :race/tz] (:review derived)))
    (is (= "Imported EMU 6-DAY RACE 2025: 144 hours. Confirm slug, start time, timezone."
           (:message derived)))))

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
            :race/name "24hrs Sittard 2025: 24 hours"
            :race/slug "24hrs-sittard-2025-timed-24"
            :race/started-at "2025-05-03T00:00"
            :race/country "NED"
            :race/city "Sittard"
            :race/tz "Europe/Amsterdam"}
           (:form derived)))
    (is (= [:race/slug :race/started-at :race/tz] (:review derived)))
    (is (= "Imported 24hrs Sittard 2025: 24 hours. Confirm slug, start time, timezone."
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
    (is (= "byu" (get-in derived [:form :rules/format])))
    (is (= "" (get-in derived [:form :rules/duration-h])))
    (is (not (some #{:race/started-at} (:review derived))))
    (is (not (some #{:rules/duration-h} (:review derived))))))

(def ^:private corredors-metadata
  {:compe-id 20241214
   :default-race "01"
   :races {"01" "24h"
           "02" "12h"
           "03" "6h"
           "P_01_PAS2" "24h Split 6h"}})

(deftest derive-corredors-form-test
  (let [derived (model/derive-corredors-form
                 (model/parse-corredors-url
                  "https://activitats.corredors.cat/24hores/live/2024.php?lang=en_US")
                 corredors-metadata)]
    (is (= {:source/type "event/corredors"
            :source/event-id "20241214"
            :source/page "01"
            :source/list ""
            :source/contest ""
            :rules/format "timed"
            :rules/duration-h "24"
            :race/name "24 Hores de Barcelona 2024: 24 hours"
            :race/slug "24-hores-de-barcelona-2024-timed-24"
            :race/started-at "2024-12-14T12:00"
            :race/country "ESP"
            :race/city "Barcelona"
            :race/tz "Europe/Madrid"}
           (:form derived)))
    (is (= [:race/slug :race/started-at :race/tz] (:review derived)))
    (is (= "Imported 24 Hores de Barcelona 2024: 24 hours. Confirm slug, start time, timezone."
           (:message derived))))
  (let [derived (model/derive-corredors-form
                 (model/parse-corredors-url
                  "https://activitats.corredors.cat/24hores/live/2024.php?race=02&lang=en_US")
                 corredors-metadata)]
    (is (= "02" (get-in derived [:form :source/page])))
    (is (= "12" (get-in derived [:form :rules/duration-h])))
    (is (= "24-hores-de-barcelona-2024-timed-12"
           (get-in derived [:form :race/slug])))))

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
