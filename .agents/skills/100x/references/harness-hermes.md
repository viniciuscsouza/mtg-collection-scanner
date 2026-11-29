# Hermes Agent

100x runs in Hermes as skill folders plus the `100x` command line tool that ships in this repository. This file is the translation table: everything the suite says in the words of another app, in the words of Hermes.

## The tool

- Run it as `./scripts/100x <command>` from the repository root, or `node tools/100x/bin/100x.mjs <command>` from anywhere. There is no install step and no `~/.100x` to set up.
- `scripts/100x doctor` says whether the checkout is healthy. Its `home` row is expected to say the folder was never created: this copy runs from the repository.
- Never `100x install`: it would link a second copy of the skills into the home folder.

## Skills

The skills live in `.agents/skills/` at the repository root. Hermes reads that folder for a git checkout only after the root is trusted, once per machine:

```sh
hermes skills trust            # from the repository, once
hermes skills list | grep 100x # they are now indexed
```

- Load one with `skill_view(name='100x-…')`, or just ask in words: "use the 100x skill on this brief".
- `skills_list` shows what is loaded. A skill added or edited mid-session is usable at once.
- A skill's own references are read with `skill_view(name, file_path='references/…')`; the shared guides of the suite are printed by `./scripts/100x ref <name>`.

## Tools

| The suite says | In Hermes |
|---|---|
| Read / Edit / Write | `read_file` / `patch`, `write_file` |
| Grep / Glob | `search_files` |
| Bash | `terminal`; `background=true` for a dev server, then `process_manage` |
| TodoWrite | `todo_list` |
| Ask the owner one question | `clarify`, one question with your guess first |
| Start a subagent | `delegate_task(tasks=[{goal, context, …}])` |
| Wait for a subagent | children report back between turns: do other work, end the turn, read the result when it arrives. `delegate_task(action='list')` shows what is running |
| Cancel a subagent | `delegate_task(action='stop', subagent_id=…)` |
| Read another agent's transcript | `session_search` |
| Schedule a wake-up | `cronjob_manage` |
| Web page | `web_search`, `web_extract`, or `browser_exec` when the page needs JavaScript |
| Screenshots of the product | `./scripts/100x shots` (Playwright, see below) |

## Judges and children

`100x review-call --json` gives you `delegateTask`. In Hermes:

- `goal`: the text of `delegateTask.task`.
- `context`: the absolute project folder, the run command, the pointers to `.100x/project.md` and `.100x/review/brief.md`, and the sentence "write your findings to `<findings>` and change nothing else".
- No model and no provider: a child inherits the model of the session unless it is pinned, so pin nothing.
- Children cannot call `delegate_task`, `clarify`, `memory` or `cronjob_manage`. A judge needs none of them; if a child says it needed one, the task was written wrong.
- A child that must look at screenshots needs a model that can see. This copy never picks one, so if the session's model cannot see images, the judge writes the blocker finding the skill's rubric asks for and the run says so.

The same table covers `100x night next --json` children, and the helpers of `100x-bakeoff`. `subagents.atOnce` is the cap on children running at the same time.

## Waiting

- Hermes wakes the parent when a child finishes, so after starting a judge: commit, keep `.100x/STATE.md` true, write the next ask, then end the turn. Read the findings when the result arrives.
- A watchdog tick (`100x ref watchdog`) is a message into this thread, answered as that guide says.
- A long run belongs in a spawned session (`hermes chat -q "$(cat .brief.txt)"`, backgrounded) rather than in one turn of a chat.

## Browser checks

```sh
./scripts/100x browsers   # once per machine: Playwright plus Chromium, pinned and hash-checked
./scripts/100x shots      # the screen runs the skill asks for
```

Never play audio on this machine; every browser 100x starts is muted by the tool. `browser_exec` is for reading a page, not for the product's own screenshots: the skill's evidence must be the files under `.100x/`.

## Context and turns

- A Hermes turn is not a whole run. Keep `STATE.md`, `run.json`, the log and the ledger true after every stage, and resume with `100x-continue` in a later turn or a later session.
- Long output goes to files under `.100x/`, never into the conversation.
- The final report is `.100x/REPORT.html`; send the path, and the two or three lines that matter.
