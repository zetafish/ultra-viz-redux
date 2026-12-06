(ns uv2.units.runner.component
  (:require [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.runner.model :as model]
            [uv2.units.runner.view :as view]))

(defn page [slug runner-id]
  (let [races @(rf/subscribe [:uv2.core/races])
        events @(rf/subscribe [:uv2.core/events])
        state @(rf/subscribe [:uv2.core/runner slug runner-id])]
    (view/runner-view
     {:race-href (rfe/href :uv2.routes/race {:event-id slug})
      :page (model/page-data races events slug (:data state) format/date)
      :state state})))
