(ns uv2.units.home.component
  (:require [re-frame.core :as rf]
            [uv2.interop.format :as format]
            [uv2.units.home.model :as model]
            [uv2.units.home.view :as view]))

(defn page []
  (let [races @(rf/subscribe [:uv2.core/races])
        loading? @(rf/subscribe [:uv2.core/races-loading?])
        error @(rf/subscribe [:uv2.core/races-error])
        data (model/page-data races format/date)]
    (view/home-view (assoc data :loading? loading? :error error))))
