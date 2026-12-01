---
name: create-pr
description: >
  Use when the user asks to create, open or raise a pull request for the
  current branch ("create a PR", "open a PR", "push and create a PR",
  "ship this branch"), or to rewrite the title or description of an open
  PR. Writes a conventional-commit title and a short, why-first,
  first-person prose description in British English. Also the style
  reference whenever a session writes a PR title or body outside the skill.
model: sonnet
compatibility: Needs git and GitHub access via the gh CLI. Local sessions can use gh pr; Claude Code cloud sessions must use the gh api REST calls given below.
---

# Create Pull Request

Opens a PR for the current branch against `main`, or rewrites an open one:
pushes the branch, writes a conventional-commit title, and a prose
description in this repo's house style. There are no reviewers, labels or
milestones to assign. The PR is created ready (not draft) unless the user
asks otherwise.

## Title

Squash-merge is the expected merge method, so the title becomes the commit
subject on `main` and `git log --oneline main` reads as a changelog. Nothing
in CI enforces this yet, so the skill is the only check.

- Format `type(scope)?!?: subject`. Types: `feat`, `fix`, `refactor`, `perf`
  for changes a user of the dashboard or API would notice; `chore`, `docs`,
  `ci`, `test`, `style` for everything else. `!` marks a breaking API change.
  Useful scopes: `frontend`, `api`, `db`, `seed`, `claude` (Claude Code
  config: CLAUDE.md, `.claude/`).
- A `feat` or `fix` title reads as the user-facing change ("feat(frontend):
  light and dark theme toggle, dark by default"), never the implementation
  or the process ("fix: address review feedback").
- 72 characters or fewer: GitHub appends ` (#N)` on squash.
- No ticket or issue numbers in the title; they go in the body.
- One purpose per PR. If no single conventional subject covers the diff, the
  branch wants splitting, not a vaguer title.

Check the title against:
`^(feat|fix|refactor|perf|chore|docs|ci|test|style)(\([a-zA-Z0-9._/ -]+\))?!?: .+`

## Description

The body is flowing first-person prose, as if explaining the change to a
colleague who is not an engineer. No `## Summary` / `## Changes` /
`## Testing` headings, no file-by-file list, no checklists.

### Tone

First person, conversational, sentence case, British English. No em or en
dashes (use a comma, colon or hyphen) and straight quotes only. PR text can
read as the user's own words, so write it the way they would say it.

Good: "The API turned a mistyped date into a 500 with a stack trace, so
anything calling it directly got noise instead of a reason. It now answers
400 with the parameter that was wrong."
Bad: "## Summary\nThis PR adds validation to query parameters."

### Content

- **Open with why, not what.** Start with the problem or context. The diff
  already shows what changed.
- **Explain the approach only when it is non-obvious**, in plain words, not
  a formal section.
- **Name the ticket** when the PR implements one: "This is TODO-231." Tickets
  live in `docs/tickets/`, not GitHub issues. If a GitHub issue is resolved,
  add `Closes #N` so it closes on merge.
- **Say how to see it when a reviewer can.** For a visible change, one
  sentence on what to click or call ("Open the dashboard and press the theme
  button in the header"). Not for config, docs or refactors.
- **Italics for caveats, scope notes and verification gaps.** Deliberate
  omissions, known limits, and anything you could not verify and why go in
  `_italics_` on their own line. In this repo that is usually behaviour only
  PostgreSQL shows (cloud sessions have no Docker, so they test on H2) or
  anything you could only check headless rather than by eye.
- **Stats at the end**, plainly: the Java and Jest counts from the release
  check, before and after when the change adds tests.

### Length

Pick the budget before writing and stay inside it. An italic caveat line
does not count against it.

| Change | Body |
|---|---|
| Docs, config, Claude Code setup, dependency or seed refresh, test-only, cleanup | 1-2 sentences |
| Bug fix, small feature, new endpoint or parameter, refactor | 2-3 sentences |
| Schema change, new data source, or an approach the diff cannot show | up to 3 short paragraphs |

At 2-3 sentences, put one sentence per line. Beyond that, use paragraphs
of two or three sentences with blank lines between. Bullets only for a
genuine list (rules, endpoints, scenarios). Then one editing pass: delete
every sentence that only repeats the title or the diff.

### Leave out

- "Test plan", "How to verify" or "Acceptance criteria" sections
- "Changes" lists that duplicate the diff
- Empty praise ("a great improvement to the codebase")
- Restating the title or narrating commits
- Attribution beyond the footer the session's instructions require. If the
  session supplies a "Generated with Claude Code" footer, end with exactly
  that and add nothing else.

## Workflow

### 0. Release check

Run `/release-check` (`.claude/skills/release-check/SKILL.md`) before
pushing. It is the repo's definition of done, so a PR is only opened on top
of a passing one.

- Verdict NOT READY: stop. Do not push or open or update the PR. Show the
  user the release-check report and leave the decision to them.
- Verdict READY: carry its Java and Jest counts into the stats line at the
  end of the body (see Content).
- Rewriting only the title or description of an open PR, with no new
  commits since the last check, does not need a fresh run.

### 1. Branch and push

```bash
BRANCH=$(git branch --show-current)   # never main
git push -u origin "$BRANCH"
```

Target is `main`. If the branch's previous PR was already merged, restart
the branch from `origin/main` and carry only the unmerged commits.

### 2. Gather the why

Read the ticket in `docs/tickets/` (or the GitHub issue) the work comes
from, and the session's own discussion. `git log origin/main..HEAD
--oneline` and `git diff --stat origin/main` show the scope: use them to
understand intent and to check the PR has one purpose, never to write a
commit list into the body.

### 3. Write the title and body

Title per the rules above, checked against the regex. Body inside its
budget, then the editing pass. Write the body to a file so quoting cannot
mangle it.

### 4. Create or update the PR

Look for an open PR from this branch first:

```bash
gh api "repos/{owner}/{repo}/pulls?head={owner}:$BRANCH&state=open" --jq '.[].number'
```

No PR yet, local session:

```bash
gh pr create --base main --title "<title>" --body-file body.md
```

No PR yet, Claude Code cloud session (only `gh api` REST works there):

```bash
gh api repos/{owner}/{repo}/pulls -f base=main -f head="$BRANCH" \
  -f title="<title>" -F body=@body.md --jq .html_url
```

PR already open: rewrite it in place rather than opening a second one.

```bash
gh api -X PATCH repos/{owner}/{repo}/pulls/<N> -f title="<title>" -F body=@body.md --jq .html_url
```

Add `--draft` (or `-F draft=true`) only if the user asked for a draft.

### 5. Report

Give the user the PR as a markdown link with the full URL and show the
title. Arm auto-merge only if the user asked for it.

## Stacked PRs

When this branch builds on another open PR, target that PR's branch instead
of `main` and end the body with `Stacked on #N.` Check with
`git log origin/<target>..HEAD --oneline` that only this PR's commits
appear. When the base PR merges, rebase onto `main` before review continues.

## Validation

- `/release-check` ran on the commits being pushed and said READY; on NOT
  READY nothing was pushed and the report went to the user.
- The branch is pushed and the PR targets `main` (or a stacked base), ready
  unless a draft was asked for. An existing PR was updated, not duplicated.
- The title matches the regex, is 72 characters or fewer, carries no ticket
  or issue number, and a `feat`/`fix` title reads as the user-facing change.
- The body is why-first first-person prose in British English, inside its
  budget, with no headings, no diff narration, no dashes other than hyphens,
  and no sentence that repeats the title or the diff.
- The ticket is named when there is one; caveats and verification gaps are
  in italics; stats, if any, are at the end.
- The PR link was given to the user.
