# TODO-234: Saved light theme flashes dark on load

**Type:** Polish
**Area:** Frontend
**Priority:** Low

## Story

Raised in the code review of TODO-231 (rossgroomio/ops-dashboard#2). `index.html`
starts with `data-theme="dark"` so the default (AC-4) shows before any script runs.
`app.js` only applies a saved `light` choice once the page has loaded, so anyone who
picked light sees the dashboard dark for a moment on every load. The wall screen
stays on dark and is unaffected; second-monitor users who chose light see it.

## Why it was deferred

The suggested fix is a small inline script in `<head>` that reads
`ops-dashboard.theme` and sets `data-theme` before first paint. That breaks the
frontend rule that all page code lives inside `initApp(document, fetchImpl)`
(`.claude/rules/frontend.md`), runs outside the Jest harness, and duplicates the
default theme and storage key. It needs a decision on that trade-off, not a
quick fix inside TODO-231.

## Acceptance criteria

- **AC-1** A user who saved `light` sees no dark frame when loading or refreshing
  the dashboard.
- **AC-2** The default theme and the storage key are defined once.
- **AC-3** Whatever runs before first paint is covered by a test, and
  `.claude/rules/frontend.md` is updated if it allows an exception.

Fences: frontend only, no new dependencies, both suites stay green.
