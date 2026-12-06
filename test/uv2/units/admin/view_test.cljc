(ns uv2.units.admin.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.admin.view :as view]))

(deftest loading-state-test
  (is (= [:p "Loading races..."]
         (last (view/admin-view {:rows [] :loading? true :error nil})))))

(deftest error-state-test
  (is (= [:p {:style {:color "crimson"}} "Failed to load races: boom"]
         (last (view/admin-view {:rows [] :loading? false :error "boom"})))))

(deftest empty-state-test
  (is (= [:p "No races yet."]
         (last (view/admin-view {:rows [] :loading? false :error nil})))))

(deftest rows-test
  (let [row {:id "r1"
             :name "Race"
             :date "DATE"
             :flag "🇳🇱"
             :city "Sittard"
             :source "raceresult · 1 · results"
             :state "onboarded"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last hiccup)
        tr (first (second (nth table 3)))]
    (is (= :table (first table)))
    (is (= "r1" (:key (meta tr))))
    (is (= ["Race" "DATE" "🇳🇱 Sittard" "raceresult · 1 · results" "onboarded"]
           (mapv last (rest tr))))))
