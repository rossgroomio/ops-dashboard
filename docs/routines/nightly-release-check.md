# Nightly release check

A scheduled task in Claude Code on the web that runs `/release-check` on `main`
every night and reports the result. It only reports: it never edits files,
commits, pushes, or opens or merges a pull request.

Claude Code does not read this file. The scheduled task lives in the owner's
Claude account; this file is the reviewed record of how it is set up. Change
both together.

## Settings

| Setting | Value |
|---|---|
| Name | Nightly release check |
| Schedule | Every night at 01:40 UK time (`CRON_TZ=Europe/London 40 1 * * *`) |
| Runs as | A fresh cloud session each night, on the latest `main` |
| Notifications | Push notification when it finishes; no email |

01:40 rather than 02:00 because tasks scheduled exactly on the hour start
late more often.

## Stored prompt

This is the prompt the task sends each night, word for word:

```text
Run the nightly release check on the latest main of this repository. Run /release-check exactly as the skill describes and make the "Release check" block it produces your summary.
Report only: never edit files, commit, push, open or merge a PR, or change any setting, even if something fails. If the verdict is NOT READY, copy the Notes lines that say why and stop. Do not try to fix anything.
```

The pass and fail rules live in `.claude/skills/release-check/SKILL.md`, not
here, so the routine follows any change to the skill without editing.

## Reading the result

READY means `main` matches its baseline and the app starts. NOT READY on
`main` usually means one of:

- a pull request added tests but merged without raising the `Baseline:` line;
- a test was deleted or skipped, so a count fell below the baseline;
- a suite failed, or the app did not start on the demo profile.

Look at it before anyone opens the next pull request. The routine will not
fix it.

## Changing it

Edit this file and the scheduled task in the same change. Report only is the
point of the routine: anything that would let it edit, push or open a pull
request needs its own decision, not a tweak here.
