(ns uv2.ports.source)

(defprotocol Source
  (fetch [this previous]
    "The sourec's current state as received (a string) or nil when
    it's unchanged since previous.")
  (parse [this raw]
    "Raw as returned by fetch -> a snapshot"))

(defprotocol ProgressSource
  (fetch-with-progress [this previous on-progress]
    "Like fetch, but calls on-progress with [raw progress] as each unit of
    work completes. raw is a partial value accepted by parse; progress is
    {:completed n :total m}. Returns the final raw value like fetch."))

(defn fetch-reporting
  "Fetches the source, forwarding progress events when it supports them."
  [source previous on-progress]
  (if (satisfies? ProgressSource source)
    (fetch-with-progress source previous on-progress)
    (fetch source previous)))

(defmulti create :source/type)

(defmethod create :default [cfg]
  (throw (ex-info (str "Unknown source type " (:source/type cfg)) {:config cfg})))
