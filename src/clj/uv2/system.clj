(ns uv2.system
  (:require [donut.system :as ds]
            [uv2.http :as http]))

(defn system [cfg]
  {::ds/defs
   {:http
    {:server
     {::ds/start (fn [_] (http/start-server (:server cfg)))
      ::ds/stop (fn [{:keys [::ds/instance]}]
                  (http/stop-server instance))}}}})
