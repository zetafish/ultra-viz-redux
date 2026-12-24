(ns uv2.units.admin.view
  (:require [uv2.view.flag :as flag]))

(def ^:private cell
  {:padding "0.35rem 0.6rem"
   :border-bottom "1px solid var(--border)"
   :text-align "left"})

(def ^:private columns
  ["" "Name" "Date" "Location" "Race status" "Active" "State"
   "Actions"])

(def ^:private action-button-style
  {:margin-right "0.35rem"
   :padding "0.2rem 0.5rem"
   :border "1px solid var(--border-input)"
   :border-radius "4px"
   :background "var(--surface)"
   :font-size "0.8rem"
   :cursor "pointer"})

(defn- action-button [label on-click {:keys [disabled title]}]
  [:button (cond-> {:type "button"
                    :on-click on-click
                    :style action-button-style}
             disabled (assoc :disabled true :title title))
   label])

(def ^:private input-style
  {:padding "0.35rem 0.5rem"
   :border "1px solid var(--border-input)"
   :border-radius "4px"
   :background "var(--surface)"
   :color "var(--text)"
   :font-size "0.95rem"})

(defn- field [{:keys [field label type value error on-change placeholder step
                      disabled]}]
  [:div {:style {:display "flex" :flex-direction "column" :gap "0.25rem"}}
   [:label {:for (name field) :style {:font-size "0.85rem" :color "var(--label)"}} label]
   [:input (cond-> {:id (name field)
                    :name (name field)
                    :type (or type "text")
                    :value (or value "")
                    :placeholder placeholder
                    :style (cond-> input-style
                             error (assoc :border-color "var(--danger)")
                             disabled (assoc :background "var(--disabled-bg)" :color "var(--disabled-fg)"))
                    :on-change (when on-change #(on-change field %))}
             error (assoc :aria-invalid "true")
             step (assoc :step step)
             disabled (assoc :disabled true :read-only true))]
   (when error
     [:span {:style {:color "var(--danger)" :font-size "0.8rem"}} error])])

(defn- select-field [{:keys [field label value options on-change disabled]}]
  [:div {:style {:display "flex" :flex-direction "column" :gap "0.25rem"}}
   [:label {:for (name field) :style {:font-size "0.85rem" :color "var(--label)"}} label]
   [:select {:id (name field)
             :name (name field)
             :value (or value "")
             :style (cond-> input-style
                      disabled (assoc :background "var(--disabled-bg)" :color "var(--disabled-fg)"))
             :disabled disabled
             :on-change (when on-change #(on-change field %))}
    (for [[option option-label] options]
      ^{:key option}
      [:option {:value option} option-label])]])

(defn- submit-message [{:keys [status message]}]
  (when (and message (not= :idle status))
    [:p {:role "status"
         :style {:margin "0" :font-size "0.9rem"
                 :color (if (= :error status) "var(--danger)" "var(--success)")}}
     message]))

(defn- import-form [{:keys [import-url import on-url-change on-import]}]
  (let [loading? (= :loading (:status import))]
    [:form {:on-submit on-import
            :aria-label "Import from a results URL"
            :style {:margin "0 0 1rem"}}
     [:label {:for "import-url" :style {:font-size "0.85rem" :color "var(--label)"}}
      "Import from a results URL"]
     [:div {:style {:display "flex" :gap "0.5rem" :margin-top "0.25rem"}}
      [:input {:id "import-url"
               :type "url"
               :value (or import-url "")
               :placeholder "https://my.raceresult.com/336870/results, https://activitats.corredors.cat/24hores/live/2024.php or https://korido.hu/2026EMU6_result"
               :on-change on-url-change
               :style (assoc input-style :flex 1)}]
      [:button {:type "submit"
                :disabled loading?
                :style {:padding "0.35rem 0.9rem"
                        :border "none"
                        :border-radius "4px"
                        :background (if loading? "var(--button-loading)" "var(--link)")
                        :color "var(--on-primary)"
                        :font-size "0.9rem"
                        :cursor (if loading? "default" "pointer")}}
       (if loading? "Importing..." "Import")]]
     (submit-message import)]))

(defn- onboarding-form [{:keys [form form-errors submit on-change on-submit
                                on-edit-cancel edit]
                         :as data}]
  (let [form (or form {})
        errors (or form-errors {})
        submitting? (= :submitting (:status submit))
        editing? (some? edit)]
    [:section {:style {:margin-top "2rem"}}
     [:h2 {:style {:margin "0 0 0.25rem"}}
      (if editing?
        (str "Edit race" (when (:race-name edit) (str " · " (:race-name edit))))
        "Onboard a race")]
     [:p {:style {:color "var(--muted)" :margin "0 0 1rem" :font-size "0.9rem"}}
      (if editing?
        "Saving resets the race to onboarded and bumps its epoch; activate again to fetch the new source. Reset a race with live data before editing it."
        "Creates the race entry only. Activation is a separate step.")]
     (when-not editing? (import-form data))
     [:form {:on-submit on-submit
             :aria-label (if editing? "Edit race" "Onboard a race")
             :style {:display "grid"
                     :grid-template-columns "repeat(2, minmax(0, 1fr))"
                     :gap "0.75rem 1rem"}}
      (field {:field :race/slug :label "Slug" :value (:race/slug form)
              :placeholder "sittard-2027"
              :error (:race/slug errors) :on-change on-change})
      (field {:field :race/name :label "Name" :value (:race/name form)
              :placeholder "24hrs Sittard 2027"
              :error (:race/name errors) :on-change on-change})
      (field {:field :race/started-at
              :label "Start (local time)"
              :placeholder "2026-05-09T12:00"
              :value (:race/started-at form)
              :error (:race/started-at errors) :on-change on-change})
      (field {:field :race/tz :label "Timezone" :value (:race/tz form)
              :error (:race/tz errors) :on-change on-change})
      (select-field {:field :rules/format :label "Format"
                     :value (:rules/format form)
                     :options [["timed" "Timed (fixed duration)"]
                               ["byu" "Backyard ultra (last one standing)"]]
                     :on-change on-change})
      (field {:field :rules/duration-h :label "Duration (hours, optional)"
              :type "number" :step 1 :placeholder "24"
              :value (:rules/duration-h form)
              :error (:rules/duration-h errors) :on-change on-change})
      (field {:field :race/country :label "Country code (optional)"
              :value (:race/country form) :placeholder "NED"
              :error (:race/country errors) :on-change on-change})
      (field {:field :race/city :label "City (optional)"
              :value (:race/city form) :placeholder "Sittard"
              :error (:race/city errors) :on-change on-change})
      (select-field {:field :source/type :label "Source"
                     :value (:source/type form)
                     :options [["event/raceresult" "raceresult"]
                               ["event/corredors" "corredors.cat"]
                               ["event/korido" "korido.hu"]]
                     :on-change on-change})
      (field {:field :source/event-id :label "Source event id"
              :value (:source/event-id form)
              :placeholder (if (= "event/korido" (:source/type form))
                             "3600"
                             "999999")
              :error (:source/event-id errors) :on-change on-change})
      (field {:field :source/page :label "Source page"
              :value (:source/page form)
              :placeholder (cond
                             (= "event/corredors" (:source/type form)) "01"
                             (= "event/korido" (:source/type form)) "2026EMU6"
                             :else "results")
              :error (:source/page errors) :on-change on-change})
      (when (= "event/raceresult" (:source/type form))
        (field {:field :source/list :label "Source list (optional)"
                :value (:source/list form) :placeholder "5E0213"
                :error (:source/list errors) :on-change on-change}))
      (when (= "event/raceresult" (:source/type form))
        (field {:field :source/contest :label "Contest (optional)"
                :value (:source/contest form) :placeholder "1"
                :error (:source/contest errors) :on-change on-change}))
      [:p {:style {:grid-column "1 / -1" :margin 0
                   :color "var(--muted)" :font-size "0.85rem"}}
       "Start is interpreted in the timezone above; an explicit offset such as "
       [:code "+02:00"] " is also accepted. For a timed race, set the duration "
       "and the finish time is calculated from the start plus it. A backyard "
       "ultra is last-one-standing and leaves the duration blank."]
      [:div {:style {:display "flex"
                     :align-items "center"
                     :gap "0.75rem"}}
       [:button {:type "submit"
                 :disabled submitting?
                 :style {:padding "0.45rem 1rem"
                         :border "none"
                         :border-radius "4px"
                         :background (if submitting? "var(--button-loading)" "var(--link)")
                         :color "var(--on-primary)"
                         :font-size "0.95rem"
                         :cursor (if submitting? "default" "pointer")}}
        (if editing?
          (if submitting? "Updating..." "Update")
          (if submitting? "Onboarding..." "Onboard race"))]
       (when editing?
         (action-button "Cancel" (when on-edit-cancel #(on-edit-cancel)) {}))
       (submit-message submit)]]]))

(defn- source-link [source source-url]
  (when source-url
    [:a {:href source-url
         :target "_blank"
         :rel "noopener noreferrer"
         :title source
         :aria-label (str "Open source: " source)
         :style {:color "var(--link)" :text-decoration "none" :font-size "1.1rem"}}
     "\u2197"]))

(defn- delete-dialog [{:keys [name slug input error submitting? on-change
                              on-confirm on-cancel]}]
  (let [matches? (= input slug)]
    [:div {:role "dialog"
           :aria-modal "true"
           :aria-labelledby "delete-title"
           :style {:position "fixed" :inset 0 :z-index 50
                   :display "flex" :align-items "center" :justify-content "center"
                   :background "rgba(0, 0, 0, 0.45)"}}
     [:form {:on-submit on-confirm
             :style {:width "min(28rem, 90vw)"
                     :padding "1.25rem"
                     :border "1px solid var(--border-strong)"
                     :border-radius "8px"
                     :background "var(--surface)"
                     :box-shadow "0 12px 32px rgba(0, 0, 0, 0.3)"}}
      [:h2 {:id "delete-title" :style {:margin "0 0 0.5rem"}}
       (str "Delete " name "?")]
      [:p {:style {:margin "0 0 0.75rem" :color "var(--muted)"}}
       "This permanently deletes the race, its snapshots, and its standings."]
      [:label {:for "delete-slug"
               :style {:display "block" :margin-bottom "0.25rem"
                       :font-size "0.85rem" :color "var(--label)"}}
       (str "Type " slug " to confirm")]
      [:input {:id "delete-slug"
               :value (or input "")
               :auto-focus true
               :on-change on-change
               :style input-style}]
      (when error
        [:p {:role "alert"
             :style {:margin "0.5rem 0 0" :color "var(--danger)"
                     :font-size "0.85rem"}}
         error])
      [:div {:style {:display "flex" :justify-content "flex-end"
                     :gap "0.5rem" :margin-top "1rem"}}
       (action-button "Cancel" (when on-cancel #(on-cancel)) {})
       [:button {:type "submit"
                 :disabled (or submitting? (not matches?))
                 :style {:padding "0.2rem 0.75rem"
                         :border "1px solid var(--danger)"
                         :border-radius "4px"
                         :background (if (and matches? (not submitting?))
                                       "var(--danger)"
                                       "var(--disabled-bg)")
                         :color (if (and matches? (not submitting?))
                                  "var(--on-primary)"
                                  "var(--disabled-fg)")
                         :font-size "0.8rem"
                         :cursor (if (and matches? (not submitting?))
                                   "pointer"
                                   "default")}}
        (if submitting? "Deleting..." "Delete")]]]]))

(defn- activation-switch [{:keys [id name checked? disabled? title on-toggle]}]
  [:label (cond-> {:style {:display "inline-flex"
                           :align-items "center"
                           :gap "0.4rem"
                           :cursor (if disabled? "default" "pointer")}}
             title (assoc :title title))
   [:span {:style {:position "relative"
                   :display "inline-block"
                   :width "2rem"
                   :height "1.1rem"}}
    [:input (cond-> {:type "checkbox"
                     :role "switch"
                     :aria-label (str "Activation for " name)
                     :aria-checked (if checked? "true" "false")
                     :checked checked?
                     :on-change (when (and on-toggle (not disabled?))
                                  (fn [_] (on-toggle id (not checked?))))
                     :style {:position "absolute"
                             :inset 0
                             :width "100%"
                             :height "100%"
                             :margin 0
                             :opacity 0
                             :cursor (if disabled? "default" "pointer")}}
                disabled? (assoc :disabled true))]
    [:span {:aria-hidden "true"
            :style {:position "absolute"
                    :inset 0
                    :border-radius "999px"
                    :background (if checked? "var(--link)" "var(--border-strong)")
                    :transition "background 120ms"}}]
    [:span {:aria-hidden "true"
            :style {:position "absolute"
                    :top "0.15rem"
                    :left (if checked? "1.05rem" "0.15rem")
                    :width "0.8rem"
                    :height "0.8rem"
                    :border-radius "50%"
                    :background "var(--surface)"
                    :transition "left 120ms"}}]]
   [:span {:aria-hidden "true"
           :style {:font-size "0.8rem" :color "var(--muted)"}}
    (if checked? "On" "Off")]])

(defn- activation-title [state loading?]
  (cond
    (= state "fetching") "Activation in progress."
    (= state "archived") "Finished race is archived."
    loading? "Working..."
    :else nil))

(defn- races-table [rows {:keys [on-toggle on-reset on-edit
                                 on-delete action]}]
  [:table {:style {:width "100%"
                   :border-collapse "collapse"
                   :margin-top "1.5rem"
                   :font-size "0.95rem"}}
   [:thead
    [:tr
     (for [column columns]
       ^{:key column}
       [:th (cond-> {:style (assoc cell :border-bottom "2px solid var(--border-strong)")}
              (empty? column) (assoc :style {:padding 0 :width "1%"}))
        column])]]
   [:tbody
    (for [{:keys [id name date city source source-url race-status
                  activation-status state] flag-src :flag} rows]
      (let [action-loading? (boolean (= :loading (:status action)))
            row-loading? (and action-loading? (= id (:id action)))
            optimistic? (and row-loading? (some? (:active? action)))
            checked? (if optimistic?
                       (boolean (:active? action))
                       (boolean (= activation-status "activated")))
            disabled? (boolean (or (#{"fetching" "archived"} state)
                                   action-loading?))]
        ^{:key id}
        [:tr
         [:td {:style cell} (source-link source source-url)]
         [:td {:style cell} name]
         [:td {:style cell} date]
         [:td {:style cell} (flag/icon flag-src) " " city]
         [:td {:style cell} race-status]
         [:td {:style cell}
          (activation-switch {:id id
                              :name name
                              :checked? checked?
                              :disabled? disabled?
                              :title (activation-title state action-loading?)
                              :on-toggle on-toggle})]
         [:td {:style cell} state]
         (let [editable? (#{"onboarded" "archived"} state)]
           [:td {:style cell}
            (action-button "Edit" (when on-edit #(on-edit id))
                           {:disabled (not editable?)
                            :title (when-not editable?
                                     "Reset this race before editing it.")})
            (action-button "Reset" (when on-reset #(on-reset id)) {})
            [:button {:type "button"
                      :on-click (when on-delete #(on-delete id))
                      :style (assoc action-button-style
                                    :color "var(--danger)"
                                    :border-color "var(--danger)")}
             "Delete"]])]))]])

(defn admin-view [{:keys [rows loading? error action edit delete
                          on-delete-change on-delete-confirm on-delete-cancel]
                   :as data}]
  [:<>
   [:h1 "Admin · Races"]
   (onboarding-form data)
   (cond
     error
     [:p {:style {:color "var(--danger)"}} (str "Failed to load races: " error)]

     loading?
     [:p "Loading races..."]

     (empty? rows)
     [:p "No races yet."]

     :else
     (cond-> [:<>
              (when action (submit-message action))
              (races-table rows data)]
       delete (conj (delete-dialog
                     (assoc delete
                            :on-change on-delete-change
                            :on-confirm on-delete-confirm
                            :on-cancel on-delete-cancel)))))])
