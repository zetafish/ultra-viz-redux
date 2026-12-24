(ns uv2.model.country-test
  (:require [clojure.test :refer [deftest is]]
            [uv2.model.country :as country]))

(deftest iso2-test
  (is (= "NL" (country/iso2 "NED")))
  (is (= "NL" (country/iso2 "nl")))
  (is (= "GB" (country/iso2 "GBR")))
  (is (= "HR" (country/iso2 "CRO")))
  (is (= "SI" (country/iso2 "SLO")))
  (is (= "PH" (country/iso2 "PHI")))
  (is (= "TW" (country/iso2 "TPE")))
  (is (= "NL" (country/iso2 "NL")))
  (is (nil? (country/iso2 nil)))
  (is (nil? (country/iso2 "FOO"))))

(deftest flag-src-test
  (is (= "/flags/nl.svg" (country/flag-src "NED")))
  (is (= "/flags/gb.svg" (country/flag-src "GBR")))
  (is (nil? (country/flag-src nil)))
  (is (nil? (country/flag-src "XX"))))

(deftest country-name-test
  (is (= "Netherlands" (country/country-name "NED")))
  (is (= "Netherlands" (country/country-name "NL")))
  (is (= "France" (country/country-name "FRA")))
  (is (= "XX" (country/country-name "XX")))
  (is (= "" (country/country-name nil))))
