(ns uv2.helper
  (:require [com.blockether.spel.assertions :as a]
            [com.blockether.spel.core :as pw]
            [com.blockether.spel.locator :as loc]
            [com.blockether.spel.page :as page])
  (:import [com.microsoft.playwright.options AriaRole]))

(def ^:private wait-timeout 10000)

(defmacro with-page
  "Runs body with a headless page navigated to url."
  [[pg url] & body]
  `(do
     (a/set-default-assertion-timeout! 10000)
     (pw/with-testing-page {:viewport {:width 1280 :height 900}
                            :color-scheme "light"}
       [~pg]
       (page/navigate ~pg ~url)
       ~@body)))

(defn fail [message]
  (throw (ex-info message {:type ::e2e-failure})))

(defn wait-visible [pg selector]
  (loc/wait-for (page/locator pg selector) {:state :visible :timeout wait-timeout}))

(defn assert-text [pg selector text]
  (a/has-text (a/assert-that (page/locator pg selector)) text))

(defn assert-attribute [pg selector name value]
  (a/has-attribute (a/assert-that (page/locator pg selector)) name value))

(defn click-button! [pg name]
  (loc/click (page/get-by-role pg AriaRole/BUTTON {:name name})))

(defn assert-pressed
  "Waits for the button to be pressed; re-frame renders after the click returns."
  [pg name]
  (a/has-attribute (a/assert-that (page/get-by-role pg AriaRole/BUTTON {:name name}))
                   "aria-pressed" "true"))
