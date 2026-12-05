(ns uv2.model.event)

(defn id-slug [id]
  (let [s (str id)
        i (.lastIndexOf s "/")]
    (if (neg? i) s (subs s (inc i)))))

(defn find-event [events slug]
  (some (fn [e] (when (= slug (id-slug (:event/id e))) e)) events))

(def ^:private raceresult-types #{:event/raceresult "event/raceresult"})

(defn results-url [{:event/keys [source]}]
  (when (and source (contains? raceresult-types (:source/type source)))
    (when-let [id (:source/event-id source)]
      (str "https://my.raceresult.com/" id "/results"))))
