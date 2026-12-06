(ns uv2.model.time)

(defn- pad2 [n]
  (if (< n 10) (str "0" n) (str n)))

(defn hms [s]
  (str (quot s 3600) ":"
       (pad2 (mod (quot s 60) 60)) ":"
       (pad2 (mod s 60))))

(defn minutes-seconds [s]
  (str (quot s 60) ":" (pad2 (mod s 60))))

(defn pace [s]
  (str (if (>= s 3600) (hms s) (minutes-seconds s)) "/km"))
