(ns uv2.units.admin.view-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.units.admin.view :as view]))

(deftest loading-state-test
  (is (= [:p "Loading races..."]
         (last (view/admin-view {:rows [] :loading? true :error nil})))))

(deftest error-state-test
  (is (= [:p {:style {:color "var(--danger)"}} "Failed to load races: boom"]
         (last (view/admin-view {:rows [] :loading? false :error "boom"})))))

(deftest empty-state-test
  (is (= [:p "No races yet."]
         (last (view/admin-view {:rows [] :loading? false :error nil})))))

(defn- by-tags [hiccup tag]
  (filter #(and (vector? %) (= tag (first %)))
          (tree-seq vector? seq hiccup)))

(defn- by-tag [hiccup tag]
  (first (by-tags hiccup tag)))

(defn- switch-label [cell]
  (last (last (last cell))))

(defn- switch-title [cell]
  (get-in cell [2 1 :title]))

(defn- form-by-label [hiccup label]
  (first (filter #(and (vector? %)
                       (= :form (first %))
                       (= label (get-in % [1 :aria-label])))
                 (tree-seq vector? seq hiccup))))

(deftest onboarding-form-test
  (let [hiccup (view/admin-view {:rows []
                                 :loading? false
                                 :error nil
                                 :form {:race/slug "" :race/name ""}
                                 :form-errors {:race/slug "Slug is required"}
                                 :submit {:status :error :message "HTTP 409"}})
        section (by-tag hiccup :section)
        form (form-by-label section "Onboard a race")
        message (first (filter #(= "status" (get-in % [1 :role]))
                               (by-tags form :p)))]
    (is (= "Onboard a race" (last (by-tag section :h2))))
    (is (= :form (first form)))
    (is (= "HTTP 409" (last message)))
    (is (= "status" (get-in message [1 :role])))))

(deftest onboarding-form-submitting-test
  (let [hiccup (view/admin-view {:rows [] :loading? false :error nil
                                 :form {} :form-errors {}
                                 :submit {:status :submitting}})
        button (by-tag (form-by-label hiccup "Onboard a race") :button)]
    (is (= "Onboarding..." (last button)))
    (is (true? (get-in button [1 :disabled])))))

(deftest import-form-test
  (let [hiccup (view/admin-view {:rows [] :loading? false :error nil
                                 :form {} :form-errors {}
                                 :import-url "https://my.raceresult.com/1/results"
                                 :import {:status :error :message "boom"}})
        form (form-by-label hiccup "Import from a results URL")
        input (by-tag form :input)
        message (by-tag form :p)]
    (is (= "https://my.raceresult.com/1/results" (get-in input [1 :value])))
    (is (= "boom" (last message)))))

(deftest rows-test
  (let [row {:id "r1"
             :name "Race"
             :date "DATE"
             :flag "/flags/nl.svg"
             :city "Sittard"
             :source "raceresult · 1 · results"
             :race-status "started"
             :activation-status "deactivated"
             :state "onboarded"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        cells (rest tr)
        switch (by-tag (nth cells 5) :input)]
    (is (= :table (first table)))
    (is (= "r1" (:key (meta tr))))
    (is (= "Race" (last (nth cells 1))))
    (is (= "Off" (switch-label (nth cells 5))))
    (is (= "onboarded" (last (nth cells 6))))
    (is (= "/flags/nl.svg" (get-in (nth cells 3) [2 1 :src])))
    (is (= "switch" (:role (get switch 1))))
    (is (= false (:checked (get switch 1))))
    (is (= ["Edit" "Reset" "Delete"]
           (mapv last (by-tags (first (filter #(seq (by-tags % :button)) cells))
                               :button))))))

(deftest source-is-a-link-test
  (let [row {:id "r1"
             :name "Race"
             :date "DATE"
             :flag "/flags/nl.svg"
             :city "Sittard"
             :source "raceresult · 1 · results"
             :source-url "https://my.raceresult.com/1/results"
             :race-status "started"
             :activation-status "deactivated"
             :state "onboarded"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        source-cell (first (rest tr))
        link (first (filter #(and (vector? %) (= :a (first %)))
                            (tree-seq vector? seq source-cell)))]
    (is (= "\u2197" (last link)))
    (is (= "https://my.raceresult.com/1/results" (get-in link [1 :href])))
    (is (= "_blank" (get-in link [1 :target])))
    (is (= "Open source: raceresult · 1 · results" (get-in link [1 :aria-label])))))

(deftest delete-dialog-test
  (let [hiccup (view/admin-view {:rows [{:id "r1" :name "Test 24h" :date "DATE" :flag nil :city "Sittard"
                                         :source "s" :source-url nil
                                         :race-status "started"
                                         :activation-status "deactivated"
                                         :state "onboarded"}] :loading? false :error nil
                                 :delete {:name "Test 24h"
                                          :slug "test-2027"
                                          :input "test-202"}
                                 :on-delete-change identity
                                 :on-delete-confirm identity
                                 :on-delete-cancel identity})
        dialog (first (filter #(= "dialog" (get-in % [1 :role])) (by-tags hiccup :div)))
        heading (by-tag dialog :h2)
        input (by-tag dialog :input)
        buttons (by-tags dialog :button)
        submit (first (filter #(= "submit" (get-in % [1 :type])) buttons))]
    (is (= "Delete Test 24h?" (last heading)))
    (is (= "delete-slug" (get-in input [1 :id])))
    (is (= "test-2027" (re-find #"test-2027" (last (by-tag dialog :label)))))
    (is (true? (get-in submit [1 :disabled])))
    (is (= "Cancel" (last (first buttons))))))

(deftest delete-submits-when-slug-matches-test
  (let [hiccup (view/admin-view {:rows [{:id "r1" :name "Test 24h" :date "DATE" :flag nil :city "Sittard"
                                         :source "s" :source-url nil
                                         :race-status "started"
                                         :activation-status "deactivated"
                                         :state "onboarded"}] :loading? false :error nil
                                 :delete {:name "Test 24h"
                                          :slug "test-2027"
                                          :input "test-2027"}
                                 :on-delete-change identity
                                 :on-delete-confirm identity
                                 :on-delete-cancel identity})
        dialog (first (filter #(= "dialog" (get-in % [1 :role])) (by-tags hiccup :div)))
        submit (first (filter #(= "submit" (get-in % [1 :type]))
                              (by-tags dialog :button)))]
    (is (not (true? (get-in submit [1 :disabled]))))
    (is (= "Delete" (last submit)))))

(deftest edit-is-disabled-for-live-data-test
  (let [row {:id "r1"
             :name "Race"
             :date "DATE"
             :flag "/flags/nl.svg"
             :city "Sittard"
             :source "raceresult · 1 · results"
             :race-status "started"
             :activation-status "deactivated"
             :state "paused"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        actions (first (filter #(seq (by-tags % :button)) (rest tr)))
        edit-button (first (filter #(= "Edit" (last %))
                                   (by-tags actions :button)))]
    (is (true? (get-in edit-button [1 :disabled])))
    (is (some? (get-in edit-button [1 :title])))))

(deftest edit-form-test
  (let [hiccup (view/admin-view
                {:rows [{:id "r1" :name "Race" :state "onboarded"}]
                 :loading? false :error nil
                 :form {:race/slug "race"
                        :source/type "event/raceresult"
                        :source/event-id "123"
                        :source/page "results"
                        :source/list ""
                        :source/contest ""}
                 :form-errors {}
                 :submit {:status :submitting}
                 :edit {:id 1
                        :race-name "Race"
                        :form {}
                        :errors {}
                        :submit {:status :submitting}}})
        form (form-by-label hiccup "Edit race")
        buttons (by-tags form :button)]
    (is (= :form (first form)))
    (is (some #(= "Updating..." (last %)) buttons))
    (is (some #(= "Cancel" (last %)) buttons))
    (is (nil? (get-in (first (by-tags form :input)) [1 :disabled])))))


(deftest activation-switch-test
  (let [row {:id "r1" :name "Race" :date "DATE" :flag nil :city "Sittard"
             :source "s" :source-url nil :race-status "started"
             :activation-status "activated" :state "fetching"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        cells (rest tr)
        switch (by-tag (nth cells 5) :input)]
    (is (= "On" (switch-label (nth cells 5))))
    (is (= "true" (:aria-checked (get switch 1))))
    (is (true? (:disabled (get switch 1))))
    (is (nil? (:on-change (get switch 1))))
    (is (= "Activation in progress." (switch-title (nth cells 5))))))

(deftest activation-switch-toggles-test
  (let [toggles (atom [])
        row {:id 7 :name "Race" :date "DATE" :flag nil :city "Sittard"
             :source "s" :source-url nil :race-status "started"
             :activation-status "deactivated" :state "onboarded"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil
                                 :on-toggle (fn [id active?]
                                              (swap! toggles conj [id active?]))})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        cells (rest tr)
        switch (by-tag (nth cells 5) :input)
        on-change (get-in switch [1 :on-change])]
    (is (= "Off" (switch-label (nth cells 5))))
    (is (= false (:checked (get switch 1))))
    (is (nil? (:disabled (get switch 1))))
    (on-change nil)
    (is (= [[7 true]] @toggles))))

(deftest activation-switch-optimistic-and-rollback-test
  (let [row {:id 7 :name "Race" :date "DATE" :flag nil :city "Sittard"
             :source "s" :source-url nil :race-status "started"
             :activation-status "deactivated" :state "onboarded"}
        cell (fn [action]
               (let [hiccup (view/admin-view {:rows [row] :loading? false
                                              :error nil :action action
                                              :on-toggle (fn [_ _])})
                     table (last (last hiccup))
                     tr (first (second (nth table 3)))
                     cells (rest tr)]
                 (nth cells 5)))]
    (let [c (cell {:id 7 :action "activate" :active? true
                   :status :loading :message "Working..."})
          switch (by-tag c :input)]
      (is (= "On" (switch-label c)))
      (is (= true (:checked (get switch 1))))
      (is (true? (:disabled (get switch 1))))
      (is (nil? (:on-change (get switch 1))))
      (is (= "Working..." (switch-title c))))
    (let [c (cell {:status :error :message "boom"})
          switch (by-tag c :input)]
      (is (= "Off" (switch-label c)))
      (is (= false (:checked (get switch 1))))
      (is (nil? (:disabled (get switch 1))))
      (is (fn? (:on-change (get switch 1)))))))

(deftest activation-switch-disabled-for-archived-test
  (let [row {:id 7 :name "Race" :date "DATE" :flag nil :city "Sittard"
             :source "s" :source-url nil :race-status "finished"
             :activation-status "activated" :state "archived"}
        hiccup (view/admin-view {:rows [row] :loading? false :error nil})
        table (last (last hiccup))
        tr (first (second (nth table 3)))
        cells (rest tr)
        cell (nth cells 5)
        switch (by-tag cell :input)]
    (is (= "On" (switch-label cell)))
    (is (true? (:disabled (get switch 1))))
    (is (= "Finished race is archived." (switch-title cell)))))
