(ns uv2.theme
  (:require [re-frame.core :as rf]))

(def modes [:system :day :night])
(def ^:private mode-set (set modes))
(def ^:private labels {:system "System" :day "Day" :night "Night"})
(def ^:private storage-key "uv2.theme")

(defn resolve-mode [mode system-dark?]
  (if (= :system mode)
    (if system-dark? :night :day)
    mode))

(defn- system-dark? []
  (and (exists? js/window)
       (.-matches (.matchMedia js/window "(prefers-color-scheme: dark)"))))

(defn stored-mode []
  (try
    (let [mode (keyword (js/localStorage.getItem storage-key))]
      (if (contains? mode-set mode) mode :system))
    (catch :default _ :system)))

(defn- store-mode! [mode]
  (try
    (js/localStorage.setItem storage-key (name mode))
    (catch :default _ nil)))

(defn- apply-theme! [mode]
  (let [theme (resolve-mode mode (system-dark?))
        root (.-documentElement js/document)]
    (.setAttribute root "data-theme" (if (= :night theme) "dark" "light"))))

(rf/reg-fx ::apply apply-theme!)

(rf/reg-sub ::mode (fn [db _] (:theme db)))

(defn- on-set-theme [{:keys [db]} [_ mode]]
  (if (contains? mode-set mode)
    (do
      (store-mode! mode)
      {:db (assoc db :theme mode) ::apply mode})
    {}))

(rf/reg-event-fx ::set on-set-theme)

(defn- on-refresh [{:keys [db]} _]
  {::apply (:theme db)})

(rf/reg-event-fx ::refresh on-refresh)

(defn install! [mode]
  (apply-theme! mode)
  (when (exists? js/window)
    (.addEventListener
     (.matchMedia js/window "(prefers-color-scheme: dark)")
     "change"
     (fn [_] (rf/dispatch [::refresh])))))

(defn- icon [mode]
  (case mode
    :system
    [:svg {:viewBox "0 0 24 24" :width 18 :height 18
           :aria-hidden "true" :focusable "false"}
     [:circle {:cx 12 :cy 12 :r 9 :fill "none"
               :stroke "currentColor" :stroke-width 2}]
     [:path {:d "M12 3a9 9 0 0 1 0 18z" :fill "currentColor"}]]

    :day
    [:svg {:viewBox "0 0 24 24" :width 18 :height 18
           :aria-hidden "true" :focusable "false"}
     [:circle {:cx 12 :cy 12 :r 4 :fill "currentColor"}]
     [:g {:stroke "currentColor" :stroke-width 2 :stroke-linecap "round"}
      [:line {:x1 12 :y1 2 :x2 12 :y2 4}]
      [:line {:x1 12 :y1 20 :x2 12 :y2 22}]
      [:line {:x1 2 :y1 12 :x2 4 :y2 12}]
      [:line {:x1 20 :y1 12 :x2 22 :y2 12}]
      [:line {:x1 4.9 :y1 4.9 :x2 6.3 :y2 6.3}]
      [:line {:x1 17.7 :y1 6.3 :x2 19.1 :y2 4.9}]
      [:line {:x1 4.9 :y1 19.1 :x2 6.3 :y2 17.7}]
      [:line {:x1 19.1 :y1 19.1 :x2 17.7 :y2 17.7}]]]

    :night
    [:svg {:viewBox "0 0 24 24" :width 18 :height 18
           :aria-hidden "true" :focusable "false"}
     [:path {:d "M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"
             :fill "currentColor"}]]))

(defn theme-switch []
  (let [mode (or @(rf/subscribe [::mode]) :system)]
    [:div {:class "theme-switch" :role "group" :aria-label "Color theme"}
     (for [m modes]
       ^{:key m}
       [:button {:type "button"
                 :aria-pressed (= m mode)
                 :aria-label (str (get labels m) " theme")
                 :title (str (get labels m) " theme")
                 :on-click #(rf/dispatch [::set m])}
        [icon m]])]))
