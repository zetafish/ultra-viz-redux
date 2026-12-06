(ns uv2.http
  (:require [muuntaja.middleware :as muuntaja]
            [org.httpkit.server :as http]
            [reitit.ring :as ring]
            [ring.middleware.content-type :refer [wrap-content-type]]
            [ring.middleware.resource :refer [wrap-resource]]
            [ring.util.response :as response]
            [uv2.app.catalog :as catalog]
            [uv2.app.standings :as standings]
            [uv2.model.event :as event]
            [uv2.schema :as schema]))

(defn health [_]
  (response/response {:status "ok" :service schema/service-name}))

(defn events [_]
  (response/response (catalog/list-events)))

(defn race-standings [{{:keys [event-id]} :path-params}]
  (if (event/find-event (catalog/list-events) event-id)
    (response/response (standings/fake-standings event-id))
    (response/not-found {:error "event not found"})))

(defn race-runner [{{:keys [event-id runner-id]} :path-params}]
  (if-not (event/find-event (catalog/list-events) event-id)
    (response/not-found {:error "event not found"})
    (if-let [runner (standings/fake-runner event-id runner-id)]
      (response/response runner)
      (response/not-found {:error "runner not found"}))))

(def ^:private cors-headers
  {"Access-Control-Allow-Origin" "*"
   "Access-Control-Allow-Methods" "GET, OPTIONS"
   "Access-Control-Allow-Headers" "Content-Type, Accept"})

(defn- wrap-cors [handler]
  (fn [req]
    (let [resp (if (= :options (:request-method req))
                 (response/response "")
                 (handler req))]
      (reduce-kv response/header resp cors-headers))))

(def handler
  (-> (ring/ring-handler
       (ring/router
        [["/api/health" {:get health}]
         ["/api/events" {:get events}]
         ["/api/races/:event-id/standings" {:get race-standings}]
         ["/api/races/:event-id/standings/:runner-id" {:get race-runner}]]))
      (muuntaja/wrap-format)
      (wrap-resource "public")
      (wrap-content-type)
      (wrap-cors)))

(defn start-server [{:keys [port]}]
  (http/run-server #(handler %) {:port port :join? false :legacy-return-value? false}))

(defn stop-server [server]
  (http/server-stop! server))
