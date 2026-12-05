(ns uv2.units.home.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.home.view :as view]))

(deftest loading-state-test
  (is (= [:p "Loading events..."]
         (last (view/home-view {:rows [] :loading? true :error nil})))))

(deftest error-state-test
  (is (= [:p {:style {:color "crimson"}} "Failed to load events: boom"]
         (last (view/home-view {:rows [] :loading? false :error "boom"})))))

(deftest empty-state-test
  (is (= [:p "No events."]
         (last (view/home-view {:rows [] :loading? false :error nil})))))

(deftest rows-test
  (let [row {:key "event/a"
             :name "A"
             :city "Sittard"
             :flag "🇳🇱"
             :href "/race/a"
             :date "DATE"}
        hiccup (view/home-view {:rows [row] :loading? false :error nil})
        list (last hiccup)
        li (first (nth list 2))]
    (is (= :ul (first list)))
    (is (= :li (first li)))
    (is (= "event/a" (:key (meta li))))
    (is (= "A" (nth (nth li 2) 2)))
    (is (= "/race/a" (get-in li [2 1 :href])))
    (is (= ["🇳🇱" " " "Sittard"] (vec (drop 2 (nth li 3)))))
    (is (= "DATE" (last (nth li 4))))))
