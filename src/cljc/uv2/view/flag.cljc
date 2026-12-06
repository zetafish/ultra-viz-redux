(ns uv2.view.flag)

(defn icon [src]
  (when (seq src)
    [:img {:src src
           :alt ""
           :width 20
           :height 15
           :style {:display "inline-block"
                   :vertical-align "-0.1em"
                   :border "1px solid var(--border-strong)"
                   :border-radius "1px"}}]))
