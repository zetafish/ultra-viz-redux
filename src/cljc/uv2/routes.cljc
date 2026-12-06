(ns uv2.routes)

(def routes
  [["/" {:name ::home}]
   ["/race/:event-id" {:name ::race
                       :parameters {:path [:map [:event-id :string]]}}]
   ["/race/:event-id/runner/:runner-id"
    {:name ::runner
     :parameters {:path [:map [:event-id :string] [:runner-id :string]]}}]
   ["/admin/races" {:name ::admin-races}]])
