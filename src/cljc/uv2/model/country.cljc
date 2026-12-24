(ns uv2.model.country
  (:require [clojure.string :as str]))

(def ^:private country->iso2
  {"NED" "NL" "NLD" "NL" "BEL" "BE" "GER" "DE" "DEU" "DE" "FRA" "FR"
   "GBR" "GB" "USA" "US" "CAN" "CA" "ITA" "IT" "ESP" "ES" "SUI" "CH"
   "CHE" "CH" "AUT" "AT" "POL" "PL" "CZE" "CZ" "SVK" "SK" "HUN" "HU"
   "SWE" "SE" "NOR" "NO" "DEN" "DK" "DNK" "DK" "FIN" "FI" "IRL" "IE"
   "POR" "PT" "PRT" "PT" "JPN" "JP" "AUS" "AU" "ARG" "AR" "UKR" "UA"
   "BGR" "BG" "BUL" "BG" "BRA" "BR" "TUR" "TR" "MEX" "MX" "CHN" "CN"
   "KOR" "KR" "IND" "IN" "RSA" "ZA" "RUS" "RU" "GRC" "GR" "GRE" "GR"
   "ROU" "RO" "SVN" "SI" "SLO" "SI" "HRV" "HR" "CRO" "HR" "SRB" "RS"
   "ISL" "IS" "EST" "EE" "LVA" "LV" "LTU" "LT" "NZL" "NZ" "ISR" "IL"
   "COL" "CO" "CHL" "CL" "PER" "PE" "URY" "UY" "PHI" "PH" "INA" "ID"
   "TPE" "TW"})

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

(def ^:private flag-codes
  #{"NL" "BE" "DE" "FR" "GB" "US" "CA" "IT" "ES" "CH" "AT" "PL"
    "CZ" "SK" "HU" "SE" "NO" "DK" "FI" "IE" "PT" "JP" "AU"})

(defn flag-src
  "Path to a rectangular flag asset, or nil when we have no asset."
  [code]
  (when-let [cc (iso2 code)]
    (when (contains? flag-codes cc)
      (str "/flags/" (str/lower-case cc) ".svg"))))

(defn country-name [code]
  (if-let [cc (iso2 code)]
    (or (get iso2->name cc) code)
    ""))
