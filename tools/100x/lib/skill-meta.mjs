import fs from 'node:fs';
import path from 'node:path';
import { parseSkillFrontmatter } from './skill-spec.mjs';

// What every SKILL.md of this repo says about itself beyond its name and description. It comes from package.json and one sentence here, so a release
// edits one file and `node scripts/stamp-skills.mjs` carries it to every skill. `100x validate` fails when a skill drifts from it.
// This repository's sentence is its own: the tool ships inside the checkout, and every job runs on the model of the session that starts it.
export const COMPATIBILITY = 'Runs on Hermes Agent and OpenCode. Needs Node 22 or newer, and git. The 100x command line tool ships in this repository: call `./scripts/100x <command>` from the root, or `node tools/100x/bin/100x.mjs` from anywhere; never run `100x install`. Every job, judges and subagents included, runs on the model of the session that starts it. Browser checks use Playwright, which `./scripts/100x browsers` installs.';

export const upstream = 'https://github.com/DeadInternetStudios/100x-engineer-skill at v0.1.3';

export const repositoryUrl = (pkg) => String(pkg.repository?.url ?? pkg.repository ?? '').replace(/^git\+/, '').replace(/\.git$/, '');

export function readStamp(root) {
  const file = path.join(root, 'package.json');
  if (!fs.existsSync(file)) return null;
  const pkg = JSON.parse(fs.readFileSync(file, 'utf8'));
  const repository = repositoryUrl(pkg);
  if (!pkg.license || !repository) return null;
  const owner = /github\.com\/([^/]+)\//.exec(repository)?.[1] ?? pkg.author;
  // Every skill carries where it came from and what changed, so a reader of one SKILL.md knows the base is upstream MIT work adapted for two harnesses.
  return {
    license: pkg.license,
    compatibility: COMPATIBILITY,
    metadata: {
      author: owner,
      version: pkg.version,
      repository,
      upstream,
      adapted_for: 'Hermes Agent, OpenCode',
    },
  };
}

const lines = (stamp) => [
  `license: ${stamp.license}`,
  `compatibility: ${JSON.stringify(stamp.compatibility)}`,
  'metadata:',
  ...Object.entries(stamp.metadata).map(([key, value]) => `  ${key}: ${JSON.stringify(String(value))}`),
];

// The front matter of `text` with the stamp written after the description, and any earlier license, compatibility or metadata lines replaced.
export function stampText(text, stamp) {
  const match = /^---\r?\n([\s\S]*?)\r?\n---/.exec(text);
  if (!match) throw new Error('no front matter to stamp');
  const kept = [];
  let skipping = false;
  for (const line of match[1].split('\n')) {
    const key = /^([A-Za-z0-9_-]+):/.exec(line)?.[1];
    if (key) skipping = ['license', 'compatibility', 'metadata'].includes(key);
    if (!skipping) kept.push(line);
  }
  const at = kept.findIndex((line) => line.startsWith('description:'));
  kept.splice(at + 1, 0, ...lines(stamp));
  return `---\n${kept.join('\n')}\n---${text.slice(match[0].length)}`;
}

// The ways a skill's front matter differs from the stamp, one sentence each.
export function stampProblems(text, stamp) {
  const front = parseSkillFrontmatter(text);
  if (!front) return [];
  const out = [];
  if (front.fields.license !== stamp.license) out.push(`license is "${front.fields.license ?? ''}", package.json says "${stamp.license}"`);
  if (front.fields.compatibility !== stamp.compatibility) out.push('compatibility is missing or not the stamped sentence');
  for (const [key, value] of Object.entries(stamp.metadata)) if (front.metadata?.[key] !== String(value)) out.push(`metadata ${key} is "${front.metadata?.[key] ?? ''}", it should be "${value}"`);
  return out;
}
