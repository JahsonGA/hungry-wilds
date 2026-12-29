// Decides whether to release, checks the jars and writes the release page.
//
//   node release.mjs check               for a pull request into main: would it release cleanly?
//   node release.mjs plan <channel>      sets the outputs "release" and "tag"
//   node release.mjs preview <channel>   prints the release page without releasing anything
//   node release.mjs publish <channel>   creates the release from the jars in the folder "jars"
//   node release.mjs packages <channel>  uploads the same jars to GitHub Packages, after publish
//   node release.mjs archive             marks the betas up to the newest full release as archived
//
// The channel is beta or stable.
import { execFileSync } from 'node:child_process';
import { appendFileSync, existsSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';

export const LOADERS = [['forge', 'Forge'], ['neoforge', 'NeoForge'], ['fabric', 'Fabric']];

// ---- Versions and tags ----

/** Reads mod_version: 1.2.3v4 is beta build 4 of 1.2.3, and 1.2.3 is the full version, where build is null. */
export function parseVersion(text) {
  const match = /^(\d+\.\d+\.\d+)(?:v([1-9]\d*))?$/.exec(text ?? '');
  if (!match) throw new Error(`mod_version must look like 1.2.3, or 1.2.3v4 for a beta, not "${text}"`);
  return { full: text, stable: match[1], build: match[2] ? Number(match[2]) : null };
}

/** Nothing has been released yet. The template starts here, so a new repo doesn't release anything by accident. */
const NOT_STARTED = '0.0.0';

export function tagFor(channel, version) {
  if (channel === 'beta') {
    if (!version.build) throw new Error(`A beta needs a version such as ${version.stable}v1, not ${version.full}`);
    return `v${version.full}-beta`;
  }
  // The one rule that keeps betas out of main. The pull request check, the release and the packages all pass through here
  if (version.build) {
    throw new Error(`${version.full} is a beta version, and main only takes full versions. Set mod_version to ${version.stable} on beta first`);
  }
  return `v${version.stable}`;
}

/**
 * The version that must be inside the jars of a release: 1.2.3 for a full release, and 1.2.3-beta.4 for a beta.
 * Throws for any other tag, so a full release can never carry the beta's v4.
 */
export function versionInside(tag) {
  const match = /^v(\d+\.\d+\.\d+)(?:v([1-9]\d*)-beta)?$/.exec(tag);
  if (!match) throw new Error(`A release must be tagged v1.2.3, or v1.2.3v4-beta for a beta, not "${tag}"`);
  return match[2] ? `${match[1]}-beta.${match[2]}` : match[1];
}

/** The mod's version from the text of its mods.toml or fabric.mod.json, or null. */
export function readModVersion(text) {
  if (text.trimStart().startsWith('{')) return JSON.parse(text).version ?? null;
  return /^\s*version\s*=\s*"([^"]*)"/m.exec(text)?.[1] ?? null;
}

/** Turns a release tag into numbers that can be compared, or null for any other tag. A full release beats its betas. */
function tagKey(tag) {
  const match = /^v(\d+)\.(\d+)\.(\d+)(?:v(\d+)-beta)?$/.exec(tag);
  return match && [match[1], match[2], match[3], match[4] ?? Infinity].map(Number);
}

function compareKeys(a, b) {
  for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return a[i] < b[i] ? -1 : 1;
  return 0;
}

/** The release before this one. A full release is compared with the last full release, skipping the betas between. */
export function previousTag(tags, tag, channel) {
  const current = tagKey(tag);
  return tags
    .filter(other => tagKey(other) && compareKeys(tagKey(other), current) < 0)
    .filter(other => channel === 'beta' || !other.endsWith('-beta'))
    .sort((a, b) => compareKeys(tagKey(a), tagKey(b)))
    .at(-1) ?? null;
}

/** Whether to release. Throws when something needs fixing, and returns a reason when there is just nothing to do. */
export function plan(channel, versionText, tags) {
  const version = parseVersion(versionText);
  if (version.stable === NOT_STARTED) return { release: false, tag: null, reason: `${NOT_STARTED} means no version has been chosen yet` };
  // Beta gets the full version just before it is merged into main, and main is what releases it
  if (channel === 'beta' && !version.build) {
    return { release: false, tag: null, reason: `${version.full} is a full version. Merge beta into main to release it` };
  }
  const tag = tagFor(channel, version);
  if (tags.includes(tag)) return { release: false, tag, reason: `${tag} is already released` };
  if (channel === 'beta' && tags.includes(`v${version.stable}`)) {
    throw new Error(`${version.stable} is already a full release. Raise mod_version, for example to the next X.Y.Zv1`);
  }
  return { release: true, tag };
}

// ---- Archiving old betas ----

/**
 * The betas to archive: those of the newest full release and of every version below it. After 1.0.0, that is 0.1.0v6
 * and 1.0.0v1, while 1.0.1v1 stays as it is until 1.0.1 or something newer is fully released.
 */
export function betasToArchive(tags) {
  const sorted = tags.filter(tagKey).sort((a, b) => compareKeys(tagKey(a), tagKey(b)));
  const stable = sorted.filter(tag => !tag.endsWith('-beta')).at(-1) ?? null;
  // A full release sorts after its own betas, so everything before it is that version or lower
  const betas = stable ? sorted.slice(0, sorted.indexOf(stable)).filter(tag => tag.endsWith('-beta')) : [];
  return { stable, betas };
}

const ARCHIVED = '[Archived] ';

/** The new title and notes for an archived beta, or null if it is archived already. The files are left alone. */
export function archivedPage({ name, body }, stable, repoUrl) {
  if (name.startsWith(ARCHIVED)) return null;
  const notice = `> **This beta is archived.** Use [${stable.slice(1)}](${repoUrl}/releases/tag/${stable}) or newer instead.`;
  return { title: ARCHIVED + name, notes: `${notice}\n\n${body ?? ''}` };
}

// ---- The release page ----

/** Issue titles are written by anyone, so they mustn't be able to add formatting, links or @mentions. */
export function plainText(text) {
  return String(text).replace(/\s+/g, ' ').trim()
    .replace(/[\\`*_{}[\]<>|~#&]/g, '\\$&')
    .replace(/@/g, '@\u200b');
}

export const jarName = (props, loader, tag) =>
  `${props.mod_name.replace(/[^A-Za-z0-9]/g, '')}-${loader}-${props.minecraft_version}-${tag.slice(1)}.jar`;

export const releaseTitle = (props, tag) =>
  `${props.mod_name.replace(/[^A-Za-z0-9]/g, '')}-${props.minecraft_version}-${tag.slice(1)}`;

/**
 * What another mod's build script uses to find this jar: group:artifact:version.
 * GitHub shows the group and artifact joined by a dot, so this reads as modid.loader-minecraft, close to the jar names.
 */
export const packageFor = (props, loader, tag) => ({
  group: props.mod_id.replace(/_/g, '-'),
  artifact: `${loader}-${props.minecraft_version}`,
  version: tag.slice(1),
});

/** The Maven command that uploads one finished jar. Nothing is built again, so the package is the tested file. */
export function deployArgs({ group, artifact, version }, file, url, settings) {
  return [
    '--batch-mode', '--no-transfer-progress', '--settings', settings,
    'org.apache.maven.plugins:maven-deploy-plugin:3.1.3:deploy-file',
    `-Dfile=${file}`, `-DgroupId=${group}`, `-DartifactId=${artifact}`, `-Dversion=${version}`,
    '-Dpackaging=jar', '-DgeneratePom=true', '-DrepositoryId=github', `-Durl=${url}`,
  ];
}

/** The part of CHANGELOG.md under "## 1.2.3", or an empty string. */
export function changelogSection(changelog, stable) {
  const lines = changelog.split(/\r?\n/);
  const start = lines.findIndex(line => line.trim() === `## ${stable}`);
  if (start < 0) return '';
  const rest = lines.slice(start + 1);
  const end = rest.findIndex(line => /^## /.test(line));
  return (end < 0 ? rest : rest.slice(0, end)).join('\n').replace(/<!--[\s\S]*?-->/g, '').trim();
}

/** Issue numbers from "Fixes #12", "closes #3" and "resolved #4" in commit messages. */
export function fixedIssues(messages) {
  const found = messages.matchAll(/\b(?:fix(?:e[sd])?|close[sd]?|resolve[sd]?):?\s+#(\d+)/gi);
  return [...new Set([...found].map(match => Number(match[1])))];
}

export function sortIssues(issues, since, fixedNumbers) {
  const real = issues.filter(issue => !issue.pull_request);
  const solved = real.filter(issue => fixedNumbers.includes(issue.number)
    || issue.state === 'closed' && issue.state_reason === 'completed' && (!since || issue.closed_at > since));
  const reported = real.filter(issue => !since || issue.created_at > since);
  const byNumber = (a, b) => a.number - b.number;
  return { solved: solved.sort(byNumber), reported: reported.sort(byNumber) };
}

const LINK_NAMES = { curseforge: 'CurseForge', modrinth: 'Modrinth', wiki: 'Wiki', discord: 'Discord' };

export function buildNotes({ channel, props, tag, previous, changelog, commits, solved, reported, repoUrl, runUrl }) {
  const download = name => `${repoUrl}/releases/download/${encodeURIComponent(tag)}/${encodeURIComponent(name)}`;
  const issueLine = issue => `- [#${issue.number}](${issue.html_url}) ${plainText(issue.title)}`;
  const since = previous ? `since ${previous}` : 'so far';
  const solvedNumbers = solved.map(issue => issue.number);
  const status = issue => solvedNumbers.includes(issue.number) ? 'solved' : issue.state === 'open' ? 'open' : 'closed';

  const changes = changelog || commits.map(subject => `- ${plainText(subject)}`).join('\n') || '- No changes listed';
  const links = [
    ['Source code', repoUrl],
    ['Report a problem', `${repoUrl}/issues/new/choose`],
    ['All issues', `${repoUrl}/issues`],
    previous
      ? ['Every change in this release', `${repoUrl}/compare/${previous}...${tag}`]
      : ['Every change in this release', `${repoUrl}/commits/${tag}`],
    ['Packages, for mod developers', `${repoUrl}/packages`],
    ['Test results', runUrl],
    ...Object.entries(props)
      .filter(([key, value]) => key.startsWith('link_') && /^https:\/\/\S+$/.test(value))
      .map(([key, value]) => [LINK_NAMES[key.slice(5)] ?? key.slice(5).replace(/_/g, ' '), value]),
  ];

  return [
    channel === 'beta'
      ? '**This is a beta for testing.** Back up your world before trying it.\n'
      : '',
    '## Download\n',
    'Pick the file for your mod loader.\n',
    '| Mod loader | Minecraft | File |',
    '| --- | --- | --- |',
    ...LOADERS.map(([id, name]) => {
      const jar = jarName(props, id, tag);
      return `| ${name} | ${props.minecraft_version} | [${jar}](${download(jar)}) |`;
    }),
    '\n## Changes\n',
    changes,
    '\n## Issues solved\n',
    solved.map(issueLine).join('\n') || `None ${since}.`,
    '\n## Issues reported\n',
    reported.map(issue => `${issueLine(issue)} (${status(issue)})`).join('\n') || `None ${since}.`,
    '\n## Links\n',
    ...links.map(([name, url]) => `- [${name}](${url})`),
    '',
  ].join('\n').replace(/^\n+/, '');
}

// ---- Command line ----

export function readProperties(text) {
  const entries = text.split(/\r?\n/).filter(line => /^[^#=]+=/.test(line))
    .map(line => [line.slice(0, line.indexOf('=')).trim(), line.slice(line.indexOf('=') + 1).trim()]);
  return Object.fromEntries(entries);
}

const run = (command, ...args) => execFileSync(command, args, { encoding: 'utf8', maxBuffer: 1 << 28 }).trim();

function main([command, channel = 'stable']) {
  if (!['beta', 'stable'].includes(channel)) throw new Error(`The channel must be beta or stable, not "${channel}"`);
  const props = readProperties(readFileSync('gradle.properties', 'utf8'));
  const version = parseVersion(props.mod_version);
  // The release exists by now, so this must come before the check that refuses to release a version twice
  if (command === 'packages') return publishPackages(props, tagFor(channel, version));
  if (command === 'archive') return archive(props);

  const tags = run('git', 'tag', '--list', 'v*').split('\n').filter(Boolean);
  const result = plan(channel, props.mod_version, tags);

  if (command === 'check') {
    // A pull request that would release nothing is almost always a forgotten version change
    if (!result.release) throw new Error(`Merging this would not release anything: ${result.reason}`);
    console.log(`Merging this releases ${result.tag}`);
  } else if (command === 'plan') {
    console.log(result.release ? `Releasing ${result.tag}` : `::notice::Nothing to release: ${result.reason}`);
    if (process.env.GITHUB_OUTPUT) {
      appendFileSync(process.env.GITHUB_OUTPUT, `release=${result.release}\ntag=${result.tag ?? ''}\n`);
    }
  } else if (command === 'preview') {
    if (!result.tag) throw new Error(result.reason);
    console.log(writeNotes(channel, props, version, result.tag, tags));
  } else if (command === 'publish') {
    if (!result.release) throw new Error(result.reason);
    publish(channel, props, version, result.tag, tags);
  } else {
    throw new Error(`Unknown command "${command}"`);
  }
}

/** The three jars that were tested, in the order of LOADERS. Stops the release if a name or a version inside is wrong. */
function findJars(props, tag) {
  const jars = LOADERS.map(([id]) => `jars/${jarName(props, id, tag)}`);
  const missing = jars.filter(jar => !existsSync(jar));
  if (missing.length) throw new Error(`Missing or misnamed: ${missing.join(', ')}`);
  const expected = versionInside(tag);
  LOADERS.forEach(([id], i) => {
    const file = id === 'fabric' ? 'fabric.mod.json' : 'META-INF/mods.toml';
    const found = readModVersion(run('unzip', '-p', jars[i], file));
    if (found !== expected) throw new Error(`${jars[i]} says it is version ${found}, but ${tag} needs ${expected}`);
  });
  return jars;
}

function publishPackages(props, tag) {
  const jars = findJars(props, tag);
  const settings = join(process.env.RUNNER_TEMP ?? tmpdir(), 'maven-settings.xml');
  // Maven fills in the token itself, so it is never written to disk
  writeFileSync(settings, '<settings><servers><server><id>github</id>'
    + '<username>${env.GITHUB_ACTOR}</username><password>${env.GH_TOKEN}</password></server></servers></settings>');
  // GitHub only accepts an owner in lowercase here
  const url = `https://maven.pkg.github.com/${process.env.GITHUB_REPOSITORY.toLowerCase()}`;
  LOADERS.forEach(([id], i) => {
    const target = packageFor(props, id, tag);
    const name = `${target.group}:${target.artifact}:${target.version}`;
    try {
      run('mvn', ...deployArgs(target, jars[i], url, settings));
      console.log(`Published ${name}`);
    } catch (error) {
      // A package version can't be replaced. When this job is run again, the ones that worked before end up here
      const output = `${error.stdout ?? ''}${error.stderr ?? ''}`;
      if (!/\b409\b/.test(output)) throw new Error(`Could not publish ${name}: ${output || error.message}`);
      console.log(`::notice::${name} was already published`);
    }
  });
}

/** Safe to run again: betas that are already archived are skipped. */
function archive(props) {
  const repo = process.env.GITHUB_REPOSITORY ?? props.repo_url.replace('https://github.com/', '');
  // Read from GitHub instead of git, because a tag can exist without a release page
  const releases = JSON.parse(run('gh', 'api', '--paginate', '--slurp', `repos/${repo}/releases?per_page=100`)).flat()
    .filter(release => !release.draft);
  const { stable, betas } = betasToArchive(releases.map(release => release.tag_name));
  if (!betas.length) return console.log('No betas to archive');
  for (const tag of betas) {
    const page = archivedPage(releases.find(release => release.tag_name === tag), stable, `https://github.com/${repo}`);
    if (!page) continue;
    writeFileSync('archived-notes.md', page.notes);
    run('gh', 'release', 'edit', tag, '--repo', repo, '--title', page.title, '--notes-file', 'archived-notes.md');
    console.log(`Archived ${tag}`);
  }
  // CurseForge's upload API can only add files
  console.log(`::notice::Archive these betas on CurseForge by hand, if they aren't already: ${betas.join(', ')}`);
}

function publish(channel, props, version, tag, tags) {
  const jars = findJars(props, tag);

  const notes = writeNotes(channel, props, version, tag, tags);
  writeFileSync('release-notes.md', notes);
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, notes);
  console.log(run('gh', 'release', 'create', tag, ...jars,
    '--repo', process.env.GITHUB_REPOSITORY, '--target', process.env.GITHUB_SHA, '--title', releaseTitle(props, tag),
    '--notes-file', 'release-notes.md',
    ...(channel === 'beta' ? ['--prerelease', '--latest=false'] : ['--latest'])));
}

function writeNotes(channel, props, version, tag, tags) {
  const repo = process.env.GITHUB_REPOSITORY ?? props.repo_url.replace('https://github.com/', '');
  const repoUrl = `https://github.com/${repo}`;
  const previous = previousTag(tags, tag, channel);
  // A full release lists everything since the last full release, including what already went out in betas
  const seen = tags.filter(t => tagKey(t) && (channel === 'beta' || !t.endsWith('-beta')));
  const range = ['HEAD', ...(seen.length ? ['--not', ...seen] : [])];
  const commits = run('git', 'log', '--no-merges', '--format=%s', ...range).split('\n').filter(Boolean);
  const fixed = fixedIssues(run('git', 'log', '--format=%B', ...range));

  const since = previous && new Date(run('git', 'log', '-1', '--format=%cI', previous)).toISOString().slice(0, 19) + 'Z';
  const query = `repos/${repo}/issues?state=all&per_page=100${since ? `&since=${since}` : ''}`;
  const issues = JSON.parse(run('gh', 'api', '--paginate', '--slurp', query)).flat();
  for (const number of fixed.filter(n => !issues.some(issue => issue.number === n))) {
    try {
      issues.push(JSON.parse(run('gh', 'api', `repos/${repo}/issues/${number}`)));
    } catch {
      console.log(`::warning::A commit mentions issue #${number}, which could not be found`);
    }
  }

  const changelog = existsSync('CHANGELOG.md')
    ? changelogSection(readFileSync('CHANGELOG.md', 'utf8'), version.stable) : '';
  return buildNotes({
    channel, props, tag, previous, changelog, commits, repoUrl,
    ...sortIssues(issues, since, fixed),
    // There is no test run to link to in a preview
    runUrl: `${repoUrl}/actions${process.env.GITHUB_RUN_ID ? `/runs/${process.env.GITHUB_RUN_ID}` : ''}`,
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    main(process.argv.slice(2));
  } catch (error) {
    console.log(`::error::${error.message}`);
    process.exit(1);
  }
}
