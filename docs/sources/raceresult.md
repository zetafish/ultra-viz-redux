# Race Result API findings

Notes from reading the live publish pages and their JavaScript
(`v2.1.498`, observed 2026-12). This is a reverse-engineered reference, not
official documentation. Treat expressions, fields, and flags as observed
examples; the shapes are what matters.

A published event page (`https://my.raceresult.com/{eventID}/{page}`) loads
`RRPublish/load.js`, which fetches three things:

1. `/{eventID}/{page}/config` - event metadata and list definitions.
2. `/{eventID}/{page}/list` - rows for the selected list (leaderboard, results).
3. `/{eventID}/{details}/view` - per-participant detail (laps, splits) over SSE.

`{page}` is the tab's URL name (`live`, `results`). `{details}` is a details tab
name from the config (`details0`, `details1`), not the page name.

The publish page HTML can be served gzip-encoded even for plain requests. The
server-side metadata scraper sends `Accept-Encoding: identity` so the embedded
JSON-LD can be read without decompressing.

## Base URL

Start at `https://my.raceresult.com` (or the event's own host). The config
response contains `server` (for example `my2.raceresult.com` or
`my4.raceresult.com`). All later requests use `https://{server}` as their base.
The JS sets `q = "https://" + Q.server` after loading config.

## 1. Config

```
GET https://my.raceresult.com/{eventID}/{page}/config?lang=en&sanitize=true
```

Top-level keys:

```
key, contests, splits, eventname, TimerLogo, TimerURL, EventOver, Time,
server, BrandColorDark, Tab, TabConfig, ContestColors
```

- `key` - required by later `list` calls (per event, can change between events).
- `contests` - `{contestId: name}`, e.g. `{"1": "24hrs", "2": "12hrs"}`.
- `splits` - split definitions (often empty).
- `EventOver` - boolean; true once the event is finished.
- `Time` - timer offset in seconds (seconds since race start at config
  generation), not a wall-clock timestamp.
- `server` - host to use for subsequent requests.
- `Tab.URLName` - the page name (`live`, `results`).
- `Tab.Type` - `lists`.
- `TabConfig.Subtype` - `boxes` or `dropdown` (how lists are presented).
- `TabConfig.InfoText` - human text; sometimes holds loop distance and start
  time (e.g. `Lap distance: 6.704km`, `START: 20-04-2024 @10:00`).
- `TabConfig.Lists[]` - the important part.

Each list entry:

```
ID          URL fragment, also the list ID (e.g. B3DC1F)
Name        display name, often "Group|Name" (e.g. "Online|Final")
Format      "V" (view), or "VP" on presenter/announcer lists
Contest     contest id as a string ("0" means general)
Leader      leaderboard flag
Live        live-update flag
Details     details tab name ("details0"/"details1") for participant view
ShowAs, Mode, Filters, SelectorResults
```

The `Name` is what you pass as `listname` to the list endpoint. `Details` is
what you pass as the tab to the view endpoint.

## 2. List

```
GET {base}/{eventID}/{page}/list
      ?key={key}
      &listname={list.Name}
      &page={page}
      &contest={contest}
      &r=all
      &l=0
      &openedGroups=%7B%7D
      &term=
      &selectorResult=
      &f=
```

Query parameters seen in `RRPublish.js`:

- `key` - from config.
- `listname` - list `Name` from config.
- `page` - the tab URL name (`live`/`results`).
- `contest` - contest id (`0` for general).
- `r` - row mode. Confirmed values: `all`, `leaders` (`X.Leader`), and `group`
  (group pagination, with `name` and `l`). The publish UI also uses it for
  favorites and search.
- `l` - leader flag (`X.Leader`), or, in group mode, the record limit.
- `openedGroups` - JSON object of expanded groups.
- `term` - search text.
- `selectorResult` - list selector value, when present.
- `f` - selected filter values joined by `\f`.
- `mid` - update cursor; omit on the first request. Pass the response `mid` to
  poll, and pass `Checksum` on the view stream to resume.
- `name` - group name, only for `r=group` pagination.

Response top-level keys:

```
list, data, DataFields, comments, mid, groupFilters,
ColumnWidths, users, LiveUpdateInterval, Favorites
```

- `list` - the list definition: `ListName`, `Fields[]`, `Orders[]`,
  `Filters[]`, `SelectorResults[]`, plus styling.
- `DataFields` - ordered column expressions. Every row is a positional array
  against this list.
- `data` - rows. It is **either**:
  - an array of row arrays when ungrouped, or
  - an object `{"#<index>_<group name>": [rows]}` when grouped.
  Handle both. Group keys start with `#`, then the group index, then `_`.
- `mid` - update cursor. Poll with `mid={mid}`. The client code reads the cursor
  back as `MID`; seen payloads use `mid`, so treat the field case-insensitively.
- `LiveUpdateInterval` - seconds between polls (observed `10`, even for finished
  events).
- `ColumnWidths` - `{Q95, Q50, OverflowWrap}` per column.
- `users`, `Favorites`, `comments` - viewer metadata.

### List fields

`list.Fields[]` describes display columns. Each field carries an `Expression`.
The JS builds an expression-to-index map from `DataFields`, then sets
`Fields[i].DataCol = map[Fields[i].Expression]` and `Fields[i].LinkCol` from the
field's `Link`. `LineDynamicFormat` is resolved the same way. Rows are read by
`DataCol`, so resolve every field you use through this map rather than assuming
column positions.

Examples across the observed events:

```
BIB, ID, DisplayName, NATION.FLAG, GenderMF, AGE, TIME1,
NumberOfLaps, AvgLap, MinLap, MaxLap, LastLap,
round(KMs; 2), TotalDistance.Decimal & " km", ...
```

`ID` is the participant id used by the detail endpoint (`pid`), not the bib.

### Polling semantics (from `RRPublish.js`)

- First request omits `mid`.
- If a response has `LiveUpdateInterval`, poll every interval seconds.
- Poll with `mid={mid}`. When nothing changed the server returns HTTP 200 with a
  small body, `{"LiveUpdateInterval": 10, "status": 304}`, not an HTTP
  `304 Not Modified`. The client tests the body's `status` field.
- On change the payload carries the list, data, and a new cursor (`MID` in the
  client code, `mid` in captured payloads).

## 3. Participant detail (SSE)

```
GET {base}/{eventID}/{details}/view
      ?lang=en
      &mid={mid}
      &pid={participant ID}
      &contest={contest}
      &selectorResult={value}
      &checksum={checksum}
      &standalone={bool}
      &embedded=1
```

- `{details}` is `Lists[].Details` from config (`details0`/`details1`).
- `pid` is the row's `ID` column; `bib` can be sent instead of `pid`. A wrong id
  returns HTTP 200 with a server-sent error event, `{"error":"pid not found"}`.
- `mid`, `checksum`, and `standalone` resume an existing view; `embedded=1` is
  set in embedded/popup mode. All are optional on a first read.
- The JS sends `Accept: text/event-stream`, then parses the stream
  (`FetchSSE`).

Stream shape:

```
retry: 3000

event: update
data: {"Checksum","Time","MID","Data":{...}}

event: error
data: {"error":"pid not found"}
```

`Data` fields seen:

```
Elements      UI tree: box -> list | legs | splits
LiveUpdate    boolean
Data          payload:
                Comments, Photos, Fields, Certificates, IsFavorite,
                TrackingData, Lists, ContestID, SplitsAndLegs
key, Server, PID, TimerLogo, TimerURL, Color, User, HideComments
```

`Data.Data.Lists` is keyed by list name (not id). Each value:

```
List         list definition (ListName, Fields[], ...)
Data         row arrays
DataFields   ordered column expressions
GroupFilters, ColumnWidths
```

`Data.Data.SplitsAndLegs` has `Splits` and `Legs` keys; both were `null` in the
observed events. The actual lap rows came from a `Lists` entry (e.g.
`Result Lists|Lap Details`, `Online|Ronden Details`).

`Data.Elements` is presentational (list/legs/splits components with `Config`).
For ingestion, read `Data.Data.Lists`, not the element tree.

### Lap row examples

Column order follows `DataFields`; do not hardcode positions.

```
24h event   (272873, details1):
  [BIB, ID, lap, distance, lapTime, totalTime, pace, speed]
  ["119","119","1","2,02","9:40","9:40","04:46  min/km","12.5  km/h"]

Backyard    (286349, details1):
  [BIB, ID, lap, distance, lapTime]
  ["31","31","1","6.704km","43:49"]

Backyard live (387219, details0):
  [BIB, ID, lap, lapTime, distance]
  ["1","2","1","38:46","6.7 km"]
```

`distance` is `lap * loopDistance`, but the expression's source differs:

- 387219: hardcoded `Round(({n}*6.704); 2)`.
- 286349: `{n}*[LapDistance]` (a race variable).
- 272873: `{n}*[Track_Length]/1000` (Track_Length in metres).

So read the distance from the row; do not recompute it from `InfoText`.
Cumulative time is the sum of lap times, or a `totalTime` column where the list
provides one (272873 has both lap time and cumulative time columns).

## Request behavior and auth

`myFetch.js` adds two headers to every request when `EventID` is set:

- `User-Event-Token` - read from
  `sessionStorage["UserEvenToken-"+eventID]`. Seed it with
  `GET /user/getusereventtoken?eventID={eventID}`. The server returns a fresh
  token in the `User-Event-Token` response header; keep it in `sessionStorage`.
- `VC` - a per-event visit counter (`getVisitCounter`).

The token endpoint also sets a `myuser` cookie. Responses send permissive CORS
headers, so a browser client can read the token:

```
access-control-allow-origin: *
access-control-allow-headers: Authorization, *
access-control-expose-headers: User-Event-Token
access-control-allow-methods: POST, GET, OPTIONS
```

Plain read-only GETs to `config` and `list` worked without these headers, but the
client flow seeds the token first.

## Quirks and normalization notes

- `data` is a list or a grouped object. Normalize to a flat row list, keeping the
  group key if you need it for display.
- `list.Fields` may be shorter than `DataFields`; the extras are dynamic-format
  or hidden columns. Join by `Expression`.
- A `Details` list row can include computed columns (pace, speed, cumulative
  time) in addition to lap time, so use `DataFields` to find them per event.
- `Time` in config is a timer offset, not the race start instant. Wall-clock
  start, when present, lives in `TabConfig.InfoText`.
- `LiveUpdateInterval` and `mid` are returned even for `EventOver: true`; polling
  is still the documented cursor mechanism.
- `contests` values are display names; `contest` ids are strings in the list
  config and integers/strings in queries. Keep them consistent.
- The detail endpoint is SSE but is a single snapshot on these events
  (`LiveUpdate: false`) with no follow-up events in a short window.

## Observed events

| Event  | Page      | Host  | Server | List ID  | List name                       | Details  | Contest |
|--------|-----------|-------|--------|----------|---------------------------------|----------|---------|
| 387219 | `live`    | my.   | my4    | B3DC1F   | Presenter/Announcer\|Live Leaderboard | details0 | 0     |
| 286349 | `results` | my.   | my4    | 8AF0E5   | Online\|Final                   | details1 | 0       |
| 272873 | `results` | my.   | my2    | 5E0213   | Result Lists\|24u Results       | details1 | 1       |
| 336870 | `results` | my.   | my2    | 5E0213   | Result Lists\|24u Results       | details1 | 1       |
| 383470 | `results` | my.   | my4    | 5E0213   | Result Lists\|24u Results       | details1 | 1       |

`TabConfig.StandardDetails` is `details0` for 387219 and 383470, `details` for
272873/336870 and 286349. Individual lists can override it (383470's 50EM list
uses `details0`; 387219's only list uses `details0`). Always take `Details` from
the list entry you are showing.

Race types seen: backyard ultra (6.704 km loop, laps), timed 24h on a fixed
~2 km loop (lap times, 6h/12h/50k/100k/100mi splits), and a multi-contest event
(24h, 12h, 6h, 3h, CLOCK, 24h TEAM).

## Onboarding auto-fill from a publish URL

Observed with `https://my.raceresult.com/336870/results#1_5E0213` (2026-12).

URL parts:

- path `/{eventID}/{page}` - `336870`, `results`.
- fragment `#<contest>_<listID>` - contest `1`, list `5E0213`. The fragment
  never reaches the server, so parse it in the browser.

Config (`/{eventID}/{page}/config`) yields:

- `eventname` - display name, here `24hrs Sittard` (no year).
- `contests` - contest id to label, here `1 -> 24hrs`. The selected contest's
  label gives the rules, e.g. `24hrs` -> timed, 24h.
- `EventOver` - finished state, which belongs to activation, not the form.
- the matching `TabConfig.Lists[]` entry (same ID as the fragment) with `Name`,
  `Contest`, and `Details`.

The HTML page (`/{eventID}/{page}`) embeds schema.org JSON-LD (note the
non-standard `context` key):

```
{"context":"https://schema.org","@type":"Event","name":"24hrs Sittard",
 "startDate":"2025-05-03","endDate":"2025-05-04",
 "location":{"@type":"Place","address":{"@type":"PostalAddress",
   "streetAddress":"Sittard","addressLocality":"Sittard",
   "postalCode":"6135 LD","addressCountry":"NL"}}}
```

- Dates are day precision, with no time of day.
- Country is ISO alpha-2 (`NL`); the dashboard uses alpha-3 (`NED`).
- `eventStatus` is `EventScheduled` even after the race finishes; ignore it.

Auto-fillable without guessing: event id, page, source type, list id, contest,
name, date, rules (format and duration from the selected contest), country,
city. Ask the admin to confirm the slug, start time, and timezone.

A duration is only derivable when the contest label states hours (e.g.
`24hrs`). Backyard ultras have no fixed duration (a 6.704 km loop until one
runner remains), so they are detected from the event/contest name and import as
`byu` with no duration; the race finishes from the source's `EventOver`.
Contest `0` means "general", so its label may be missing from `contests` even
though a list uses it.

Not derivable:

- Start time of day. `config.Time` is seconds since race start at generation,
  not a wall clock, and it is frozen for finished events. Only
  `TabConfig.InfoText` sometimes states `START: 20-04-2024 @10:00` (observed on
  286349); the Sittard pages do not.
- Finish instant. `endDate` is a day, not a timestamp; a multi-day backyard's
  `endDate` is just the last scheduled day.
- Timezone. It is not in the payload; infer from country/city (NL ->
  Europe/Amsterdam) and let the admin override.
- Slug. Derivable heuristically from name plus start year (`sittard-2025`), but
  it must stay unique and immutable, so show it for confirmation.

## Mapping to the internal model (draft)

- `Runner.id` <- row `ID` (participant id, event-scoped); `:runner/bib` <- `BIB`.
- `Runner` name/sex/age/country <- `DisplayName`/`GenderMF`/`AGE`/`NATION.FLAG`.
- `Passing` <- one lap row: `:passing/n` = lap, `:passing/laps-s` = lap time,
  `:passing/elapsed-s` = cumulative lap time, `:passing/point-id` = loop/point.
- `Point` <- the loop. Take lap distance from the detail row; the config does
  not expose it as a number. Otherwise use checkpoint splits when present.
- `:passing/at` needs a real race start; config `Time` is only a timer offset.
  Decide whether to store elapsed seconds only, or resolve wall clock from
  `InfoText`/event metadata.

## Open questions

- Where is a machine-readable loop distance and start time? The detail
  expressions reference `[LapDistance]` and `[Track_Length]`, but config does
  not expose those variables. Only `InfoText` states the distance and start for
  these events.
- Are `legs`/`splits` ever populated (point-to-point events)? `SplitsAndLegs`
  exists on 286349 with `Splits` and `Legs` both `null`; absent on the others.
- Does the token become required for the detail stream once the server starts
  enforcing it? Plain GETs worked, but the client always seeds it.

## References

- `/RRPublish/load.js?v=v2.1.498` - entry point; constructs `RRPublish`.
- `/RRPublish/RRPublish.js?v=v2.1.498` - config, list, polling, detail handoff.
- `/RRParticipantView/load.js` and `/RRParticipantView/RRParticipantView.js` -
  detail SSE (`/view`).
- `/general/components/general/myFetch.js` - query building, token and `VC`
  headers, `FetchSSE`.
- `/general/components/general/lists.js` - list parsing and column mapping.
