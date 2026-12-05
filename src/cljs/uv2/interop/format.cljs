(ns uv2.interop.format)

(defn date [s]
  (when s
    (.toLocaleDateString (js/Date. s) "en-GB"
                         #js {:year "numeric" :month "short" :day "numeric"})))
