(ns uv2.model.country
  (:require [clojure.string :as str]))

(def ^:private country->iso2
  {"NED" "NL" "BEL" "BE" "GER" "DE" "DEU" "DE" "FRA" "FR" "GBR" "GB"
   "USA" "US" "CAN" "CA" "ITA" "IT" "ESP" "ES" "SUI" "CH" "AUT" "AT"
   "POL" "PL" "CZE" "CZ" "SVK" "SK" "HUN" "HU" "SWE" "SE" "NOR" "NO"
   "DEN" "DK" "FIN" "FI" "IRL" "IE" "POR" "PT" "JPN" "JP" "AUS" "AU"})

(def ^:private iso2->alpha3
  {"NL" "NED" "BE" "BEL" "DE" "GER" "FR" "FRA" "GB" "GBR" "US" "USA"
   "CA" "CAN" "IT" "ITA" "ES" "ESP" "CH" "SUI" "AT" "AUT" "PL" "POL"
   "CZ" "CZE" "SK" "SVK" "HU" "HUN" "SE" "SWE" "NO" "NOR" "DK" "DEN"
   "FI" "FIN" "IE" "IRL" "PT" "POR" "JP" "JPN" "AU" "AUS"})

(defn alpha3
  "Best-effort conversion from an ISO alpha-2 or alpha-3 code to the
  three-letter code used by the catalog (NED, BEL, ...). Unknown codes pass
  through unchanged."
  [code]
  (let [code (some-> code str str/upper-case)]
    (or (get iso2->alpha3 code)
        (when (and code (re-matches #"[A-Z]{3}" code)) code)
        (when (and code (re-matches #"[A-Z]{2}" code)) code))))

(def ^:private iso2->name
  {"NL" "Netherlands" "BE" "Belgium" "DE" "Germany" "FR" "France"
   "GB" "United Kingdom" "US" "United States" "CA" "Canada" "IT" "Italy"
   "ES" "Spain" "CH" "Switzerland" "AT" "Austria" "PL" "Poland"
   "CZ" "Czechia" "SK" "Slovakia" "HU" "Hungary" "SE" "Sweden"
   "NO" "Norway" "DK" "Denmark" "FI" "Finland" "IE" "Ireland"
   "PT" "Portugal" "JP" "Japan" "AU" "Australia"})

(defn iso2 [code]
  (let [code (some-> code str/upper-case)]
    (or (get country->iso2 code)
        (when (and code (re-matches #"[A-Z]{2}" code)) code))))

(defn- char-code [ch]
  #?(:clj (int ch)
     :cljs (.charCodeAt ch 0)))

(defn- code-point->str [cp]
  #?(:clj (String. (Character/toChars cp))
     :cljs (js/String.fromCodePoint cp)))

(defn- flag-emoji [cc]
  (apply str (map (fn [ch] (code-point->str (+ 127397 (char-code ch))))
                  (str/upper-case cc))))

(defn flag [code]
  (if-let [cc (iso2 code)]
    (flag-emoji cc)
    ""))

(defn country-name [code]
  (if-let [cc (iso2 code)]
    (or (get iso2->name cc) code)
    ""))
