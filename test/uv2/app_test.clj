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
        body (body resp)
        leader (first body)]
    (is (= 200 (:status resp)))
    (is (= 105 (count body)))
    (is (= 1 (:standing/position leader)))
    (is (= "119" (:runner/id leader)))
    (is (= "Tibor Erős" (:runner/name leader)))
    (is (= 128 (:standing/laps leader)))
    (is (= 260.535 (:standing/km leader)))
    (is (= 85957 (:standing/time-seconds leader)))
    (is (= 330 (:standing/avg-pace-s-per-km leader)))
    (is (= 823 (:standing/rest-m leader)))
    (is (= 1034 (:standing/last-lap-seconds leader)))
    (is (= 128 (count (:standing/lap-seconds leader))))
    (is (= 1034 (last (:standing/lap-seconds leader))))
    (is (every? pos-int? (:standing/lap-seconds leader)))
    (is (= 128 (count (:standing/lap-paces leader))))
    (is (= 287 (first (:standing/lap-paces leader))))
    (is (= 509 (last (:standing/lap-paces leader))))
    (is (every? (fn [r]
                  (and (string? (:runner/id r))
                       (string? (:runner/name r))
                       (string? (:runner/bib r))
                       (int? (:standing/laps r))
                       (number? (:standing/km r))
                       (pos-int? (:standing/time-seconds r))
                       (pos-int? (:standing/avg-pace-s-per-km r))
                       (pos-int? (:standing/last-lap-seconds r))
                       (seq (:standing/lap-seconds r))
                       (every? pos-int? (:standing/lap-seconds r))
                       (seq (:standing/lap-paces r))
                       (every? pos-int? (:standing/lap-paces r))))
                body))))

(deftest standings-per-event
  (let [body (body (http/handler {:request-method :get
                                  :uri "/api/races/sittard-2022/standings"}))
        leader (first body)]
    (is (= 32 (count body)))
    (is (= "Daniel Hawkins" (:runner/name leader)))
    (is (= 255.65 (:standing/km leader)))
    (is (= 336 (:standing/avg-pace-s-per-km leader))))
  (let [body (body (http/handler {:request-method :get
                                  :uri "/api/races/sittard-2026/standings"}))
        leader (first body)]
    (is (= 116 (count body)))
    (is (= "Andrii Tkachuk" (:runner/name leader)))
    (is (= 266.22 (:standing/km leader)))
    (is (= 322 (:standing/avg-pace-s-per-km leader)))))

(deftest standings-unknown-event
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/nope/standings"})))))

(deftest runner-endpoint
  (let [resp (http/handler {:request-method :get
                            :uri "/api/races/sittard-2024/standings/119"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= "Tibor Erős" (:runner/name body)))
    (is (= 1 (:standing/position body)))))

(deftest runner-unknown
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/sittard-2024/standings/nope"}))))
  (is (= 404 (:status (http/handler {:request-method :get
                                     :uri "/api/races/nope/standings/119"})))))

(deftest unknown-api-route
  (let [resp (http/handler {:request-method :get :uri "/api/nope"})]
    (is (= 404 (:status resp)))
    (is (= "not found" (:error (body resp))))))

(deftest config-reads
  (is (pos-int? (get-in (config/read-config) [:server :port]))))

(deftest system-lifecycle
  (let [sys (ds/start (system/system {:server {:port 0}}))]
    (is (some? sys))
    (ds/stop sys)))
