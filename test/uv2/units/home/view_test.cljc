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
             :flag "/flags/nl.svg"
             :href "/race/test-2027"
             :date "DATE"}
        hiccup (view/home-view {:rows [row] :loading? false :error nil})
        list (last hiccup)
        li (first (nth list 2))]
    (is (= :ul (first list)))
    (is (= :li (first li)))
    (is (= "1" (:key (meta li))))
    (is (= :a (first (nth li 2))))
    (is (= "A" (nth (nth li 2) 2)))
    (is (= "/race/test-2027" (get-in li [2 1 :href])))
    (is (= "/flags/nl.svg" (get-in (nth li 3) [2 1 :src])))
    (is (= "Sittard" (last (nth li 3))))
    (is (= "DATE" (last (nth li 4))))))

(deftest filter-bar-test
  (let [hiccup (view/home-view {:rows []
                                :loading? false
                                :error nil
                                :filter {:format :timed :length nil}
                                :formats [{:value :timed :label "Timed"}]
                                :lengths [{:value 24 :label "24h"}]
                                :on-format identity
                                :on-length identity})
        bar (nth hiccup 2)
        labels (fn [group] (mapv last (drop 2 (nth group 3))))]
    (is (= "Race filters" (get-in bar [1 :aria-label])))
    (is (= ["All" "Timed"] (labels (nth bar 2))))
    (is (= ["All" "24h"] (labels (nth bar 3))))
    (is (= [:p "No races match these filters."] (last hiccup)))))
