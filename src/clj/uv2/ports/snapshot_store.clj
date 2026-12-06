(ns uv2.ports.snapshot-store)

(defprotocol SnapshotStore
  (put-snapshot! [store race-id epoch snapshot])
  (get-snapshot [store race-id epoch])
  (delete-snapshots! [store race-id]))
