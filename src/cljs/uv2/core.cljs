(ns uv2.core
  (:require [reagent.dom :as rdom]
            [re-frame.core :as rf]
            [uv2.views :as views]))

(rf/reg-event-db ::initialize (fn [_ _] {:ready? true}))
(rf/reg-sub ::ready? (fn [db _] (:ready? db)))

(defn ^:dev/after-load mount-root []
  (rf/dispatch-sync [::initialize])
  (rdom/render [views/root] (.getElementById js/document "app")))

(defn init []
  (mount-root))
