(ns uv2.units.race.component
  (:require [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.units.race.model :as model]
            [uv2.units.race.view :as view]))

(def ^:private mode-key "uv2.race.view-mode")
(def ^:private modes #{:ranking :pace})
(def ^:private bucket-key "uv2.race.bucket-mode")
(def ^:private bucket-modes #{:own-median :field-median :margin})

(defn- stored-mode []
  (try
    (let [mode (keyword (js/localStorage.getItem mode-key))]
      (if (contains? modes mode) mode :ranking))
    (catch :default _ :ranking)))

(defn- store-mode! [mode]
  (try
    (js/localStorage.setItem mode-key (name mode))
    (catch :default _ nil)))

(defn- stored-bucket-mode []
  (try
    (let [bucket (keyword (js/localStorage.getItem bucket-key))]
      (cond
        (contains? bucket-modes bucket) bucket
        (= :absolute bucket) :field-median
        :else :own-median))
    (catch :default _ :own-median)))

(defn- store-bucket-mode! [bucket]
  (try
    (js/localStorage.setItem bucket-key (name bucket))
    (catch :default _ nil)))

(defn- with-href [slug row]
  (assoc row :href (rfe/href :uv2.routes/runner
                             {:event-id slug :runner-id (:id row)})))

(defn page [slug]
  (r/with-let [mode (r/atom (stored-mode))
               bucket-mode (r/atom (stored-bucket-mode))]
    (let [races @(rf/subscribe [:uv2.core/races])
          events @(rf/subscribe [:uv2.core/events])
          loading? (or @(rf/subscribe [:uv2.core/races-loading?])
                       @(rf/subscribe [:uv2.core/loading?]))
          standings @(rf/subscribe [:uv2.core/standings slug])]
      (view/race-view
       {:home-href (rfe/href :uv2.routes/home)
        :event (model/page-data races events slug format/date)
        :loading? loading?
        :standings (if standings
                     {:loading? (:loading? standings)
                      :error (:error standings)
                      :rows (mapv (partial with-href slug)
                                  (model/table-rows (:data standings)))}
                     {:loading? true})
        :mode @mode
        :on-mode (fn [m]
                   (reset! mode m)
                   (store-mode! m))
        :bucket-mode @bucket-mode
        :on-bucket-mode (fn [b]
                          (reset! bucket-mode b)
                          (store-bucket-mode! b))}))))
