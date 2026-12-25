(ns uv2.core
  (:require [reagent.dom :as rdom]
            [re-frame.core :as rf]
            [reitit.frontend :as rtf]
            [reitit.frontend.easy :as rfe]
            [uv2.routes :as routes]
            [uv2.theme :as theme]
            [uv2.units.admin.component :as admin]
            [uv2.units.admin.model :as admin-model]
            [uv2.units.home.component :as home]
            [uv2.units.race.component :as race]
            [uv2.units.runner.component :as runner]))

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

(defn- load-races! []
  (-> (js/fetch (str api-base "/api/races")
                #js {:headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (throw (js/Error. (str "HTTP " (.-status resp)))))))
      (.then (fn [data]
               (rf/dispatch [::races-loaded
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::races-failed (str err)])))))

(defn- load-standings! [slug]
  (-> (js/fetch (str api-base "/api/races/" (js/encodeURIComponent slug) "/standings")
                #js {:headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (throw (js/Error. (str "HTTP " (.-status resp)))))))
      (.then (fn [data]
               (rf/dispatch [::standings-loaded
                             slug
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::standings-failed slug (str err)])))))

(defn- load-runner! [[slug runner-id]]
  (-> (js/fetch (str api-base "/api/races/" (js/encodeURIComponent slug)
                     "/standings/" (js/encodeURIComponent runner-id))
                #js {:headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (throw (js/Error. (str "HTTP " (.-status resp)))))))
      (.then (fn [data]
               (rf/dispatch [::runner-loaded
                             slug
                             runner-id
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::runner-failed slug runner-id (str err)])))))

(defn- load-admin-races! [_]
  (-> (js/fetch (str api-base "/api/admin/races")
                #js {:headers #js {"Accept" "application/json"}
                     :cache "no-store"})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (throw (js/Error. (str "HTTP " (.-status resp)))))))
      (.then (fn [data]
               (rf/dispatch [::admin-races-loaded
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-races-failed (str err)])))))

(defn- import-race-url! [url]
  (-> (js/fetch (str api-base "/api/admin/races/prefill")
                #js {:method "POST"
                     :headers #js {"Content-Type" "application/json"
                                   "Accept" "application/json"}
                     :body (js/JSON.stringify #js {:url url})})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (-> (.json resp)
                     (.catch (fn [_] (js/Promise.resolve nil)))
                     (.then (fn [body]
                              (throw (js/Error.
                                      (or (some-> body .-error)
                                          (str "HTTP " (.-status resp)))))))))))
      (.then (fn [data]
               (rf/dispatch [::admin-imported
                             (js->clj data :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-import-failed
                              (or (.-message err) (str err))])))))

(defn- onboard-race! [dto]
  (-> (js/fetch (str api-base "/api/admin/races")
                #js {:method "POST"
                     :headers #js {"Content-Type" "application/json"
                                   "Accept" "application/json"}
                     :body (js/JSON.stringify
                            (clj->js (admin-model/json-ready dto)))})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (-> (.json resp)
                     (.catch (fn [_] (js/Promise.resolve nil)))
                     (.then (fn [body]
                              (throw (js/Error.
                                      (or (some-> body .-error)
                                          (str "HTTP " (.-status resp)))))))))))
      (.then (fn [race]
               (rf/dispatch [::admin-onboard-succeeded
                             (js->clj race :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-onboard-failed (str err)])))))

(defn- post-admin-action! [[id action]]
  (-> (js/fetch (str api-base "/api/admin/races/" id "/" action)
                #js {:method "POST"
                     :headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (-> (.json resp)
                     (.catch (fn [_] (js/Promise.resolve nil)))
                     (.then (fn [body]
                              (throw (js/Error.
                                      (or (some-> body .-error)
                                          (str "HTTP " (.-status resp)))))))))))
      (.then (fn [result]
               (rf/dispatch [::admin-action-succeeded
                             (js->clj result :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-action-failed
                              (or (.-message err) (str err))])))))

(defn- put-race-source! [[id dto]]
  (-> (js/fetch (str api-base "/api/admin/races/" id "/source")
                #js {:method "PUT"
                     :headers #js {"Content-Type" "application/json"
                                   "Accept" "application/json"}
                     :body (js/JSON.stringify
                            (clj->js (admin-model/json-ready dto)))})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (-> (.json resp)
                     (.catch (fn [_] (js/Promise.resolve nil)))
                     (.then (fn [body]
                              (throw (js/Error.
                                      (or (some-> body .-error)
                                          (str "HTTP " (.-status resp)))))))))))
      (.then (fn [result]
               (rf/dispatch [::admin-edit-succeeded
                             (js->clj result :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-edit-failed
                              (or (.-message err) (str err))])))))

(defn- delete-admin-race! [id]
  (-> (js/fetch (str api-base "/api/admin/races/" id "/delete")
                #js {:method "DELETE"
                     :headers #js {"Accept" "application/json"}})
      (.then (fn [resp]
               (if (.-ok resp)
                 (.json resp)
                 (-> (.json resp)
                     (.catch (fn [_] (js/Promise.resolve nil)))
                     (.then (fn [body]
                              (throw (js/Error.
                                      (or (some-> body .-error)
                                          (str "HTTP " (.-status resp)))))))))))
      (.then (fn [result]
               (rf/dispatch [::admin-delete-succeeded
                             (js->clj result :keywordize-keys true)])))
      (.catch (fn [err]
                (rf/dispatch [::admin-delete-failed
                              (or (.-message err) (str err))])))))

(defn- outcome-message [result]
  (case (:outcome result)
    "fetched" (str "Fetched " (:runners result) " runners, "
                   (:passings result) " passings. Poller not started yet.")
    "archived" "Fetched a finished race and archived it."
    "already-finished" "Race is already finished."
    "already-fetched" "Data already present. Poller not started yet."
    "already-activating" "Activation already in progress."
    "stopped" "Stopped. Data kept."
    "noop" (or (:message result) "Nothing to do.")
    "reset" "Reset to onboarded. Epoch bumped."
    "deleted" (str "Deleted " (get-in result [:race :race/name]) ".")
    "edited" "Race updated. Activate to fetch the new source."
    "error" (str "Activation failed: " (:message result))
    (str "Outcome: " (:outcome result))))

(defn- parse-t
  "Reads the pinned time cursor from a query string like \"?t=3600\"."
  [query]
  (try
    (let [raw (.get (js/URLSearchParams. query) "t")]
      (when raw
        (let [n (js/parseInt raw 10)]
          (when-not (js/isNaN n) n))))
    (catch :default _ nil)))

(defn- query-t
  "Reads the pinned time cursor from the URL. The router uses fragment history,
  so the query can live in the hash rather than `location.search`."
  []
  (or (parse-t js/window.location.search)
      (let [hash js/window.location.hash
            i (.indexOf hash "?")]
        (when (>= i 0)
          (parse-t (subs hash i))))))

(defn- on-navigate [match]
  (rf/dispatch [::navigated match])
  (let [name (get-in match [:data :name])
        params (:path-params match)]
    (case name
      :uv2.routes/race
      (do
        (rf/dispatch [::load-standings (:event-id params)])
        (rf/dispatch [::load-races]))
      :uv2.routes/runner
      (do
        (rf/dispatch [::load-standings (:event-id params)])
        (rf/dispatch [::load-runner (:event-id params) (:runner-id params)]))
      :uv2.routes/admin-races
      (rf/dispatch [::load-admin-races])
      nil)))

(rf/reg-event-db ::initialize
  (fn [_ _]
    {:ready? true
     :theme (theme/stored-mode)
     :loading? true
     :races-loading? true
     :admin-form (admin-model/initial-form)
     :admin-form-errors {}
     :admin-submit {:status :idle}
     :admin-action {:status :idle}
     :admin-import-url ""
     :admin-import {:status :idle}}))

(rf/reg-event-db ::navigated
  (fn [db [_ match]]
    (assoc db :route
           (when match
             {:name (get-in match [:data :name])
              :params (:path-params match)
              :t (when (= :uv2.routes/race (get-in match [:data :name]))
                   (query-t))}))))

(rf/reg-fx ::pin-url
  (fn [[slug t]]
    (let [path (str "#/race/" (js/encodeURIComponent slug)
                    (if (some? t) (str "?t=" t) ""))]
      (.replaceState js/window.history #js {} "" path))))

(rf/reg-event-fx ::pin-time
  (fn [{:keys [db]} [_ slug t]]
    {:db (assoc-in db [:route :t] t)
     ::pin-url [slug t]}))

(rf/reg-event-fx ::load-events
  (fn [_ _]
    (load-events!)
    {}))

(rf/reg-event-fx ::load-races
  (fn [_ _]
    (load-races!)
    {}))

(rf/reg-fx ::fetch-standings load-standings!)

(rf/reg-event-fx ::load-standings
  (fn [{:keys [db]} [_ slug]]
    (if (get-in db [:standings slug])
      {}
      {:db (assoc-in db [:standings slug] {:loading? true})
       ::fetch-standings slug})))

(rf/reg-event-fx ::refresh-standings
  (fn [_ [_ slug]]
    {::fetch-standings slug}))

(rf/reg-event-db ::standings-loaded
  (fn [db [_ slug data]]
    (assoc-in db [:standings slug] {:loading? false :data data :error nil})))

(rf/reg-event-db ::standings-failed
  (fn [db [_ slug error]]
    (assoc-in db [:standings slug] {:loading? false :error error})))

(rf/reg-fx ::fetch-runner load-runner!)

(rf/reg-event-fx ::load-runner
  (fn [{:keys [db]} [_ slug runner-id]]
    (if (get-in db [:runner slug runner-id])
      {}
      {:db (assoc-in db [:runner slug runner-id] {:loading? true})
       ::fetch-runner [slug runner-id]})))

(rf/reg-event-db ::runner-loaded
  (fn [db [_ slug runner-id data]]
    (assoc-in db [:runner slug runner-id]
              {:loading? false :data data :error nil})))

(rf/reg-event-db ::runner-failed
  (fn [db [_ slug runner-id error]]
    (assoc-in db [:runner slug runner-id] {:loading? false :error error})))

(rf/reg-event-db ::events-loaded
  (fn [db [_ events]]
    (assoc db :events events :loading? false :error nil)))

(rf/reg-event-db ::events-failed
  (fn [db [_ error]]
    (assoc db :error error :loading? false)))

(rf/reg-event-db ::races-loaded
  (fn [db [_ races]]
    (assoc db :races races :races-loading? false :races-error nil)))

(rf/reg-event-db ::races-failed
  (fn [db [_ error]]
    (assoc db :races-error error :races-loading? false)))

(rf/reg-fx ::fetch-admin-races load-admin-races!)

(rf/reg-event-fx ::load-admin-races
  (fn [{:keys [db]} _]
    {:db (assoc db :admin-races-loading? true :admin-races-error nil)
     ::fetch-admin-races nil}))

(rf/reg-event-db ::admin-races-loaded
  (fn [db [_ races]]
    (assoc db :admin-races races
           :admin-races-loading? false
           :admin-races-error nil)))

(rf/reg-event-db ::admin-races-failed
  (fn [db [_ error]]
    (assoc db :admin-races-loading? false :admin-races-error error)))

(rf/reg-event-db ::admin-form-changed
  (fn [db [_ field value]]
    (-> db
        (assoc-in [:admin-form field] value)
        (assoc :admin-submit {:status :idle})
        (update :admin-form-errors dissoc field))))

(rf/reg-fx ::fetch-onboard onboard-race!)

(rf/reg-event-fx ::admin-onboard
  (fn [{:keys [db]} _]
    (let [form (:admin-form db)
          errors (admin-model/form-errors form)]
      (if (seq errors)
        {:db (assoc db :admin-form-errors errors)}
        {:db (assoc db :admin-form-errors {} :admin-submit {:status :submitting})
         ::fetch-onboard (admin-model/form->dto form)}))))

(rf/reg-event-fx ::admin-onboard-succeeded
  (fn [{:keys [db]} [_ race]]
    {:db (assoc db
                :admin-form (admin-model/initial-form)
                :admin-form-errors {}
                :admin-submit {:status :ok
                               :message (str "Onboarded " (:race/name race) ".")})
     ::fetch-admin-races nil}))

(rf/reg-event-db ::admin-onboard-failed
  (fn [db [_ error]]
    (assoc db :admin-submit {:status :error :message error})))

(rf/reg-fx ::fetch-admin-action post-admin-action!)

(rf/reg-event-fx ::admin-action
  (fn [{:keys [db]} [_ id action]]
    (if (= :loading (get-in db [:admin-action :status]))
      {}
      {:db (assoc db :admin-action
                  {:id id
                   :action action
                   :active? (case action
                              "activate" true
                              "stop" false
                              nil)
                   :status :loading
                   :message "Working..."})
       ::fetch-admin-action [id action]})))

(defn- upsert-race [races race]
  (if race
    (mapv (fn [r]
            (if (= (:race/id r) (:race/id race)) race r))
          (or races []))
    races))

(rf/reg-event-fx ::admin-action-succeeded
  (fn [{:keys [db]} [_ result]]
    {:db (-> db
             (assoc :admin-action {:id (:race/id result)
                                   :status :ok
                                   :message (outcome-message result)})
             (update :admin-races upsert-race (:race result)))}))

(rf/reg-event-db ::admin-action-failed
  (fn [db [_ error]]
    (assoc db :admin-action {:status :error :message error})))

(rf/reg-event-db ::admin-delete-start
  (fn [db [_ id]]
    (if-let [race (some #(when (= id (:race/id %)) %) (:admin-races db))]
      (assoc db :admin-delete
             {:id id
              :slug (:race/slug race)
              :name (:race/name race)
              :input ""})
      db)))

(rf/reg-event-db ::admin-delete-input-changed
  (fn [db [_ value]]
    (if (:admin-delete db)
      (-> db
          (assoc-in [:admin-delete :input] value)
          (update :admin-delete dissoc :error))
      db)))

(rf/reg-event-db ::admin-delete-cancelled
  (fn [db _]
    (dissoc db :admin-delete)))

(rf/reg-fx ::fetch-admin-delete delete-admin-race!)

(rf/reg-event-fx ::admin-delete-confirm
  (fn [{:keys [db]} _]
    (let [{:keys [id slug input]} (:admin-delete db)]
      (cond
        (nil? (:admin-delete db)) {}
        (= input slug) {:db (assoc-in db [:admin-delete :submitting?] true)
                        ::fetch-admin-delete id}
        :else {:db (assoc-in db [:admin-delete :error]
                             "Type the slug exactly to confirm.")}))))

(rf/reg-event-fx ::admin-delete-succeeded
  (fn [{:keys [db]} [_ result]]
    {:db (-> db
             (dissoc :admin-delete)
             (assoc :admin-action
                    {:id (:race/id (:race result))
                     :status :ok
                     :message (outcome-message result)}))
     ::fetch-admin-races nil}))

(rf/reg-event-db ::admin-delete-failed
  (fn [db [_ error]]
    (if (:admin-delete db)
      (-> db
          (assoc-in [:admin-delete :error] error)
          (assoc-in [:admin-delete :submitting?] false))
      db)))

(rf/reg-event-db ::admin-edit-start
  (fn [db [_ id]]
    (if-let [race (some #(when (= id (:race/id %)) %) (:admin-races db))]
      (assoc db :admin-edit
             {:id id
              :race-name (:race/name race)
              :form (admin-model/race-form race)
              :errors {}
              :submit {:status :idle}})
      db)))

(rf/reg-event-db ::admin-edit-changed
  (fn [db [_ field value]]
    (if (:admin-edit db)
      (-> db
          (assoc-in [:admin-edit :form field] value)
          (assoc-in [:admin-edit :submit] {:status :idle})
          (update-in [:admin-edit :errors] dissoc field))
      db)))

(rf/reg-event-db ::admin-edit-cancelled
  (fn [db _]
    (dissoc db :admin-edit)))

(rf/reg-fx ::fetch-admin-edit put-race-source!)

(rf/reg-event-fx ::admin-edit-submit
  (fn [{:keys [db]} _]
    (let [edit (:admin-edit db)
          form (:form edit)
          errors (admin-model/form-errors form)]
      (if (seq errors)
        {:db (assoc-in db [:admin-edit :errors] errors)}
        {:db (-> db
                 (assoc-in [:admin-edit :errors] {})
                 (assoc-in [:admin-edit :submit] {:status :submitting}))
         ::fetch-admin-edit [(:id edit) (admin-model/edit-form->dto form)]}))))

(rf/reg-event-fx ::admin-edit-succeeded
  (fn [{:keys [db]} [_ result]]
    {:db (-> db
             (dissoc :admin-edit)
             (assoc :admin-action
                    {:id (:race/id result)
                     :status :ok
                     :message (outcome-message result)}))
     ::fetch-admin-races nil}))

(rf/reg-event-db ::admin-edit-failed
  (fn [db [_ error]]
    (assoc-in db [:admin-edit :submit] {:status :error :message error})))

(rf/reg-event-db ::admin-import-url-changed
  (fn [db [_ value]]
    (assoc db :admin-import-url value)))

(rf/reg-fx ::fetch-import import-race-url!)

(rf/reg-event-fx ::admin-import-url
  (fn [{:keys [db]} _]
    {:db (assoc db :admin-import {:status :loading :message "Importing..."})
     ::fetch-import (:admin-import-url db)}))

(rf/reg-event-db ::admin-imported
  (fn [db [_ derived]]
    (-> db
        (update :admin-form merge (:form derived))
        (assoc :admin-form-errors {}
               :admin-submit {:status :idle}
               :admin-import {:status :ok :message (:message derived)}))))

(rf/reg-event-db ::admin-import-failed
  (fn [db [_ error]]
    (assoc db :admin-import {:status :error :message error})))

(rf/reg-sub ::ready? (fn [db _] (:ready? db)))
(rf/reg-sub ::events (fn [db _] (:events db)))
(rf/reg-sub ::loading? (fn [db _] (:loading? db)))
(rf/reg-sub ::error (fn [db _] (:error db)))
(rf/reg-sub ::races (fn [db _] (:races db)))
(rf/reg-sub ::races-loading? (fn [db _] (:races-loading? db)))
(rf/reg-sub ::races-error (fn [db _] (:races-error db)))
(rf/reg-sub ::route (fn [db _] (:route db)))
(rf/reg-sub ::standings
  (fn [db [_ slug]] (get-in db [:standings slug])))
(rf/reg-sub ::runner
  (fn [db [_ slug runner-id]] (get-in db [:runner slug runner-id])))
(rf/reg-sub ::admin-races (fn [db _] (:admin-races db)))
(rf/reg-sub ::admin-delete (fn [db _] (:admin-delete db)))
(rf/reg-sub ::admin-races-loading? (fn [db _] (:admin-races-loading? db)))
(rf/reg-sub ::admin-races-error (fn [db _] (:admin-races-error db)))
(rf/reg-sub ::admin-form (fn [db _] (:admin-form db)))
(rf/reg-sub ::admin-form-errors (fn [db _] (:admin-form-errors db)))
(rf/reg-sub ::admin-submit (fn [db _] (:admin-submit db)))
(rf/reg-sub ::admin-action (fn [db _] (:admin-action db)))
(rf/reg-sub ::admin-import-url (fn [db _] (:admin-import-url db)))
(rf/reg-sub ::admin-edit (fn [db _] (:admin-edit db)))
(rf/reg-sub ::admin-import (fn [db _] (:admin-import db)))

(defn- nav []
  [:nav {:style {:display "flex" :gap "1rem" :font-size "0.9rem"}}
   [:a {:href (rfe/href :uv2.routes/home)
        :style {:color "var(--link)" :text-decoration "none"}} "Races"]
   [:a {:href (rfe/href :uv2.routes/admin-races)
        :style {:color "var(--link)" :text-decoration "none"}} "Admin"]])

(defn- top-bar []
  [:div {:style {:display "flex"
                 :justify-content "space-between"
                 :align-items "center"
                 :gap "1rem"
                 :margin-bottom "1.5rem"}}
   [nav]
   [theme/theme-switch]])

(defn- root []
  (let [route @(rf/subscribe [::route])]
    [:main {:style {:padding "2rem"
                    :max-width "80rem"
                    :margin "0 auto"}}
     [top-bar]
     (case (:name route)
       :uv2.routes/race [race/page (get-in route [:params :event-id])
                         (get-in route [:t])]
       :uv2.routes/runner [runner/page (get-in route [:params :event-id])
                           (get-in route [:params :runner-id])]
       :uv2.routes/admin-races [admin/page]
       [home/page])]))

(defn ^:dev/after-load mount-root []
  (rdom/render [root] (.getElementById js/document "app")))

(defn init []
  (rf/dispatch-sync [::initialize])
  (theme/install! (theme/stored-mode))
  (rf/dispatch [::load-events])
  (rf/dispatch [::load-races])
  (rfe/start! router on-navigate {:use-fragment true})
  (mount-root))
