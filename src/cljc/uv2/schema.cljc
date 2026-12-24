(ns uv2.schema
  (:require [malli.core :as m]))

(def service-name "uv2")

(def Id [:string {:min 1}])
(def RaceId [:int {:min 1}])
(def Slug [:string {:min 1}])
(def Bib [:string {:min 1}])
(def Seconds nat-int?)
(def Metres nat-int?)
(def Instant inst?)
(def Tz [:string {:min 1}])

(def Point
  [:map
   [:point/id Id]
   [:point/at-m Metres] ; from the start of the course
   [:point/name {:optional true} :string]
   [:point/cutoff-s {:optional true} Seconds]])

(def Runner
  "Runner in the context of an event."
  [:map
   [:runner/id Id]
   [:runner/name :string]
   [:runner/bib Bib]
   [:runner/sex {:optional true} [:enum :m :f :x]]
   [:runner/age {:optional true} [:int {:min 12 :max 120}]]
   [:runner/country {:optional true} :string]
   [:runner/total-laps {:optional true} :int]
   [:runner/rest-m {:optional true} nat-int?]
   [:runner/total-km {:optional true} number?]])

(def Passing
  "Crossed a point, the n-th time, at some time. Sources give different parts:
  at least n or one time. lap-s alone needs n, to know which start it's from"
  [:map
   [:passing/point-id Id]
   [:passing/runner-id Id]
   [:passing/n pos-int?] ; the n-th time accross this point
   [:passing/at Instant]
   [:passing/elapsed-s Seconds] ; since the start
   [:passing/laps-s Seconds] ; since the start this lap belongs to
   ])

(def Source
  [:multi {:dispatch :source/type}
   [:event/raceresult [:map
                       [:source/id {:optional true} Id]
                       [:source/type :keyword]
                       [:source/event-id :int]
                       [:source/page :string]
                       [:source/list {:optional true} :string]
                       [:source/contest {:optional true} :string]]]
    [:event/corredors [:map
                       [:source/id {:optional true} Id]
                       [:source/type :keyword]
                       [:source/event-id :int]
                       [:source/page :string]
                       [:source/list {:optional true} :string]
                       [:source/contest {:optional true} :string]]]
    [:event/korido [:map
                    [:source/id {:optional true} Id]
                    [:source/type :keyword]
                    [:source/event-id :int]
                    [:source/page :string]
                    [:source/list {:optional true} :string]
                    [:source/contest {:optional true} :string]]]])

(def Rules
  [:multi {:dispatch :rules/format}
   [:timed [:map
            [:rules/format [:= :timed]]
            [:rules/duration-h {:optional true} pos-int?]]]
   [:byu [:map
          [:rules/format [:= :byu]]]]
   [:distance [:map
               [:rules/format [:= :distance]]
               [:rules/limit pos-int?]]]])

(def Event
  [:map
   [:event/id Id]
   [:event/name :string]
   [:event/tz {:optional true} Tz]
   [:event/rules Rules]
   [:event/start Instant]
   [:event/end {:optional true} Instant]
   [:event/runners [:vector Runner]]
   [:event/source {:optional true} Source]])

(def Onboarding
  "Admin input that creates a race entry. No race data is fetched."
  [:map
   [:race/slug Slug]
   [:race/name :string]
   [:race/started-at Instant]
   [:race/finished-at {:optional true} Instant]
   [:race/tz Tz]
   [:race/rules Rules]
   [:race/country {:optional true} :string]
   [:race/city {:optional true} :string]
   [:race/source Source]])

(def PrefillRequest
  "Admin input that asks the server to derive an onboarding form from a
  published source URL."
  [:map
   [:url [:string {:min 1}]]])

(def Snapshot
  "What a source hands over: everything it knows now."
  [:map
   [:runners [:vector Runner]]
   [:passings [:vector Passing]]])
