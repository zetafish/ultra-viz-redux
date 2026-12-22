# corredors.cat API findings

Notes from the live timing pages for `activitats.corredors.cat/24hores/live`
(observed 2026-12). This is a reverse-engineered reference, not official
documentation.

The public page is
`https://activitats.corredors.cat/24hores/live/?compe={compe_id}&race={race_id}&lang=en_US`.
Its JavaScript calls PHP-style JSON endpoints under `/api/`.

## Endpoints

All calls are `POST` with `application/x-www-form-urlencoded` bodies. Every
request includes `compe_id` and `race_id` (for the 2026 event: `20261212` and
`01`).

### `api/api.get_classif.php`

Params: `compe_id`, `race_id`, `gender` (empty for all), `user` (empty).

Returns a JSON array of classification rows, one per runner. Observed fields:

```
posicio, poscat, first_name, last_name, bib, gender, cat, country_iso,
birthdate, club, poscategoria, lap, total_distance, last_lap_distance,
total_total_distance, time_class, total_total_distance_unf, total_time_f, pace
```

- `country_iso` is alpha-3 (`NLD`, `ESP`, `DEU`); `uv2.model.country`
  normalizes it to alpha-2.
- `lap` is the completed-lap count as a string.
- `total_distance` and `total_total_distance` are comma-decimal strings in km.
- `total_total_distance_unf` is total distance in metres as an integer (includes
  the current partial lap).
- `last_lap_distance` is the partial-lap distance in km, or null.
- `time_class` is always `86400000` (24h in ms) and `total_time_f` is always
  `"24:00:00"`; `pace` is likewise a placeholder. Do not use them for elapsed
  time.

### `api/api.get_results_bib.php`

Params: `compe_id`, `race_id`, `bib`, `type=laps`.

Returns `{"data": [{...lap rows...}]}`. There is no bulk form: omitting `bib`
returns `{"data": null}`, and `bib=all` returns `{"data": []}`. Laps must be
fetched one runner at a time.

Observed lap row fields:

```
xip_time_id, compe_id, race_id, location, xip, time, time_ms, lap,
backup_location, xip_lap, creation_time, time_low, time_high, sent,
lap_distance, total_distance, total_time_ms, lap_time_ms, lap_time_f,
lap_distance_f, lap_pace_f, total_time_f, total_distance_f, total_pace_f
```

- `lap` is the 1-based lap number.
- `time` is local wall-clock `YYYY-MM-DD HH:MM:SS.mmm`; `time_ms` is epoch ms
  and is what the adapter uses for `:passing/at`.
- `total_time_ms` and `lap_time_ms` are integer milliseconds.
- `total_distance` is metres; `lap_distance` is a decimal-metre string with an
  unreliable number of decimals (`"400.00"`).
- `xip_lap` is unrelated to the lap count and is not used.

### Other endpoints seen in the page JavaScript

- `api/api.utils.php` with `action=dropdownAtletesCompe` populates the runner
  dropdown.
- `api.get_results_bib.php` also accepts `type=hours`: the page reads it as
  `[tableRows, chart1Data, chart2Data, ...]`. Not used by the adapter.

## Rate limit (important)

Requests without a `Referer` header are capped at roughly **10 requests per
60 seconds per IP**: at ~0.3–0.5s spacing the 11th call returned HTTP 429 with
an HTML body (`Content-Type: text/html; charset=iso-8859-1`,
`Server: HTTPd`), and waiting ~60s cleared it.

Requests carrying any `Referer` header were not limited: bursts of 40+ calls
returned 200, and 12-call bursts with the live page root, the site root, and
even `https://example.com/` all returned 200. The value does not appear to
matter; the header's presence does. The adapter sends the live page's
`Referer`, so activation is not throttled on the client side.

## Prefill

Accepted URL forms include:

- `https://activitats.corredors.cat/24hores/live/2024.php?lang=en_US`
- `https://activitats.corredors.cat/24hores/live/?compe=20261212&race=01&lang=en_US`

The server fetches the page, reads `compe_id` from the inline JavaScript and
the race options from `#form_race`. `compe_id` is `YYYYMMDD`; prefill uses that
date at 12:00 local time (flagged for review), the selected race (default `01`,
`24h`, or the explicit `?race=`), and the event identity
`24 Hores de Barcelona` in Barcelona, Spain (`ESP`, `Europe/Madrid`). Explicit
`?compe=` overrides the page's `compe_id`.

## Adapter normalization

Adapter: `uv2.adapters.source.corredors` (source type `:event/corredors`).

- `:event-id` → `compe_id`, `:page` → `race_id` (usually `"01"`).
- The raw snapshot stores `:fingerprint`, `:classification`, and `:laps`
  keyed by bib. `fingerprint` covers only progress fields, so elapsed-time
  placeholders do not trigger refetches.
- A later fetch reuses stored laps for runners whose classification signature
  (`lap`, `total_distance`, `last_lap_distance`, `total_total_distance`,
  `total_total_distance_unf`) is unchanged and fetches only changed runners.
- One loop point (`point-id "loop"`) per loop pass; `:passing/n` is the lap
  number, `:passing/elapsed-s` comes from `total_time_ms`, and
  `:passing/laps-s` from `lap_time_ms`.
- Event finish is not encoded in these endpoints; `:event-over` is reported as
  false and archive timing comes from the race's configured finish time.

## Country flags

Country codes are rendered with SVGs from `resources/public/flags`. Observed
event countries include ARG, BGR, BRA, CHE, DEU, ESP, FRA, GBR, IRL, ITA, MEX,
NLD, PRT, TUR, and UKR; some flags (for example `ua.svg`, `tr.svg`, `ar.svg`)
are not present in the current flag set.
