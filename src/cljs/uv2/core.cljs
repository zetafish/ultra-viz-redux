(ns uv2.core
  (:require [reagent.dom :as rdom]
            [re-frame.core :as rf]
            [uv2.views :as views]))

(def ^:private api-base
  (if (= "9631" (.-port js/window.location))
    "http://localhost:3999"
    ""))

(defn- load-events! []
  (-> (js/fetch (str api-base "/api/events")
                #js {:headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (throw (js/Error. (str "HTTP " (.-status resp)))))))
      (.then (fn [data]
               (rf/dispatch [::events-loaded
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::events-failed (str err)])))))

(rf/reg-event-db ::initialize
  (fn [_ _] {:ready? true :loading? true}))

(rf/reg-event-fx ::load-events
  (fn [_ _]
    (load-events!)
    {}))

(rf/reg-event-db ::events-loaded
  (fn [db [_ events]]
    (assoc db :events events :loading? false :error nil)))

(rf/reg-event-db ::events-failed
  (fn [db [_ error]]
    (assoc db :error error :loading? false)))

(rf/reg-sub ::ready? (fn [db _] (:ready? db)))
(rf/reg-sub ::events (fn [db _] (:events db)))
(rf/reg-sub ::loading? (fn [db _] (:loading? db)))
(rf/reg-sub ::error (fn [db _] (:error db)))

(defn ^:dev/after-load mount-root []
  (rdom/render [views/root] (.getElementById js/document "app")))

(defn init []
  (rf/dispatch-sync [::initialize])
  (rf/dispatch [::load-events])
  (mount-root))
