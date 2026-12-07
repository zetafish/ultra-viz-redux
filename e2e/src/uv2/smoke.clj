(ns uv2.smoke
  (:require [com.blockether.spel.locator :as loc]
            [com.blockether.spel.page :as page]
            [uv2.helper :as h]))

(def ^:private default-base-url "http://localhost:9631")
(def ^:private home-path "/")
(def ^:private race-path "/#/race/24hrs-sittard-2025")
(def ^:private race-title "24hrs Sittard 2025: 24 hours")

(def ^:private lap-fills
  #{"rgb(205, 220, 240)" "rgb(159, 192, 226)" "rgb(111, 159, 208)"
    "rgb(74, 127, 184)" "rgb(42, 93, 156)" "rgb(20, 61, 117)"})

(defn- assert-bar-count [bars]
  (let [n (loc/count-elements bars)]
    (when (< n 100)
      (h/fail (str "Expected a full lap strip, found " n " bars")))))

(defn- home-scenario [url]
  (h/with-page [pg url]
    (h/assert-text pg "h1" "UV2")
    (h/wait-visible pg "a:has-text('24hrs Sittard 2025: 24 hours')")
    (h/assert-text pg "li:has-text('24hrs Sittard 2025: 24 hours')" #"24hrs Sittard 2025: 24 hours")

    (let [href (loc/get-attribute
                (page/locator pg "a:has-text('24hrs Sittard 2025: 24 hours')")
                "href")]
      (when-not (re-find #"/race/24hrs-sittard-2025$" href)
        (h/fail (str "Unexpected race link: " (pr-str href)))))))

(defn- race-scenario [url]
  (h/with-page [pg url]
    (h/assert-text pg "h1" race-title)
    (h/assert-text pg "tbody tr:first-child" #"Moritz Ehm")
    (h/assert-text pg "thead" #"Avg pace")

    (when-not (h/pressed? pg "Ranking")
      (h/fail "Ranking mode should be the default"))))

(defn- pace-scenario [url]
  (h/with-page [pg url]
    (h/click-button! pg "Pace")

    (let [bars (page/locator pg "tbody tr:first-child .lap-bar")]
      (h/wait-visible pg "tbody tr:first-child .lap-bar")
      (assert-bar-count bars)
      (h/assert-text pg "thead th:last-child" #"0h")
      (h/assert-text pg "thead th:last-child" #"22h")

      (let [bar (loc/first-element bars)
            tip (loc/get-attribute bar "data-tip")
            fill (get (loc/computed-styles bar) "backgroundColor")]
        (when-not (re-find #"Moritz Ehm · Lap 1 · \d+:\d\d · \d+:\d\d/km" tip)
          (h/fail (str "Unexpected lap tooltip: " (pr-str tip))))
        (when-not (contains? lap-fills fill)
          (h/fail (str "Unexpected lap fill: " (pr-str fill))))))))

(defn- time-travel-scenario [url]
  (h/with-page [pg url]
    (h/assert-text pg "[aria-label='Time travel'] span[aria-live]"
                   "Pinned at 1:00:00")
    (h/click-button! pg "Live")
    (h/assert-text pg "[aria-label='Time travel'] span[aria-live]" "Live")))

(defn- theme-scenario [url]
  (h/with-page [pg url]
    (h/click-button! pg "Night theme")
    (h/assert-attribute pg "html" "data-theme" "dark")
    (when-not (h/pressed? pg "Night")
      (h/fail "Night theme should be selected"))

    (page/reload pg)
    (h/wait-visible pg "h1")
    (h/assert-attribute pg "html" "data-theme" "dark")
    (when-not (h/pressed? pg "Night")
      (h/fail "Night theme should stay selected after a reload"))

    (h/click-button! pg "Day theme")
    (h/assert-attribute pg "html" "data-theme" "light")

    (h/click-button! pg "System theme")
    (h/assert-attribute pg "html" "data-theme" "light")))

(defn -main [& _]
  (let [base-url (or (System/getenv "BASE_URL") default-base-url)]
    (doseq [[label path scenario] [["home" home-path home-scenario]
                                   ["race" race-path race-scenario]
                                   ["pace" race-path pace-scenario]
                                   ["time-travel" (str race-path "?t=3600")
                                    time-travel-scenario]
                                   ["theme" home-path theme-scenario]]
            :let [url (str base-url path)]]
      (println "Visiting" label url)
      (scenario url)
      (println "PASS" label)))
  (shutdown-agents))
