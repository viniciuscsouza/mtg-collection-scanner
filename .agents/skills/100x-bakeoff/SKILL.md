---
name: 100x-bakeoff
description: "Use for /100x-bakeoff, or when the owner asks whether 100x makes better prototypes than the same agent without it: 'does 100x help', 'run the bake-off'. In this copy it explains in three lines why it cannot run, and what would make it run. It tests the skill and builds no prototype. A project's own review is 100x-judge."
license: MIT
compatibility: "Runs on Hermes Agent and OpenCode. Needs Node 22 or newer, and git. The 100x command line tool ships in this repository: call `./scripts/100x <command>` from the root, or `node tools/100x/bin/100x.mjs` from anywhere; never run `100x install`. Every job, judges and subagents included, runs on the model of the session that starts it. Browser checks use Playwright, which `./scripts/100x browsers` installs."
metadata:
  author: "viniciuscsouza"
  version: "0.1.3-local.1"
  repository: "https://github.com/viniciuscsouza/mtg-collection-scanner"
  upstream: "https://github.com/DeadInternetStudios/100x-engineer-skill at v0.1.3"
  adapted_for: "Hermes Agent, OpenCode"
---

# Bake-off

> **This copy runs on Hermes Agent and OpenCode.** Every job runs on the model of the session that starts it, judges and children included, so a judge's look is a self-review and is recorded as one. Read `100x ref harness-models` once, and `100x ref harness-hermes` or `100x ref harness-opencode` for your app's tool names.

This skill does not run in this copy, and says so instead of pretending.

The bake-off compares two arms of the same agent, one with the 100x method and one without, and it needs a receipt for every arm and every judge: the model that was asked for, the model and settings that ran, and the tokens it took, signed by the machine that started it. Those receipts come from the Cursor SDK through `100x helper run`. This copy starts every job as a plain child through the app's own subagent tool, on the session's own model, so there is no receipt, and `100x eval bakeoff score` would withhold the word for exactly that reason.

## What to reply

Three lines, no more.

1. What it would do: two blind arms on the same briefs, each pair judged twice with A and B swapped, the key sealed and signed, and one word from the tool: "ahead" or "not shown".
2. Why it cannot run here: no signed receipt exists without the Cursor SDK, and a bake-off whose word is withheld is not a result.
3. The one decision that is the owner's: install the Cursor SDK and run it from Cursor (`100x helper setup`, `100x helper login`, then the upstream steps), or skip it. Never run a stand-in and never quote "ahead" without a report.

## What still works here

- The method itself: `100x` for a full run, `100x-mockup` for the fast version, `100x-judge` for rounds on what is built.
- The verification ledger, the one thing that must not break, the screens and the report.
- `100x eval` for the other evaluations it ships, which do not need receipts. `100x eval --help` lists them; read `docs/evals` in the upstream repository for what each one means.

## Rules

- Never invent a number, a p value or a verdict for this skill. A missing receipt is not "not shown": it is "did not run".
- Never start an arm or a judge through `100x helper run` in this copy, even to "make the test work": that pins a model, and the model rule of this copy is the session's own.
- The `100x-judge` skill is for a project's own review. This skill never edits what an arm made.
