(ns uv2.views
  (:require [clojure.string :as str]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]))

(def ^:private country->iso2
  {"NED" "NL" "BEL" "BE" "GER" "DE" "DEU" "DE" "FRA" "FR" "GBR" "GB"
   "USA" "US" "CAN" "CA" "ITA" "IT" "ESP" "ES" "SUI" "CH" "AUT" "AT"
   "POL" "PL" "CZE" "CZ" "SVK" "SK" "HUN" "HU" "SWE" "SE" "NOR" "NO"
   "DEN" "DK" "FIN" "FI" "IRL" "IE" "POR" "PT" "JPN" "JP" "AUS" "AU"})

(defn- flag-emoji [cc]
  (->> (str/upper-case cc)
       (map (fn [ch] (.fromCodePoint js/String (+ 127397 (.charCodeAt ch 0)))))
       (apply str)))

(defn- iso2 [code]
  (let [code (some-> code str/upper-case)]
    (or (get country->iso2 code)
        (when (and code (re-matches #"[A-Z]{2}" code)) code))))

(defn- flag [code]
  (let [cc (iso2 code)]
    (if cc (flag-emoji cc) (or code ""))))

(def ^:private region-display
  (when (and (exists? js/Intl) (.-DisplayNames js/Intl))
    (js/Intl.DisplayNames. #js ["en"] #js {:type "region"})))

(defn- country-name [code]
  (let [cc (iso2 code)]
    (or (when (and cc region-display) (.of region-display cc))
        code
        "")))

(defn- fmt-date [s]
  (when s
    (.toLocaleDateString (js/Date. s) "en-GB"
                         #js {:year "numeric" :month "short" :day "numeric"})))

(defn- id-slug [id]
  (let [s (str id)
        i (.lastIndexOf s "/")]
    (if (neg? i) s (subs s (inc i)))))

(defn- event-item [{:event/keys [id name city country start]}]
  ^{:key (str id)}
  [:li {:style {:display "flex"
                :align-items "baseline"
                :gap "0.75rem"
                :padding "0.4rem 0"
                :border-bottom "1px solid #e5e5e5"}}
   [:a {:href (rfe/href :uv2.routes/race {:event-id (id-slug id)})
        :style {:font-weight 600 :color "#1a0dab" :text-decoration "none"}}
    name]
   [:span {:style {:color "#555" :flex 1}}
    (flag country) " " city]
   [:span {:style {:color "#777" :font-variant-numeric "tabular-nums"}}
    (fmt-date start)]])

(defn- home-page [events loading? error]
  [:<> 
   [:h1 "UV2"]
   (cond
     error [:p {:style {:color "crimson"}} "Failed to load events: " error]
     loading? [:p "Loading events..."]
     (empty? events) [:p "No events."]
     :else [:ul {:style {:list-style "none" :padding 0}}
            (for [event events]
              (event-item event))])])

(defn- find-event [events slug]
  (some (fn [e] (when (= slug (id-slug (:event/id e))) e)) events))

(defn- results-url [event]
  (when-let [id (get-in event [:event/source :source/event-id])]
    (str "https://my.raceresult.com/" id "/results")))

(defn- race-page [event loading?]
  [:<> 
   [:a {:href (rfe/href :uv2.routes/home)
        :style {:color "#1a0dab" :text-decoration "none"}}
    "← All events"]
   (cond
     event
     [:<> 
      [:h1 (:event/name event)]
      [:div {:style {:display "flex"
                     :flex-wrap "wrap"
                     :align-items "baseline"
                     :gap "0.75rem"
                     :color "#555"}}
       [:span (fmt-date (:event/start event))]
       [:span (flag (:event/country event)) " "
        (:event/city event) ", " (country-name (:event/country event))]
       (when-let [url (results-url event)]
         [:a {:href url
              :target "_blank"
              :rel "noopener noreferrer"
              :style {:color "#1a0dab" :text-decoration "underline"}}
          "Official results ↗"])]]
     loading?
     [:p "Loading event..."]

     :else
     [:h1 "Event not found"])])

(defn root []
  (let [route @(rf/subscribe [:uv2.core/route])
        events @(rf/subscribe [:uv2.core/events])
        loading? @(rf/subscribe [:uv2.core/loading?])
        error @(rf/subscribe [:uv2.core/error])]
    [:main {:style {:padding "2rem" :max-width "48rem" :margin "0 auto"}}
     (case (:name route)
       :uv2.routes/race
       (race-page (find-event events (get-in route [:params :event-id])) loading?)
       (home-page events loading? error))]))
