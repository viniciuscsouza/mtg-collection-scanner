# OpenCode

100x runs in OpenCode the same way it runs in Hermes: skill folders plus the `100x` command line tool from this repository. This file is the translation table for OpenCode's own names.

## The tool

- Run it as `./scripts/100x <command>` from the repository root, or `node tools/100x/bin/100x.mjs <command>` from anywhere.
- There is no install step. Never `100x install`, and never `opencode run` as a way to start a judge.

## Skills

The skills live in `.agents/skills/`, which OpenCode scans for a project without any setting. `.opencode/skills/` would work too; this repository uses the `.agents` path because Hermes reads the same one.

- The agent loads one with `skill({ name: "100x-overnight" })`, or the owner asks in words and the model picks it. The `description` line is what the model chooses from.
- Global installs go to `~/.config/opencode/skills/`; this project never needs one.
- The shared guides are printed by `./scripts/100x ref <name>`.

## Tools

| The suite says | In OpenCode |
|---|---|
| Read / Edit / Write | the `read` / `edit` / `write` tools |
| Grep / Glob | `grep` / `glob` |
| Bash | `bash`; run a dev server with the app's background option and keep the session id |
| Start a subagent | the `subagent` tool with a named child agent (`general` is the broad one), or ask in words: "use a subagent to judge this" |
| Wait for a subagent | children always run in the background and report back when they go idle: do other work, end the turn, read the report when it arrives |
| Ask the owner one question | ask in the chat, one question, with your guess first |
| Schedule a wake-up | the app's own scheduler in `opencode.json`, or leave the run for the owner |

## Judges and children

`100x review-call --json` gives you `delegateTask`. In OpenCode:

- Give the child the text of `delegateTask.task` as its instruction, plus the absolute project folder, the run command and the pointers to `.100x/project.md` and `.100x/review/brief.md`.
- **Do not set `model` on the child.** A subagent inherits the parent session's model when none is configured, which is exactly what this copy wants. A project `.opencode/agents/*.md` that names a model is a bug in this repository, not a feature.
- Children have fresh context and their own permissions. A child that must look at screenshots needs a model that can see; if the session's model cannot, the child writes the blocker finding the rubric asks for and the run says so.

## Waiting

- OpenCode's children report back on their own, so after starting a judge: commit, keep `.100x/STATE.md` true, write the next ask, then end the turn.
- A watchdog tick (`100x ref watchdog`) is a message into this session, answered as that guide says.

## Browser checks

```sh
./scripts/100x browsers   # once per machine
./scripts/100x shots      # the screen runs the skill asks for
```

The product's own screenshots come from `100x shots`, never from a browser tool the agent drives by hand: the evidence must be the files under `.100x/`. Never play audio.

## Context

- A session may end before the run does. Keep `STATE.md`, `run.json`, the log and the verification ledger true after every stage, and resume with `100x-continue`.
- Long output goes to files under `.100x/`, never into the conversation.
- The final report is `.100x/REPORT.html`; send the path and the two or three lines that matter.
