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

(defn- flag [code]
  (let [code (some-> code str/upper-case)
        cc (or (get country->iso2 code)
               (when (and code (re-matches #"[A-Z]{2}" code)) code))]
    (if cc (flag-emoji cc) (or code ""))))

(defn- fmt-date [s]
  (when s
    (.toLocaleDateString (js/Date. s) "en-GB"
                         #js {:year "numeric" :month "short" :day "numeric"})))

(defn- slug [id]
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
   [:a {:href (rfe/href :uv2.routes/race {:event-id (slug id)})
        :style {:font-weight 600 :color "#1a0dab" :text-decoration "none"}}
    name]
   [:span {:style {:color "#555" :flex 1}}
    (flag country) " " city]
   [:span {:style {:color "#777" :font-variant-numeric "tabular-nums"}}
    (fmt-date start)]])

(defn- home-page []
  (let [events @(rf/subscribe [:uv2.core/events])
        loading? @(rf/subscribe [:uv2.core/loading?])
        error @(rf/subscribe [:uv2.core/error])]
    [:<> 
     [:h1 "UV2"]
     (cond
       error [:p {:style {:color "crimson"}} "Failed to load events: " error]
       loading? [:p "Loading events..."]
       (empty? events) [:p "No events."]
       :else [:ul {:style {:list-style "none" :padding 0}}
              (for [event events]
                (event-item event))])]))

(defn- race-page [event-id]
  [:<> 
   [:a {:href (rfe/href :uv2.routes/home)
        :style {:color "#1a0dab" :text-decoration "none"}}
    "← All events"]
   [:h1 "Race " event-id]
   [:p "Race page coming soon."]])

(defn root []
  (let [route @(rf/subscribe [:uv2.core/route])]
    [:main {:style {:padding "2rem" :max-width "48rem" :margin "0 auto"}}
     (case (:name route)
       :uv2.routes/race (race-page (get-in route [:params :event-id]))
       (home-page))]))
