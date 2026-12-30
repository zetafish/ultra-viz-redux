(ns uv2.units.race.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.race.view :as view]))

(def ^:private data
  {:name "Race A"
   :date "DATE"
   :flag "/flags/nl.svg"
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
           :time-seconds 86352
           :lap-seconds [300 320 280]
           :lap-paces [300 320 280]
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
           :time-seconds 86420
           :lap-seconds [330 360 540 690]
           :lap-paces [330 360 540 690]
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
    (is (= "/flags/nl.svg" (get-in (nth div 3) [1 1 :src])))
    (is (= "Sittard, Netherlands" (last (nth div 3))))
    (is (= "https://example.test/results" (get-in link [1 :href])))
    (is (= "Official results ↗" (last link)))))

(deftest no-results-link-test
  (let [div (get-in (render {:event (assoc data :results-url nil)}) [2 2])]
    (is (nil? (last div)))))

(deftest syncing-indicator-test
  (let [banner (nth (render {:sync {:syncing? true
                                    :completed 2
                                    :total 37}})
                    3)]
    (is (= :p (first banner)))
    (is (= "status" (get-in banner [1 :role])))
    (is (= "Syncing race data: 2 of 37 runners fetched" (last banner))))
  (is (= "Syncing race data..."
         (last (nth (render {:sync {:syncing? true}}) 3))))
  (is (nil? (some #(and (vector? %)
                        (= "status" (get-in % [1 :role])))
                  (render {})))))

(deftest incomplete-indicator-test
  (let [banner (nth (render {:sync {:incomplete? true}}) 3)]
    (is (= :p (first banner)))
    (is (= "status" (get-in banner [1 :role])))
    (is (re-find #"incomplete" (last banner))))
  (is (nil? (some #(and (vector? %)
                        (re-find #"incomplete" (str (last %))))
                  (render {:sync {:incomplete? false}})))))

(deftest syncing-empty-standings-test
  (let [table (last (render {:sync {:syncing? true}
                             :standings {:loading? false
                                         :error nil
                                         :syncing? true
                                         :rows []}}))]
    (is (= [:p "Standings will appear as runners are synced."] table))))

(deftest race-facts-test
  (let [facts [{:label "Format" :value "Timed · 24 hours"}
               {:label "Lap distance" :value "0.4 km"}
               {:label "Runners" :value "121"}
               {:label "Timezone" :value "Europe/Madrid"}]
        header (nth (render {:event (assoc data :facts facts)}) 2)
        details (nth header 3)]
    (is (= :dl (first details)))
    (is (= "Race details" (get-in details [1 :aria-label])))
    (is (= [["Format" "Timed · 24 hours"]
            ["Lap distance" "0.4 km"]
            ["Runners" "121"]
            ["Timezone" "Europe/Madrid"]]
           (mapv (fn [item]
                   [(last (nth item 2)) (last (nth item 3))])
                 (drop 2 details)))))
  (let [header (nth (render {}) 2)]
    (is (nil? (nth header 3)))))

(deftest standings-table-test
  (let [hiccup (render {})
        table (last hiccup)
        thead (nth table 2)
        tbody (nth table 3)
        headers (mapv last (nth (nth thead 1) 1))
        row (first (nth tbody 1))]
    (is (= :table (first table)))
    (is (= ["Pos" "Name" "Laps" "Distance (km)" "Rest (m)" "Time" "Avg pace" "Last lap"]
           headers))
    (is (= "Anna de Vries" (last (nth (nth row 2) 2))))
    (is (= "#/race/a/runner/r1" (get-in row [2 2 1 :href])))
    (is (= [1 24 "160.900" 900 "23:59:12" "4:29" "12:38"]
           (mapv (fn [i] (last (nth row i))) [1 3 4 5 6 7 8])))
    (is (= 2 (count (nth tbody 1))))))

(deftest mode-switch-test
  (let [switch (nth (render {}) 3)
        buttons (drop 2 switch)]
    (is (= :div (first switch)))
    (is (= "Table view" (get-in switch [1 :aria-label])))
    (is (= ["Ranking" "Laps"] (mapv last buttons)))
    (is (= [true false] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [false true]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (render {:mode :pace}) 3)))))
    (is (= ["Ranking" "Laps"]
           (mapv last (drop 2 (nth (render {:event (assoc data :format :byu)})
                                   3)))))))

(deftest pace-table-test
  (let [table (last (render {:mode :pace}))
        thead (nth table 2)
        tbody (nth table 3)
        head-row (nth thead 1)
        row (first (nth tbody 1))
        strip (nth (nth (nth row 5) 2) 2)
        bars (drop 2 strip)]
    (is (= ["" "" "Laps" "Distance (km)"]
           (mapv #(nth % 2) (take 4 (drop 1 head-row)))))
    (is (= ["0h" "2h" "4h" "6h" "8h" "10h" "12h" "14h"
            "16h" "18h" "20h" "22h" "24h"]
           (mapv last (first (drop 2 (nth (nth head-row 5) 2))))))
    (is (= 6 (count row)))
    (is (= "fixed" (get-in table [1 :style :table-layout])))
    (is (= "2.5rem" (get-in head-row [1 1 :style :width])))
    (is (= "10rem" (get-in head-row [2 1 :style :width])))
    (is (= "hidden" (get-in row [2 1 :style :overflow])))
    (is (= "Anna de Vries" (last (nth (nth row 2) 2))))
    (is (= [24 "160.900"] (mapv #(last (nth row %)) [3 4])))
    (is (= :div (first strip)))
    (is (= ["300 1 0" "320 1 0" "280 1 0"]
           (mapv #(get-in % [1 :style :flex]) bars)))
    (is (= ["var(--lap-pace-3)" "var(--lap-pace-4)" "var(--lap-pace-3)"]
           (mapv #(get-in % [1 :style :background]) bars)))
    (is (= "Anna de Vries · Lap 1 · 5:00 · 5:00/km"
           (get-in (first bars) [1 :data-tip])))))

(deftest dense-lap-strip-test
  (let [standings {:loading? false
                   :error nil
                   :rows [{:id "d1"
                           :position 1
                           :name "Dense"
                           :laps 121
                           :km "48.400"
                           :time-seconds 7260
                           :lap-seconds (vec (repeat 121 60))
                           :lap-paces (vec (repeat 121 60))}]}
        table (last (render {:mode :pace :standings standings}))
        tbody (nth table 3)
        row (first (nth tbody 1))
        strip (nth (nth (nth row 5) 2) 2)
        flex strip
        bars (drop 2 flex)]
    (is (nil? (get-in flex [1 :style :gap])))
    (is (= 121 (count bars)))
    (is (every? #(nil? (get-in % [1 :style :min-width])) bars))))

(deftest strip-width-gap-test
  (let [standings {:loading? false
                   :error nil
                   :rows [{:id "d1"
                           :position 1
                           :name "Dense"
                           :laps 121
                           :km "48.400"
                           :time-seconds 7260
                           :lap-seconds (vec (repeat 121 60))
                           :lap-paces (vec (repeat 121 60))}]}
        flex-at (fn [width]
                  (let [table (last (render {:mode :pace
                                             :standings standings
                                             :strip-width width}))
                        row (first (nth (nth table 3) 1))]
                    (nth (nth (nth row 5) 2) 2)))
        wide (flex-at 600)
        narrow (flex-at 400)]
    (is (= "1px" (get-in wide [1 :style :gap])))
    (is (= "1px" (get-in (first (drop 2 wide)) [1 :style :min-width])))
    (is (nil? (get-in narrow [1 :style :gap])))
    (is (nil? (get-in (first (drop 2 narrow)) [1 :style :min-width])))))

(deftest block-switch-test
  (let [control (nth (render {:mode :pace}) 5)
        select (nth control 3)
        options (drop 2 select)]
    (is (= "Laps per block" (last (nth control 2))))
    (is (= "laps-per-block" (get-in select [1 :id])))
    (is (= "1" (get-in select [1 :value])))
    (is (= ["1 lap" "2 laps" "3 laps" "4 laps" "5 laps" "10 laps"
            "20 laps" "50 laps"]
           (mapv last options)))
    (is (= "5" (get-in (nth (render {:mode :pace :laps-per-block 5}) 5)
                       [3 1 :value]))))
  (let [byu-control (nth (render {:mode :pace
                                  :event (assoc data :format :byu)})
                         5)]
    (is (not= :select (first (nth byu-control 3))))))

(deftest grouped-lap-gap-test
  (let [row {:id "g1" :position 1 :name "Grouper" :laps 600
             :km "240.000" :time-seconds 86400
             :lap-seconds (vec (repeat 600 144))
             :lap-paces (vec (repeat 600 360))}
        standings {:loading? false :error nil :rows [row]}
        render-strip (fn [opts]
                       (let [table (last (render (merge {:mode :pace
                                                         :standings standings
                                                         :strip-width 808}
                                                        opts)))
                             row (first (nth (nth table 3) 1))]
                         (nth (nth (nth row 5) 2) 2)))
        one (render-strip {})
        two (render-strip {:laps-per-block 2})]
    (is (= 600 (count (drop 2 one))))
    (is (nil? (get-in one [1 :style :gap])))
    (is (= 300 (count (drop 2 two))))
    (is (= "1px" (get-in two [1 :style :gap])))
    (is (= "1px" (get-in (nth two 2) [1 :style :min-width])))
    (is (= "Grouper · Laps 1–2 · 4:48 · 6:00/km"
           (get-in (nth two 2) [1 :data-tip])))))

(deftest pace-block-aggregation-test
  (let [standings {:loading? false
                   :error nil
                   :rows [{:id "r1"
                           :position 1
                           :name "Anna"
                           :laps 5
                           :km "2.000"
                           :time-seconds 1610
                           :lap-seconds [300 320 280 400 310]
                           :lap-paces [300 320 280 400 310]}]}
        table (last (render {:mode :pace :standings standings
                             :laps-per-block 2}))
        row (first (nth (nth table 3) 1))
        strip (nth (nth (nth row 5) 2) 2)
        bars (drop 2 strip)]
    (is (= 3 (count bars)))
    (is (= ["620 1 0" "680 1 0" "310 1 0"]
           (mapv #(get-in % [1 :style :flex]) bars)))
    (is (= ["Anna · Laps 1–2 · 10:20 · 5:10/km"
            "Anna · Laps 3–4 · 11:20 · 5:40/km"
            "Anna · Lap 5 · 5:10 · 5:10/km"]
           (mapv #(get-in % [1 :data-tip]) bars)))
    (is (= ["var(--lap-pace-3)" "var(--lap-pace-4)" "var(--lap-pace-3)"]
           (mapv #(get-in % [1 :style :background]) bars)))))

(deftest lap-tooltip-hours-test
  (let [standings {:loading? false
                   :error nil
                   :rows [{:position 1
                           :name "Slow"
                           :time-seconds 3700
                           :lap-seconds [3700]
                           :lap-paces [3700]}]}
        table (last (render {:mode :pace :standings standings}))
        tbody (nth table 3)
        row (first (nth tbody 1))
        strip (nth (nth (nth row 5) 2) 2)
        bar (first (drop 2 strip))]
    (is (= "Slow · Lap 1 · 1:01:40 · 1:01:40/km"
           (get-in bar [1 :data-tip])))))

(deftest own-median-color-buckets-test
  (let [tbody (nth (last (render {:mode :pace})) 3)
        row (second (nth tbody 1))
        strip (nth (nth (nth row 5) 2) 2)
        bars (drop 2 strip)]
    (is (= ["var(--lap-pace-1)" "var(--lap-pace-2)" "var(--lap-pace-5)" "var(--lap-pace-7)"]
           (mapv #(get-in % [1 :style :background]) bars)))))

(deftest field-median-color-buckets-test
  (let [tbody (nth (last (render {:mode :pace :bucket-mode :field-median})) 3)
        row (second (nth tbody 1))
        strip (nth (nth (nth row 5) 2) 2)
        bars (drop 2 strip)]
    (is (= ["var(--lap-pace-4)" "var(--lap-pace-4)" "var(--lap-pace-6)" "var(--lap-pace-3)"]
           (mapv #(get-in % [1 :style :background]) bars)))))

(deftest bucket-switch-test
  (let [pace-view (render {:mode :pace})
        switch (nth pace-view 4)
        buttons (drop 2 (nth switch 3))]
    (is (= :div (first switch)))
    (is (= "Lap color by" (last (nth switch 2))))
    (is (= "Lap color buckets" (get-in switch [3 1 :aria-label])))
    (is (= ["Absolute" "Own median" "Field median"] (mapv last buttons)))
    (is (= [false true false] (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [false false true]
           (mapv #(get-in % [1 :aria-pressed])
                 (drop 2 (nth (nth (render {:mode :pace :bucket-mode :field-median}) 4) 3)))))
    (is (not= "Lap color buckets"
              (get-in (nth (render {:mode :ranking}) 3) [1 :aria-label])))))

(deftest bucket-legend-test
  (let [legend (nth (render {:mode :pace}) 6)
        items (drop 2 legend)]
    (is (= :div (first legend)))
    (is (= "Lap color legend" (get-in legend [1 :aria-label])))
    (is (= ["over 20% faster" "10–20% faster" "0–10% faster"
            "0–10% slower" "+10–25%" "+25–50%" "+50–75%" "over 1.75×"]
           (mapv #(get-in % [3 2]) items)))
    (is (= ["var(--lap-pace-1)" "var(--lap-pace-2)" "var(--lap-pace-3)"
            "var(--lap-pace-4)" "var(--lap-pace-5)" "var(--lap-pace-6)"
            "var(--lap-pace-7)" "var(--lap-pace-8)"]
           (mapv #(get-in % [2 1 :style :background]) items))))
  (let [legend (nth (render {:mode :pace :bucket-mode :field-median}) 6)
        items (drop 2 legend)]
    (is (= ["over 20% faster" "10–20% faster" "0–10% faster"
            "0–10% slower" "+10–25%" "+25–50%" "+50–75%" "over 1.75×"]
           (mapv #(get-in % [3 2]) items)))))

(deftest absolute-color-buckets-test
  (let [tbody (nth (last (render {:mode :pace :bucket-mode :absolute})) 3)
        anna (first (nth tbody 1))
        marco (second (nth tbody 1))
        anna-bars (drop 2 (nth (nth (nth anna 5) 2) 2))
        marco-bars (drop 2 (nth (nth (nth marco 5) 2) 2))]
    (is (= ["var(--lap-pace-2)" "var(--lap-pace-2)" "var(--lap-pace-1)"]
           (mapv #(get-in % [1 :style :background]) anna-bars)))
    (is (= ["var(--lap-pace-3)" "var(--lap-pace-3)"
            "var(--lap-pace-6)" "var(--lap-pace-8)"]
           (mapv #(get-in % [1 :style :background]) marco-bars))))
  (let [legend (nth (render {:mode :pace :bucket-mode :absolute}) 6)
        items (drop 2 legend)]
    (is (= ["< 4:46 /km" "4:46–5:28 /km" "5:28–6:15 /km"
            "6:15–7:09 /km" "7:09–8:12 /km" "8:12–9:23 /km"
            "9:23–10:45 /km" "≥ 10:45 /km"]
           (mapv #(get-in % [3 2]) items)))
    (is (= ["var(--lap-pace-1)" "var(--lap-pace-2)" "var(--lap-pace-3)"
            "var(--lap-pace-4)" "var(--lap-pace-5)" "var(--lap-pace-6)"
            "var(--lap-pace-7)" "var(--lap-pace-8)"]
           (mapv #(get-in % [2 1 :style :background]) items)))))

(deftest standings-states-test
  (is (= [:p "Loading standings..."]
         (last (render {:standings {:loading? true}}))))
  (is (= [:p {:style {:color "var(--danger)"}} "Failed to load standings: boom"]
         (last (render {:standings {:error "boom"}}))))
  (is (= [:p "No standings."]
         (last (render {:standings {:rows []}})))))

(deftest states-test
  (is (= [:h1 "Event not found"]
         (nth (render {:event nil :standings nil}) 2)))
  (is (= [:p "Loading event..."]
         (nth (render {:event nil :loading? true :standings nil}) 2))))

(def ^:private byu-data (assoc data :format :byu))

(def ^:private byu-standings
  {:loading? false
   :error nil
   :rows [{:id "r1"
           :href "#/race/a/runner/r1"
           :position 1
           :name "Anna de Vries"
           :laps 3
           :km "20.112"
           :time-seconds 8929
           :lap-seconds [2629 2700 3600]
           :lap-paces [392 400 500]
           :time "02:28:49"
           :avg-pace "7:25"
           :last-lap "1:00:00"
           :last-lap-seconds 3600}
          {:id "r2"
           :href "#/race/a/runner/r2"
           :position 2
           :name "Marco Janssen"
           :laps 2
           :km "13.408"
           :time-seconds 5960
           :lap-seconds [2900 3060]
           :lap-paces [430 450]
           :time "01:39:20"
           :avg-pace "7:40"
           :last-lap "51:00"
           :last-lap-seconds 3060}]})

(deftest byu-ranking-test
  (let [hiccup (render {:event byu-data :standings byu-standings})
        table (last hiccup)
        thead (nth table 2)
        tbody (nth table 3)
        headers (mapv last (nth (nth thead 1) 1))
        row (first (nth tbody 1))]
    (is (= ["Pos" "Name" "Laps" "Distance (km)" "Time" "Avg pace"
            "Last lap" "To spare"]
           headers))
    (is (= "0:00" (last (last row))))
    (is (= "9:00" (last (last (second (nth tbody 1))))))))

(deftest byu-pace-test
  (let [hiccup (render {:event byu-data :standings byu-standings :mode :pace})
        table (last hiccup)
        thead (nth table 2)
        tbody (nth table 3)
        head-row (nth thead 1)
        row (first (nth tbody 1))
        strip (nth (nth row 5) 2)
        bars (->> (drop 2 strip)
                  (filter #(= "lap-bar byu-lap-bar" (get-in % [1 :class])))
                  vec)
        bar1 (first bars)
        bar3 (nth bars 2)]
    (is (= ["1" "6" "12" "18" "24"]
           (mapv last (nth (nth (nth head-row 5) 2) 2))))
    (is (= ["Laps" "Distance (km)"] (mapv #(last (nth head-row %)) [3 4])))
    (is (= 6 (count row)))
    (is (= [3 "20.112"] (mapv #(last (nth row %)) [3 4])))
    (is (= 3 (count bars)))
    (is (= "Anna de Vries · Lap 1 · 43:49 · 6:32/km · 16:11 to spare"
           (get-in bar1 [1 :data-tip])))
    (is (= ["1 1 0" "1 1 0" "1 1 0"]
           (mapv #(get-in % [1 :style :flex]) bars)))
    (is (= "var(--lap-pace-5)" (get-in bar3 [1 :style :background-color])))
    (is (= "var(--lap-pace-3)" (get-in bar1 [1 :style :background-color])))))

(deftest byu-axis-snaps-to-leagues-test
  (let [render-row (fn [n]
                     (let [row {:id "r" :position 1 :name "Solo" :laps n :km "0"
                                :lap-seconds (vec (repeat n 3000))
                                :lap-paces (vec (repeat n 450))}
                           hiccup (render {:event byu-data
                                           :standings {:loading? false :rows [row]}
                                           :mode :pace})
                           table (last hiccup)
                           head-row (nth (nth table 2) 1)
                           tbody (nth table 3)
                           strip (get-in (first (nth tbody 1)) [5 2])]
                       {:labels (mapv last (nth (nth (nth head-row 5) 2) 2))
                        :filler (get-in (last (drop 2 strip)) [1 :style :flex-grow])}))]
    (is (= ["1" "6" "12" "18" "24"] (:labels (render-row 5))))
    (is (= 19 (:filler (render-row 5))))
    (is (= ["1" "6" "12" "18" "24"] (:labels (render-row 13))))
    (is (= 11 (:filler (render-row 13))))
    (is (= ["1" "6" "12" "18" "24"] (:labels (render-row 24))))
    (is (nil? (:filler (render-row 24))))))

(deftest byu-stopped-runner-test
  (let [rows (nth (nth (last (render {:event byu-data
                                      :standings byu-standings
                                      :mode :pace})) 3) 1)
        marco (nth rows 1)
        cells (drop 2 (get-in marco [5 2]))]
    (is (= 2 (count (filter #(get-in % [1 :class]) cells))))
    (is (nil? (get-in (last cells) [1 :class])))
    (is (= 22 (get-in (last cells) [1 :style :flex-grow])))))

(deftest byu-slowing-test
  (let [rows [{:position 1 :name "Quick" :lap-seconds (vec (repeat 6 3000))
               :lap-paces (vec (repeat 6 450))}
              {:position 2 :name "Fading"
               :lap-seconds [3000 3000 3000 3000 3000 3000 3300 3300]
               :lap-paces [450 450 450 450 450 450 495 495]}]
        render-row (fn [hiccup]
                     (first (filter #(= "Fading" (get-in % [2 2]))
                                    (nth (nth (last hiccup) 3) 1))))
        render-bars (fn [bucket-mode]
                      (let [hiccup (render {:event byu-data
                                            :standings {:loading? false :rows rows}
                                            :mode :pace :bucket-mode bucket-mode})
                            row (render-row hiccup)]
                        [row (drop 2 (get-in row [5 2]))]))
        dark? #(get-in % [1 :style :background-image])
        [row bars] (render-bars :margin)
        [_ own-bars] (render-bars :own-median)
        [_ field-bars] (render-bars :field-median)]
    (is (= "Fading" (get-in row [2 2])))
    (is (nil? (dark? (nth bars 5))))
    (is (every? dark? (drop 6 (filter #(get-in % [1 :class]) bars))))
    (is (not-any? dark? own-bars))
    (is (not-any? dark? field-bars))))

(deftest byu-margin-test
  (let [rows [{:position 1 :name "Bea" :lap-seconds [3600 3300 3000]
               :lap-paces [600 550 500]}]
        hiccup (render {:event byu-data
                        :standings {:loading? false :rows rows}
                        :mode :pace :bucket-mode :margin})
        row (first (nth (nth (last hiccup) 3) 1))
        bars (->> (drop 2 (get-in row [5 2]))
                  (filter #(= "lap-bar byu-lap-bar" (get-in % [1 :class]))))]
    (is (= ["var(--margin-8)" "var(--margin-7)" "var(--margin-6)"]
           (mapv #(get-in % [1 :style :background-color]) bars))))
  (let [switch (nth (render {:event byu-data :mode :pace}) 4)
        buttons (drop 2 (nth switch 3))]
    (is (= ["Own median" "Field median" "Margin"]
           (mapv last buttons))))
  (let [legend (nth (render {:event byu-data :mode :pace
                             :bucket-mode :margin}) 5)
        items (take 9 (drop 2 legend))
        extras (drop 11 legend)]
    (is (= ["18:00 or more" "15–18 min" "12–15 min" "10–12 min"
            "8–10 min" "6–8 min" "4–6 min" "2–4 min" "under 2:00"]
           (mapv #(get-in % [3 2]) items)))
    (is (= ["var(--margin-0)" "var(--margin-1)" "var(--margin-2)"
            "var(--margin-3)" "var(--margin-4)" "var(--margin-5)"
            "var(--margin-6)" "var(--margin-7)" "var(--margin-8)"]
           (mapv #(get-in % [2 1 :style :background]) items)))
    (is (= ["slowing lap"] (mapv #(get-in % [3 2]) extras)))
    (is (= "var(--margin-4)" (get-in (first extras) [2 1 :style :background]))))
  (let [legend (nth (render {:event byu-data :mode :pace}) 5)]
    (is (empty? (drop 11 legend))))
  (let [hiccup (render {:event byu-data :mode :pace :bucket-mode :absolute})]
    (is (= ["Own median" "Field median" "Margin"]
           (mapv last (drop 2 (nth (nth hiccup 4) 3)))))
    (is (= ["over 20% faster" "10–20% faster" "0–10% faster"
            "0–10% slower" "+10–25%" "+25–50%" "+50–75%" "over 1.75×"]
           (mapv #(get-in % [3 2]) (drop 2 (nth hiccup 5)))))))

(deftest timeline-control-test
  (let [pinned (atom ::unset)
        hiccup (render {:race-max 86400 :t 2400 :on-t #(reset! pinned %)})
        control (nth hiccup 3)
        input (nth control 3)
        readout (nth control 4)
        live (nth control 5)]
    (is (= "Time travel" (get-in control [1 :aria-label])))
    (is (= "range" (get-in input [1 :type])))
    (is (= 0 (get-in input [1 :min])))
    (is (= 86400 (get-in input [1 :max])))
    (is (= 2400 (get-in input [1 :value])))
    (is (= "Pinned at 0:40:00" (get-in input [1 :aria-valuetext])))
    (is (= "Pinned at 0:40:00" (last readout)))
    (is (not (get-in live [1 :disabled])))
    ((get-in live [1 :on-click]))
    (is (nil? @pinned))))

(deftest shared-position-row-keys-test
  (let [rows [{:id "a" :position 1 :name "A" :laps 3 :km "20.112"
               :lap-seconds [1000 1000 1000] :lap-paces [149 149 149]}
              {:id "b" :position 1 :name "B" :laps 3 :km "20.112"
               :lap-seconds [1000 1000 1000] :lap-paces [149 149 149]}]
        hiccup (render {:event byu-data
                        :standings {:loading? false :rows rows}
                        :mode :pace})
        tbody (nth (last hiccup) 3)
        row-keys (mapv (comp :key meta) (nth tbody 1))]
    (is (= ["a" "b"] row-keys))))
