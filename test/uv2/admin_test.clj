(ns uv2.admin-test
  (:require [clojure.test :refer [deftest is]]
            [jsonista.core :as json]
            [uv2.adapters.store.race :as race-store]
            [uv2.adapters.store.snapshot :as snapshot-store]
            [uv2.http :as http]
            [uv2.ports.race-store :as race-port]
            [uv2.ports.snapshot-store :as snapshots]
            [uv2.ports.source :as source]
            [uv2.units.admin.model :as admin-model])
  (:import (java.io ByteArrayInputStream InputStream)))

(def ^:private mapper json/keyword-keys-object-mapper)

(defn- body [resp]
  (let [b (:body resp)
        b (if (instance? InputStream b) (slurp b) b)]
    (json/read-value b mapper)))

(defn- test-handler []
  (http/make-handler {:race-store (race-store/memory)}))

(defn- post-race [handler dto]
  (handler {:request-method :post
            :uri "/api/admin/races"
            :headers {"content-type" "application/json"
                      "accept" "application/json"}
            :body (ByteArrayInputStream.
                   (.getBytes (json/write-value-as-string dto) "UTF-8"))}))

(def ^:private prefill-config
  {"eventname" "24hrs Sittard"
   "contests" {"1" "24hrs"}
   "TabConfig" {"InfoText" "<p>CLICK ON THE PARTICIPANT</p>"
                "Lists" [{"ID" "5E0213" "Contest" "1" "Details" "details1"}]}})

(def ^:private prefill-ld
  {"name" "24hrs Sittard"
   "startDate" "2025-05-03"
   "location" {"address" {"addressLocality" "Sittard"
                          "addressCountry" "NL"}}})

(defn- prefill-handler [fetch-metadata]
  (http/make-handler {:race-store (race-store/memory)
                      :fetch-metadata fetch-metadata}))

(defn- post-prefill [handler dto]
  (handler {:request-method :post
            :uri "/api/admin/races/prefill"
            :headers {"content-type" "application/json"
                      "accept" "application/json"}
            :body (ByteArrayInputStream.
                   (.getBytes (json/write-value-as-string dto) "UTF-8"))}))

(defn- dto [overrides]
  (merge {:race/slug "test-2027"
          :race/name "Test 24h"
          :race/started-at "2027-05-08T10:00:00Z"
          :race/finished-at "2027-05-09T10:00:00Z"
          :race/tz "Europe/Amsterdam"
          :race/rules {:rules/format "timed" :rules/duration-h 24}
          :race/country "NED"
          :race/city "Sittard"
          :race/source {:source/type "event/raceresult"
                        :source/event-id 999999
                        :source/page "results"
                        :source/list "5E0213"
                        :source/contest "1"}}
         overrides))

(deftest onboard-creates-onboarded-race
  (let [handler (test-handler)
        resp (post-race handler (dto {}))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (pos-int? (:race/id race)))
    (is (= "test-2027" (:race/slug race)))
    (is (= "Test 24h" (:race/name race)))
    (is (= "onboarded" (:race/activation-state race)))
    (is (= 1 (:race/epoch race)))
    (is (= "event/raceresult" (get-in race [:race/source :source/type])))
    (is (= 999999 (get-in race [:race/source :source/event-id])))
    (is (= "5E0213" (get-in race [:race/source :source/list])))
    (is (= "1" (get-in race [:race/source :source/contest])))))

(deftest list-returns-onboarded-races
  (let [handler (test-handler)]
    (is (= [] (body (handler {:request-method :get :uri "/api/admin/races"}))))
    (post-race handler (dto {}))
    (let [resp (handler {:request-method :get :uri "/api/admin/races"})
          races (body resp)]
      (is (= 200 (:status resp)))
      (is (= 1 (count races)))
      (is (= "test-2027" (:race/slug (first races)))))))

(deftest public-races-lists-onboarded-races
  (let [handler (test-handler)]
    (is (= [] (body (handler {:request-method :get :uri "/api/races"}))))
    (post-race handler (dto {}))
    (let [resp (handler {:request-method :get :uri "/api/races"})
          races (body resp)]
      (is (= 200 (:status resp)))
      (is (= 1 (count races)))
      (is (= "test-2027" (:race/slug (first races)))))))

(deftest duplicate-race-conflicts
  (let [handler (test-handler)]
    (is (= 201 (:status (post-race handler (dto {})))))
    (is (= 409 (:status (post-race handler (dto {})))))
    (is (= 409 (:status (post-race handler (dto {:race/slug "other-2027"})))))))

(deftest invalid-race-is-rejected
  (let [handler (test-handler)
        resp (post-race handler (dto {:race/name nil}))]
    (is (= 400 (:status resp)))
    (is (= "invalid race" (:error (body resp))))))

(deftest onboard-without-finished-at
  (let [handler (test-handler)
        resp (post-race handler (dissoc (dto {}) :race/finished-at))]
    (is (= 201 (:status resp)))
    (is (= "2027-05-09T10:00:00Z" (:race/finished-at (body resp))))))

(deftest onboard-with-null-finished-at
  (let [handler (test-handler)
        resp (post-race handler (assoc (dto {}) :race/finished-at nil))]
    (is (= 201 (:status resp)))
    (is (= "2027-05-09T10:00:00Z" (:race/finished-at (body resp))))))

(deftest onboard-timed-without-duration
  (let [handler (test-handler)
        resp (post-race handler (dissoc (dto {:race/rules {:rules/format "timed"
                                                           :rules/duration-h nil}})
                                        :race/finished-at))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "timed" (get-in race [:race/rules :rules/format])))
    (is (not (contains? (:race/rules race) :rules/duration-h)))
    (is (not (contains? race :race/finished-at)))))

(deftest onboard-byu-without-duration
  (let [handler (test-handler)
        resp (post-race handler (dissoc (dto {:race/rules {:rules/format "byu"}})
                                        :race/finished-at))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "byu" (get-in race [:race/rules :rules/format])))
    (is (not (contains? (:race/rules race) :rules/duration-h)))
    (is (not (contains? race :race/finished-at)))))

(deftest onboard-from-ui-form
  (let [handler (test-handler)
        form (assoc (admin-model/initial-form)
                    :race/slug "ui-2027"
                    :race/name "UI Race"
                    :race/started-at "2027-05-08T10:00"
                    :source/event-id "123456")
        dto (-> (admin-model/form->dto form) admin-model/json-ready)
        resp (post-race handler dto)
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "onboarded" (:race/activation-state race)))
    (is (some? (:race/started-at race)))
    (is (= "event/raceresult" (get-in race [:race/source :source/type])))
    (is (= 123456 (get-in race [:race/source :source/event-id])))))

(deftest invalid-json-is-rejected
  (let [handler (test-handler)
        resp (handler {:request-method :post
                       :uri "/api/admin/races"
                       :headers {"content-type" "application/json"}
                       :body (ByteArrayInputStream. (.getBytes "not json" "UTF-8"))})]
    (is (= 400 (:status resp)))))

(deftest local-start-uses-timezone
  (let [handler (test-handler)
        resp (post-race handler
                        (dissoc (dto {:race/started-at "2027-05-08T10:00:00"})
                                :race/finished-at))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "2027-05-08T08:00:00Z" (:race/started-at race)))
    (is (= "2027-05-09T08:00:00Z" (:race/finished-at race)))))

(deftest offset-start-is-normalized
  (let [handler (test-handler)
        resp (post-race handler
                        (dissoc (dto {:race/started-at "2027-05-08T10:00:00+02:00"})
                                :race/finished-at))
        race (body resp)]
    (is (= 201 (:status resp)))
    (is (= "2027-05-08T08:00:00Z" (:race/started-at race)))))

(deftest invalid-timezone-is-rejected
  (let [handler (test-handler)
        resp (post-race handler (dto {:race/tz "Mars/Base"}))]
    (is (= 400 (:status resp)))
    (is (= "invalid race" (:error (body resp))))))

(defn- activation-handler [make-source]
  (let [races (race-store/memory)
        snapshots (snapshot-store/memory)]
    {:races races
     :snapshots snapshots
     :handler (http/make-handler {:race-store races
                                  :snapshot-store snapshots
                                  :make-source make-source})}))

(defn- future-dto []
  (dto {:race/started-at "2099-05-08T10:00:00Z"
        :race/finished-at "2099-05-09T10:00:00Z"}))

(defn- post-action [handler id action]
  (handler {:request-method :post
            :uri (str "/api/admin/races/" id "/" action)}))

(defn- put-source [handler id source]
  (handler {:request-method :put
            :uri (str "/api/admin/races/" id "/source")
            :headers {"content-type" "application/json"
                      "accept" "application/json"}
            :body (ByteArrayInputStream.
                   (.getBytes (json/write-value-as-string source) "UTF-8"))}))

(defn- delete-race [handler id]
  (handler {:request-method :delete
            :uri (str "/api/admin/races/" id "/delete")}))

(defn- new-source [event-id]
  {:source/type "event/raceresult"
   :source/event-id event-id
   :source/page "results"
   :source/list "NEWLIST"
   :source/contest "2"})

(defn- snapshot-source
  ([snapshot] (snapshot-source snapshot (atom 0)))
  ([snapshot calls]
   (fn [_]
     (reify source/Source
       (fetch [_ _] (swap! calls inc) "raw")
       (parse [_ _] snapshot)))))

(deftest activation-stores-progress-snapshots
  (let [races (race-store/memory)
        snapshots (snapshot-store/memory)
        seen (atom [])
        make-source
        (fn [_]
          (reify source/Source
            (fetch [_ _] "final")
            (parse [_ raw]
              (if (= raw "partial")
                {:runners [{:runner/id "1" :runner/name "First"
                            :runner/bib "1"}]
                 :passings []}
                {:runners [{:runner/id "1" :runner/name "First"
                            :runner/bib "1"}
                           {:runner/id "2" :runner/name "Second"
                            :runner/bib "2"}]
                 :passings []
                 :event-over false}))
            source/ProgressSource
            (fetch-with-progress [_ _ on-progress]
              (on-progress "partial" {:completed 1 :total 2})
              (swap! seen conj
                     {:snapshot (snapshots/get-snapshot snapshots 1 1)
                      :sync (:race/sync (race-port/get-race races 1))})
              "final")))
        handler (http/make-handler {:race-store races
                                    :snapshot-store snapshots
                                    :make-source make-source})]
    (post-race handler (future-dto))
    (let [body (body (post-action handler 1 "activate"))]
      (is (= "fetched" (:outcome body)))
      (is (= [{:snapshot {:runners [{:runner/id "1" :runner/name "First"
                                     :runner/bib "1"}]
                          :passings []}
               :sync {:completed 1 :total 2}}]
             @seen))
      (is (nil? (:race/sync (:race body))))
      (is (= ["1" "2"] (mapv :runner/id
                             (:runners (snapshots/get-snapshot snapshots 1 1))))))))

(deftest races-expose-sync-progress-while-fetching
  (let [progressed (promise)
        release (promise)
        first-run (atom nil)
        make-source
        (fn [_]
          (reify source/Source
            (fetch [_ _] "final")
            (parse [_ raw]
              (if (= raw "partial")
                {:runners [{:runner/id "1" :runner/name "First"
                            :runner/bib "1"}]
                 :passings []}
                {:runners [] :passings [] :event-over false}))
            source/ProgressSource
            (fetch-with-progress [_ _ on-progress]
              (on-progress "partial" {:completed 2 :total 5})
              (deliver progressed true)
              @release
              "final")))
        {:keys [handler snapshots]} (activation-handler make-source)]
    (post-race handler (future-dto))
    (reset! first-run (future (post-action handler 1 "activate")))
    (is (= true (deref progressed 2000 false)))
    (let [race (first (body (handler {:request-method :get
                                      :uri "/api/races"})))]
      (is (= "fetching" (:race/activation-state race)))
      (is (= {:completed 2 :total 5} (:race/sync race)))
      (is (= ["1"] (mapv :runner/id
                         (:runners (snapshots/get-snapshot snapshots 1 1))))))
    (deliver release true)
    (let [result (body (deref @first-run 2000 nil))]
      (is (= "fetched" (:outcome result)))
      (is (nil? (:race/sync (:race result)))))))

(deftest failed-progress-fetch-can-be-retried
  (let [calls (atom 0)
        make-source
        (fn [_]
          (reify source/Source
            (fetch [_ _] "final")
            (parse [_ raw]
              (if (= raw "partial")
                {:runners [{:runner/id "1" :runner/name "First"
                            :runner/bib "1"}]
                 :passings []}
                {:runners [] :passings [] :event-over false}))
            source/ProgressSource
            (fetch-with-progress [_ _ on-progress]
              (if (= 1 (swap! calls inc))
                (do
                  (on-progress "partial" {:completed 1 :total 2})
                  (throw (ex-info "boom" {})))
                "final"))))
        {:keys [handler snapshots]} (activation-handler make-source)]
    (post-race handler (future-dto))
    (let [failed (body (post-action handler 1 "activate"))]
      (is (= "error" (:outcome failed)))
      (is (= "error" (get-in failed [:race :race/activation-state])))
      (is (some? (snapshots/get-snapshot snapshots 1 1))))
    (let [retried (body (post-action handler 1 "activate"))]
      (is (= "fetched" (:outcome retried)))
      (is (= 2 @calls))
      (is (= {:runners [] :passings []}
             (snapshots/get-snapshot snapshots 1 1))))))

(deftest activate-fetches-and-stores
  (let [{:keys [handler snapshots]}
        (activation-handler
         (snapshot-source {:runners [{:runner/id "1"}]
                           :passings [{:passing/n 1}]
                           :event-over false}))
        _ (post-race handler (future-dto))
        resp (post-action handler 1 "activate")
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= "fetched" (:outcome body)))
    (is (= "paused" (get-in body [:race :race/activation-state])))
    (is (= 1 (count (:runners (snapshots/get-snapshot snapshots 1 1)))))
    (is (= 1 (count (:passings (snapshots/get-snapshot snapshots 1 1)))))))

(deftest activate-archives-finished-source
  (let [{:keys [handler]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over true}))
        _ (post-race handler (future-dto))
        body (body (post-action handler 1 "activate"))]
    (is (= "archived" (:outcome body)))
    (is (= "archived" (get-in body [:race :race/activation-state])))))

(deftest fetched-at-set-before-final-activation-state
  (doseq [{:keys [over? final]}
          [{:over? false :final :paused}
           {:over? true :final :archived}]]
    (let [{:keys [races handler]}
          (activation-handler
           (snapshot-source {:runners [] :passings [] :event-over over?}))
          seen (atom [])]
      (post-race handler (future-dto))
      (add-watch (:state races) ::activation-state-watch
                 (fn [_ _ _ state]
                   (when-let [race (get-in state [:races 1])]
                     (when (#{:paused :archived} (:race/activation-state race))
                       (swap! seen conj
                              {:state (:race/activation-state race)
                               :fetched-at (:race/fetched-at race)})))))
      (let [body (body (post-action handler 1 "activate"))]
        (is (= (name final) (get-in body [:race :race/activation-state])))
        (is (= [final] (mapv :state @seen)))
        (is (every? #(some? (:fetched-at %)) @seen))
        (is (some? (get-in body [:race :race/fetched-at])))))))

(deftest concurrent-activation-is-rejected
  (let [started (promise)
        release (promise)
        calls (atom 0)
        make-source (fn [_]
                      (reify source/Source
                        (fetch [_ _]
                          (swap! calls inc)
                          (deliver started true)
                          @release
                          "raw")
                        (parse [_ _]
                          {:runners [] :passings [] :event-over false})))
        {:keys [handler]}
        (activation-handler make-source)
        _ (post-race handler (future-dto))
        first-run (future (post-action handler 1 "activate"))]
    (is (= true (deref started 2000 false)))
    (let [race (first (body (handler {:request-method :get
                                      :uri "/api/admin/races"})))
          second-run (body (post-action handler 1 "activate"))]
      (is (= "fetching" (:race/activation-state race)))
      (is (= "already-activating" (:outcome second-run)))
      (is (= "fetching" (get-in second-run [:race :race/activation-state]))))
    (deliver release true)
    (let [first-result (body (deref first-run 2000 nil))]
      (is (= "fetched" (:outcome first-result)))
      (is (= 1 @calls)))))

(deftest activate-is-idempotent
  (let [calls (atom 0)
        {:keys [handler]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over false} calls))
        _ (post-race handler (future-dto))
        first (body (post-action handler 1 "activate"))
        second (body (post-action handler 1 "activate"))]
    (is (= "fetched" (:outcome first)))
    (is (= "already-fetched" (:outcome second)))
    (is (= 1 @calls))))

(deftest reset-bumps-epoch-and-allows-refetch
  (let [calls (atom 0)
        {:keys [handler snapshots]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over false} calls))
        _ (post-race handler (future-dto))
        _ (post-action handler 1 "activate")
        reset-body (body (post-action handler 1 "reset"))]
    (is (= "reset" (:outcome reset-body)))
    (is (= "onboarded" (get-in reset-body [:race :race/activation-state])))
    (is (= 2 (get-in reset-body [:race :race/epoch])))
    (is (nil? (snapshots/get-snapshot snapshots 1 2)))
    (is (some? (snapshots/get-snapshot snapshots 1 1)))
    (let [again (body (post-action handler 1 "activate"))]
      (is (= "fetched" (:outcome again)))
      (is (= 2 @calls))
      (is (some? (snapshots/get-snapshot snapshots 1 2))))))

(deftest delete-removes-race-and-snapshots
  (let [{:keys [handler snapshots]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over false}))
        _ (post-race handler (future-dto))
        _ (post-action handler 1 "activate")
        resp (delete-race handler 1)
        deleted (body resp)]
    (is (= 200 (:status resp)))
    (is (= "deleted" (:outcome deleted)))
    (is (= "Test 24h" (get-in deleted [:race :race/name])))
    (is (= [] (body (handler {:request-method :get
                              :uri "/api/admin/races"}))))
    (is (nil? (snapshots/get-snapshot snapshots 1 1)))
    (is (= 404 (:status (delete-race handler 1))))))

(deftest edit-onboarded-source
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (let [resp (put-source handler 1 (new-source 888888))
          body (body resp)]
      (is (= 200 (:status resp)))
      (is (= "edited" (:outcome body)))
      (is (= "onboarded" (get-in body [:race :race/activation-state])))
      (is (= 2 (get-in body [:race :race/epoch])))
      (is (= 888888 (get-in body [:race :race/source :source/event-id])))
      (is (= "NEWLIST" (get-in body [:race :race/source :source/list])))
      (is (= "2" (get-in body [:race :race/source :source/contest]))))))

(deftest edit-all-fields
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (let [resp (put-source handler 1
                           {:race/slug "renamed-2027"
                            :race/name "Renamed 2027"
                            :race/started-at "2027-06-01T09:00:00Z"
                            :race/tz "Europe/Berlin"
                            :race/rules {:rules/format "timed"
                                         :rules/duration-h 12}
                            :race/country "GER"
                            :race/city "Berlin"
                            :race/source (new-source 888888)})
          body (body resp)]
      (is (= 200 (:status resp)))
      (is (= "renamed-2027" (get-in body [:race :race/slug])))
      (is (= "Renamed 2027" (get-in body [:race :race/name])))
      (is (= "2027-06-01T09:00:00Z" (get-in body [:race :race/started-at])))
      (is (= "Europe/Berlin" (get-in body [:race :race/tz])))
      (is (= 12 (get-in body [:race :race/rules :rules/duration-h])))
      (is (= "GER" (get-in body [:race :race/country])))
      (is (= "Berlin" (get-in body [:race :race/city])))
      (is (= 888888 (get-in body [:race :race/source :source/event-id])))
      (is (= "onboarded" (get-in body [:race :race/activation-state])))
      (is (= 2 (get-in body [:race :race/epoch]))))))

(deftest edit-all-fields-recomputes-finish
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (let [body (body (put-source handler 1
                                 {:race/started-at "2027-06-01T09:00:00Z"
                                  :race/tz "Europe/Berlin"
                                  :race/rules {:rules/format "timed"
                                               :rules/duration-h 6}}))]
      (is (= "2027-06-01T15:00:00Z"
             (get-in body [:race :race/finished-at]))))))

(deftest edit-rejects-duplicate-slug
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (post-race handler (dto {:race/slug "second-2027"
                             :race/source {:source/type "event/raceresult"
                                           :source/event-id 123456
                                           :source/page "results"
                                           :source/list "OTHER"
                                           :source/contest "3"}}))
    (let [resp (put-source handler 1 (assoc (new-source 888888)
                                            :race/slug "second-2027"))]
      (is (= 409 (:status resp)))
      (is (= "slug already belongs to another race" (:error (body resp)))))))

(deftest activate-after-edit-uses-new-source
  (let [seen (atom nil)
        make-source (fn [config]
                      (reset! seen config)
                      (reify source/Source
                        (fetch [_ _] "raw")
                        (parse [_ _] {:runners [] :passings []
                                      :event-over false})))
        {:keys [handler]} (activation-handler make-source)]
    (post-race handler (future-dto))
    (put-source handler 1 (new-source 888888))
    (let [body (body (post-action handler 1 "activate"))]
      (is (= 888888 (:event-id @seen)))
      (is (= "results" (:page @seen)))
      (is (= "NEWLIST" (:list @seen)))
      (is (= "2" (:contest @seen)))
      (is (= "fetched" (:outcome body))))))

(deftest edit-archived-source-reonboards
  (let [{:keys [handler snapshots]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over true}))]
    (post-race handler (future-dto))
    (post-action handler 1 "activate")
    (is (some? (snapshots/get-snapshot snapshots 1 1)))
    (let [body (body (put-source handler 1 (new-source 888888)))]
      (is (= "edited" (:outcome body)))
      (is (= "onboarded" (get-in body [:race :race/activation-state])))
      (is (= 2 (get-in body [:race :race/epoch])))
      (is (nil? (snapshots/get-snapshot snapshots 1 2))))
    (let [body (body (post-action handler 1 "activate"))]
      (is (= "archived" (:outcome body)))
      (is (= 2 (get-in body [:race :race/epoch]))))))

(deftest edit-live-source-is-rejected
  (let [{:keys [handler]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over false}))]
    (post-race handler (future-dto))
    (post-action handler 1 "activate")
    (let [resp (put-source handler 1 (new-source 888888))
          body (body resp)]
      (is (= 409 (:status resp)))
      (is (= "reset the race before editing it" (:error body))))
    (let [race (body (handler {:request-method :get :uri "/api/admin/races"}))]
      (is (= 999999 (get-in (first race) [:race/source :source/event-id])))
      (is (= "paused" (:race/activation-state (first race)))))))

(deftest edit-source-validates-and-checks-existence
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (is (= 400 (:status (put-source handler 1 (assoc (new-source 1)
                                                     :source/event-id "abc")))))
    (is (= 400 (:status (put-source handler 1 (assoc (new-source 1)
                                                     :source/type "event/nope")))))
    (is (= 404 (:status (put-source handler 999 (new-source 1)))))))

(deftest edit-source-rejects-duplicate-source
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (post-race handler (future-dto))
    (post-race handler (dto {:race/slug "second-2027"
                             :race/source {:source/type "event/raceresult"
                                           :source/event-id 123456
                                           :source/page "results"
                                           :source/list "OTHER"
                                           :source/contest "3"}}))
    (let [resp (put-source handler 1 {:source/type "event/raceresult"
                                      :source/event-id 123456
                                      :source/page "results"
                                      :source/list "OTHER"
                                      :source/contest "3"})]
      (is (= 409 (:status resp))))))

(deftest stop-pauses-active-race
  (let [{:keys [handler]}
        (activation-handler
         (snapshot-source {:runners [] :passings [] :event-over false}))
        _ (post-race handler (future-dto))
        noop (body (post-action handler 1 "stop"))]
    (is (= "noop" (:outcome noop)))
    (post-action handler 1 "activate")
    (let [body (body (post-action handler 1 "stop"))]
      (is (= "stopped" (:outcome body)))
      (is (= "paused" (get-in body [:race :race/activation-state]))))))

(deftest activate-records-fetch-failure
  (let [{:keys [handler]}
        (activation-handler
         (fn [_]
           (reify source/Source
             (fetch [_ _] (throw (ex-info "boom" {})))
             (parse [_ _] nil))))
        _ (post-race handler (future-dto))
        body (body (post-action handler 1 "activate"))]
    (is (= "error" (:outcome body)))
    (is (= "error" (get-in body [:race :race/activation-state])))
    (is (= "boom" (get-in body [:race :race/last-error])))))

(deftest activation-unknown-race
  (let [{:keys [handler]} (activation-handler (fn [_] nil))]
    (is (= 404 (:status (post-action handler 999 "activate"))))))

(defn- handler-with-snapshot []
  (let [races (race-store/memory)
        snapshots (snapshot-store/memory)
        handler (http/make-handler {:race-store races
                                    :snapshot-store snapshots})]
    (post-race handler (dto {}))
    (snapshots/put-snapshot!
     snapshots 1 1
     {:runners [{:runner/id "119" :runner/name "Tibor Erős"}
                {:runner/id "7" :runner/name "Second"}]
      :passings [{:passing/point-id "loop" :passing/runner-id "119"
                  :passing/n 2 :passing/elapsed-s 7200
                  :passing/laps-s 3600 :passing/km 13.4}
                 {:passing/point-id "loop" :passing/runner-id "7"
                  :passing/n 1 :passing/elapsed-s 4000
                  :passing/laps-s 4000 :passing/km 6.7}]})
    handler))

(deftest standings-from-stored-snapshot
  (let [handler (handler-with-snapshot)
        body (body (handler {:request-method :get
                             :uri "/api/races/test-2027/standings"}))]
    (is (= 2 (count body)))
    (is (= "Tibor Erős" (:runner/name (first body))))
    (is (= 1 (:standing/position (first body))))
    (is (= 2 (:standing/laps (first body))))))

(deftest runner-from-stored-snapshot
  (let [handler (handler-with-snapshot)
        resp (handler {:request-method :get
                       :uri "/api/races/test-2027/standings/7"})
        runner (body resp)]
    (is (= 200 (:status resp)))
    (is (= "Second" (:runner/name runner)))
    (is (= 2 (:standing/position runner)))))

(deftest byu-standings-share-positions
  (let [races (race-store/memory)
        snapshots (snapshot-store/memory)
        handler (http/make-handler {:race-store races
                                    :snapshot-store snapshots})]
    (post-race handler (dto {:race/slug "byu-2024"
                             :race/name "BYU"
                             :race/rules {:rules/format "byu"}}))
    (snapshots/put-snapshot!
     snapshots 1 1
     {:runners [{:runner/id "a" :runner/name "A"}
                {:runner/id "b" :runner/name "B"}
                {:runner/id "c" :runner/name "C"}]
      :passings [{:passing/point-id "loop" :passing/runner-id "a"
                  :passing/n 3 :passing/elapsed-s 3300
                  :passing/laps-s 1000 :passing/km 20.1}
                 {:passing/point-id "loop" :passing/runner-id "b"
                  :passing/n 3 :passing/elapsed-s 3400
                  :passing/laps-s 1000 :passing/km 20.1}
                 {:passing/point-id "loop" :passing/runner-id "c"
                  :passing/n 2 :passing/elapsed-s 2500
                  :passing/laps-s 1000 :passing/km 13.4}]})
    (let [body (body (handler {:request-method :get
                               :uri "/api/races/byu-2024/standings"}))]
      (is (= ["a" "b" "c"] (mapv :runner/id body)))
      (is (= [1 1 3] (mapv :standing/position body))))))

(deftest standings-without-snapshot-empty
  (let [handler (test-handler)]
    (post-race handler (dto {}))
    (is (= [] (body (handler {:request-method :get
                              :uri "/api/races/test-2027/standings"}))))))

(deftest prefill-derives-form
  (let [parsed (atom nil)
        handler (prefill-handler (fn [p]
                                   (reset! parsed p)
                                   {:config prefill-config :ld prefill-ld}))
        resp (post-prefill handler
                           {:url "https://my.raceresult.com/336870/results#1_5E0213"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= 336870 (:event-id @parsed)))
    (is (= "24hrs Sittard 2025: 24 hours" (get-in body [:form :race/name])))
    (is (= "24hrs-sittard-2025-timed-24" (get-in body [:form :race/slug])))
    (is (= "336870" (get-in body [:form :source/event-id])))
    (is (= "5E0213" (get-in body [:form :source/list])))
    (is (= ["race/slug" "race/started-at" "race/tz"] (:review body)))))

(deftest prefill-corredors-derives-form
  (let [parsed (atom nil)
        handler (prefill-handler (fn [p]
                                   (reset! parsed p)
                                   {:compe-id 20241214
                                    :default-race "01"
                                    :races {"01" "24h" "02" "12h"}}))
        resp (post-prefill handler
                           {:url "https://activitats.corredors.cat/24hores/live/2024.php?lang=en_US"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= :corredors (:source @parsed)))
    (is (= "/24hores/live/2024.php" (:path @parsed)))
    (is (= "event/corredors" (get-in body [:form :source/type])))
    (is (= "20241214" (get-in body [:form :source/event-id])))
    (is (= "01" (get-in body [:form :source/page])))
    (is (= "24 Hores de Barcelona 2024: 24 hours"
           (get-in body [:form :race/name])))
    (is (= "24-hores-de-barcelona-2024-timed-24"
           (get-in body [:form :race/slug])))
    (is (= ["race/slug" "race/started-at" "race/tz"] (:review body)))))

(deftest prefill-korido-derives-form
  (let [parsed (atom nil)
        handler (prefill-handler (fn [p]
                                   (reset! parsed p)
                                   {:rc 2600
                                    :event-name "EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025"
                                    :date "2025-09-04"
                                    :city "Balatonfüred"
                                    :country "HUN"
                                    :duration-h 144}))
        resp (post-prefill handler
                           {:url "https://korido.hu/2025EMU6_result"})
        body (body resp)]
    (is (= 200 (:status resp)))
    (is (= :korido (:source @parsed)))
    (is (= "2025EMU6" (:page @parsed)))
    (is (= "event/korido" (get-in body [:form :source/type])))
    (is (= "2600" (get-in body [:form :source/event-id])))
    (is (= "2025EMU6" (get-in body [:form :source/page])))
    (is (= "EMU 6-DAY RACE 2025: 144 hours"
           (get-in body [:form :race/name])))
    (is (= "emu-6-day-race-2025-timed-144"
           (get-in body [:form :race/slug])))
    (is (= ["race/slug" "race/started-at" "race/tz"] (:review body)))))

(deftest prefill-rejects-invalid-url
  (let [handler (prefill-handler (fn [_] (throw (ex-info "should not fetch" {}))))]
    (is (= 400 (:status (post-prefill handler {:url "not a url"}))))
    (is (= 400 (:status (post-prefill handler {}))))
    (is (= 400 (:status (post-prefill handler
                                      {:url "https://evil.test/123/results"}))))
    (is (= 400 (:status (post-prefill handler
                                      {:url "https://activitats.corredors.cat/other"}))))
    (is (= 400 (:status (post-prefill handler
                                      {:url "https://evil.test/24hores/live/2024.php"}))))
    (is (= 400 (:status (post-prefill handler
                                      {:url "https://evil.test/2026EMU6_result"}))))))

(deftest prefill-fetch-failure-is-bad-gateway
  (let [handler (prefill-handler (fn [_] (throw (ex-info "boom" {}))))
        resp (post-prefill handler
                           {:url "https://my.raceresult.com/336870/results"})]
    (is (= 502 (:status resp)))
    (is (= "could not fetch race details" (:error (body resp))))))
