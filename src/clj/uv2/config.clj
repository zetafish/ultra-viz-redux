(ns uv2.config
  (:require [aero.core :as aero]
            [clojure.java.io :as io]))

(defn read-config
  ([] (read-config :default))
  ([profile]
   (aero/read-config (io/resource "config.edn") {:profile profile})))
