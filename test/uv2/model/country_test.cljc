(ns uv2.model.country-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.country :as country]))

(deftest iso2-test
  (is (= "NL" (country/iso2 "NED")))
  (is (= "NL" (country/iso2 "nl")))
  (is (= "GB" (country/iso2 "GBR")))
  (is (= "NL" (country/iso2 "NL")))
  (is (nil? (country/iso2 nil)))
  (is (nil? (country/iso2 "FOO"))))

(deftest flag-test
  (is (= "🇳🇱" (country/flag "NED")))
  (is (= "🇬🇧" (country/flag "GBR")))
  (is (= "" (country/flag nil))))

(deftest country-name-test
  (is (= "Netherlands" (country/country-name "NED")))
  (is (= "Netherlands" (country/country-name "NL")))
  (is (= "France" (country/country-name "FRA")))
  (is (= "XX" (country/country-name "XX")))
  (is (= "" (country/country-name nil))))
