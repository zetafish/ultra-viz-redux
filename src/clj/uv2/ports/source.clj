(ns uv2.ports.source)

(defprotocol Source
  (fetch [this previous]
    "The sourec's current state as received (a string) or nil when
    it's unchanged since previous.")
  (parse [this raw]
    "Raw as returned by fetch -> a snapshot"))

(defmulti create :source/type)

(defmethod create :default [cfg]
  (throw (ex-info (str "Unknown source type " (:source/type cfg)) {:config cfg})))
