(ns uv2.shared-test
  (:require [clojure.test :refer [deftest is]]
            [donut.system :as ds]
            [uv2.config :as config]
            [uv2.db]
            [uv2.http :as http]
            [uv2.shared :as shared]
            [uv2.system :as system]))

(deftest service-name
  (is (= "uv2" shared/service-name)))

(deftest event-schema
  (is (shared/valid-event? {:id (random-uuid)
                            :race-id (random-uuid)
                            :sequence 1
                            :type :split
                            :occurred-at (java.util.Date.)
                            :payload {}}))
  (is (not (shared/valid-event? {:id (random-uuid)}))))

(deftest health-endpoint
  (let [resp (http/handler {:request-method :get :uri "/api/health"})]
    (is (= 200 (:status resp)))
    (is (= "ok" (get-in resp [:body :status])))))

(deftest config-reads
  (is (pos-int? (get-in (config/read-config) [:server :port]))))

(deftest system-lifecycle
  (let [sys (ds/start (system/system {:server {:port 0}}))]
    (is (some? sys))
    (ds/stop sys)))
