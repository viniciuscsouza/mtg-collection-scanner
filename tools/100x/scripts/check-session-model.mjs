#!/usr/bin/env node
// Proves the model rule of this copy on a throwaway project: every role resolves to an empty target, so every judge and child inherits the
// session's model, and the review is reported as a self-review. Exits 1 and prints what disagreed. Nothing outside a temp folder is touched.
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const REPO = path.resolve(here, '..', '..', '..');
const CLI = path.join(REPO, 'tools', '100x', 'bin', '100x.mjs');
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), '100x-session-model-'));
const home = path.join(tmp, 'home');
const project = path.join(tmp, 'project');
fs.mkdirSync(home, { recursive: true });
fs.mkdirSync(project, { recursive: true });

const run = (args, { json = false } = {}) =>
  execFileSync(process.execPath, [CLI, ...args], {
    cwd: project,
    env: { ...process.env, HOME: home, X100_HOME: path.join(home, '.100x') },
    encoding: 'utf8',
  }).trim();

const failures = [];
const check = (name, ok, detail) => {
  if (!ok) failures.push(`${name}: ${detail}`);
  console.log(`${ok ? 'ok  ' : 'FAIL'} ${name}${ok ? '' : `  ${detail}`}`);
};

try {
  run(['init']);
  const target = run(['config', 'target', 'review']);
  check('review target is empty (session model)', target === '{}', `got ${target}`);

  const overnight = run(['config', 'target', 'overnight']);
  check('overnight target is empty (session model)', overnight === '{}', `got ${overnight}`);

  const call = JSON.parse(run(['review-call', '--json']));
  check('review starts through the harness', call.via === 'harness', `via ${call.via}`);
  check('delegateTask carries no model', JSON.stringify(call.delegateTask?.target) === '{}', `target ${JSON.stringify(call.delegateTask?.target)}`);
  check('review is reported as a self-review', call.selfReview === true, `selfReview ${call.selfReview}`);

  run(['config', 'role', 'review', '--clear', '--local']);
  check('the judge can be put back to the session model', run(['config', 'target', 'review']) === '{}', 'clear did not take');

  const validate = run(['config', 'validate']);
  check('config validates', validate === 'config ok', validate);

  const doctor = run(['doctor', '--quiet']) || 'clean';
  check('no failure in doctor', !/^fail\b/m.test(doctor) && !/^[1-9]\d* fail/m.test(doctor), doctor.split('\n').at(-1));
} catch (error) {
  failures.push(`the run itself failed: ${error.message}`);
  console.log(`FAIL run itself  ${error.message}`);
} finally {
  fs.rmSync(tmp, { recursive: true, force: true });
}

if (failures.length) {
  console.log(`\n${failures.length} check(s) failed.`);
  process.exit(1);
}
console.log('\nThe model rule holds: every role is the session\'s own model, and the judge says it is a self-review.');
