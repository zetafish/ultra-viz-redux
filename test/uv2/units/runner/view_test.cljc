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

(defn- find-tables [hiccup]
  (filterv #(and (vector? %) (= :table (first %)))
           (tree-seq vector? seq hiccup)))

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
    (is (= ["Splits" "Pace" "Projection" "Distance" "Gap"]
           (mapv last buttons)))
    (is (= [false true false false false]
           (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [false false true false false]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :projection}) 2) 2)))))
    (is (= [false false false true false]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :distance}) 2) 2)))))
    (is (= [false false false false true]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart chart
                                            :chart-mode :gap}) 2) 2)))))
    (is (= [true false false false false]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:chart nil
                                            :splits []
                                            :chart-mode :splits}) 2) 2)))))
    (is (= (last (render {})) (last hiccup)))))

(deftest splits-view-test
  (let [timed [{:label "6h" :kind :timed :time-seconds 21600
                :km 60.667 :section-km 60.667
                :section-pace-s-per-km 356 :position 2
                :behind-leader-km 4.2}
               {:label "12h" :kind :timed :time-seconds 43200
                :km 112.121 :section-km 51.454
                :section-pace-s-per-km 419 :position 3
                :behind-leader-km 8.0}]
        distance [{:label "Marathon" :kind :distance
                   :time-seconds 15190 :km 42.195 :position 2
                   :behind-leader-s 2531 :section-km 42.195
                   :section-time-seconds 15190
                   :section-pace-s-per-km 360}
                  {:label "50km" :kind :distance
                   :time-seconds 18000 :km 50 :position 2
                   :behind-leader-s 3600 :section-km 7.805
                   :section-time-seconds 2810
                   :section-pace-s-per-km 360}]
        hiccup (render {:chart nil
                        :splits timed
                        :distance-splits distance
                        :chart-mode :splits})
        tables (find-tables hiccup)
        timed-table (first tables)
        distance-table (second tables)
        timed-head (nth timed-table 2)
        timed-rows (drop 1 (nth timed-table 3))
        distance-head (nth distance-table 2)
        distance-rows (drop 1 (nth distance-table 3))]
    (is (= 2 (count tables)))
    (is (= ["Time" "Distance (km)" "Position" "Behind leader (km)"
            "Section (km)" "Pace"]
           (mapv last (drop 1 (nth timed-head 1)))))
    (is (= [["6h" "60.667" 2 "4.200" "60.667" "5:56"]
            ["12h" "112.121" 3 "8.000" "51.454" "6:59"]]
           (mapv (fn [row] (mapv last (drop 1 row))) timed-rows)))
    (is (= ["Distance" "Time" "Position" "Behind leader" "Section time"
            "Pace"]
           (mapv last (drop 1 (nth distance-head 1)))))
    (is (= [["Marathon" "4:13:10" 2 "42:11" "4:13:10" "6:00"]
            ["50km" "5:00:00" 2 "1:00:00" "0:46:50" "6:00"]]
           (mapv (fn [row] (mapv last (drop 1 row))) distance-rows))))
  (let [section (nth (render {:chart nil
                              :splits []
                              :distance-splits []
                              :chart-mode :splits}) 2)]
    (is (= [:p {:style {:color "var(--muted)"}} "No splits."]
           (last section)))))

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

(deftest timed-laps-button-test
  (let [timed (render {:page (assoc page :format :timed)
                       :chart [:div "chart"]})
        switch (nth (nth timed 2) 2)
        buttons (drop 2 switch)]
    (is (= ["Splits" "Laps" "Pace" "Projection" "Distance" "Gap"]
           (mapv last buttons)))
    (is (= [false false true false false false]
           (mapv #(get-in % [1 :aria-pressed]) buttons))))
  (let [distance (render {:page (assoc page :format :distance)
                          :chart [:div "chart"]})
        switch (nth (nth distance 2) 2)]
    (is (= ["Splits" "Pace" "Projection" "Distance" "Gap"]
           (mapv last (drop 2 switch))))))

(deftest laps-view-test
  (let [laps [{:lap 1 :distance-km 1.479 :lap-seconds 379
               :total-time-seconds 379 :pace-s-per-km 256
               :speed-km-h 14.0 :cum-pace-s-per-km 256
               :cum-speed-km-h 14.0}
              {:lap 2 :distance-km 2.958 :lap-seconds 376
               :total-time-seconds 755 :pace-s-per-km 254
               :speed-km-h 14.2 :cum-pace-s-per-km 255
               :cum-speed-km-h 14.1}]
        hiccup (render {:page (assoc page :format :timed)
                        :chart [:div "chart"]
                        :laps laps
                        :chart-mode :laps})
        section (nth hiccup 2)
        table (last section)
        head (nth table 2)
        rows (drop 1 (nth table 3))]
    (is (= ["Lap" "Distance" "Lap time" "Total Time"
            "Pace (min/km)" "Speed (km/u)" "Cum Pace" "Cum Speed"]
           (mapv last (drop 1 (nth head 1)))))
    (is (= [[1 "1.479" "6:19" "6:19" "4:16" "14.0" "4:16" "14.0"]
            [2 "2.958" "6:16" "12:35" "4:14" "14.2" "4:15" "14.1"]]
           (mapv (fn [row] (mapv last (drop 1 row))) rows))))
  (let [section (nth (render {:page (assoc page :format :timed)
                              :chart [:div "chart"]
                              :laps []
                              :chart-mode :laps}) 2)]
    (is (= [:p {:style {:color "var(--muted)"}} "No laps."]
           (last section)))))

(deftest states-test
  (is (= [:p "Loading runner..."]
         (nth (render {:page nil :state {:loading? true}}) 1)))
  (is (= [:h1 "Runner not found"]
         (nth (render {:page nil :state {:error "HTTP 404"}}) 1)))
  (is (nil? (nth (render {:page nil :state {:loading? true}}) 2))))

(deftest byu-chart-test
  (let [hiccup (render {:page (assoc page :format :byu)
                        :chart [:div "chart"]
                        :pace-window 5})
        section (nth hiccup 2)
        switch (nth section 2)
        buttons (drop 2 switch)]
    (is (= [:div "chart"] (last section)))
    (is (= "Chart" (get-in switch [1 :aria-label])))
    (is (= ["Pace" "Time"] (mapv last buttons)))
    (is (= [true false] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (nil? (nth section 4))))
  (let [hiccup (render {:page (assoc page :format :byu)
                        :chart [:div "chart"]
                        :chart-mode :time
                        :pace-window 5})
        section (nth hiccup 2)
        switch (nth section 2)
        buttons (drop 2 switch)]
    (is (= [:div "chart"] (last section)))
    (is (= [false true] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (nil? (nth section 4)))))
