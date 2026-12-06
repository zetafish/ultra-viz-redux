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

(defn- by-tags [hiccup tag]
  (filter #(and (vector? %) (= tag (first %)))
          (tree-seq vector? seq hiccup)))

(defn- by-tag [hiccup tag]
  (first (by-tags hiccup tag)))

(deftest onboarding-form-test
  (let [hiccup (view/admin-view {:rows []
                                 :loading? false
                                 :error nil
                                 :form {:race/slug "" :race/name ""}
                                 :form-errors {:race/slug "Slug is required"}
                                 :submit {:status :error :message "HTTP 409"}})
        section (by-tag hiccup :section)
        form (by-tag section :form)
        message (by-tag form :p)]
    (is (= "Onboard a race" (last (by-tag section :h2))))
    (is (= :form (first form)))
    (is (= "HTTP 409" (last message)))
    (is (= "status" (get-in message [1 :role])))))

(deftest onboarding-form-submitting-test
  (let [hiccup (view/admin-view {:rows [] :loading? false :error nil
                                 :form {} :form-errors {}
                                 :submit {:status :submitting}})
        button (by-tag (by-tag hiccup :section) :button)]
    (is (= "Onboarding..." (last button)))
    (is (true? (get-in button [1 :disabled])))))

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
