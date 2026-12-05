(ns uv2.http
  (:require [org.httpkit.server :as http]
            [reitit.ring :as ring]
            [ring.middleware.content-type :refer [wrap-content-type]]
            [ring.middleware.resource :refer [wrap-resource]]
            [ring.util.response :as response]
            [uv2.shared :as shared]))

(defn health [_]
  (response/response {:status "ok" :service shared/service-name}))

(def handler
  (-> (ring/ring-handler
       (ring/router
        [["/api/health" {:get health}]]))
      (wrap-resource "public")
      (wrap-content-type)))

(defn start-server [{:keys [port]}]
  (http/run-server handler {:port port :join? false :legacy-return-value? false}))

(defn stop-server [server]
  (http/server-stop! server))
