(ns uv2.units.race.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.race.view :as view]))

(def ^:private data
  {:name "Race A"
   :date "DATE"
   :flag "🇳🇱"
   :place "Sittard, Netherlands"
   :results-url "https://example.test/results"})

(deftest header-test
  (let [hiccup (view/race-view "#/" data false)
        back (nth hiccup 1)
        header (nth hiccup 2)
        div (nth header 2)
        link (last div)]
    (is (= "← All events" (last back)))
    (is (= "#/" (get-in back [1 :href])))
    (is (= [:h1 "Race A"] (nth header 1)))
    (is (= "DATE" (last (nth div 2))))
    (is (= ["🇳🇱" " " "Sittard, Netherlands"]
           (vec (drop 1 (nth div 3)))))
    (is (= "https://example.test/results" (get-in link [1 :href])))
    (is (= "Official results ↗" (last link)))))

(deftest no-results-link-test
  (let [div (get-in (view/race-view "#/" (assoc data :results-url nil) false)
                    [2 2])]
    (is (nil? (last div)))))

(deftest states-test
  (is (= [:h1 "Event not found"] (last (view/race-view "#/" nil false))))
  (is (= [:p "Loading event..."] (last (view/race-view "#/" nil true)))))
