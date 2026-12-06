(ns uv2.model.time-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.time :as time]))

(deftest hms-test
  (is (= "0:00:00" (time/hms 0)))
  (is (= "23:59:12" (time/hms 86352)))
  (is (= "1:01:40" (time/hms 3700))))

(deftest minutes-seconds-test
  (is (= "4:29" (time/minutes-seconds 269)))
  (is (= "12:38" (time/minutes-seconds 758))))

(deftest pace-test
  (is (= "4:29/km" (time/pace 269)))
  (is (= "1:01:40/km" (time/pace 3700))))
