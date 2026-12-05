(ns uv2.routes)

(def routes
  [["/" {:name ::home}]
   ["/race/:event-id" {:name ::race
                       :parameters {:path [:map [:event-id :string]]}}]])
