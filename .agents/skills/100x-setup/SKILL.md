---
name: 100x-setup
description: "Use for /100x-setup, or when a 100x run is about to start and its settings should be checked: confirms that every job uses the model of the session that runs it, judges and children included, and that nothing names a model of its own."
license: MIT
compatibility: "Runs on Hermes Agent and OpenCode. Needs Node 22 or newer, and git. The 100x command line tool ships in this repository: call `./scripts/100x <command>` from the root, or `node tools/100x/bin/100x.mjs` from anywhere; never run `100x install`. Every job, judges and subagents included, runs on the model of the session that starts it. Browser checks use Playwright, which `./scripts/100x browsers` installs."
metadata:
  author: "viniciuscsouza"
  version: "0.1.3-local.1"
  repository: "https://github.com/viniciuscsouza/mtg-collection-scanner"
  upstream: "https://github.com/DeadInternetStudios/100x-engineer-skill at v0.1.3"
  adapted_for: "Hermes Agent, OpenCode"
---

# Setup

> **This copy runs on Hermes Agent and OpenCode.** Every job runs on the model of the session that starts it, judges and children included, so a judge's look is a self-review and is recorded as one. Read `100x ref harness-models` once, and `100x ref harness-hermes` or `100x ref harness-opencode` for your app's tool names.

There is nothing to choose here. This copy has one rule: every job of a run runs on the model of the session that runs it, the builder, the judge in each round, the judge in each loop, children and overnight briefs. Setup confirms that the settings say so, and stops.

Done when `100x config validate` is clean, `100x config target review` prints `{}`, `100x doctor` shows the judge as this session's own model, and the reply is two lines.

## Voice

Shortest possible. Two lines, no preamble, no config key and no model id. Say "this session's model", never a product name for it. `100x ref voice` has the whole shape.

## Steps

1. `100x config print --sources`. `session.inheritModel` is `true` in the defaults of this copy, so every role is an empty target: no model id is written anywhere.
2. If a file sets a role by hand, put it back with `100x config role <role> --clear` and the same scope, and say in one line what was cleared. A binding a person set on purpose is theirs to keep only when they say so.
3. `100x config validate`. Fix what it names. A project file that sets `review.command` or `helper.only` is refused by design: the first is a shell command inside a project, the second is the machine owner's limit.
4. Make sure no shell command judges: `100x config unset review.command --global` when a global file carries one. In this copy the judge starts through the app's own subagent tool.
5. `100x config target review` and `100x config target overnight` print `{}`. That is the wanted answer, not a gap: an empty target means the child inherits the session's model in Hermes and in OpenCode, and nothing needs to be set for it.
6. Reply, two lines:

   ```
   Every job runs on this session's model: the build, the judges, any child. Nothing names a model.
   The judge is this model in a fresh context, so every run says its review was a self-review.
   ```

## What this skill is here for

Upstream asks one question and sorts the answer into jobs: which model builds, which judges, which does the quick work. That question does not exist in this copy. The skill keeps its place because two things still matter: the settings must say "the session's model" and not something stale from another project, and the agent must know that a judge here is a self-review rather than a second opinion.

## When the owner wants a second model

Only when they say so in words. Then `100x config role review --model <the id they named> --provider <their provider> --global`, and `100x config role fallback --clear --global` if the backup should follow. Say what changes: judges are no longer self-reviews and the reports stop saying they were. Never suggest a model, never pick one, and never do this to "improve" a run on your own. Turning it back is `100x config role review --clear --global`.

## Settings that are not about models

The owner may still choose how much work a run does: `100x config preset lite|medium|standard`, `review.rounds`, `polish.passes`, `depth.max`, `subagents.atOnce`, `verify.enabled`, `test.budget`. `100x config print` shows them all. These change how much is checked, never who checks it.

## Examples

- `100x config role review --clear --local` puts the judge back on this session's model.
- `100x config target review` prints `{}`.
- `100x config unset review.command --global` removes a command judge left by another project.
- `100x config set subagents.atOnce 3 --local`
- `100x config preset lite --local`
- `100x config set polish.passes 2` changes how many polish passes a run does.
