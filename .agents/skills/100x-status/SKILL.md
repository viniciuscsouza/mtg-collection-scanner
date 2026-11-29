---
name: 100x-status
description: "Use for /100x-status, or when the owner asks where a 100x project is at: 'where are we at', 'explain where this run is'. Answers in at most six lines: stage, done, next, risks, and the one thing waiting on the owner. Nothing builds. Not for git status, build status or the status of any tool but a 100x run."
license: MIT
compatibility: "Runs on Hermes Agent and OpenCode. Needs Node 22 or newer, and git. The 100x command line tool ships in this repository: call `./scripts/100x <command>` from the root, or `node tools/100x/bin/100x.mjs` from anywhere; never run `100x install`. Every job, judges and subagents included, runs on the model of the session that starts it. Browser checks use Playwright, which `./scripts/100x browsers` installs."
metadata:
  author: "viniciuscsouza"
  version: "0.1.3-local.1"
  repository: "https://github.com/viniciuscsouza/mtg-collection-scanner"
  upstream: "https://github.com/DeadInternetStudios/100x-engineer-skill at v0.1.3"
  adapted_for: "Hermes Agent, OpenCode"
---

# Status

> **This copy runs on Hermes Agent and OpenCode.** Every job runs on the model of the session that starts it, judges and children included, so a judge's look is a self-review and is recorded as one. Read `100x ref harness-models` once, and `100x ref harness-hermes` or `100x ref harness-opencode` for your app's tool names.

The owner asks where we are at with this project. Answer short, always in this shape. Nothing builds, nothing is asked back unless one line at the end names the one decision waiting on the owner.

Messages to the owner follow `100x ref voice`: the answer first, one idea per line, one question last, every fact kept.

## Steps

1. Run `100x status`. Read `.100x/STATE.md` and the last five lines of `.100x/decisions.tsv`. `git log --oneline -5`. Its Stage, Next and Risks lines are cut short, and a State line means STATE.md is behind the log, so trust the log and the commits over the file.
2. Answer in at most six lines, one idea per line:
   - **Stage.** Which stage the run is at, in plain words. `100x ref words` has a phrase for each stage. In the judge rounds, add the round and what the last judge said from the `Rounds` line, and say so when a grind is on and how it stands.
   - **Done.** What is finished and proven, with the number or screenshot that proves it.
   - **Next.** The one next step.
   - **Risks.** Open risks from `STATE.md`, or "none".
   - **Waiting.** The one thing waiting on the owner, or "nothing".
3. No brief and no run in this folder: say so in one line and ask what they want built.
