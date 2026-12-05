(ns uv2.db
  (:require [next.jdbc.connection :as conn])
  (:import (com.zaxxer.hikari HikariDataSource)))

(defn pool [{:keys [url user password]}]
  (conn/->pool HikariDataSource
               {:jdbcUrl url
                :username user
                :password password
                :maximumPoolSize 10}))
