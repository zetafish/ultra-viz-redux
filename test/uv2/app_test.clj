(ns uv2.app-test
  (:require [clojure.test :refer [deftest is]]
            [donut.system :as ds]
            [jsonista.core :as json]
            [uv2.config :as config]
            [uv2.db]
            [uv2.http :as http]
            [uv2.system :as system]))

(defn- body [resp]
  (json/read-value (:body resp) json/keyword-keys-object-mapper))

(deftest health-endpoint
  (let [resp (http/handler {:request-method :get :uri "/api/health"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= "ok" (:status body)))))

(deftest events-endpoint
  (let [resp (http/handler {:request-method :get :uri "/api/events"})
        body (body resp)
        ids (mapv :event/id body)]
    (is (= 200 (:status resp)))
    (is (= 5 (count body)))
    (is (= "event/sittard-2026" (first ids)))
    (is (= "event/sittard-2022" (last ids)))))

(deftest standings-endpoint
  (let [resp (http/handler {:request-method :get
                            :uri "/api/races/sittard-2024/standings"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= 8 (count body)))
    (is (= 1 (:standing/position (first body))))
    (is (every? (fn [r]
                  (and (string? (:runner/id r))
                       (string? (:runner/name r))
                       (int? (:standing/laps r))
                       (number? (:standing/km r))
                       (pos-int? (:standing/time-seconds r))
                       (pos-int? (:standing/avg-pace-s-per-km r))
                       (pos-int? (:standing/last-lap-seconds r))))
                body))))

(deftest standings-unknown-event
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/nope/standings"})))))

(deftest runner-endpoint
  (let [resp (http/handler {:request-method :get
                            :uri "/api/races/sittard-2024/standings/anna-de-vries"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= "Anna de Vries" (:runner/name body)))
    (is (= 1 (:standing/position body)))))

(deftest runner-unknown
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/sittard-2024/standings/nope"}))))
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/nope/standings/anna-de-vries"})))))

(deftest config-reads
  (is (pos-int? (get-in (config/read-config) [:server :port]))))

(deftest system-lifecycle
  (let [sys (ds/start (system/system {:server {:port 0}}))]
    (is (some? sys))
    (ds/stop sys)))
