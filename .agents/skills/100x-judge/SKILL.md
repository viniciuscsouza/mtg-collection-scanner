---
name: 100x-judge
description: "Use for /100x-judge, or when the owner wants a second model to judge what 100x already built: 'judge it', 'is this ready to ship'. Runs judge rounds, triage and fixes, and builds nothing new. Stage 6 of a normal build runs these same rounds."
license: MIT
compatibility: "Runs on Hermes Agent and OpenCode. Needs Node 22 or newer, and git. The 100x command line tool ships in this repository: call `./scripts/100x <command>` from the root, or `node tools/100x/bin/100x.mjs` from anywhere; never run `100x install`. Every job, judges and subagents included, runs on the model of the session that starts it. Browser checks use Playwright, which `./scripts/100x browsers` installs."
metadata:
  author: "viniciuscsouza"
  version: "0.1.3-local.1"
  repository: "https://github.com/viniciuscsouza/mtg-collection-scanner"
  upstream: "https://github.com/DeadInternetStudios/100x-engineer-skill at v0.1.3"
  adapted_for: "Hermes Agent, OpenCode"
---

# Judge

> **This copy runs on Hermes Agent and OpenCode.** Every job runs on the model of the session that starts it, judges and children included, so a judge's look is a self-review and is recorded as one. Read `100x ref harness-models` once, and `100x ref harness-hermes` or `100x ref harness-opencode` for your app's tool names.

Judge rounds on what is already built. Nothing new builds.

The model that built a prototype shares its own blind spots. A judge that was not in the room, that runs the thing and reads it with fresh eyes, catches what the builder explained away. In this copy that judge is the same model in a fresh child session, so its look is a self-review and every run says so. It is asked one question, "is this ready to ship, be brutal", in rounds. The judge looks, you fix, a fresh judge looks again and checks your fixes. `review.rounds` sets how many, 5 by default. Round by round the lens moves from the code and how it behaves, to the UI and UX, and the last round is the ship test over everything. A clean round skips the rest of its lens. It is the only second agent a run starts by default. No setting about helpers or counts limits it, and only `review.enabled false` turns it off. Never skip it because you expect a limit. Try to start it. The `100x-grind` skill is this skill with no round count: the rounds go on until a judge says yes.

In a solo run (`run.json` says mode solo) no second model starts, so skip steps 5 and 6, the check of the model that ran, and the section "When the call fails": nothing can fail to start and nothing falls back. `100x review-call` says so, and the rounds are written challenges by this model: follow `100x ref solo` for them, the log rows of steps 4 and 10 included, worded there as a self-review. `review.model` is this chat's own model, never one a check names.

Done when `100x triage` says all rounds are done, every accepted finding is fixed and re-checked, and the run is marked reviewed, or it is UNREVIEWED with the reason.

Messages to the owner follow `100x ref voice`: the answer first, one idea per line, one question last, every fact kept.

The same judge also sits in every loop, not only here. Each polish pass and each fill round asks a fresh judge the brutal question through `100x review-call --loop <name>`, with the ask at `.100x/loops/<name>/ask.md` and the answers at `answers.md`. The polish and fill references say when. Start and wait for a loop judge exactly as in steps 5 and 6 below, with the loop's 20 minute deadline. A loop judge adapts to its loop: it judges what a user sees with its eyes on the single screenshots and never from code, runs flows end to end, and tests numbers with its own inputs. Its first line says how it judged.

## Steps, once per round

Start after polish and the one thing that must not break check. The owner can set the number in words, "three rounds of judging", so run `100x config set review.rounds 3 --local`. Before each round run `100x clock`. `100x review-call` sizes `deadlineMinutes` to the clock, at most `review.timeoutMinutes`, so a run with an hour left still gets a short review and not none. A judge needs 15 minutes. The last fifth of a plain deadline belongs to wrap up and a fill clock keeps 5 minutes for triage and finish, so the judge never runs into them. When `review-call` says there is no room, stop the rounds, run the `100x run set review` command it prints, and finish, which then only warns.

1. `100x review-call`. If it says review is off, run the `100x run set review` command it prints, which records `unreviewed` with that reason, log it, and stop. It also prints `via`, which decides step 5, and the round and its lens. It says `selfReview` in `--json` and says so in the text, because in this copy the judge is this session's model: write that in the step 4 row and in the review note, every round, and never claim another vendor looked. With no judge configured at all, see the `none` bullet in step 5. "All rounds are done" means go to step 9 and finish.
2. Commit or save all work. The reviewer shares this checkout, so uncommitted files are visible to it. Stop your own dev server so its port is free.
3. `100x brief`. It opens the next round, archives the last one and carries the earlier findings with your answers to the judge. Skim the top of `.100x/review/brief.md`. The asks, the moment, the one thing that must not break and the run command must be right, because the reviewer gets nothing else from you. Fix `project.md` and rebuild the brief if not.
4. `100x log review "starting the judge" "<why now>"` with this session's model named as `session`. Write the row after the child has started, so its id goes in.
5. Start the reviewer by `via` from `100x review-call --json`. It returns at once while the reviewer works. The reviewer sees only the task and the brief, so keep your opinions out of both. Log the time you started and the task id or pid.
   - `command`. Only when the owner's global config carries one, which this copy does not set. Run `100x review-run`. The configured shell command starts in the background, so it works in any agent app and with any vendor's command line tool. A command judge is not a second model here: it usually runs one pinned by the command, so say in the review note what ran.
   - `harness`. This is the normal path in this copy. Pass `delegateTask.task` to your app's own subagent tool with no model of its own: `delegate_task(tasks=[{goal: <task>, context: <the project folder, the run command, the brief and findings paths>}])` in Hermes, or the `subagent` tool in OpenCode. `100x ref harness-hermes` and `100x ref harness-opencode` have the exact wording. The child inherits this session's model, so the look is a self-review and the review note says so.
   - `none`. No judge is configured at all, which in this copy means `session.inheritModel` was turned off and no model was named. Put the rule back first: `100x config set session.inheritModel true --local`, then run `100x review-call` again. If the owner deliberately named another model, start the child on that model through the app's own tool. If nothing can start, take the last bullet under "When the call fails".
   - Then check which model ran. In this copy there is nothing to verify: the child inherited the session's model, no model id was sent, and `100x review-verify` reads another app's hooks log and does not apply. Write `"model":"session"` in the review note.
6. Wait the way `100x ref apps` says: where the app wakes your thread when the subagent ends, do other work and end the turn, and elsewhere run `sleep 240`, check `.100x/review/findings.md` and repeat. Never use a call that waits for the result, because it gives up after about a minute while the reviewer keeps going. The review is done when that file ends with a `## Verdict` section, or when `100x review-run --status` says exited, or when your app reports the subagent complete. Read the result once, and do not poll a running task. A real review takes 10 to 60 minutes. Past `deadlineMinutes` from `review-call --json`, see "When the call fails".
7. Read `.100x/review/findings.md`. It must contain findings or a "No findings" line. Triage every finding in `.100x/review/triage.md`, one line each. A reason points at something checkable, which is a commit, a file path, a command in backticks or a number, and `100x triage` refuses `ok` and `blah`.
   - `F1 accept. fixed in a1b2c3d, the row wraps at 320px`
   - `F2 reject. the button is hidden on tablets by design, shown in shots/pass-3/tablet.png`
   - `F3 defer. needs a backend, listed under next asks`
8. Fix accepted findings, blockers first. Re-run `100x shots` or the one thing that must not break check for what you touched. Commit.
9. `100x triage` must pass. It closes the round and says what comes next, another `100x brief` or all rounds done. Back to step 1 for the next round. After the first round, `100x run set review '{"status":"reviewed","model":"session","note":"self-review: same model, fresh context"}'`, so a run that stops early still shows that a judge looked and that nobody else did. `100x finish` fills in the counts and the rounds from the files and refuses while a planned round is missing.
10. `100x log review "<n> findings, <a> accepted, <r> rejected, <d> deferred" "<what changed>" "<evidence>" done`.

## Judging findings

- Accept when the reviewer's evidence holds on your own run. Fix the cause.
- Reject only with your own evidence, such as a command output or a screenshot path. "I disagree" is not evidence.
- Defer only what costs more than the owner would pay tonight, with the cost named. A blocker cannot be deferred.
- If you reject more than half, read them again. Two models share priors, and the common mistake is defending your own work.
- A weak moment, a generic look and an ask that was narrowed are findings to act on, as much as bugs.
- A finding whose heading has no severity word counts as a blocker, so it cannot be deferred.

## When the call fails

- The child cannot start: the app refuses it, the model is unavailable, or the child dies before writing anything. Retry once with a fresh child. A status of `died` or a nonzero exit code with an empty findings file counts as cannot start.
- The app cannot start a subagent at all. Review the work yourself in a fresh reading, from the files and the running product, record it with `100x run set review '{"status":"reviewed","model":"session","note":"the app could not start a child, so the builder judged its own work in writing"}'`, and say so in the final message. Do not call the round a fresh look.
- The deadline passes and the child still runs. Stop it with your app's cancel tool and say why, or for a command reviewer `100x review-run --stop`. If `findings.md` has content, triage it as a partial review and say "partial" in the note. If it is empty, the run is UNREVIEWED.
- `findings.md` is missing but the child's summary lists findings. Treat the review as failed. Do not copy the summary into the file, since the file is the evidence.

## Settings

Rounds, timeout, grinding and the review switch live in config, not in this skill. `100x config print` shows them and `100x-setup` checks them. The model is not one of them: this copy runs every job on the session's model (`100x ref harness-models`). `100x doctor` says so in its `judge` row.
