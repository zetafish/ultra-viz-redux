(ns uv2.test-runner
  (:require [clojure.test :as t]
            [uv2.app-test]))

(defn -main [& _]
  (let [{:keys [fail error]} (t/run-tests 'uv2.app-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))
