(ns uv2.units.admin.component
  (:require [re-frame.core :as rf]
            [uv2.interop.format :as format]
            [uv2.units.admin.model :as model]
            [uv2.units.admin.view :as view]))

(defn page []
  (let [races @(rf/subscribe [:uv2.core/admin-races])
        loading? @(rf/subscribe [:uv2.core/admin-races-loading?])
        error @(rf/subscribe [:uv2.core/admin-races-error])]
    (view/admin-view
     (assoc (model/page-data races format/date)
            :loading? loading?
            :error error))))
