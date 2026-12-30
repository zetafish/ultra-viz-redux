(ns uv2.units.race.component
  (:require [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.model.format :as fmt]
            [uv2.model.standings :as standings-model]
            [uv2.units.race.model :as model]
            [uv2.units.race.view :as view]))

(def ^:private mode-key "uv2.race.view-mode")
(def ^:private modes #{:ranking :pace})
(def ^:private bucket-key "uv2.race.bucket-mode")
(def ^:private bucket-modes #{:own-median :field-median :absolute :margin})
(def ^:private block-key "uv2.race.laps-per-block")

(defn- stored-mode []
  (try
    (let [mode (keyword (js/localStorage.getItem mode-key))]
      (if (contains? modes mode) mode :ranking))
    (catch :default _ :ranking)))

(defn- store-mode! [mode]
  (try
    (js/localStorage.setItem mode-key (name mode))
    (catch :default _ nil)))

(defn- stored-bucket-mode []
  (try
    (let [bucket (keyword (js/localStorage.getItem bucket-key))]
      (cond
        (contains? bucket-modes bucket) bucket
        (= :absolute bucket) :field-median
        :else :own-median))
    (catch :default _ :own-median)))

(defn- store-bucket-mode! [bucket]
  (try
    (js/localStorage.setItem bucket-key (name bucket))
    (catch :default _ nil)))

(defn- stored-laps-per-block []
  (try
    (let [n (js/parseInt (js/localStorage.getItem block-key) 10)]
      (if (and (not (js/isNaN n)) (pos? n)) n 1))
    (catch :default _ 1)))

(defn- store-laps-per-block! [n]
  (try
    (js/localStorage.setItem block-key (str n))
    (catch :default _ nil)))

(defn- with-href [slug row]
  (assoc row :href (rfe/href :uv2.routes/runner
                             {:event-id slug :runner-id (:id row)})))

(def ^:private sync-poll-ms 2000)

(defn page [slug t]
  (r/with-let [mode (r/atom (stored-mode))
               bucket-mode (r/atom (stored-bucket-mode))
               laps-per-block (r/atom (stored-laps-per-block))
               pending (r/atom ::none)
               frame (r/atom nil)
               strip-width (r/atom nil)
               strip-ro (atom nil)
               poll-timer (atom nil)
               slug-ref (atom slug)
               was-syncing? (atom false)
               set-polling!
               (fn [on?]
                 (if on?
                   (when-not @poll-timer
                     (reset! poll-timer
                             (js/setInterval
                              (fn []
                                (rf/dispatch [:uv2.core/load-races])
                                (rf/dispatch [:uv2.core/refresh-standings
                                              @slug-ref]))
                              sync-poll-ms)))
                   (when-let [timer @poll-timer]
                     (js/clearInterval timer)
                     (reset! poll-timer nil))))
               timeline-ref (fn [node]
                              (when-let [o @strip-ro]
                                (.disconnect o)
                                (reset! strip-ro nil))
                              (when node
                                (reset! strip-width (.-clientWidth node))
                                (when (exists? js/ResizeObserver)
                                  (let [observer
                                        (js/ResizeObserver.
                                         (fn [entries]
                                           (when-let [entry (aget entries 0)]
                                             (reset! strip-width
                                                     (.-width (.-contentRect entry))))))]
                                    (.observe observer node)
                                    (reset! strip-ro observer)))))]
    (let [races @(rf/subscribe [:uv2.core/races])
          events @(rf/subscribe [:uv2.core/events])
          loading? (or @(rf/subscribe [:uv2.core/races-loading?])
                       @(rf/subscribe [:uv2.core/loading?]))
          race (model/find-race races slug)
          event (model/page-data races events slug format/date)
          standings @(rf/subscribe [:uv2.core/standings slug])
          raw (:data standings)
          sync (model/sync-status race (boolean (seq raw)))
          syncing? (boolean (:syncing? sync))
          event (when event
                  (assoc event :facts (model/race-facts event raw)))
          race-max (model/race-max event raw)
          t (when (some? t) (max 0 (min t race-max)))
          folded (if (some? t)
                   (standings-model/standings-at
                    raw t {:shared-positions? (fmt/shared-positions? (:format event))})
                   raw)
          full-laps (apply max 0 (map #(count (:standing/lap-seconds %)) folded))
          pin! (fn [value]
                 (reset! pending value)
                 (when-not @frame
                   (reset! frame
                           (js/requestAnimationFrame
                            (fn []
                              (reset! frame nil)
                              (let [v @pending]
                                (when-not (= ::none v)
                                  (rf/dispatch [:uv2.core/pin-time slug v]))))))))]
      (reset! slug-ref slug)
      (r/after-render
       (fn []
         (when (and @was-syncing? (not syncing?))
           (rf/dispatch [:uv2.core/refresh-standings slug]))
         (reset! was-syncing? syncing?)
         (set-polling! syncing?)))
      (view/race-view
       {:home-href (rfe/href :uv2.routes/home)
        :event event
        :loading? loading?
        :sync sync
        :standings (if standings
                     {:loading? (:loading? standings)
                      :error (:error standings)
                      :syncing? syncing?
                      :rows (mapv (partial with-href slug)
                                  (model/table-rows folded))}
                     {:loading? true :syncing? syncing?})
        :mode @mode
        :on-mode (fn [m]
                   (reset! mode m)
                   (store-mode! m))
        :bucket-mode @bucket-mode
        :on-bucket-mode (fn [b]
                          (reset! bucket-mode b)
                          (store-bucket-mode! b))
        :laps-per-block @laps-per-block
        :on-laps-per-block (fn [n]
                             (reset! laps-per-block n)
                             (store-laps-per-block! n))
        :t t
        :race-max race-max
        :full-laps full-laps
        :strip-width @strip-width
        :timeline-ref timeline-ref
        :on-t pin!}))
    (finally
      (when-let [o @strip-ro] (.disconnect o))
      (when-let [timer @poll-timer] (js/clearInterval timer)))))
