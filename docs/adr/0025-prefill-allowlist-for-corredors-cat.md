# 0025. Prefill allowlist for corredors.cat

- Status: accepted
- Date: 2026-12-22
- Deciders: <names>
- Scope: cross-cutting
- Related ADRs: 0022 (server-side race prefill), 0002 (Malli), 0003 (shared
  `.cljc`)

## Context and Problem Statement

ADR 0022 limited `POST /api/admin/races/prefill` to `*.raceresult.com` hosts
and deferred other publish hosts to an explicit allowlist. `corredors.cat` is
now a supported source type, and admins need the same URL prefill for its live
results pages.

## Decision Drivers

- Keep outbound fetches constrained to known source hosts
- Reuse the server-side prefill endpoint and pure form derivation
- Handle corredors pages whose event id and race options live in page HTML

## Considered Options

1. Keep prefill raceresult-only and require manual corredors entry
2. Allow arbitrary result URLs
3. Allowlist the corredors.cat live-results host and path explicitly

## Decision

Chosen option: "explicit host and path allowlist", because it adds the source
without turning the endpoint into a general SSRF proxy. This amends only the
host restriction in ADR 0022; the rest of that decision stands.

- Accept `https://activitats.corredors.cat/24hores/live/` pages, including
  year pages like `/24hores/live/2024.php` and the live root with query params.
- Fetch the page server-side, extract `compe_id` from its inline JavaScript and
  the race options from `#form_race`, and derive the form with the pure
  `uv2.units.admin.model/derive-corredors-form`.
- Explicit `?compe=` and `?race=` query params override page defaults. The
  source event id uses `compe_id`, source page uses the race id, and duration
  comes from race labels such as `24h`.
- Event identity is `24 Hores de Barcelona` in Barcelona, `ESP`,
  `Europe/Madrid`. The `YYYYMMDD` event id supplies the date; 12:00 local time
  is prefilled and flagged for review.
- Existing errors remain: invalid URL -> 400; fetch or metadata failure -> 502.

## Consequences

### Positive

- Admins can paste a corredors.cat results URL to fill the onboarding form.
- The SSRF surface stays limited to one host and path prefix.
- Source parsing stays server-side and the derivation stays testable.

### Negative

- The server depends on corredors.cat page markup and inline JavaScript.
- Corredors event identity and start time are partly assumed and need review.

### Neutral

- The endpoint still persists nothing; onboarding remains a separate POST.

## Links

- Related ADRs: 0022, 0002, 0003
- References: `docs/sources/corredors.md`
