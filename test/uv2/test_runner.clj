(ns uv2.test-runner
  (:require [clojure.test :as t]
            [uv2.admin-test]
            [uv2.app.standings-test]
            [uv2.app-test]
            [uv2.model.country-test]
            [uv2.model.event-test]
            [uv2.model.format-test]
            [uv2.model.standings-test]
            [uv2.model.time-test]
            [uv2.source-roots-test]
            [uv2.source.corredors-test]
            [uv2.source.korido-test]
            [uv2.source.raceresult-test]
            [uv2.units.admin.model-test]
            [uv2.units.admin.view-test]
            [uv2.units.home.model-test]
            [uv2.units.home.view-test]
            [uv2.units.race.model-test]
            [uv2.units.race.view-test]
            [uv2.units.runner.model-test]
            [uv2.units.runner.view-test]))

(def ^:private test-namespaces
  '[uv2.admin-test
    uv2.app.standings-test
    uv2.app-test
    uv2.model.country-test
    uv2.model.event-test
    uv2.model.format-test
    uv2.model.standings-test
    uv2.model.time-test
    uv2.source-roots-test
    uv2.source.corredors-test
    uv2.source.korido-test
    uv2.source.raceresult-test
    uv2.units.admin.model-test
    uv2.units.admin.view-test
    uv2.units.home.model-test
    uv2.units.home.view-test
    uv2.units.race.model-test
    uv2.units.race.view-test
    uv2.units.runner.model-test
    uv2.units.runner.view-test])

(defn -main [& _]
  (let [{:keys [fail error]} (apply t/run-tests test-namespaces)]
    (shutdown-agents)
    (when (pos? (+ fail error))
      (System/exit 1))))
