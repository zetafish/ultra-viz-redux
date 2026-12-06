(ns uv2.app.catalog)

(def rules-24h {:rules/format :timed :rules/duration-h 24})

(def ^:private events
  [{:event/id :event/sittard-2022
    :event/source {:source/type :event/raceresult :source/event-id 192684 :source/page "results"}
    :event/tz "Europe/Amsterdam"
    :event/rules rules-24h
    :event/name "24hrs Sittard 2022"
    :event/country "NED"
    :event/city "Sittard"
    :event/start #inst "2022-03-19T16:00+01:00"
    :event/end #inst "2022-03-20T16:00+01:00"}
   {:event/id :event/sittard-2023
    :event/source {:source/type :event/raceresult :source/event-id 236109 :source/page "results"}
    :event/tz "Europe/Amsterdam"
    :event/rules rules-24h
    :event/name "24hrs Sittard 2023"
    :event/country "NED"
    :event/city "Sittard"
    :event/start #inst "2023-03-18T16:00+01:00"
    :event/end #inst "2023-03-19T16:00+01:00"}
   {:event/id :event/sittard-2024
    :event/source {:source/type :event/raceresult :source/event-id 272873 :source/page "results"}
    :event/tz "Europe/Amsterdam"
    :event/rules rules-24h
    :event/name "24hrs Sittard 2024"
    :event/country "NED"
    :event/city "Sittard"
    :event/start #inst "2024-03-23T16:00+01:00"
    :event/end #inst "2024-03-24T16:00+01:00"}
   {:event/id :event/sittard-2025
    :event/source {:source/type :event/raceresult :source/event-id 336870 :source/page "results"}
    :event/tz "Europe/Amsterdam"
    :event/rules rules-24h
    :event/name "24hrs Sittard 2025"
    :event/country "NED"
    :event/city "Sittard"
    :event/start #inst "2025-05-03T12:00+01:00"
    :event/end #inst "2025-05-04T12:00+01:00"}
   {:event/id :event/sittard-2026
    :event/source {:source/type :event/raceresult :source/event-id 383470 :source/page "results"}
    :event/tz "Europe/Amsterdam"
    :event/rules rules-24h
    :event/name "24hrs Sittard 2026"
    :event/city "Sittard"
    :event/country "NED"
    :event/start #inst "2026-05-09T12:00+02:00"
    :event/end #inst "2026-05-10T12:00+02:00"}])

(defn list-events []
  (reverse (sort-by :event/start events)))
