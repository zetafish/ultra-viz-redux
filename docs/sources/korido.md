# Köridő (korido.hu) findings

Notes from the EMU 6-Day Race result pages, checked against the 2026 and 2025
archives (observed 2026-12). This is a reverse-engineered reference, not
official documentation.

Events checked:

- 2026 (`2026EMU6`): XV. EMU 6-Day Race / GOMU 6-Day World Championship (144H),
  Balatonfüred, Hungary, 2026.09.03–10, `rc=3600`.
- 2025 (`2025EMU6`): EMU 6-DAY RACE / HUNGARIAN NATIONAL CHAMPIONSHIP 2025
  (144H), Balatonfüred, Hungary, 2025.09.04–10, `rc=2600`.

Both use a `898.2` m lap and are finished static archives.

## Access gate and rate limit

The result pages are behind a confirmation form and need a browser User-Agent.

1. Send a browser-like `User-Agent`. A plain curl UA returned `404`.
2. `GET https://korido.hu/{eventSlug}_result` returns `302` to `/VH` and sets a
   `PHPSESSID` cookie.
3. `GET https://korido.hu/VH` returns an HTML form ("Ellenőrzés") with a POST
   button named `verify`.
4. `POST https://korido.hu/VH` with `verify=` (empty value, same cookie jar)
   returns `302` to the event result page; subsequent requests with that
   session cookie serve the data.

The same flow worked for both `2026EMU6` and `2025EMU6`.

Bursts of requests return `429 Too Many Requests` with a short text body;
waiting about 10–15 seconds cleared it. Spacing requests and reusing the
cookie jar avoids most of it.

## URLs

- Result page (HTML shell, JS loads the table):
  `https://korido.hu/{eventSlug}_result` (for example `2026EMU6_result`).
  `?team=1` switches the page to team results.
- Result table (AJAX, HTML fragment):
  `https://korido.hu/events/getResultTable.php?{eventSlug}&rc={rc}&age=&gender=&hour=&km=&mi=&team=0&online=1`
  `team=0` (individual) or `team=1`. The other query parameters are filters
  used by the page. `rc` is per event and must be read from the result page JS
  (it appears in the laps links and the `queryString`): `2026EMU6` → `rc=3600`,
  `2025EMU6` → `rc=2600`.
- Runner laps (HTML page):
  `https://korido.hu/events/resultTableLaps.php?rc={rc}&bib={bib}`
  `bib` must be URL-encoded.
- Splits page: `https://korido.hu/events/{eventSlug}/splits.html`, linking
  static PDFs for 6H, 12H, 24H, 48H, 72H, 50K, 100K, 100M.

There is no JSON endpoint found. Both the result table and the per-runner laps
are server-rendered HTML. The result page HTML shell contains no data rows;
the table comes from `getResultTable.php`.

## Result table

The endpoint returns a `<table>` fragment with runner rows sorted by position.
Columns are not identical across events:

- 2026: `Pos, Category pos, Bibnumber, Name, Category, Country, Gender, Km`
  (108 runners).
- 2025: `Pos, Category pos, Bibnumber, Name, Category, Country, Km, Certificate`
  (37 runners; no `Gender` column, extra certificate link column).

- `Name` links to the runner laps page.
- `Category` is an age group such as `W40`, `M45`. `Category pos` is the rank
  within that category.
- `Country` is a code plus sex suffix, for example `USA_W`, `NOR_M`, `CRO_M`.
- `Gender` (`W`/`M`) appears in 2026 but not 2025.
- `Bibnumber` is usually numeric but can be alphanumeric (`W21` in 2026), so
  keep bibs as strings.
- `Km` is total distance in km with 3 decimals; the final partial lap is
  included.
- `Certificate` (2025) links to
  `index.php?{eventSlug}_cert&id={rc}&rajtszam={bib}&tbl`.
- There is no status field (finisher/DNF etc.) and no lap count in this table.
- Names can contain non-ASCII characters; the HTML is UTF-8 with a BOM.

Parse columns by header name or by locating the links rather than by fixed
position, since the column set varies between years.

For 2026: 108 runners, 38 women and 70 men, 22 age categories, 46
country+sex values, distances from 112.275 km to 1024.319 km. For 2025: 37
runners, 18 age categories, 21 country+sex values, distances from 54.790 km to
805.735 km.

## Team results

`getResultTable.php?...&team=1` returns an HTML table of teams: 38 teams in
2026 and 11 in 2025. Columns: Place, Name (team code, for example `FRA_M1`),
Team member, Lap, Km.

`Team member` is a single text cell listing members with bib and full-lap
count, for example `(31) Jean-Michel Terme: 919 lap; (26) Christian Mauduit:
894 lap` (2026) or `(19) Luke Ivory: 897 lap; (4) Steven Battle: 626 lap`
(2025). The `Lap` column sums member lap counts and `Km` sums their distances.

## Runner laps page

The page is server-rendered HTML per runner. Header fields:

```
Name, Bib, Laps
```

`Laps` is the completed full-lap count.

Table columns:

```
Lap, Km, Lap time, Lap length, Full time, ReadTime
```

Example (first and last rows for 2026 bib 24, Megan Eckert):

```
1    0.898   05:16  898.20  0:05:16    2026.09.03 12:05:16
1140 1023.948 08:20 898.20  143:57:27  2026.09.09 11:57:27
1141 1024.319 02:32 371.40  144:00:00  2026.09.09 12:00:00
```

Example (first and last rows for 2025 bib 19, Luke Ivory):

```
1   0.898   05:30  898.20  0:05:30    2025.09.04 12:05:30
897 805.685 22:15  898.20  143:52:28  2025.09.10 11:52:28
898 805.735 07:31  49.80   144:00:00  2025.09.10 12:00:00
```

- `Lap` is 1-based.
- `Km` is cumulative distance with 3 decimals.
- `Lap time` is `mm:ss` (or `h:mm:ss` for long stops).
- `Lap length` is metres with 2 decimals; full laps are `898.20`, and the
  final partial lap has its actual length (`371.40` here).
- `Full time` is elapsed time `h:mm:ss` (hours not zero-padded).
- `ReadTime` is local wall-clock `YYYY.MM.DD HH:MM:SS`.

### Partial final lap and the Laps header

When a runner is still moving at the race cutoff, the table has one extra row
beyond the `Laps` header: a partial lap clipped to 144:00:00. For 2026 bib 24
the header says `Laps: 1140`, but there are 1141 rows; for 2025 bib 19 the
header says `Laps: 897`, but there are 898 rows. The final row's `Full time` is
capped at the cutoff and its `ReadTime` is the cutoff timestamp, while its
`Lap time` is only the remainder of the cutoff window.

Runners who stopped before the cutoff have no partial row: 2026 bib 65 has
`Laps: 125` and 125 rows, ending at `20:23:00` elapsed on 2026.09.04.

Distance uses `full_laps * 898.2 m + partial_length`. For 2026 bib 24:
`1140 * 0.8982 = 1023.948 km`, plus `0.37140 = 1024.3194 km`, rounded to
`1024.319` in the result table and lap table. For 2025 bib 19:
`897 * 0.8982 = 805.6854 km`, plus `0.04980 = 805.7352 km`, rounded to
`805.735`.

### Embedded chart quirk

Each laps page also embeds a Google Charts data array:

```js
['Lap', 'Lap Time'],
[1,[0,5,16]],
...
[1141,[0,10,53]]
```

It has one point per lap and lap times as `[hours, minutes, seconds]`. The
final partial-lap value is computed from raw ReadTime crossings, not clipped to
the cutoff: for 2026 bib 24 the chart says `10:53` while the table row says
`02:32` at `144:00:00`; for 2025 bib 19 the chart says `29:47` while the table
row says `07:31`. Treat the table as canonical; do not use the chart for
passing times or progress.

## Adapter normalization

Adapter: `uv2.adapters.source.korido` (source type `:event/korido`).

- `:source/event-id` is `rc` (for example `3600` for 2026, `2600` for 2025);
  `:source/page` is the event slug from the result URL (`2026EMU6`). The result
  URL is `https://korido.hu/{page}_result`.
- Fetch creates a session, passes `/VH` with the `verify` form, gets the result
  page shell, the result table, and one laps page per runner. It reuses previous
  laps for runners whose result-table `Km` is unchanged.
- Result table columns are located by header name (2025 has no `Gender` and has
  a `Certificate` column; 2026 has `Gender` and no certificate).
- Keep bibs as strings end to end; URL-encode them in the laps URL.
- Runner `:runner/total-laps` is the `Laps` header (completed full laps), not
  the number of table rows. `:runner/rest-m` is the rounded length of a partial
  final row when the last lap is shorter than a full lap, otherwise `0`.
  `:runner/total-km` comes from the result table `Km`.
- Every lap row becomes a passing (`point-id "loop"`, `n` = lap, `at` from
  `ReadTime` in the race timezone, `elapsed-s` from `Full time`, `laps-s` from
  `Lap time`, `km` from cumulative `Km`), including a partial final row. That
  mirrors the corredors adapter, where a runner can have one more passing than
  completed laps.
- Sex falls back to the category prefix or the country suffix when the 2025
  table has no `Gender` column. Country strips the `_M`/`_W` suffix and converts
  alpha-3 to alpha-2 where known.
- `:event-over` is true when the page shell contains the Hungarian finished
  message (`A futam befejeződött`).
- The event has no per-runner status flag; the last lap row plus `Laps` header
  is the only progress data. Finished-at-cutoff can be inferred from a partial
  final lap at `144:00:00`, but there is no explicit DNF marker.
- The page's displayed event name, date, and lap length are only in HTML text
  on the page; `getResultTable.php` returns only the table fragment.
- Prefill reads the event title, date range, city, duration (`144H`), and `rc`
  from the page shell. It uses the title part before ` / ` (minus a leading
  roman numeral) for the name and slug, so 2025 becomes `EMU 6-DAY RACE 2025:
  144 hours` / `emu-6-day-race-2025-timed-144`. Start time is inferred as 12:00
  in `Europe/Budapest` and flagged for review.
