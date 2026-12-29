(ns uv2.model.time)

(defn- seconds-int [s]
  #?(:clj (Math/round (double s))
     :cljs (js/Math.round s)))

(defn- pad2 [n]
  (if (< n 10) (str "0" n) (str n)))

(defn hms [s]
  (let [s (seconds-int s)]
    (str (quot s 3600) ":"
         (pad2 (mod (quot s 60) 60)) ":"
         (pad2 (mod s 60)))))

(defn minutes-seconds [s]
  (let [s (seconds-int s)]
    (str (quot s 60) ":" (pad2 (mod s 60)))))

(defn duration [s]
  (let [s (seconds-int s)]
    (if (>= s 3600) (hms s) (minutes-seconds s))))

(defn pace [s] (duration s))
