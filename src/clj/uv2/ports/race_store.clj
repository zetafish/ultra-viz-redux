(ns uv2.ports.race-store)

(defprotocol RaceStore
  (create-race! [store race])
  (list-races [store])
  (get-race [store id])
  (set-activation-state! [store id state])
  (set-sync-progress! [store id progress])
  (mark-fetched! [store id])
  (mark-error! [store id message])
  (reset-race! [store id])
  (update-race! [store id race])
  (delete-race! [store id]))
