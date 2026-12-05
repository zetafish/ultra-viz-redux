(ns uv2.core
  (:require [reagent.dom :as rdom]
            [re-frame.core :as rf]
            [reitit.frontend :as rtf]
            [reitit.frontend.easy :as rfe]
            [uv2.routes :as routes]
            [uv2.units.home.component :as home]
            [uv2.units.race.component :as race]))

(def ^:private api-base
  (if (= "9631" (.-port js/window.location))
    "http://localhost:3999"
    ""))

(defonce router
  (rtf/router routes/routes))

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

(defn- on-navigate [match]
  (rf/dispatch [::navigated match]))

(rf/reg-event-db ::initialize
  (fn [_ _] {:ready? true :loading? true}))

(rf/reg-event-db ::navigated
  (fn [db [_ match]]
    (assoc db :route
           (when match
             {:name (get-in match [:data :name])
              :params (:path-params match)}))))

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
(rf/reg-sub ::route (fn [db _] (:route db)))

(defn- root []
  (let [route @(rf/subscribe [::route])]
    [:main {:style {:padding "2rem" :max-width "48rem" :margin "0 auto"}}
     (case (:name route)
       :uv2.routes/race [race/page (get-in route [:params :event-id])]
       [home/page])]))

(defn ^:dev/after-load mount-root []
  (rdom/render [root] (.getElementById js/document "app")))

(defn init []
  (rf/dispatch-sync [::initialize])
  (rf/dispatch [::load-events])
  (rfe/start! router on-navigate {:use-fragment true})
  (mount-root))
