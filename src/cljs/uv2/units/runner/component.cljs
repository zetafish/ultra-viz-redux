(ns uv2.units.runner.component
  (:require ["echarts/charts" :as charts]
            ["echarts/components" :as components]
            ["echarts/core" :as echarts]
            ["echarts/renderers" :as renderers]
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

(defn- pace-option [{:keys [points x-axis-max x-interval pace-min pace-max fastest]} name]
  (let [muted (css-var "--muted")
        border (css-var "--border")
        surface (css-var "--surface")
        background (css-var "--bg")
        text (css-var "--text")
        line (css-var "--link")
        y-min (if (= pace-min pace-max) (dec pace-min) pace-min)
        y-max (if (= pace-min pace-max) (inc pace-max) pace-max)]
    #js {:animation false
         :aria #js {:enabled true
                    :description (str "Lap pace over elapsed time for " name
                                      ". An open circle marks the fastest lap.")}
         :grid #js {:left 8 :right 16 :top 16 :bottom 8 :containLabel true}
         :tooltip #js {:trigger "axis"
                       :backgroundColor surface
                       :borderColor border
                       :textStyle #js {:color text}
                       :formatter (fn [params]
                                    (let [p (aget params 0)
                                          [elapsed pace] (js->clj (.-value p))]
                                      (str (time/hms elapsed)
                                           "<br/>"
                                           (time/pace pace) "/km")))}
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
         :series #js [#js {:name "Pace"
                           :type "line"
                           :symbol "circle"
                           :symbolSize 5
                           :lineStyle #js {:color line :width 2}
                           :itemStyle #js {:color line}
                           :markPoint #js {:symbol "circle"
                                           :symbolSize 12
                                           :itemStyle #js {:color background
                                                           :borderColor line
                                                           :borderWidth 2}
                                           :label #js {:show false}
                                           :data #js [#js {:coord (clj->js fastest)}]}
                           :data (clj->js points)}]}))

(defn- pace-chart [data name]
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
         (.setOption @inst (pace-option data name)))))
    [:div {:ref node-ref
           :role "img"
           :aria-label "Lap pace over elapsed time"
           :style {:width "100%" :height "18rem"}}]
    (finally
      (when-let [o @ro] (.disconnect o))
      (when-let [i @inst] (.dispose i)))))

(defn page [slug runner-id]
  (let [_theme @(rf/subscribe [:uv2.theme/mode])
        races @(rf/subscribe [:uv2.core/races])
        events @(rf/subscribe [:uv2.core/events])
        state @(rf/subscribe [:uv2.core/runner slug runner-id])
        page (model/page-data races events slug (:data state) format/date)]
    (view/runner-view
     {:race-href (rfe/href :uv2.routes/race {:event-id slug})
      :page page
      :chart (when-let [data (:chart page)]
               (pace-chart data (:name page)))
      :state state})))
