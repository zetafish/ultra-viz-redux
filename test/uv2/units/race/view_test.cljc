(ns uv2.units.race.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.race.view :as view]))

(def ^:private data
  {:name "Race A"
   :date "DATE"
   :flag "🇳🇱"
   :place "Sittard, Netherlands"
   :results-url "https://example.test/results"})

(def ^:private standings
  {:loading? false
   :error nil
   :rows [{:id "r1"
           :href "#/race/a/runner/r1"
           :position 1
           :name "Anna de Vries"
           :laps 24
           :km "160.900"
           :rest-m 900
           :time "23:59:12"
           :avg-pace "4:29"
           :last-lap "12:38"}
          {:id "r2"
           :href "#/race/a/runner/r2"
           :position 2
           :name "Marco Janssen"
           :laps 24
           :km "160.900"
           :rest-m 900
           :time "24:00:20"
           :avg-pace "4:30"
           :last-lap "12:42"}]})

(defn- render [opts]
  (view/race-view (merge {:home-href "#/" :event data :loading? false
                          :standings standings}
                         opts)))

(deftest header-test
  (let [hiccup (render {})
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
  (let [div (get-in (render {:event (assoc data :results-url nil)}) [2 2])]
    (is (nil? (last div)))))

(deftest standings-table-test
  (let [hiccup (render {})
        table (last hiccup)
        thead (nth table 2)
        tbody (nth table 3)
        headers (mapv last (nth (nth thead 1) 1))
        row (first (nth tbody 1))]
    (is (= :table (first table)))
    (is (= ["Pos" "Name" "Laps" "km" "Rest (m)" "Time" "Avg pace" "Last lap"] headers))
    (is (= "Anna de Vries" (last (nth (nth row 2) 2))))
    (is (= "#/race/a/runner/r1" (get-in row [2 2 1 :href])))
    (is (= [1 24 "160.900" 900 "23:59:12" "4:29" "12:38"]
           (mapv (fn [i] (last (nth row i))) [1 3 4 5 6 7 8])))
    (is (= 2 (count (nth tbody 1))))))

(deftest standings-states-test
  (is (= [:p "Loading standings..."]
         (last (render {:standings {:loading? true}}))))
  (is (= [:p {:style {:color "crimson"}} "Failed to load standings: boom"]
         (last (render {:standings {:error "boom"}}))))
  (is (= [:p "No standings."]
         (last (render {:standings {:rows []}})))))

(deftest states-test
  (is (= [:h1 "Event not found"]
         (nth (render {:event nil :standings nil}) 2)))
  (is (= [:p "Loading event..."]
         (nth (render {:event nil :loading? true :standings nil}) 2))))
