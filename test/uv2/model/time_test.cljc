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
  (is (= "4:29" (time/pace 269)))
  (is (= "1:01:40" (time/pace 3700))))

(deftest duration-test
  (is (= "9:40" (time/duration 580)))
  (is (= "1:07:26" (time/duration 4046)))
  (is (= "4:30" (time/duration 269.6))))

(deftest fractional-seconds-test
  (is (= "17:42" (time/pace 1062.36753522004733)))
  (is (= "4:30" (time/pace 269.6)))
  (is (= "1:01:40" (time/pace 3699.6)))
  (is (= "4:30" (time/minutes-seconds 269.6)))
  (is (= "0:00:00" (time/hms 0.4))))
