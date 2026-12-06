(ns uv2.units.admin.component
  (:require [re-frame.core :as rf]
            [uv2.interop.format :as format]
            [uv2.units.admin.model :as model]
            [uv2.units.admin.view :as view]))

(defn- on-change [field e]
  (rf/dispatch [:uv2.core/admin-form-changed field (.. e -target -value)]))

(defn- on-submit [e]
  (.preventDefault e)
  (rf/dispatch [:uv2.core/admin-onboard]))

(defn- on-url-change [e]
  (rf/dispatch [:uv2.core/admin-import-url-changed (.. e -target -value)]))

(defn- on-import [e]
  (.preventDefault e)
  (rf/dispatch [:uv2.core/admin-import-url]))

(defn- on-activate [id]
  (rf/dispatch [:uv2.core/admin-action id "activate"]))

(defn- on-stop [id]
  (rf/dispatch [:uv2.core/admin-action id "stop"]))

(defn- on-reset [id]
  (rf/dispatch [:uv2.core/admin-action id "reset"]))

(defn page []
  (let [races @(rf/subscribe [:uv2.core/admin-races])
        loading? @(rf/subscribe [:uv2.core/admin-races-loading?])
        error @(rf/subscribe [:uv2.core/admin-races-error])
        form @(rf/subscribe [:uv2.core/admin-form])
        form-errors @(rf/subscribe [:uv2.core/admin-form-errors])
        submit @(rf/subscribe [:uv2.core/admin-submit])
        action @(rf/subscribe [:uv2.core/admin-action])
        import-url @(rf/subscribe [:uv2.core/admin-import-url])
        import @(rf/subscribe [:uv2.core/admin-import])]
    (view/admin-view
     (assoc (model/page-data races format/date (.now js/Date))
            :loading? loading?
            :error error
            :form form
            :form-errors form-errors
            :submit submit
            :action action
            :import-url import-url
            :import import
            :on-change on-change
            :on-submit on-submit
            :on-url-change on-url-change
            :on-import on-import
            :on-activate on-activate
            :on-stop on-stop
            :on-reset on-reset))))
