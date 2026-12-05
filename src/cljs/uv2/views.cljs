(ns uv2.views
  (:require [re-frame.core :as rf]))

(defn root []
  (let [ready? @(rf/subscribe [:uv2.core/ready?])]
    [:main {:style {:padding "2rem"}}
     [:h1 "UV2"]
     [:p (if ready? "Scaffold ready." "Loading...")]]))
