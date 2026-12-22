(ns uv2.units.home.component
  (:require [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.home.model :as model]
            [uv2.units.home.view :as view]))

(def ^:private filter-key "uv2.home.filter")
(def ^:private formats #{:timed :byu :distance})

(defn- stored-filter []
  (try
    (let [raw (js/localStorage.getItem filter-key)
          parsed (when raw
                   (js->clj (js/JSON.parse raw) :keywordize-keys true))
          format (keyword (:format parsed))
          length (:length parsed)]
      {:format (when (contains? formats format) format)
       :length (when (and (number? length) (pos? length)) (int length))})
    (catch :default _ {:format nil :length nil})))

(defn- store-filter! [filters]
  (try
    (js/localStorage.setItem
     filter-key
     (js/JSON.stringify
      (clj->js {:format (some-> (:format filters) name)
                :length (:length filters)})))
    (catch :default _ nil)))

(defn page []
  (r/with-let [filters (r/atom (stored-filter))]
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
        :on-format (fn [format]
                     (let [next {:format format :length nil}]
                       (reset! filters next)
                       (store-filter! next)))
        :on-length (fn [length]
                     (let [next (assoc state :length length)]
                       (reset! filters next)
                       (store-filter! next)))}))))
