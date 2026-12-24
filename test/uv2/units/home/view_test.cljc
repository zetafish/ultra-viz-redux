(ns uv2.units.home.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.home.view :as view]))

(deftest loading-state-test
  (is (= [:p "Loading races..."]
         (last (view/home-view {:rows [] :loading? true :error nil})))))

(deftest error-state-test
  (is (= [:p {:style {:color "var(--danger)"}} "Failed to load races: boom"]
         (last (view/home-view {:rows [] :loading? false :error "boom"})))))

(deftest empty-state-test
  (is (= [:p "No races."]
         (last (view/home-view {:rows [] :loading? false :error nil})))))

(deftest rows-test
  (let [row {:key "1"
             :name "A"
             :city "Sittard"
             :country-name "Netherlands"
             :format-label "24h"
             :flag "/flags/nl.svg"
             :href "/race/test-2027"
             :date "DATE"}
        hiccup (view/home-view {:rows [row] :loading? false :error nil})
        table (last hiccup)
        thead (nth table 2)
        tbody (nth table 3)
        tr (second tbody)]
    (is (= :table (first table)))
    (is (= ["Date" "Name" "Format" "Location"]
           (mapv last (rest (first (rest thead))))))
    (is (= "1" (:key (meta tr))))
    (is (= "DATE" (last (nth tr 1))))
    (is (= "A" (last (nth (nth tr 2) 2))))
    (is (= "/race/test-2027" (get-in tr [2 2 1 :href])))
    (is (= "24h" (last (nth tr 3))))
    (is (= "/flags/nl.svg" (get-in (nth tr 4) [2 1 :src])))
    (is (= " Netherlands · Sittard" (nth (nth tr 4) 3)))))

(deftest filter-bar-test
  (let [hiccup (view/home-view {:rows []
                                :loading? false
                                :error nil
                                :filter {:format :timed :length 24}
                                :types [{:value {:format :byu :length nil}
                                         :label "byu"}
                                        {:value {:format :timed :length 24}
                                         :label "24h"}
                                        {:value {:format :timed :length 144}
                                         :label "144h"}]
                                :on-type identity})
        bar (nth hiccup 2)
        buttons (drop 2 bar)]
    (is (= "Race filters" (get-in bar [1 :aria-label])))
    (is (= ["All" "byu" "24h" "144h"] (mapv last buttons)))
    (is (= [false false true false]
           (mapv #(get-in % [1 :aria-pressed]) buttons)))
    (is (= [:p "No races match these filters."] (last hiccup)))))
