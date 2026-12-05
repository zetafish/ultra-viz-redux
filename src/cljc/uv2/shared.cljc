(ns uv2.shared
  (:require [malli.core :as m]))

(def service-name "uv2")

(def event-schema
  [:map
   [:id :uuid]
   [:race-id :uuid]
   [:sequence :int]
   [:type :keyword]
   [:occurred-at [:fn inst?]]
   [:payload :map]])

(defn valid-event? [event]
  (m/validate event-schema event))
