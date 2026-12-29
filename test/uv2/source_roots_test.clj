(ns uv2.source-roots-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(def ^:private roots ["src/clj" "src/cljs" "src/cljc"])

(defn- path-of [^java.io.File f]
  (str/replace (.getPath f) "\\" "/"))

(defn- source-file? [^java.io.File f]
  (and (.isFile f)
       (contains? #{"clj" "cljs" "cljc"}
                  (last (str/split (.getName f) #"\.")))))

(defn- namespace-of [root ^java.io.File f]
  (let [rel (subs (path-of f) (inc (count root)))]
    (-> rel
        (str/replace #"\.clj[sc]?$" "")
        (str/replace "/" ".")
        (str/replace "_" "-"))))

(deftest no-duplicate-namespaces
  (let [by-ns (->> roots
                   (mapcat (fn [root]
                             (for [f (file-seq (io/file root))
                                   :when (source-file? f)]
                               [(namespace-of root f) (path-of f)])))
                   (group-by first)
                   (keep (fn [[ns files]]
                           (when (< 1 (count files))
                             [ns (mapv second files)])))
                   (into (sorted-map)))]
    (is (empty? by-ns)
        (str "Namespace defined in multiple source roots: " (pr-str by-ns)))))

(deftest every-test-file-is-in-the-runner
  (let [registered (set @(requiring-resolve 'uv2.test-runner/test-namespaces))
        missing (->> (file-seq (io/file "test"))
                     (filter #(re-find #"_test\.cljc?$" (path-of %)))
                     (map #(symbol (namespace-of "test" %)))
                     (remove registered)
                     sort)]
    (is (empty? missing)
        (str "Add to uv2.test-runner: " (pr-str missing)))))
