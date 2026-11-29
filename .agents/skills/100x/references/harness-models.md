# Models: the session's own, everywhere

This copy of 100x runs every job on the model of the session that starts the work. Nothing chooses a model, nothing asks the owner for one, and no model id is written into a file, a message or a note. Builders, judges, loop judges, children, overnight briefs and the quick jobs all run on that one model.

The rule holds in Hermes Agent and in OpenCode, and in a chat, a cron run, a spawned session and a subagent.

## How it works

- `session.inheritModel` is on in the config defaults. While it is on, every role is an empty target, and an empty target means "the model this thread runs" for the app's own subagent tool.
- `100x review-call --json` returns `"via": "harness"` with `"target": {}` and `"selfReview": true`. Hand `delegateTask.task` to the subagent tool and pass no model with it.
- `100x config target review` prints `{}`, and `100x config role <role> --clear` puts a role back to this state.
- `100x doctor` shows the judge as this session's own model.

## What that costs, and what is done about it

A judge that is the model that builds shares the builder's blind spots. The skill keeps the parts that do not depend on a different model, and says the rest out loud:

- The judge runs in a **fresh context**: its own child session, the brief file and nothing of the builder's reasoning, so it reads the work rather than the story about the work.
- It is asked the brutal question, with the rubric, and it must write evidence to `.100x/review/findings.md` before anything is fixed.
- Every run that a judge looked at is recorded as a **self-review**: `100x run set review '{"status":"reviewed","model":"session","note":"self-review: same model, fresh context"}'`. The report and the final message repeat it. Never write that another model looked.
- The one thing that must not break is still a real check that must fail once on a planted bug before it counts. The verification ledger is still exhaustive over its model.
- `100x-grind` is weaker here, because a fresh judge that says yes is this same model. It still runs, and its verdict is still written down.
- `100x-solo` stays what it is: no child at all, the work judged in this thread. In this copy the difference from a normal run is the fresh context, not the model.

If the owner wants a second model on purpose, that is their call, made out loud: `100x config role review --model <id> --provider <provider> --global` puts one back, and `100x config role review --clear --global` returns to the session's model. Do not do it on your own, and do not suggest a specific model.

## Never

- Never run `100x-config role <role> --model` to pick a model, and never name one in `project.md`, a log row, a findings file or the pre-flight.
- Never start a judge with `100x helper run`, `100x review-run`, `100x review-verify`, `claude -p`, `codex exec`, `gemini -p`, `cursor-agent`, `opencode run` or `hermes chat -m`. Those either pin a model or verify one, and there is nothing to verify.
- Never pass `model` to a subagent: in Hermes a `delegate_task` child inherits the parent model, in OpenCode a subagent inherits the session's model when none is configured. Passing one is the one way to break this rule.
- Never tell the owner that a judge from another vendor looked at the work.
- `100x-setup` has nothing to choose here. It confirms the bindings and stops, as that skill says.
