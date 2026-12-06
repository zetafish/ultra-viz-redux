(ns uv2.config
  (:require [aero.core :as aero]))

(defn read-config
  ([] (read-config :default))
  ([profile]
   (aero/read-config (or (System/getenv "CONFIG_FILE") "config.edn")
                     {:profile profile})))
