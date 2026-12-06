(ns uv2.migrate
  (:require [migratus.core :as migratus]
            [uv2.config :as config]
            [uv2.db :as db]))

(defn- mode [args]
  (let [flags (set args)]
    (cond
      (empty? flags) :migrate
      (= flags #{"--migrate"}) :migrate
      (= flags #{"--rollback"}) :rollback
      (= flags #{"--list"}) :list
      :else (throw (ex-info "Usage: clj -M:migrate [--migrate | --rollback]"
                            {:args args})))))

(defn -main [& args]
  (let [cfg (config/read-config)
        action (mode args)]
    (with-open [datasource (db/pool (:database cfg))]
      (let [migratus-cfg {:store :database
                          :db {:datasource datasource}
                          :migration-dir "migrations"
                          :init-in-transaction? true}]
        (case action
          :migrate (migratus/migrate migratus-cfg)
          :rollback (migratus/rollback migratus-cfg)
          :list (migratus/pending-list migratus-cfg))))))
