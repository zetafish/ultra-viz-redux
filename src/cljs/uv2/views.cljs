(ns uv2.views
  (:require [clojure.string :as str]
            [re-frame.core :as rf]))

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

(defn- event-item [{:event/keys [id name city country start]}]
  ^{:key (str id)}
  [:li {:style {:display "flex"
                :align-items "baseline"
                :gap "0.75rem"
                :padding "0.4rem 0"
                :border-bottom "1px solid #e5e5e5"}}
   [:span {:style {:font-weight 600}} name]
   [:span {:style {:color "#555" :flex 1}}
    (flag country) " " city]
   [:span {:style {:color "#777" :font-variant-numeric "tabular-nums"}}
    (fmt-date start)]])

(defn root []
  (let [events @(rf/subscribe [:uv2.core/events])
        loading? @(rf/subscribe [:uv2.core/loading?])
        error @(rf/subscribe [:uv2.core/error])]
    [:main {:style {:padding "2rem" :max-width "48rem" :margin "0 auto"}}
     [:h1 "UV2"]
     (cond
       error [:p {:style {:color "crimson"}} "Failed to load events: " error]
       loading? [:p "Loading events..."]
       (empty? events) [:p "No events."]
       :else [:ul {:style {:list-style "none" :padding 0}}
              (for [event events]
                (event-item event))])]))
