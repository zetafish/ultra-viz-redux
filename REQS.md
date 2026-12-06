# Requirements

## R1. Home page lists events

The home page shows the list of events.

## R2. Event links to race page

Clicking an event navigates to its race page. The race page header shows the
event name, date, flag + city, country, and a link to the official results.
The header is followed by the standings table (R3).

## R3. Race standings table

The race page shows the standings at the current moment in a table with these
columns: position, name, laps, km, time, avg pace, last lap. Data comes from a
hardcoded fake endpoint until a live source is wired in.

## R4. Runner detail page

Clicking a runner in the standings table navigates to a runner detail page.
The page shows the runner's name, event context, and current stats: position,
laps, distance, time, avg pace, and last lap. Data comes from a hardcoded fake
endpoint until a live source is wired in.
