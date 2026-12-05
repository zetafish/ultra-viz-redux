(ns uv2.main
  (:gen-class)
  (:require [donut.system :as ds]
            [uv2.config :as config]
            [uv2.system :as system]))

(defn -main [& _]
  (let [cfg (config/read-config)
        sys (ds/start (system/system cfg))]
    (.addShutdownHook (Runtime/getRuntime)
                      (Thread. ^Runnable (fn [] (ds/stop sys))))
    @(promise)))
