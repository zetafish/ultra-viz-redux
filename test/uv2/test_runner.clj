(ns uv2.test-runner
  (:require [clojure.test :as t]
            [uv2.shared-test]))

(defn -main [& _]
  (let [{:keys [fail error]} (t/run-tests 'uv2.shared-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))
