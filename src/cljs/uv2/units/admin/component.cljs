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

(defn- on-edit [id]
  (rf/dispatch [:uv2.core/admin-edit-start id]))

(defn- on-delete [id]
  (rf/dispatch [:uv2.core/admin-delete-start id]))

(defn- on-delete-input [e]
  (rf/dispatch [:uv2.core/admin-delete-input-changed (.. e -target -value)]))

(defn- on-delete-confirm [e]
  (.preventDefault e)
  (rf/dispatch [:uv2.core/admin-delete-confirm]))

(defn- on-delete-cancel []
  (rf/dispatch [:uv2.core/admin-delete-cancelled]))

(defn- on-edit-change [field e]
  (rf/dispatch [:uv2.core/admin-edit-changed field (.. e -target -value)]))

(defn- on-edit-submit [e]
  (.preventDefault e)
  (rf/dispatch [:uv2.core/admin-edit-submit]))

(defn- on-edit-cancel []
  (rf/dispatch [:uv2.core/admin-edit-cancelled]))

(defn page []
  (let [races @(rf/subscribe [:uv2.core/admin-races])
        loading? @(rf/subscribe [:uv2.core/admin-races-loading?])
        error @(rf/subscribe [:uv2.core/admin-races-error])
        base-form @(rf/subscribe [:uv2.core/admin-form])
        base-form-errors @(rf/subscribe [:uv2.core/admin-form-errors])
        base-submit @(rf/subscribe [:uv2.core/admin-submit])
        action @(rf/subscribe [:uv2.core/admin-action])
        import-url @(rf/subscribe [:uv2.core/admin-import-url])
        import @(rf/subscribe [:uv2.core/admin-import])
        edit @(rf/subscribe [:uv2.core/admin-edit])
        delete @(rf/subscribe [:uv2.core/admin-delete])
        form (if edit (:form edit) base-form)
        form-errors (if edit (:errors edit) base-form-errors)
        submit (if edit (:submit edit) base-submit)
        form-change (if edit on-edit-change on-change)
        form-submit (if edit on-edit-submit on-submit)]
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
            :edit edit
            :on-change form-change
            :on-submit form-submit
            :on-url-change on-url-change
            :on-import on-import
            :on-activate on-activate
            :on-stop on-stop
            :on-reset on-reset
            :on-edit on-edit
            :delete delete
            :on-delete on-delete
            :on-delete-change on-delete-input
            :on-delete-confirm on-delete-confirm
            :on-delete-cancel on-delete-cancel
            :on-edit-change on-edit-change
            :on-edit-submit on-edit-submit
            :on-edit-cancel on-edit-cancel))))
