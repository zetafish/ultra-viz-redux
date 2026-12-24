(ns uv2.model.event-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.event :as event]))

(deftest id-slug-test
  (is (= "sittard-2024" (event/id-slug "event/sittard-2024")))
  (is (= "sittard-2024" (event/id-slug :event/sittard-2024)))
  (is (= "bare" (event/id-slug "bare"))))

(deftest find-event-test
  (let [events [{:event/id "event/a"} {:event/id "event/b"}]]
    (is (= {:event/id "event/b"} (event/find-event events "b")))
    (is (nil? (event/find-event events "z")))))

(deftest results-url-test
  (is (= "https://my.raceresult.com/272873/results"
         (event/results-url {:event/source {:source/type "event/raceresult"
                                            :source/event-id 272873}})))
  (is (= "https://korido.hu/2026EMU6_result"
         (event/results-url {:event/source {:source/type "event/korido"
                                            :source/event-id 3600
                                            :source/page "2026EMU6"}})))
  (is (nil? (event/results-url {:event/source {:source/type "other"
                                               :source/event-id 1}})))
  (is (nil? (event/results-url {}))))
