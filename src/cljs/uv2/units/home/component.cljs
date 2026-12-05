(ns uv2.units.home.component
  (:require [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.home.model :as model]
            [uv2.units.home.view :as view]))

(defn page []
  (let [events @(rf/subscribe [:uv2.core/events])
        loading? @(rf/subscribe [:uv2.core/loading?])
        error @(rf/subscribe [:uv2.core/error])
        data (model/page-data events
                              #(rfe/href :uv2.routes/race {:event-id %})
                              format/date)]
    (view/home-view (assoc data :loading? loading? :error error))))
