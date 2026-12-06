(ns uv2.admin-test
  (:require [clojure.test :refer [deftest is]]
            [jsonista.core :as json]
            [uv2.app.race-store :as race-store]
            [uv2.http :as http])
  (:import (java.io ByteArrayInputStream)))

(def ^:private mapper json/keyword-keys-object-mapper)

(defn- body [resp]
  (json/read-value (:body resp) mapper))

(defn- test-handler []
  (http/make-handler {:race-store (race-store/memory)}))

(defn- post-race [handler dto]
  (handler {:request-method :post
            :uri "/api/admin/races"
            :headers {"content-type" "application/json"
                      "accept" "application/json"}
            :body (ByteArrayInputStream.
                   (.getBytes (json/write-value-as-string dto) "UTF-8"))}))

(defn- dto [overrides]
  (merge {:race/id "test-2027"
          :race/name "Test 24h"
          :race/started-at "2027-05-08T10:00:00Z"
          :race/finished-at "2027-05-09T10:00:00Z"
          :race/tz "Europe/Amsterdam"
          :race/rules {:rules/format "timed" :rules/duration-h 24}
          :race/country "NED"
          :race/city "Sittard"
          :race/source {:source/type "event/raceresult"
                        :source/event-id 999999
                        :source/page "results"}}
         overrides))

(deftest onboard-creates-onboarded-race
  (let [handler (test-handler)
        resp (post-race handler (dto {}))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "test-2027" (:race/id race)))
    (is (= "Test 24h" (:race/name race)))
    (is (= "onboarded" (:race/activation-state race)))
    (is (= 1 (:race/epoch race)))
    (is (= "event/raceresult" (get-in race [:race/source :source/type])))
    (is (= 999999 (get-in race [:race/source :source/event-id])))))

(deftest list-returns-onboarded-races
  (let [handler (test-handler)]
    (is (= [] (body (handler {:request-method :get :uri "/api/admin/races"}))))
    (post-race handler (dto {}))
    (let [resp (handler {:request-method :get :uri "/api/admin/races"})
          races (body resp)]
      (is (= 200 (:status resp)))
      (is (= 1 (count races)))
      (is (= "test-2027" (:race/id (first races)))))))

(deftest duplicate-race-conflicts
  (let [handler (test-handler)]
    (is (= 201 (:status (post-race handler (dto {})))))
    (is (= 409 (:status (post-race handler (dto {})))))
    (is (= 409 (:status (post-race handler (dto {:race/id "other-2027"})))))))

(deftest invalid-race-is-rejected
  (let [handler (test-handler)
        resp (post-race handler (dto {:race/name nil}))]
    (is (= 400 (:status resp)))
    (is (= "invalid race" (:error (body resp))))))

(deftest onboard-without-finished-at
  (let [handler (test-handler)
        resp (post-race handler (dissoc (dto {}) :race/finished-at))]
    (is (= 201 (:status resp)))
    (is (nil? (:race/finished-at (body resp))))))

(deftest onboard-with-null-finished-at
  (let [handler (test-handler)
        resp (post-race handler (assoc (dto {}) :race/finished-at nil))]
    (is (= 201 (:status resp)))
    (is (nil? (:race/finished-at (body resp))))))

(deftest invalid-json-is-rejected
  (let [handler (test-handler)
        resp (handler {:request-method :post
                       :uri "/api/admin/races"
                       :headers {"content-type" "application/json"}
                       :body (ByteArrayInputStream. (.getBytes "not json" "UTF-8"))})]
    (is (= 400 (:status resp)))))
