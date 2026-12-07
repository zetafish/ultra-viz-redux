(ns uv2.units.runner.component
  (:require ["echarts/charts" :as charts]
            ["echarts/components" :as components]
            ["echarts/core" :as echarts]
            ["echarts/renderers" :as renderers]
            [clojure.string :as str]
            [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.model.time :as time]
            [uv2.units.runner.model :as model]
            [uv2.units.runner.view :as view]))

(echarts/use #js [charts/LineChart
                  components/GridComponent
                  components/TooltipComponent
                  components/MarkPointComponent
                  components/MarkAreaComponent
                  components/AriaComponent
                  renderers/CanvasRenderer])

(defn- css-var [name]
  (.trim (.getPropertyValue (js/getComputedStyle js/document.documentElement)
                            name)))

(defn- chart-time [s]
  (let [s (js/Math.round s)
        hours (quot s 3600)
        minutes (quot (mod s 3600) 60)]
    (cond
      (zero? hours) (str minutes "m")
      (zero? minutes) (str hours "h")
      :else (str hours "h" minutes))))

(defn- mark-data [fastest over y-max background muted line]
  (let [data #js []]
    (.push data #js {:coord (clj->js fastest)
                     :symbol "circle"
                     :symbolSize 12
                     :itemStyle #js {:color background
                                     :borderColor line
                                     :borderWidth 2}
                     :label #js {:show false}})
    (doseq [[elapsed pace] over]
      (.push data #js {:coord #js [elapsed y-max]
                       :symbol "triangle"
                       :symbolSize 10
                       :itemStyle #js {:color muted}
                       :label #js {:show true
                                   :position "bottom"
                                   :color muted
                                   :fontSize 10
                                   :formatter (fn [_] (time/pace pace))}}))
    data))

(defn- line-series
  ([name id points line] (line-series name id points line "solid"))
  ([name id points line line-type]
   #js {:id id
        :name name
        :type "line"
        :symbol "circle"
        :symbolSize 5
        :lineStyle #js {:color line :width 2 :type line-type}
        :itemStyle #js {:color line}
        :data (clj->js points)}))

(defn- cum-series [name prefix cum-runs line]
  (let [arr #js []]
    (doseq [[i {:keys [slow? points]}] (map-indexed vector cum-runs)]
      (.push arr (line-series name
                              (str prefix "-" i)
                              points
                              line
                              (if slow? "dotted" "solid"))))
    arr))

(defn- pause-area [pauses]
  (when (seq pauses)
    #js {:silent true
         :z 0
         :itemStyle #js {:color (css-var "--pause-band")}
         :data (clj->js (mapv (fn [[start end]]
                                [{:xAxis start} {:xAxis end}])
                              pauses))}))

(defn- nearest-index [points elapsed]
  (second (apply min-key
                 first
                 (map-indexed (fn [i [t _]]
                                [(js/Math.abs (- t elapsed)) i])
                              points))))

(defn- tooltip-row [{:keys [name points]} elapsed]
  (let [idx (nearest-index points elapsed)
        [lap-elapsed pace] (nth points idx)
        prev-elapsed (if (pos? idx) (first (nth points (dec idx))) 0)]
    (str "<b>Lap " (inc idx) "</b> · " name " · "
         (time/pace (- lap-elapsed prev-elapsed)) " · "
         (time/pace pace) "/km")))

(defn- tooltip-html [primary compare params]
  (let [{:keys [axisValue value]} (first (js->clj params :keywordize-keys true))
        elapsed (or axisValue (first value))]
    (->> (cond-> [(tooltip-row primary elapsed)]
           compare (conj (tooltip-row compare elapsed)))
         (str/join "<br/>"))))

(defn- chart-option [{:keys [points cum-points cum-runs pauses x-axis-max
                             x-interval pace-min pace-max pace-over
                             cum-pace-min cum-pace-max fastest compare]} name mode]
  (let [cum? (= :cum-pace mode)
        low (if cum? cum-pace-min pace-min)
        high (if cum? cum-pace-max pace-max)
        y-min (if (= low high) (dec low) low)
        y-max (if (= low high) (inc high) high)
        muted (css-var "--muted")
        border (css-var "--border")
        surface (css-var "--surface")
        background (css-var "--bg")
        text (css-var "--text")
        line (css-var "--link")
        compare-line (css-var "--chart-compare")
        compare-note (when compare (str " compared with " (:name compare)))
        over-note (when (and (not cum?) (seq pace-over))
                    (let [n (count pace-over)]
                      (str " " n (if (= 1 n) " lap is" " laps are")
                           " above the visible range at the top edge.")))
        cum-note (when (some :slow? cum-runs)
                   " Dotted segments mark laps slower than three times the median, such as stops.")
        pause-note (when (seq pauses) " Gray bands mark pauses.")
        pause (pause-area pauses)
        primary {:name name
                 :points (if cum? cum-points points)}
        compare-info (when compare
                       {:name (:name compare)
                        :points (if cum? (:cum-points compare)
                                    (:points compare))})
        primary-series (if cum?
                         (cum-series name "primary" cum-runs line)
                         #js [(line-series name "primary-0" points line)])
        compare-series (when compare
                         (if cum?
                           (cum-series (:name compare) "compare"
                                       (:cum-runs compare) compare-line)
                           #js [(line-series (:name compare) "compare-0"
                                             (:points compare) compare-line)]))
        _over (when-not cum?
                (aset (aget primary-series 0) "markPoint"
                      #js {:data (mark-data fastest pace-over y-max
                                            background muted line)}))
        _pause (when (and pause (pos? (alength primary-series)))
                 (aset (aget primary-series 0) "markArea" pause))
        _compare (when compare-series
                   (doseq [s compare-series]
                     (.push primary-series s)))
        series primary-series]
    #js {:animation false
         :aria #js {:enabled true
                    :description (if cum?
                                   (str "Cumulative average pace over elapsed time for "
                                        name compare-note "." cum-note pause-note)
                                   (str "Lap pace over elapsed time for " name
                                        compare-note
                                        ". An open circle marks the fastest lap."
                                        over-note pause-note))}
         :grid #js {:left 8 :right 16 :top 16 :bottom 8 :containLabel true}
         :tooltip #js {:trigger "axis"
                       :backgroundColor surface
                       :borderColor border
                       :textStyle #js {:color text}
                       :formatter (fn [params]
                                    (when (pos? (alength params))
                                      (tooltip-html primary compare-info params)))}
         :xAxis #js {:type "value"
                     :min 0
                     :max x-axis-max
                     :interval x-interval
                     :axisLine #js {:lineStyle #js {:color border}}
                     :axisLabel #js {:color muted
                                     :formatter (fn [v]
                                                  (when-not (zero? v)
                                                    (chart-time v)))}
                     :splitLine #js {:show false}}
         :yAxis #js {:type "value"
                     :min y-min
                     :max y-max
                     :axisLine #js {:lineStyle #js {:color border}}
                     :axisLabel #js {:color muted
                                     :formatter (fn [v] (time/pace v))}
                     :splitLine #js {:lineStyle #js {:color border}}}
         :series series}))

(defn- pace-chart [data name mode]
  (r/with-let [inst (atom nil)
               ro (atom nil)
               node-ref (fn [node]
                          (when (and node (nil? @inst))
                            (let [chart (echarts/init node)]
                              (reset! inst chart)
                              (when (exists? js/ResizeObserver)
                                (let [observer (js/ResizeObserver.
                                                (fn [] (.resize chart)))]
                                  (.observe observer node)
                                  (reset! ro observer))))))]
    (r/after-render
     (fn []
       (when @inst
         (.clear @inst)
         (.setOption @inst (chart-option data name mode) true))))
    [:div {:ref node-ref
           :role "img"
           :aria-label (if (= :cum-pace mode)
                         "Cumulative average pace over elapsed time"
                         "Lap pace over elapsed time")
           :style {:width "100%" :height "18rem"}}]
    (finally
      (when-let [o @ro] (.disconnect o))
      (when-let [i @inst] (.dispose i)))))

(def ^:private chart-mode-key "uv2.runner.chart-mode")
(def ^:private chart-modes #{:pace :cum-pace})

(defn- stored-chart-mode []
  (try
    (let [mode (keyword (js/localStorage.getItem chart-mode-key))]
      (if (contains? chart-modes mode) mode :pace))
    (catch :default _ :pace)))

(defn- store-chart-mode! [mode]
  (try
    (js/localStorage.setItem chart-mode-key (name mode))
    (catch :default _ nil)))

(def ^:private compare-key-prefix "uv2.runner.compare/")

(defn- stored-compare [slug]
  (try
    (js/localStorage.getItem (str compare-key-prefix slug))
    (catch :default _ nil)))

(defn- store-compare! [slug id]
  (try
    (if id
      (js/localStorage.setItem (str compare-key-prefix slug) (str id))
      (js/localStorage.removeItem (str compare-key-prefix slug)))
    (catch :default _ nil)))

(defn- runner-picker
  [{:keys [runners current-id placeholder allow-none? on-select variant]}]
  (r/with-let [open? (r/atom false)
               query (r/atom "")
               input (r/atom nil)]
    (let [current (some (fn [r] (when (= (str current-id) (str (:id r))) r))
                        runners)
          q (str/trim @query)
          matches (if (str/blank? q)
                    runners
                    (filterv (fn [{:keys [name bib]}]
                               (or (str/includes? (str/lower-case (str name))
                                                  (str/lower-case q))
                                   (str/includes? (str bib) q)))
                             runners))
          select! (fn [id]
                    (reset! open? false)
                    (when on-select (on-select id)))
          trigger [:button {:type "button"
                            :class "runner-picker-trigger"
                            :aria-haspopup "listbox"
                            :aria-expanded (str (boolean @open?))
                            :on-click (fn []
                                        (swap! open? not)
                                        (reset! query ""))}
                   [:span (or (:name current) placeholder (str current-id))]
                   [:span {:class "runner-picker-caret" :aria-hidden "true"} "▾"]]
          panel (when @open?
                  [:div {:class "runner-picker-panel"}
                   [:input {:ref #(reset! input %)
                            :class "runner-picker-filter"
                            :type "text"
                            :placeholder "Filter by name or bib"
                            :value @query
                            :on-change #(reset! query (.. % -target -value))
                            :on-key-down (fn [e]
                                           (when (= "Escape" (.-key e))
                                             (reset! open? false)))}]
                   [:div {:class "runner-picker-list"
                          :role "listbox"
                          :aria-label (if (= variant :inline)
                                        "Compare with runner"
                                        "Runner")}
                    (when allow-none?
                      [:div {:class "runner-picker-option"
                             :role "option"
                             :aria-selected (str (nil? current))
                             :on-click #(select! nil)}
                       "No comparison"])
                    (if (seq matches)
                      (for [{:keys [id name bib position]} matches]
                        ^{:key id}
                        [:div {:class "runner-picker-option"
                               :role "option"
                               :aria-selected (str (= (str id) (str current-id)))
                               :on-click #(select! id)}
                         [:span (if position (str position ". " name) name)]
                         (when bib
                           [:span {:class "runner-picker-bib"} (str "bib " bib)])])
                      [:div {:class "runner-picker-empty"} "No runners match."])]])]
      (r/after-render
       (fn []
         (when (and @open? @input)
           (.focus @input))))
      (if (= variant :inline)
        [:div {:class "runner-picker runner-picker-inline"}
         [:span {:class "runner-picker-label"} "Compare with"]
         (when @open?
           [:div {:class "runner-picker-backdrop"
                  :on-click #(reset! open? false)}])
         trigger
         panel]
        [:div {:class "runner-picker"}
         (when @open?
           [:div {:class "runner-picker-backdrop"
                  :on-click #(reset! open? false)}])
         [:h1 {:class "runner-picker-heading"} trigger]
         panel]))))

(defn- standing-row [standings runner-id]
  (some (fn [r] (when (= (str runner-id) (str (:runner/id r))) r))
        standings))

(defn page [slug runner-id]
  (r/with-let [chart-mode (r/atom (stored-chart-mode))
               compare-id (r/atom (stored-compare slug))
               owner-slug (r/atom slug)]
    (r/after-render
     (fn []
       (when (not= @owner-slug slug)
         (reset! owner-slug slug)
         (reset! compare-id (stored-compare slug)))))
    (let [_theme @(rf/subscribe [:uv2.theme/mode])
          races @(rf/subscribe [:uv2.core/races])
          events @(rf/subscribe [:uv2.core/events])
          standings @(rf/subscribe [:uv2.core/standings slug])
          state @(rf/subscribe [:uv2.core/runner slug runner-id])
          rows (:data standings)
          runner (or (:data state) (standing-row rows runner-id))
          options (model/runner-options rows)
          compare-runners (filterv (fn [r]
                                     (not= (str (:id r)) (str runner-id)))
                                   options)
          compare-runner (when @compare-id
                           (standing-row rows @compare-id))
          page (model/page-data races events slug runner format/date
                                compare-runner)]
      (view/runner-view
       {:race-href (rfe/href :uv2.routes/race {:event-id slug})
        :page page
        :runner-select
        (when (seq rows)
          [runner-picker {:runners options
                          :current-id runner-id
                          :variant :heading
                          :on-select (fn [id]
                                       (when (= (str id) (str @compare-id))
                                         (reset! compare-id nil)
                                         (store-compare! slug nil))
                                       (when (not= (str id) (str runner-id))
                                         (rfe/push-state
                                          :uv2.routes/runner
                                          {:event-id slug
                                           :runner-id (str id)})))}])
        :compare-select
        (when (seq compare-runners)
          [runner-picker {:runners compare-runners
                          :current-id @compare-id
                          :placeholder "—"
                          :allow-none? true
                          :variant :inline
                          :on-select (fn [id]
                                       (reset! compare-id id)
                                       (store-compare! slug id))}])
        :chart (when-let [data (:chart page)]
                 (pace-chart data (:name page) @chart-mode))
        :chart-mode @chart-mode
        :on-chart-mode (fn [mode]
                         (reset! chart-mode mode)
                         (store-chart-mode! mode))
        :state state}))))
