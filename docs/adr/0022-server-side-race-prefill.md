# 0022. Server-side race prefill

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

The admin import field fetched the raceresult config and page HTML from the
browser, parsed JSON-LD there, and derived the onboarding form with shared
`.cljc` code. That put source-specific fetching and parsing in the SPA, relied on
the browser's CORS behaviour, and made the derivation hard to reuse or test
outside a page.

## Decision Drivers

- Keep external HTTP and parsing out of the browser
- Reuse the existing pure derivation and its tests
- Validate the request at the API boundary
- Fail clearly when the source cannot be reached

## Considered Options

1. Keep browser-side fetching, only share the derivation
2. Add a server endpoint that fetches metadata and returns the derived form
3. Persist a draft race at import time and edit it afterwards

## Decision

Chosen option: "server endpoint", because it centralizes outbound source access
and leaves the browser with one POST.

- `POST /api/admin/races/prefill` takes `{"url": "..."}` validated by Malli.
- `uv2.app.onboarding/prefill` parses the publish URL, fetches metadata through
  an injected function, and calls the existing pure `derive-form`.
- `uv2.adapters.source.raceresult/fetch-prefill-metadata` performs the two
  server-side fetches: config (string-keyed, as on the wire) and the page's
  schema.org JSON-LD. A missing page or JSON-LD is tolerated; a failed config
  fetch is not.
- Only `*.raceresult.com` hosts are accepted, to avoid turning the endpoint
  into an SSRF proxy. Custom publish hosts need an explicit allowlist later.
- Errors: invalid input or URL -> 400; source fetch failure -> 502.

## Consequences

### Positive

- The browser no longer talks to raceresult or needs CORS for import.
- The derivation stays a pure function with existing unit tests.
- The endpoint is easy to exercise from tests by injecting a fake fetcher.

### Negative

- The server needs outbound network access to raceresult.
- Onboarding now depends on a unit model (`uv2.units.admin.model`); that pure
  code may later move to `uv2.model`.

### Neutral

- The endpoint does not persist anything; onboarding remains a separate POST.
- Caching prefilled metadata can be added if imports become frequent.

## Links

- Related ADRs: 0002 (Malli), 0003 (shared `.cljc`), 0016 (feature units)
- References: `docs/sources/raceresult.md`
