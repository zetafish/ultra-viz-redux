(ns uv2.system
  (:require [donut.system :as ds]
            [nrepl.server :as nrepl]
            [uv2.http :as http]))

(defn system [cfg]
  {::ds/defs
   {:http
    {:server
     {::ds/start (fn [_] (http/start-server (:server cfg)))
      ::ds/stop (fn [{:keys [::ds/instance]}]
                  (http/stop-server instance))}}
    :nrepl
    {:server
     {::ds/start (fn [_]
                   (when-let [port (get-in cfg [:nrepl :port])]
                     (nrepl/start-server :bind (get-in cfg [:nrepl :bind] "127.0.0.1")
                                         :port port)))
      ::ds/stop (fn [{:keys [::ds/instance]}]
                  (when instance
                    (nrepl/stop-server instance)))}}}})
