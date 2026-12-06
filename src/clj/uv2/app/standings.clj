(ns uv2.app.standings)

(def ^:private fake
  [{:standing/position 1
    :runner/name "Anna de Vries"
    :standing/laps 24
    :standing/km 160.9
    :standing/time-seconds 86352
    :standing/avg-pace-s-per-km 269
    :standing/last-lap-seconds 758}
   {:standing/position 2
    :runner/name "Marco Janssen"
    :standing/laps 24
    :standing/km 160.9
    :standing/time-seconds 86420
    :standing/avg-pace-s-per-km 270
    :standing/last-lap-seconds 762}
   {:standing/position 3
    :runner/name "Elin Karlsson"
    :standing/laps 23
    :standing/km 154.2
    :standing/time-seconds 86488
    :standing/avg-pace-s-per-km 280
    :standing/last-lap-seconds 770}
   {:standing/position 4
    :runner/name "Thomas Meyer"
    :standing/laps 23
    :standing/km 154.2
    :standing/time-seconds 86549
    :standing/avg-pace-s-per-km 281
    :standing/last-lap-seconds 780}
   {:standing/position 5
    :runner/name "Sara van Dijk"
    :standing/laps 22
    :standing/km 147.5
    :standing/time-seconds 86310
    :standing/avg-pace-s-per-km 293
    :standing/last-lap-seconds 800}
   {:standing/position 6
    :runner/name "Lukas Weber"
    :standing/laps 22
    :standing/km 147.5
    :standing/time-seconds 86400
    :standing/avg-pace-s-per-km 294
    :standing/last-lap-seconds 812}
   {:standing/position 7
    :runner/name "Noor Hassan"
    :standing/laps 21
    :standing/km 140.8
    :standing/time-seconds 86450
    :standing/avg-pace-s-per-km 307
    :standing/last-lap-seconds 830}
   {:standing/position 8
    :runner/name "Jonas Peeters"
    :standing/laps 21
    :standing/km 140.8
    :standing/time-seconds 86520
    :standing/avg-pace-s-per-km 308
    :standing/last-lap-seconds 845}])

(defn fake-standings []
  fake)
