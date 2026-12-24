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
          length (:length parsed)
          countries (vec (filter #(and (string? %) (not (empty? %)))
                                 (:countries parsed)))]
      {:format (when (contains? formats format) format)
       :length (when (and (number? length) (pos? length)) (int length))
       :countries countries})
    (catch :default _ {:format nil :length nil :countries []})))

(defn- store-filter! [filters]
  (try
    (js/localStorage.setItem
     filter-key
     (js/JSON.stringify
      (clj->js {:format (some-> (:format filters) name)
                :length (:length filters)
                :countries (vec (:countries filters))})))
    (catch :default _ nil)))

(defn- close-countries! [country-open?]
  (reset! country-open? false))

(defn page []
  (r/with-let [filters (r/atom (stored-filter))
               country-open? (r/atom false)]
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
        :types (model/type-options (:rows data))
        :countries (model/country-options (:rows data))
        :on-type (fn [value]
                   (let [next (if (or (nil? value)
                                      (and (= (:format state) (:format value))
                                           (= (:length state) (:length value))))
                                {:format nil :length nil
                                 :countries (:countries state)}
                                (assoc value :countries (:countries state)))]
                     (reset! filters next)
                     (store-filter! next)))
        :on-toggle-country
        (fn [code]
          (let [selected (vec (:countries state))
                next-countries (if (some #(= code %) selected)
                                 (vec (remove #(= code %) selected))
                                 (conj selected code))
                next (assoc state :countries next-countries)]
            (reset! filters next)
            (store-filter! next)))
        :on-clear-countries
        (fn []
          (let [next (assoc state :countries [])]
            (reset! filters next)
            (store-filter! next)))
        :country-open? @country-open?
        :on-toggle-countries #(swap! country-open? not)
        :on-close-countries #(close-countries! country-open?)}))))
