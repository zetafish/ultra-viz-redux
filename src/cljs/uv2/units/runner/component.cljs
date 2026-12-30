(ns uv2.units.runner.component
  (:require ["echarts/charts" :as charts]
            ["echarts/components" :as components]
            ["echarts/core" :as echarts]
            ["echarts/renderers" :as renderers]
            [clojure.string :as str]
            [goog.string :as gstring]
            [reagent.core :as r]
            [re-frame.core :as rf]
            [reitit.frontend.easy :as rfe]
            [uv2.interop.format :as format]
            [uv2.model.format :as fmt]
            [uv2.model.time :as time]
            [uv2.units.runner.model :as model]
            [uv2.units.runner.view :as view]))

(echarts/use #js [charts/LineChart
                  charts/ScatterChart
                  components/GridComponent
                  components/TooltipComponent
                  components/MarkPointComponent
                  components/MarkAreaComponent
                  components/MarkLineComponent
                  components/AriaComponent
                  renderers/CanvasRenderer])

(defn- css-var [name]
  (.trim (.getPropertyValue (js/getComputedStyle js/document.documentElement)
                            name)))

(def ^:private max-compares 5)

(defn- compare-token [i]
  (str "--chart-compare-" (inc (mod i max-compares))))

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

(defn- runs-series [name prefix runs line y-axis-index]
  (let [arr #js []]
    (doseq [[i {:keys [slow? points]}] (map-indexed vector runs)]
      (let [series (line-series name
                                (str prefix "-" i)
                                points
                                line
                                (if slow? "dotted" "solid"))]
        (when y-axis-index
          (aset series "yAxisIndex" y-axis-index))
        (.push arr series)))
    arr))

(defn- gap-line [name id points color]
  (let [series (line-series name id points color)]
    (aset series "showSymbol" false)
    series))

(defn- gap-marker-series [name id points color]
  #js {:id id
       :name name
       :type "scatter"
       :symbol "circle"
       :symbolSize 5
       :itemStyle #js {:color color}
       :data (clj->js points)})

(defn- gap-series [name zero-points lap-times compares line]
  (let [arr #js []]
    (.push arr (gap-line name "gap-primary" zero-points line))
    (.push arr (gap-marker-series name "gap-primary-markers"
                                  (mapv (fn [elapsed] [elapsed 0.0]) lap-times)
                                  line))
    (doseq [[i c] (map-indexed vector compares)]
      (let [color (css-var (compare-token i))
            gap-by-time (into {} (map (fn [[elapsed gap]] [elapsed gap]))
                              (:gap-points c))
            markers (mapv (fn [[elapsed _]]
                            [elapsed (get gap-by-time elapsed)])
                          (:distance-points c))]
        (.push arr (gap-line (:name c)
                             (str "gap-" i)
                             (:gap-points c)
                             color))
        (.push arr (gap-marker-series (:name c)
                                      (str "gap-" i "-markers")
                                      markers
                                      color))))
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

(defn- gap-text [v]
  (let [v (double v)
        sign (cond (pos? v) "+" (neg? v) "-" :else "")]
    (str sign (.toFixed (js/Math.abs v) 1) " km")))

(defn- tooltip-row [mode race-seconds pace-window projection-window
                    {:keys [name points time-points projection-paces]} elapsed]
  (let [mode-points (if (= :time mode) time-points points)]
    (when (seq mode-points)
      (let [name (gstring/htmlEscape name) ; from timing sites; ECharts renders this as HTML
            idx (nearest-index mode-points elapsed)
            [lap-elapsed value] (nth mode-points idx)
            prev (when (pos? idx) (nth mode-points (dec idx)))
            prev-elapsed (if prev (first prev) 0)
            projection-pace (if projection-paces
                              (nth projection-paces idx)
                              (js/Math.round (/ race-seconds value)))]
        (case mode
          :time
          (str "<b>Lap " (inc idx) "</b> · " name " · "
               (time/minutes-seconds value))
          :projection
          (str "<b>Lap " (inc idx) "</b> · " name " · "
               (time/pace projection-pace) " /km"
               (when (pos? projection-window)
                 (str " (last " projection-window
                      (if (= 1 projection-window) " lap)" " laps)")))
               " · "
               (.toFixed (double value) 1) " km projected")
          :distance
          (str "<b>Lap " (inc idx) "</b> · " name " · "
               (.toFixed (double value) 1) " km")
          :gap
          (str "<b>Lap " (inc idx) "</b> · " name " · "
               (gap-text value))
          (str "<b>Lap " (inc idx) "</b> · " name " · "
               (time/pace (- lap-elapsed prev-elapsed)) " · "
               (time/pace value) "/km"
               (when (> pace-window 1)
                 (str " (" pace-window "-lap rolling)"))))))))

(defn- tooltip-html [mode race-seconds pace-window projection-window infos
                     params]
  (let [{:keys [axisValue value]} (first (js->clj params :keywordize-keys true))
        elapsed (or axisValue (first value))
        rows (keep #(tooltip-row mode race-seconds pace-window projection-window
                                 % elapsed)
                   infos)]
    (when (seq rows)
      (str/join "<br/>" rows))))

(defn- km-axis [v]
  (let [v (double v)]
    (str (if (== v (js/Math.round v))
           (.toFixed v 0)
           (.toFixed v 1))
         " km")))

(defn- gap-axis [v]
  (let [v (double v)
        absolute (js/Math.abs v)
        body (if (== absolute (js/Math.round absolute))
               (.toFixed absolute 0)
               (.toFixed absolute 1))]
    (str (if (pos? v) "+" "") (if (neg? v) "-" "") body " km")))

(defn- chart-option [{:keys [points time-points time-min time-max
                             time-interval
                             distance-points distance-runs
                             distance-min distance-max distance-interval
                             gap-times gap-min gap-max gap-interval
                             projected-points projected-runs
                             projected-min projected-max projected-interval
                             race-seconds pauses x-axis-max x-interval
                             pace-min pace-max pace-over fastest compares
                             pace-window projection-window
                             projection-paces]}
                     name mode]
  (let [projection? (= :projection mode)
        distance? (= :distance mode)
        gap? (= :gap mode)
        time? (= :time mode)
        pace? (= :pace mode)
        pace-window (max 1 (or pace-window 1))
        projection-window (max 0 (or projection-window 0))
        trailing-projection? (and projection? (pos? projection-window))
        y-min (if (= pace-min pace-max) (dec pace-min) pace-min)
        y-max (if (= pace-min pace-max) (inc pace-max) pace-max)
        muted (css-var "--muted")
        border (css-var "--border")
        surface (css-var "--surface")
        background (css-var "--bg")
        text (css-var "--text")
        line (css-var "--link")
        compares (vec compares)
        compare-note (when (seq compares)
                       (str " compared with "
                            (str/join ", " (map :name compares))))
        over-note (when (and pace? (seq pace-over))
                    (let [n (count pace-over)]
                      (str " " n (if (= 1 n) " lap is" " laps are")
                           " above the visible range at the top edge.")))
        slow-note (when (some :slow?
                              (case mode
                                :projection projected-runs
                                :distance distance-runs
                                []))
                    " Dotted segments mark laps slower than three times the median, such as stops.")
        rolling-note (when (and pace? (> pace-window 1))
                       (str " Pace is a " pace-window "-lap rolling average."))
        pause-note (when (seq pauses) " Gray bands mark pauses.")
        pause (pause-area pauses)
        info-points (fn [points distance-points projected-points time-points]
                      (case mode
                        :projection projected-points
                        :distance distance-points
                        :time time-points
                        points))
        primary-lap-times (when gap? (mapv first distance-points))
        zero-points (when gap?
                      (mapv (fn [elapsed] [elapsed 0.0]) gap-times))
        infos (if gap?
                (into [{:name name :points zero-points}]
                      (map (fn [c]
                             {:name (:name c) :points (:gap-points c)})
                           compares))
                (into [{:name name
                        :points (info-points points distance-points
                                             projected-points time-points)
                        :time-points time-points
                        :projection-paces projection-paces}]
                      (map (fn [c]
                             {:name (:name c)
                              :points (info-points (:points c)
                                                   (:distance-points c)
                                                   (:projected-points c)
                                                   (:time-points c))
                              :time-points (:time-points c)
                              :projection-paces (:projection-paces c)})
                           compares)))
        primary-series (cond
                         gap?
                         (gap-series name zero-points primary-lap-times
                                     compares line)
                         time?
                         #js [(line-series name "primary-0"
                                           (or time-points []) line)]
                         projection?
                         (runs-series name "primary" projected-runs line
                                      (when-not trailing-projection? 1))
                         distance?
                         (runs-series name "primary" distance-runs line nil)
                         :else
                         #js [(line-series name "primary-0" points line)])
        compare-series (when-not gap?
                         (mapv (fn [i c]
                                 (let [color (css-var (compare-token i))]
                                   (cond
                                     time?
                                     #js [(line-series (:name c)
                                                       (str "compare-" i "-0")
                                                       (or (:time-points c) [])
                                                       color)]
                                     projection?
                                     (runs-series (:name c)
                                                  (str "compare-" i)
                                                  (:projected-runs c)
                                                  color
                                                  (when-not trailing-projection? 1))
                                     distance?
                                     (runs-series (:name c)
                                                  (str "compare-" i)
                                                  (:distance-runs c)
                                                  color nil)
                                     :else
                                     #js [(line-series (:name c)
                                                       (str "compare-" i "-0")
                                                       (:points c)
                                                       color)])))
                               (range) compares))
        _over (when pace?
                (aset (aget primary-series 0) "markPoint"
                      #js {:data (mark-data fastest pace-over y-max
                                            background muted line)}))
        _zero (when (and gap? (pos? (alength primary-series)))
                (aset (aget primary-series 0) "markLine"
                      #js {:silent true
                           :symbol "none"
                           :lineStyle #js {:color border :type "solid"}
                           :data #js [#js {:yAxis 0}]}))
        _pause (when (and pause (pos? (alength primary-series)))
                 (aset (aget primary-series 0) "markArea" pause))
        _compare (when compare-series
                   (doseq [arr compare-series
                           s arr]
                     (.push primary-series s)))
        series primary-series
        projected-axis #js {:type "value"
                            :name "Projected"
                            :nameTextStyle #js {:color muted}
                            :min projected-min
                            :max projected-max
                            :interval projected-interval
                            :axisLine #js {:lineStyle #js {:color border}}
                            :axisLabel #js {:color muted
                                            :formatter km-axis}
                            :splitLine #js {:lineStyle #js {:color border}}}
        y-axis (cond
                 trailing-projection?
                 projected-axis
                 time?
                 #js {:type "value"
                      :min (or time-min 1200)
                      :max (or time-max 3600)
                      :interval (or time-interval 600)
                      :axisLine #js {:lineStyle #js {:color border}}
                      :axisLabel #js {:color muted
                                      :formatter (fn [v]
                                                   (time/minutes-seconds v))}
                      :splitLine #js {:lineStyle #js {:color border}}}
                 projection?
                 #js [#js {:type "value"
                           :position "left"
                           :name "Pace"
                           :nameTextStyle #js {:color muted}
                           :min projected-min
                           :max projected-max
                           :interval projected-interval
                           :axisLine #js {:lineStyle #js {:color border}}
                           :axisLabel #js {:color muted
                                           :formatter (fn [v]
                                                        (when (pos? v)
                                                          (time/pace
                                                           (js/Math.round
                                                            (/ race-seconds v)))))}
                           :splitLine #js {:show false}}
                      (let [axis projected-axis]
                        (aset axis "position" "right")
                        axis)]
                 distance?
                 #js {:type "value"
                      :min distance-min
                      :max distance-max
                      :interval distance-interval
                      :axisLine #js {:lineStyle #js {:color border}}
                      :axisLabel #js {:color muted
                                      :formatter km-axis}
                      :splitLine #js {:lineStyle #js {:color border}}}
                 gap?
                 #js {:type "value"
                      :min gap-min
                      :max gap-max
                      :interval gap-interval
                      :axisLine #js {:lineStyle #js {:color border}}
                      :axisLabel #js {:color muted
                                      :formatter gap-axis}
                      :splitLine #js {:lineStyle #js {:color border}}}
                 :else
                 #js {:type "value"
                      :min y-min
                      :max y-max
                      :axisLine #js {:lineStyle #js {:color border}}
                      :axisLabel #js {:color muted
                                      :formatter (fn [v] (time/pace v))}
                      :splitLine #js {:lineStyle #js {:color border}}})]
    #js {:animation false
         :aria #js {:enabled true
                    :description (cond
                                   trailing-projection?
                                   (str "Projected total distance over elapsed time for "
                                        name compare-note
                                        ": distance already covered plus the remaining"
                                        " race time at the trailing "
                                        projection-window
                                        "-lap average pace. The vertical axis shows"
                                        " projected distance and the hover shows the"
                                        " average pace used."
                                        slow-note pause-note)
                                   time?
                                   (str "Lap time over elapsed time for " name
                                        compare-note
                                        ". The vertical axis shows lap time clamped"
                                        " between 20 and 60 minutes." pause-note)
                                   projection?
                                   (str "Projected distance over elapsed time for "
                                        name compare-note
                                        ", assuming the cumulative pace at each point"
                                        " holds to the end of the race. The left axis"
                                        " shows pace and the right axis projected"
                                        " distance."
                                        slow-note pause-note)
                                   distance?
                                   (str "Cumulative distance over elapsed time for "
                                        name compare-note
                                        ". Dotted segments mark slow laps."
                                        pause-note)
                                   gap?
                                   (str "Distance gap over elapsed time between "
                                        name " and "
                                        (str/join ", " (map :name compares))
                                        ". Positive values mean " name
                                        " is ahead." pause-note)
                                   :else
                                   (str "Lap pace over elapsed time for " name
                                        compare-note
                                        ". An open circle marks the fastest lap."
                                        rolling-note over-note pause-note))}
         :grid #js {:left 8 :right 16 :top (if projection? 30 16) :bottom 8
                    :containLabel true}
         :tooltip #js {:trigger "axis"
                       :backgroundColor surface
                       :borderColor border
                       :textStyle #js {:color text}
                       :formatter (fn [params]
                                    (when (pos? (alength params))
                                      (tooltip-html mode race-seconds pace-window
                                                    projection-window infos
                                                    params)))}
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
         :yAxis y-axis
         :series series}))

(defn- pace-chart [data name mode]
  (let [projection-window (max 0 (or (:projection-window data) 0))]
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
             :aria-label (case mode
                           :time "Lap time over elapsed time"
                           :projection (if (pos? projection-window)
                                         (str "Projected total distance from covered"
                                              " distance and the trailing "
                                              projection-window
                                              "-lap average pace over elapsed time")
                                         "Projected distance at the cumulative pace over elapsed time")
                           :distance "Cumulative distance over elapsed time"
                           :gap "Distance gap over elapsed time against compared runners"
                           "Lap pace over elapsed time")
             :style {:width "100%" :height "18rem"}}]
      (finally
        (when-let [o @ro] (.disconnect o))
        (when-let [i @inst] (.dispose i))))))

(def ^:private chart-mode-key "uv2.runner.chart-mode")
(def ^:private chart-modes #{:splits :laps :pace :time :projection :distance :gap})
(def ^:private pace-window-key "uv2.runner.pace-window")
(def ^:private projection-window-key "uv2.runner.projection-window")

(defn- stored-chart-mode []
  (try
    (let [mode (keyword (js/localStorage.getItem chart-mode-key))]
      (cond
        (contains? chart-modes mode) mode
        (= :cum-pace mode) :projection
        :else :pace))
    (catch :default _ :pace)))

(defn- store-chart-mode! [mode]
  (try
    (js/localStorage.setItem chart-mode-key (name mode))
    (catch :default _ nil)))

(defn- stored-pace-window []
  (try
    (let [n (js/parseInt (js/localStorage.getItem pace-window-key) 10)]
      (if (and (not (js/isNaN n)) (pos? n)) n 1))
    (catch :default _ 1)))

(defn- store-pace-window! [n]
  (try
    (js/localStorage.setItem pace-window-key (str n))
    (catch :default _ nil)))

(defn- stored-projection-window []
  (try
    (let [n (js/parseInt (js/localStorage.getItem projection-window-key) 10)]
      (if (and (not (js/isNaN n)) (pos? n)) n 0))
    (catch :default _ 0)))

(defn- store-projection-window! [n]
  (try
    (js/localStorage.setItem projection-window-key (str n))
    (catch :default _ nil)))

(def ^:private compare-key-prefix "uv2.runner.compare/")

(defn- stored-compares [slug]
  (try
    (let [raw (js/localStorage.getItem (str compare-key-prefix slug))]
      (if (nil? raw)
        []
        (try
          (let [parsed (js->clj (js/JSON.parse raw))]
            (cond
              (vector? parsed) (mapv str parsed)
              (nil? parsed) []
              :else [(str parsed)]))
          (catch :default _ [raw]))))
    (catch :default _ [])))

(defn- store-compares! [slug ids]
  (try
    (let [ids (vec (map str ids))]
      (if (seq ids)
        (js/localStorage.setItem (str compare-key-prefix slug)
                                 (js/JSON.stringify (clj->js ids)))
        (js/localStorage.removeItem (str compare-key-prefix slug))))
    (catch :default _ nil)))

(defn- without-id [ids id]
  (filterv #(not= (str id) (str %)) ids))

(defn- runner-picker
  [{:keys [runners selected-ids placeholder multi? max-selected
           on-select on-toggle on-clear variant]}]
  (r/with-let [open? (r/atom false)
               query (r/atom "")
               input (r/atom nil)]
    (let [selected-ids (vec selected-ids)
          selected-set (set (map str selected-ids))
          selected? (fn [id] (contains? selected-set (str id)))
          by-id (into {} (map (fn [r] [(str (:id r)) r]) runners))
          chosen (keep (fn [id] (get by-id (str id))) selected-ids)
          at-max? (and multi? max-selected
                       (>= (count selected-ids) max-selected))
          display (if (seq chosen)
                    (str/join ", " (map :name chosen))
                    (when (and multi? (seq selected-ids))
                      (str (count selected-ids) " selected")))
          label (or display placeholder (first selected-ids))
          q (str/trim @query)
          matches (if (str/blank? q)
                    runners
                    (filterv (fn [{:keys [name bib]}]
                               (or (str/includes? (str/lower-case (str name))
                                                  (str/lower-case q))
                                   (str/includes? (str bib) q)))
                             runners))
          select! (fn [id]
                    (if multi?
                      (when (and on-toggle
                                 (or (selected? id) (not at-max?)))
                        (on-toggle id))
                      (do
                        (reset! open? false)
                        (when on-select (on-select id)))))
          trigger [:button {:type "button"
                            :class "runner-picker-trigger"
                            :title display
                            :aria-haspopup "listbox"
                            :aria-expanded (str (boolean @open?))
                            :on-click (fn []
                                        (swap! open? not)
                                        (reset! query ""))}
                   [:span label]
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
                          :aria-multiselectable (when multi? "true")
                          :aria-label (if multi?
                                        "Compare with runners"
                                        "Runner")}
                    (when (and multi? (seq selected-ids))
                      [:div {:class "runner-picker-option runner-picker-clear"
                             :role "option"
                             :aria-selected "false"
                             :on-click (fn [] (when on-clear (on-clear)))}
                       "Clear all"])
                    (if (seq matches)
                      (for [{:keys [id name bib position]} matches]
                        (let [picked? (selected? id)
                              disabled? (and multi? at-max? (not picked?))]
                          ^{:key id}
                          [:div {:class (cond-> "runner-picker-option"
                                          picked?
                                          (str " runner-picker-option-selected")
                                          disabled?
                                          (str " runner-picker-option-disabled"))
                                 :role "option"
                                 :aria-selected (str picked?)
                                 :aria-disabled (str disabled?)
                                 :on-click (when-not disabled? #(select! id))}
                           [:span (if position (str position ". " name) name)]
                           [:span {:class "runner-picker-option-meta"}
                            (when picked?
                              [:span {:class "runner-picker-check"
                                      :aria-hidden "true"} "✓"])
                            (when bib
                              [:span {:class "runner-picker-bib"}
                               (str "bib " bib)])]]))
                      [:div {:class "runner-picker-empty"} "No runners match."])]
                   (when at-max?
                     [:div {:class "runner-picker-note"}
                      (str "Comparing " max-selected " runners is the maximum.")])])]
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
               pace-window (r/atom (stored-pace-window))
               projection-window (r/atom (stored-projection-window))
               compare-ids (r/atom (without-id (stored-compares slug) runner-id))
               owner-slug (r/atom slug)]
    (r/after-render
     (fn []
       (when (not= @owner-slug slug)
         (reset! owner-slug slug)
         (reset! compare-ids (without-id (stored-compares slug) runner-id)))
       (when (some #(= (str runner-id) (str %)) @compare-ids)
         (swap! compare-ids without-id runner-id)
         (store-compares! slug @compare-ids))))
    (let [_theme @(rf/subscribe [:uv2.theme/mode])
          races @(rf/subscribe [:uv2.core/races])
          events @(rf/subscribe [:uv2.core/events])
          standings @(rf/subscribe [:uv2.core/standings slug])
          state @(rf/subscribe [:uv2.core/runner slug runner-id])
          rows (:data standings)
          runner (or (:data state) (standing-row rows runner-id))
          options (model/runner-options rows)
          selected-ids (vec @compare-ids)
          compare-runners (filterv (fn [r]
                                     (not= (str (:id r)) (str runner-id)))
                                   options)
          compare-rows (keep (fn [id] (standing-row rows id)) selected-ids)
          page (model/page-data races events slug runner format/date
                                compare-rows @pace-window @projection-window
                                rows)
          active-mode (fmt/resolve-view (fmt/runner-views (:format page))
                                        @chart-mode)
          compares (:compares (:chart page))
          compare-legend (map-indexed
                          (fn [i c]
                            {:name (:name c)
                             :color (str "var(" (compare-token i) ")")})
                          compares)
          legend (when (seq compares)
                   (into [{:name (:name page) :color "var(--link)"}]
                         compare-legend))]
      (view/runner-view
       {:race-href (rfe/href :uv2.routes/race {:event-id slug})
        :page page
        :legend legend
        :runner-select
        (when (seq rows)
          [runner-picker {:runners options
                          :selected-ids [runner-id]
                          :variant :heading
                          :on-select (fn [id]
                                       (when (some #(= (str id) (str %))
                                                   @compare-ids)
                                         (swap! compare-ids without-id id)
                                         (store-compares! slug @compare-ids))
                                       (when (not= (str id) (str runner-id))
                                         (rfe/push-state
                                          :uv2.routes/runner
                                          {:event-id slug
                                           :runner-id (str id)})))}])
        :compare-select
        (when (seq compare-runners)
          [runner-picker {:runners compare-runners
                          :selected-ids selected-ids
                          :placeholder "—"
                          :multi? true
                          :max-selected max-compares
                          :variant :inline
                          :on-toggle (fn [id]
                                       (let [sid (str id)]
                                         (swap! compare-ids
                                                (fn [ids]
                                                  (if (some #(= sid (str %)) ids)
                                                    (without-id ids sid)
                                                    (if (< (count ids) max-compares)
                                                      (conj (vec ids) sid)
                                                      ids))))
                                         (store-compares! slug @compare-ids)))
                          :on-clear (fn []
                                      (reset! compare-ids [])
                                      (store-compares! slug []))}])
        :chart (when (and (not (contains? #{:splits :laps} active-mode))
                          (:chart page))
                 (let [data (:chart page)]
                   (if (and (= :gap active-mode) (empty? (:compares data)))
                     [:p {:style {:color "var(--muted)"}}
                      "Select at least one runner in Compare with to see the gap."]
                     (pace-chart data (:name page) active-mode))))
        :splits (when (:chart page) (or (:splits page) []))
        :distance-splits (when (:chart page) (or (:distance-splits page) []))
        :laps (:laps page)
        :chart-mode active-mode
        :on-chart-mode (fn [mode]
                         (reset! chart-mode mode)
                         (store-chart-mode! mode))
        :pace-window @pace-window
        :on-pace-window (fn [n]
                          (reset! pace-window n)
                          (store-pace-window! n))
        :projection-window @projection-window
        :on-projection-window (fn [n]
                                (reset! projection-window n)
                                (store-projection-window! n))
        :state state}))))
