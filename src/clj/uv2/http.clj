(ns uv2.http
  (:require [muuntaja.middleware :as muuntaja]
            [org.httpkit.server :as http]
            [reitit.ring :as ring]
            [ring.middleware.content-type :refer [wrap-content-type]]
            [ring.middleware.resource :refer [wrap-resource]]
            [ring.util.response :as response]
            [uv2.app.catalog :as catalog]
            [uv2.schema :as schema]))

(defn health [_]
  (response/response {:status "ok" :service schema/service-name}))

(defn events [_]
  (response/response (catalog/list-events)))

(def handler
  (-> (ring/ring-handler
       (ring/router
        [["/api/health" {:get health}]
         ["/api/events" {:get events}]]))
      (muuntaja/wrap-format)
      (wrap-resource "public")
      (wrap-content-type)))

(defn start-server [{:keys [port]}]
  (http/run-server handler {:port port :join? false :legacy-return-value? false}))

(defn stop-server [server]
  (http/server-stop! server))
