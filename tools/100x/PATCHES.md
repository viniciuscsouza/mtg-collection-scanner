# Patches in this copy of the 100x CLI

Everything here is the upstream 100x Engineer Skill CLI at v0.1.3, plus one feature: `session.inheritModel`. With it on, which is the default in `lib/config.defaults.json`, every role resolves to an empty target, and an empty target means "the model of the session that starts the work" for the app's own subagent tool. Judges, loop judges, children and overnight briefs get the session's model without anyone writing a model id down.

Re-apply these after any re-sync from upstream. Each entry names the file and the symbol, not a line number, because line numbers move.

## 1. The setting

- `lib/config.defaults.json`: a new `session` section with `"inheritModel": true`.
- `lib/config.mjs`: `SCHEMA` gains `'session.inheritModel': { type: 'boolean' }` so `validate`, `config print` and `config set` know it.

## 2. Every role is the session's model

- `lib/config.mjs`, `targetFor()`: first line is `if (effective.session?.inheritModel) return {};`. Every role, judge and fallback included, becomes an empty target.
- `lib/config.mjs`, `applyRole()`: `100x config role review --clear` is allowed while the setting is on, and writes the role back to this state. Upstream refuses to clear the judge, because upstream needs a second model. This copy does not.

## 3. The judge says it is a self-review

- `lib/review.mjs`, `reviewCall()`: `selfReview` is true when `session.inheritModel` is on, whatever the model ids say. So `100x review-call --json` carries `"target": {}` and `"selfReview": true`, and every run records `"model":"session"`.
- `lib/review.mjs`, `reviewCall()`: a fallback target with no model is not reported, so the text output stops printing `fallback undefined`.
- `lib/commands/review-call.mjs`: the model line reads "this session's model" instead of "the command picks its own model", and the self-review line no longer sends the owner to `100x-setup` for another model.

## 4. The words, in the places an agent reads them

- `lib/delegate.mjs`, `cursorRoute()`: a target with no model returns one sentence about inheriting the session's model, instead of Cursor SDK instructions.
- `lib/commands/config.mjs`: the judge line in `config print` reads "this session's own model" instead of "Not chosen yet".
- `lib/doctor.mjs`: `judgeCheck()` reports the judge as this session's own model instead of "no judge chosen"; the skills check reads the checkout's own `.agents/skills` (through the `skills` symlink) instead of `~/.100x`; a missing `~/.100x` is `ok` (this copy never installs); the vendored companion `unslop-text` is `ok` when it is read from `vendor/`.

## 5. The stamp

- `lib/skill-meta.mjs`: `COMPATIBILITY` is this repository's sentence, and the stamp carries `upstream` and `adapted_for` beside `author`, `version` and `repository`.
- `scripts/stamp-skills.mjs`: carried over unchanged, so `node tools/100x/scripts/stamp-skills.mjs` re-stamps all thirteen skills from `package.json`.
- `package.json`: version `0.1.3-local.1`, repository pointing here, `upstream` block naming the original.

## Check it

```sh
./scripts/100x validate                      # skills are stamped, under budget, and every name resolves
./scripts/100x config target review          # {}
./scripts/100x review-call --json            # "via": "harness", "target": {}, "selfReview": true
./scripts/100x doctor                        # judge: this session's own model
```

Naming a model on purpose still works: `100x config role review --model <id> --provider <provider> --global` turns the judge into a real second model, and `--clear` puts it back. The skills say so, and say nothing suggests it on its own.
