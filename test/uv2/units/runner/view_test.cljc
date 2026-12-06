(ns uv2.units.runner.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.runner.view :as view]))

(def ^:private page
  {:name "Anna de Vries"
   :flag "/flags/nl.svg"
   :race "Race A"
   :date "DATE"
   :stats [{:label "Position" :value "1"}
           {:label "Laps" :value "24"}
           {:label "Distance" :value "160.9 km"}
           {:label "Time" :value "23:59:12"}
           {:label "Avg pace" :value "4:29"}
           {:label "Last lap" :value "12:38"}]})

(defn- render [opts]
  (view/runner-view (merge {:race-href "#/race/a" :page page
                            :state {:loading? false}}
                           opts)))

(deftest header-test
  (let [hiccup (render {})
        back (nth hiccup 1)
        header (nth hiccup 2)
        div (nth header 2)]
    (is (= "← Back to race" (last back)))
    (is (= "#/race/a" (get-in back [1 :href])))
    (is (= [:h1 "Anna de Vries"] (nth header 1)))
    (is (= "/flags/nl.svg" (get-in (nth div 2) [1 1 :src])))
    (is (= "Race A · DATE" (last (nth div 3))))))

(deftest stats-test
  (let [hiccup (render {})
        stats (last hiccup)
        rows (mapv (fn [d] [(last (nth d 2)) (last (nth d 3))])
                   (nth stats 2))]
    (is (= :dl (first stats)))
    (is (= [["Position" "1"]
            ["Laps" "24"]
            ["Distance" "160.9 km"]
            ["Time" "23:59:12"]
            ["Avg pace" "4:29"]
            ["Last lap" "12:38"]]
           rows))))

(deftest chart-test
  (let [chart [:div "chart"]
        hiccup (render {:chart chart})
        section (nth hiccup 3)
        switch (nth section 2)
        buttons (drop 2 switch)]
    (is (= chart (last section)))
    (is (= "Chart" (get-in switch [1 :aria-label])))
    (is (= ["Pace" "Cum Pace"] (mapv last buttons)))
    (is (= [true false] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [false true]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :cum-pace}) 3) 2)))))
    (is (= (last (render {})) (last hiccup)))))

(deftest states-test
  (is (= [:p "Loading runner..."]
         (nth (render {:page nil :state {:loading? true}}) 2)))
  (is (= [:h1 "Runner not found"]
         (nth (render {:page nil :state {:error "HTTP 404"}}) 2)))
  (is (nil? (nth (render {:page nil :state {:loading? true}}) 3))))
