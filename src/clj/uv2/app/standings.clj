(ns uv2.app.standings)

(def ^:private fake
  [{:runner/id "anna-de-vries"
    :standing/position 1
    :runner/name "Anna de Vries"
    :standing/laps 24
    :standing/km 160.9
    :standing/time-seconds 86352
    :standing/avg-pace-s-per-km 269
    :standing/last-lap-seconds 758}
   {:runner/id "marco-janssen"
    :standing/position 2
    :runner/name "Marco Janssen"
    :standing/laps 24
    :standing/km 160.9
    :standing/time-seconds 86420
    :standing/avg-pace-s-per-km 270
    :standing/last-lap-seconds 762}
   {:runner/id "elin-karlsson"
    :standing/position 3
    :runner/name "Elin Karlsson"
    :standing/laps 23
    :standing/km 154.2
    :standing/time-seconds 86488
    :standing/avg-pace-s-per-km 280
    :standing/last-lap-seconds 770}
   {:runner/id "thomas-meyer"
    :standing/position 4
    :runner/name "Thomas Meyer"
    :standing/laps 23
    :standing/km 154.2
    :standing/time-seconds 86549
    :standing/avg-pace-s-per-km 281
    :standing/last-lap-seconds 780}
   {:runner/id "sara-van-dijk"
    :standing/position 5
    :runner/name "Sara van Dijk"
    :standing/laps 22
    :standing/km 147.5
    :standing/time-seconds 86310
    :standing/avg-pace-s-per-km 293
    :standing/last-lap-seconds 800}
   {:runner/id "lukas-weber"
    :standing/position 6
    :runner/name "Lukas Weber"
    :standing/laps 22
    :standing/km 147.5
    :standing/time-seconds 86400
    :standing/avg-pace-s-per-km 294
    :standing/last-lap-seconds 812}
   {:runner/id "noor-hassan"
    :standing/position 7
    :runner/name "Noor Hassan"
    :standing/laps 21
    :standing/km 140.8
    :standing/time-seconds 86450
    :standing/avg-pace-s-per-km 307
    :standing/last-lap-seconds 830}
   {:runner/id "jonas-peeters"
    :standing/position 8
    :runner/name "Jonas Peeters"
    :standing/laps 21
    :standing/km 140.8
    :standing/time-seconds 86520
    :standing/avg-pace-s-per-km 308
    :standing/last-lap-seconds 845}])

(defn fake-standings []
  fake)

(defn fake-runner [runner-id]
  (first (filter #(= runner-id (:runner/id %)) fake)))
