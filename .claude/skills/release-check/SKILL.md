---
name: release-check
description: >
  The definition of done for ops-dashboard. Use before saying a change is done
  or before opening a PR, or when the user types /release-check. Runs both test
  suites against the baseline counts, checks every element id in index.html is
  registered in the test harness, and starts the app on the demo profile to
  prove it serves. Reports only; never fixes, skips or opens a PR.
---

# Release check

The definition of done from `docs/PRE-WORK.md`, as a repeatable check:

1. Run `./mvnw test` and `npm test` and report both counts.
2. Register any new element id in `src/test/javascript/setup/loadApp.js`.
3. Restart the app so it can be clicked at http://localhost:8080.

Item 3 is checked by starting the app and calling the API, because a cloud
session cannot click it. Locally, tell the user the app is ready to click
instead of stopping it, if they ask.

## Preconditions

- You are at the repository root (`pom.xml` and `package.json` both present).
- `node_modules/` exists. If not, run `npm install` first and say so in Notes.
- The working tree holds the change to ship. Do not stash, reset or discard
  anything.

## Steps

1. **Java suite.** Run `./mvnw test`. Capture the final summary line that
   starts with `Tests run:` (the one after all the per-class lines). Stack
   traces logged during the run are expected noise; only the summary counts.
2. **Jest suite.** Run `npm test`. Capture the line that starts with `Tests:`.
3. **Baseline.** Compare both totals with the baseline below.
4. **Element ids.** List every `id="..."` in
   `src/main/resources/static/index.html` and every entry in `REGISTERED_IDS`
   in `src/test/javascript/setup/loadApp.js`. Any id in the page but not in the
   list is a FAIL; name it. (`harness.test.js` also enforces this, but report it
   explicitly so the cause is obvious.)
5. **App starts and serves.**
   - If something is already listening on port 8080, say so and check that
     instead of starting a second copy.
   - Otherwise start it in the background, logging to a file:
     `SPRING_PROFILES_ACTIVE=demo ./mvnw -q spring-boot:run > target/release-check-app.log 2>&1 &`
   - Poll `curl -s http://localhost:8080/api/health` every few seconds for up
     to 90 seconds. PASS when it returns `"status":"UP"` and
     `"today":"2026-09-21"`. Then fetch `http://localhost:8080/` and confirm it
     returns HTML containing `theme-toggle`.
   - On timeout, FAIL and quote the last 20 lines of the log.
   - Stop the app you started (kill the process and any child Java process on
     port 8080). Leave an app you did not start running.
6. Report using the output format.

## Constraints

- Baseline: **Java 25**, **Jest 57** (the counts after TODO-231).
- A count BELOW the baseline is a **FAIL**, even if every test that ran
  passed. Fewer tests means something was deleted or skipped; look at
  `git diff --stat` and `git status` for the likely cause and name it.
- A count above the baseline is fine when the change adds tests. Raise the
  baseline in this file as part of the same change, and say so in Notes.
- Any failure or error in either suite is a FAIL.
- Never edit, skip or delete a test, or change the baseline downwards, to make
  the check pass.
- Do not use the real date; "today" for this app is 2026-09-21.
- Do not open the PR from this skill; it only reports.

## Output format

```
Release check
  Java:  <n> run, <f> failures, <e> errors   (baseline 25)  PASS|FAIL
  Jest:  <n> passed, <t> total               (baseline 57)  PASS|FAIL
  Ids:   <n> in page, <m> unregistered                      PASS|FAIL
  App:   /api/health UP, today 2026-09-21, page served      PASS|FAIL
  Verdict: READY, baseline held | NOT READY
  Notes: <one line per problem, or "none">
```
