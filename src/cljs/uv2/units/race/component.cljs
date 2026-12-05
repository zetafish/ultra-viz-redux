(ns uv2.units.race.component
  (:require [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.race.model :as model]
            [uv2.units.race.view :as view]))

(defn page [slug]
  (let [events @(rf/subscribe [:uv2.core/events])
        loading? @(rf/subscribe [:uv2.core/loading?])]
    (view/race-view (rfe/href :uv2.routes/home)
                    (model/page-data events slug format/date)
                    loading?)))
