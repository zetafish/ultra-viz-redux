(ns uv2.system
  (:require [donut.system :as ds]
            [nrepl.server :as nrepl]
            [uv2.adapters.store.race :as race-store]
            [uv2.adapters.store.snapshot :as snapshot-store]
            [uv2.db :as db]
            [uv2.http :as http]))

(defn- defs [cfg database?]
  (cond-> {:race-store
           {:store
            (if database?
              {::ds/start (fn [{:keys [datasource]}]
                            (race-store/pg datasource))
               :datasource (ds/ref [:db :datasource])}
              {::ds/start (fn [_] (race-store/memory))})}

           :snapshot-store
           {:store
            (if database?
              {::ds/start (fn [{:keys [datasource]}]
                            (snapshot-store/pg datasource))
               :datasource (ds/ref [:db :datasource])}
              {::ds/start (fn [_] (snapshot-store/memory))})}

           :http
           {:server
            {::ds/start (fn [{:keys [race-store snapshot-store]}]
                          (http/start-server
                           (assoc (:server cfg)
                                  :handler (http/make-handler
                                            {:race-store race-store
                                             :snapshot-store snapshot-store}))))
             ::ds/stop (fn [{:keys [::ds/instance]}]
                         (http/stop-server instance))
             :race-store (ds/ref [:race-store :store])
             :snapshot-store (ds/ref [:snapshot-store :store])}}

           :nrepl
           {:server
            {::ds/start (fn [_]
                          (when-let [port (get-in cfg [:nrepl :port])]
                            (nrepl/start-server :bind (get-in cfg [:nrepl :bind] "127.0.0.1")
                                                :port port)))
             ::ds/stop (fn [{:keys [::ds/instance]}]
                         (when instance
                           (nrepl/stop-server instance)))}}}

    database?
    (assoc :db
           {:datasource
            {::ds/start (fn [_] (db/pool (:database cfg)))
             ::ds/stop (fn [{:keys [::ds/instance]}]
                         (.close ^java.io.Closeable instance))}})))

(defn system [cfg]
  {::ds/defs (defs cfg (some? (:database cfg)))})
