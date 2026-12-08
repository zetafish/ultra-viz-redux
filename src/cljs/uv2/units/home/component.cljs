(ns uv2.units.home.component
  (:require [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.home.model :as model]
            [uv2.units.home.view :as view]))

(defn page []
  (r/with-let [filters (r/atom {:format nil :length nil})]
    (let [races @(rf/subscribe [:uv2.core/races])
          loading? @(rf/subscribe [:uv2.core/races-loading?])
          error @(rf/subscribe [:uv2.core/races-error])
          data (model/page-data races
                                #(rfe/href :uv2.routes/race {:event-id %})
                                format/date)
          state @filters]
      (view/home-view
       {:rows (model/filter-rows (:rows data) state)
        :loading? loading?
        :error error
        :filter state
        :formats (model/format-options (:rows data))
        :lengths (model/length-options (:rows data) (:format state))
        :on-format (fn [format] (reset! filters {:format format :length nil}))
        :on-length (fn [length] (swap! filters assoc :length length))}))))
