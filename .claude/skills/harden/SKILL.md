---
name: harden
description: >
  Runs a hardening ticket from docs/tickets/ through the three project
  subagents (auditor, then fixer, then verifier), agrees the design decisions
  with the user before any code changes, then raises the release-check
  baseline, updates stale docs, runs /release-check and the ticket's own
  definition of done, and opens a PR. Typed only, as /harden <ticket path>.
argument-hint: <ticket path>
disable-model-invocation: true
---

# Harden

Orchestrates one hardening ticket, `$ARGUMENTS` (for example
`docs/tickets/TODO-232.md`), end to end. You are the orchestrator: the
subagents do the reading, the code and the tests; you brief them, check their
work, agree decisions with the user, and do the finishing steps yourself.

The ticket is the specification. Where the ticket and a chat instruction
disagree, the ticket wins (CLAUDE.md). `pom.xml` is frozen: if the work seems to
need a dependency, stop and tell the user it needs a CHG ticket.

## 1. Preconditions

Check all of these before anything else. If any of the first three fails,
stop and say which one.

- `$ARGUMENTS` was given and the file exists. If no path was given, ask for one.
- `.claude/agents/` contains `auditor.md`, `fixer.md` and `verifier.md`.
- `.claude/skills/release-check/SKILL.md` has a `- Baseline:` line under
  Constraints. Note its counts: they are the "before" counts for the report.
- Warn, but carry on, if the ticket's `**Type:**` is not `Hardening`.

Then set up the branch: fetch `main`, and work on the session's branch started
from the latest `origin/main`. If that branch holds commits not on main, or
carries an open PR for other work, ask the user before moving it.

## 2. Orchestration rules

- Hand each agent the ticket path plus the previous agent's summary (and,
  for the fixer and verifier, the approved design decisions). The brief is the
  only context an agent has, so pass on every warning the previous agent raised.
- Ask each agent for a summary of ten lines or fewer. Show the user each
  summary, then the combined result. Never paste transcripts.
- The suites going red between fixer and verifier is expected: old-behaviour
  tests fail until the verifier rewrites them. Do not stop or fix it yourself.
- Commit only once the verifier reports both suites green.
- If `./mvnw` cannot download Maven (the cloud proxy sometimes rejects it),
  use the pre-installed `mvn`. The verifier and /release-check already know
  this; the fixer's definition has no fallback, so tell it in its brief.
  Never edit the wrapper.
- After each of fixer and verifier, run `git status --short` yourself. The
  fixer should have touched `src/main` only, and the verifier `src/test` only.
  Anything else (a `package-lock.json` changed by `npm install`, a stray file)
  must be explained or reverted before you commit.

## 3. Auditor

Brief the auditor with the ticket. If the user has already observed how the
app behaves with bad input, give those observations as facts to confirm from
the code, and ask it to say which it cannot confirm and why.

It must list, per entry point, the parameters, what is checked today and what
happens with bad input, plus every test (Java and Jest) that documents the old
behaviour.

When its summary comes back, cross-check the old-behaviour tests yourself:
search `src/test` for tests whose name or comments say "currently", that
mention the ticket ID, or that assert the outcomes the ticket says are wrong
(a 5xx, an empty list or zeros for bad input). Add any the auditor missed and
tell the user. Tickets often name one such test when there are more.

Also note any constraint the auditor found on where the change can go (for
example, other tests that build the same objects directly and would break if
checks went into a constructor). It goes into the fixer's brief.

## 4. Design decisions (user approval required)

Before the fixer starts, draft the design decisions from the ticket and the
audit, and ask the user to approve them. Cover:

- Where the checks live (one shared place the controllers call) and where the
  HTTP error shape is produced (a controller advice that handles only the new
  exception, leaving other error handling alone).
- How each parameter is parsed, including how values the framework would
  reject before our code runs are made to reach it (for example, binding a
  number as a String), so that all problems are reported together if the
  ticket asks for that.
- Edge cases: missing versus blank values, inclusive or exclusive bounds,
  how ranges are counted (show one passing and one failing example at each
  boundary), and the order in which checks run.
- How defaults interact with the checks, and your reading of any ambiguous
  acceptance criterion. Prefer the literal reading of the ticket and say so.
- The exact error messages, and their order when several apply.
- Any doc comment or README text the change makes untrue.

Present them as a short numbered list and wait. Do not brief the fixer until
the user approves; apply any changes they make. A decision that contradicts
the ticket loses to the ticket.

## 5. Fixer

Brief the fixer with the ticket, the auditor's summary (including its
constraints), the approved decisions, the "today" rule from CLAUDE.md, and the
Maven fallback. Production code only, no tests, no `pom.xml` or
`package.json`, no frontend changes unless the ticket asks for them. It builds
with a compile, not the suites.

## 6. Verifier

Brief the verifier with the ticket, the auditor's summary, the fixer's summary
and the approved decisions. Ask for:

- Old-behaviour tests rewritten, never deleted, and renamed to describe the
  new behaviour. Keep how they exercise the app (a real HTTP call stays a
  real HTTP call).
- One test per acceptance criterion, plus every edge case the ticket names.
- A test pinning each approved decision, including both sides of each
  boundary.
- Existing valid-request tests left as they are.
- Both suites run, with the two count lines exactly as printed.

When it reports both suites green, check `git status`, then commit the code
and tests together.

## 7. Finish, in this order

1. **Raise the baseline.** Set the `- Baseline:` line in
   `.claude/skills/release-check/SKILL.md` (its only copy) to the verifier's
   counts, with the ticket ID in its brackets: `(the counts after TODO-NNN)`.
   Do this before /release-check, or it reports NOT READY. Never lower it.
2. **Update stale docs.** Search `README.md`, `docs/` and code comments for
   text the change makes untrue (for example "no validation yet" or the
   ticket ID), and update it.
3. **Run /release-check.** It must say READY. The skill text you were given
   when it loads can be a copy from session start that still shows the old
   baseline: compare against the `Baseline:` line in the file on disk, and say
   so if they differ. Compare its counts with the verifier's and flag any
   mismatch. On NOT READY, stop and show the user the report.
4. **Commit** the baseline and doc changes.
5. **Definition of done.** Run the ticket's own definition of done steps. If
   one says to restart the app, stop any copy running, start it again on the
   demo profile (`SPRING_PROFILES_ACTIVE=demo`, with `mvn` if the wrapper
   fails), wait for `/api/health`, capture the evidence (for example the full
   `curl -i` output), then stop the app.
6. **Check frontend impact.** Even when the ticket rules out frontend changes,
   work out whether the dashboard itself can now trigger the new errors (for
   example a form that can send values the server now rejects) and how the
   page shows them. Unless the user has said otherwise, that becomes a
   caveat, not a fix.
7. **Open the PR** with /create-pr. Put scope caveats (frontend impact, follow-ups
   out of scope, H2-only testing) in italics, and the before and after counts
   at the end.

## 8. Final report

Give the user, in this order:

- the auditor, fixer and verifier summaries (ten lines or fewer each)
- the combined result, including any old-behaviour tests you added to the
  auditor's list and any stale-skill-text or count mismatch from the release check
- both counts, before and after
- the definition of done evidence (for example the curl output)
- the PR link
