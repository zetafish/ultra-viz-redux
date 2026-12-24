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
        header (nth hiccup 1)
        race-link (nth header 1)]
    (is (= "#/race/a" (get-in race-link [1 :href])))
    (is (= "/flags/nl.svg" (get-in (nth race-link 2) [1 1 :src])))
    (is (= "Race A · DATE" (last (nth race-link 3))))
    (is (= [:h1 "Anna de Vries"] (nth header 2)))))

(deftest header-runner-select-test
  (let [picker [:div "picker"]
        header (nth (render {:runner-select picker}) 1)]
    (is (= picker (nth header 2)))))

(deftest compare-select-test
  (let [picker [:div "compare"]
        header (nth (render {:runner-select [:div "picker"]
                             :compare-select picker}) 1)
        controls (nth header 2)]
    (is (= "runner-controls" (get-in controls [1 :class])))
    (is (= [:div "picker"] (nth controls 2)))
    (is (= picker (nth controls 3)))))

(deftest compare-legend-test
  (let [legend [{:name "Anna de Vries" :color "var(--link)"}
                {:name "Bert" :color "var(--chart-compare-1)"}]
        hiccup (view/runner-view {:race-href "#/race/a"
                                  :page page
                                  :state {:loading? false}
                                  :legend legend
                                  :chart [:div "chart"]})
        section (nth hiccup 2)
        legend-node (nth section 3)]
    (is (= [:div "chart"] (last section)))
    (is (= "chart-legend" (get-in legend-node [1 :class])))
    (is (= ["Anna de Vries" "Bert"]
           (mapv (fn [item] (last (nth item 3))) (drop 2 legend-node))))))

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
        section (nth hiccup 2)
        switch (nth section 2)
        buttons (drop 2 switch)]
    (is (= chart (last section)))
    (is (= "Chart" (get-in switch [1 :aria-label])))
    (is (= ["Pace" "Projection" "Distance" "Gap"] (mapv last buttons)))
    (is (= [true false false false] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [false true false false]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :projection}) 2) 2)))))
    (is (= [false false true false]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :distance}) 2) 2)))))
    (is (= [false false false true]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :gap}) 2) 2)))))
    (is (= (last (render {})) (last hiccup)))))

(deftest pace-window-control-test
  (let [section (nth (render {:chart [:div "chart"]}) 2)
        control (nth section 4)
        input (nth control 3)]
    (is (= "Rolling window" (last (nth control 2))))
    (is (= "pace-window" (get-in input [1 :id])))
    (is (= "number" (get-in input [1 :type])))
    (is (= 1 (get-in input [1 :value])))
    (is (= "lap" (last (nth control 4))))
    (is (= 5 (get-in (nth (nth (render {:chart [:div "chart"]
                                         :pace-window 5}) 2) 4)
                     [3 1 :value]))))
  (is (nil? (nth (nth (render {:chart [:div "chart"]
                               :chart-mode :projection}) 2)
                 4))))

(deftest projection-window-control-test
  (let [section (nth (render {:chart [:div "chart"]
                             :chart-mode :projection}) 2)
        control (nth section 5)
        input (nth control 3)]
    (is (= "Average pace over last" (last (nth control 2))))
    (is (= "projection-window" (get-in input [1 :id])))
    (is (= "number" (get-in input [1 :type])))
    (is (= "" (get-in input [1 :value])))
    (is (= "all" (get-in input [1 :placeholder])))
    (is (= "laps" (last (nth control 4)))))
  (let [section (nth (render {:chart [:div "chart"]
                             :chart-mode :projection
                             :projection-window 5}) 2)
        input (nth (nth section 5) 3)]
    (is (= 5 (get-in input [1 :value]))))
  (is (nil? (nth (nth (render {:chart [:div "chart"]}) 2) 5))))

(deftest states-test
  (is (= [:p "Loading runner..."]
         (nth (render {:page nil :state {:loading? true}}) 1)))
  (is (= [:h1 "Runner not found"]
         (nth (render {:page nil :state {:error "HTTP 404"}}) 1)))
  (is (nil? (nth (render {:page nil :state {:loading? true}}) 2))))

(deftest byu-chart-test
  (let [hiccup (render {:page (assoc page :format :byu)
                        :chart [:div "chart"]})
        section (nth hiccup 2)]
    (is (= [:div "chart"] (last section)))
    (is (nil? (nth section 2)))))
