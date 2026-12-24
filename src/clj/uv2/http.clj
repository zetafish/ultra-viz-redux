(ns uv2.http
  (:require [malli.core :as m]
            [muuntaja.middleware :as muuntaja]
            [org.httpkit.server :as http]
            [reitit.ring :as ring]
            [ring.middleware.content-type :refer [wrap-content-type]]
            [ring.middleware.resource :refer [wrap-resource]]
            [ring.util.response :as response]
            [uv2.adapters.source.corredors :as corredors]
            [uv2.adapters.source.korido :as korido]
            [uv2.adapters.source.raceresult :as raceresult]
            [uv2.adapters.standings.fake :as fixtures]
            [uv2.adapters.store.race :as race-store]
            [uv2.adapters.store.snapshot :as snapshot-store]
            [uv2.app.catalog :as catalog]
            [uv2.app.onboarding :as onboarding]
            [uv2.app.races :as races]
            [uv2.app.standings :as standings]
            [uv2.model.event :as event]
            [uv2.model.format :as fmt]
            [uv2.ports.snapshot-store :as snapshots]
            [uv2.ports.source :as source]
            [uv2.schema :as schema]))

(defn health [_]
  (response/response {:status "ok" :service schema/service-name}))

(defn events [_]
  (response/response (catalog/list-events)))

(defn- snapshot-standings [snapshot-store race]
  (standings/standings-from-snapshot
   (snapshots/get-snapshot snapshot-store
                           (:race/id race)
                           (:race/epoch race))
   {:shared-positions?
    (fmt/shared-positions? (get-in race [:race/rules :rules/format]))}))

(defn- race-standings [race-store snapshot-store
                       {{:keys [event-id]} :path-params}]
  (if-let [race (races/find-by-slug race-store event-id)]
    (response/response (snapshot-standings snapshot-store race))
    (if (event/find-event (catalog/list-events) event-id)
      (response/response (fixtures/fake-standings event-id))
      (response/not-found {:error "event not found"}))))

(defn- race-runner [race-store snapshot-store
                    {{:keys [event-id runner-id]} :path-params}]
  (if-let [race (races/find-by-slug race-store event-id)]
    (if-let [runner (standings/find-standing
                     (snapshot-standings snapshot-store race)
                     runner-id)]
      (response/response runner)
      (response/not-found {:error "runner not found"}))
    (if-not (event/find-event (catalog/list-events) event-id)
      (response/not-found {:error "event not found"})
      (if-let [runner (fixtures/fake-runner event-id runner-id)]
        (response/response runner)
        (response/not-found {:error "runner not found"})))))

(defn- list-races [store _]
  (response/response (races/list! store)))

(defn- admin-onboard [store req]
  (let [dto (:body-params req)]
    (if (empty? dto)
      (response/bad-request {:error "invalid JSON body"})
      (try
        (-> (races/onboard! store dto)
            response/response
            (response/status 201))
        (catch clojure.lang.ExceptionInfo e
          (case (:type (ex-data e))
            :invalid (response/bad-request
                      {:error "invalid race"
                       :details (pr-str (:explain (ex-data e)))})
            :conflict (-> (response/response {:error "race already exists"})
                          (response/status 409))
            (throw e)))))))

(defn- admin-prefill [fetch-metadata req]
  (let [body (:body-params req)]
    (if-let [explain (m/explain schema/PrefillRequest body)]
      (response/bad-request {:error "invalid prefill request"
                             :details (pr-str explain)})
      (try
        (response/response (onboarding/prefill fetch-metadata (:url body)))
        (catch clojure.lang.ExceptionInfo e
          (if (= :invalid-url (:type (ex-data e)))
            (response/bad-request {:error "invalid source URL"})
            (-> (response/response {:error "could not fetch race details"})
                (response/status 502))))
        (catch Exception _
          (-> (response/response {:error "could not fetch race details"})
              (response/status 502)))))))

(defn- parse-id [s]
  (try
    (Long/parseLong (str s))
    (catch Exception _ nil)))

(defn- not-found-race [_]
  (response/not-found {:error "race not found"}))

(defn- admin-activate [store snapshot-store make-source req]
  (if-let [id (parse-id (get-in req [:path-params :id]))]
    (try
      (response/response
       (races/activate! store snapshot-store make-source id (java.util.Date.)))
      (catch clojure.lang.ExceptionInfo e
        (if (= :not-found (:type (ex-data e)))
          (not-found-race req)
          (throw e))))
    (not-found-race req)))

(defn- admin-stop [store req]
  (if-let [id (parse-id (get-in req [:path-params :id]))]
    (try
      (response/response (races/stop! store id))
      (catch clojure.lang.ExceptionInfo e
        (if (= :not-found (:type (ex-data e)))
          (not-found-race req)
          (throw e))))
    (not-found-race req)))

(defn- admin-delete [store snapshot-store req]
  (if-let [id (parse-id (get-in req [:path-params :id]))]
    (try
      (response/response (races/delete-race! store snapshot-store id))
      (catch clojure.lang.ExceptionInfo e
        (if (= :not-found (:type (ex-data e)))
          (not-found-race req)
          (throw e))))
    (not-found-race req)))

(defn- admin-edit-race [store req]
  (if-let [id (parse-id (get-in req [:path-params :id]))]
    (try
      (response/response (races/edit-race! store id (:body-params req)))
      (catch clojure.lang.ExceptionInfo e
        (case (:type (ex-data e))
          :invalid (response/bad-request
                    {:error "invalid race"
                     :details (pr-str (:explain (ex-data e)))})
          :conflict (-> (response/response
                         {:error (case (:reason (ex-data e))
                                   :duplicate-source
                                   "source already belongs to another race"
                                   :duplicate-slug
                                   "slug already belongs to another race"
                                   "reset the race before editing it")})
                        (response/status 409))
          :not-found (not-found-race req)
          (throw e))))
    (not-found-race req)))

(defn- admin-reset [store req]
  (if-let [id (parse-id (get-in req [:path-params :id]))]
    (try
      (response/response (races/reset-race! store id))
      (catch clojure.lang.ExceptionInfo e
        (if (= :not-found (:type (ex-data e)))
          (not-found-race req)
          (throw e))))
    (not-found-race req)))

(def ^:private cors-headers
  {"Access-Control-Allow-Origin" "*"
   "Access-Control-Allow-Methods" "GET, POST, PUT, DELETE, OPTIONS"
   "Access-Control-Allow-Headers" "Content-Type, Accept"})

(defn- wrap-cors [handler]
  (fn [req]
    (let [resp (if (= :options (:request-method req))
                 (response/response "")
                 (handler req))]
      (reduce-kv response/header resp cors-headers))))

(defn- not-found [_]
  (response/not-found {:error "not found"}))

(defn- default-prefill-metadata [parsed]
  (case (:source parsed)
    :corredors (corredors/fetch-prefill-metadata parsed)
    :korido (korido/fetch-prefill-metadata parsed)
    (raceresult/fetch-prefill-metadata parsed)))

(defn make-handler [{:keys [race-store snapshot-store make-source fetch-metadata]
                     :or {snapshot-store (snapshot-store/memory)
                          make-source source/create
                          fetch-metadata default-prefill-metadata}}]
  (-> (ring/ring-handler
       (ring/router
        [["/api/health" {:get health}]
         ["/api/events" {:get events}]
         ["/api/races" {:get (partial list-races race-store)}]
         ["/api/races/:event-id/standings"
          {:get (partial race-standings race-store snapshot-store)}]
         ["/api/races/:event-id/standings/:runner-id"
          {:get (partial race-runner race-store snapshot-store)}]
         ["/api/admin/races" {:get (partial list-races race-store)
                              :post (partial admin-onboard race-store)}]
         ["/api/admin/races/prefill"
          {:post (partial admin-prefill fetch-metadata)}]
         ["/api/admin/races/:id/activate"
          {:post (partial admin-activate race-store snapshot-store make-source)}]
         ["/api/admin/races/:id/source"
          {:put (partial admin-edit-race race-store)}]
         ["/api/admin/races/:id/stop"
          {:post (partial admin-stop race-store)}]
         ["/api/admin/races/:id/reset"
          {:post (partial admin-reset race-store)}]
         ["/api/admin/races/:id/delete"
          {:delete (partial admin-delete race-store snapshot-store)}]])
       not-found)
      (muuntaja/wrap-format)
      (wrap-resource "public")
      (wrap-content-type)
      (wrap-cors)
      (muuntaja/wrap-exception)))

(def handler
  (make-handler {:race-store (race-store/memory)}))

(defn start-server [{:keys [port handler]}]
  (http/run-server #((or handler (make-handler {:race-store (race-store/memory)})) %)
                   {:port port :join? false :legacy-return-value? false}))

(defn stop-server [server]
  (http/server-stop! server))
