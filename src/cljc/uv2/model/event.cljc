(ns uv2.model.event)

(defn id-slug [id]
  (let [s (str id)
        i (.lastIndexOf s "/")]
    (if (neg? i) s (subs s (inc i)))))

(defn find-event [events slug]
  (some (fn [e] (when (= slug (id-slug (:event/id e))) e)) events))

(def ^:private raceresult-types #{:event/raceresult "event/raceresult"})
(def ^:private corredors-types #{:event/corredors "event/corredors"})

(defn results-url [{:event/keys [source]}]
  (when-let [id (:source/event-id source)]
    (cond
      (contains? raceresult-types (:source/type source))
      (str "https://my.raceresult.com/" id "/results")

      (contains? corredors-types (:source/type source))
      (str "https://activitats.corredors.cat/24hores/live/?compe=" id
           "&race=" (or (:source/page source) "01") "&lang=en_US"))))
