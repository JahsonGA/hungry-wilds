// Run with: node --test .github/scripts/release.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  archivedPage, betasToArchive, buildNotes, changelogSection, deployArgs, fixedIssues, jarName, packageFor, parseVersion, plainText, plan, previousTag, readProperties,
  readModVersion, releaseTitle, sortIssues, tagFor, versionInside,
} from './release.mjs';

const props = { mod_name: 'Example Mod', minecraft_version: '1.20.1', link_curseforge: '', link_modrinth: 'https://modrinth.com/mod/example' };

test('versions must be X.Y.Z, or X.Y.ZvW for a beta', () => {
  assert.deepEqual(parseVersion('1.2.3v4'), { full: '1.2.3v4', stable: '1.2.3', build: 4 });
  assert.deepEqual(parseVersion('1.2.3'), { full: '1.2.3', stable: '1.2.3', build: null });
  for (const bad of ['1.2v1', '1.2.3v0', '1.2.3v', '1.2.3v4-beta', 'v1.2.3', '', undefined]) {
    assert.throws(() => parseVersion(bad), String(bad));
  }
});

test('a full release never has a v number, anywhere', () => {
  const mod = { ...props, mod_id: 'example_mod' };
  const tag = tagFor('stable', parseVersion('1.2.3'));
  assert.equal(tag, 'v1.2.3');
  assert.equal(versionInside(tag), '1.2.3');
  assert.equal(releaseTitle(mod, tag), 'ExampleMod-1.20.1-1.2.3');
  for (const loader of ['forge', 'neoforge', 'fabric']) {
    assert.equal(jarName(mod, loader, tag), `ExampleMod-${loader}-1.20.1-1.2.3.jar`);
    assert.equal(packageFor(mod, loader, tag).version, '1.2.3');
  }
  assert.equal(versionInside('v1.2.3v4-beta'), '1.2.3-beta.4');
  for (const bad of ['v1.2.3v4', 'v1.2.3-beta', '1.2.3', 'v1.2']) assert.throws(() => versionInside(bad), bad);
});

test('the version inside a jar is read for every loader', () => {
  assert.equal(readModVersion('loaderVersion = "[47,)"\n[[mods]]\nmodId = "a"\nversion = "1.2.3"\n[[dependencies.a]]\nversionRange = "[1,)"\n'), '1.2.3');
  assert.equal(readModVersion('{"schemaVersion":1,"version":"1.2.3-beta.4"}'), '1.2.3-beta.4');
  assert.equal(readModVersion('modId = "a"\n'), null);
});

test('jars and releases are named mod-loader-minecraft-version', () => {
  assert.equal(jarName(props, 'neoforge', 'v1.2.3v4-beta'), 'ExampleMod-neoforge-1.20.1-1.2.3v4-beta.jar');
  assert.equal(jarName(props, 'fabric', 'v1.2.3'), 'ExampleMod-fabric-1.20.1-1.2.3.jar');
  assert.equal(releaseTitle(props, 'v1.2.3'), 'ExampleMod-1.20.1-1.2.3');
});

test('packages have a name for each loader and hold the tested jar', () => {
  const mod = { mod_id: 'example_mod', minecraft_version: '1.20.1' };
  const target = packageFor(mod, 'neoforge', 'v1.2.3v4-beta');
  assert.deepEqual(target, { group: 'example-mod', artifact: 'neoforge-1.20.1', version: '1.2.3v4-beta' });
  assert.equal(packageFor(mod, 'fabric', 'v1.2.3').version, '1.2.3');
  const args = deployArgs(target, 'jars/a.jar', 'https://maven.pkg.github.com/a/b', 'settings.xml');
  for (const part of ['-Dfile=jars/a.jar', '-DartifactId=neoforge-1.20.1', '-Dversion=1.2.3v4-beta',
    '-DrepositoryId=github', '-Durl=https://maven.pkg.github.com/a/b']) assert.ok(args.includes(part), part);
});

test('a beta is released once, and not after its full release', () => {
  assert.deepEqual(plan('beta', '1.0.0v2', ['v1.0.0v1-beta']), { release: true, tag: 'v1.0.0v2-beta' });
  assert.equal(plan('beta', '1.0.0v2', ['v1.0.0v2-beta', 'v1.0.0']).release, false);
  assert.throws(() => plan('beta', '1.0.0v3', ['v1.0.0v2-beta', 'v1.0.0']), /already a full release/);
});

test('a beta version can never be released from main', () => {
  for (const version of ['1.0.0v1', '1.0.0v12', '2.3.4v1']) {
    for (const tags of [[], ['v1.0.0v1-beta'], ['v1.0.0']]) {
      assert.throws(() => plan('stable', version, tags), /beta version, and main only takes full versions/, version);
    }
    assert.throws(() => tagFor('stable', parseVersion(version)), /main only takes full versions/);
  }
});

test('a full version is released from main, once', () => {
  assert.deepEqual(plan('stable', '1.0.0', ['v1.0.0v1-beta']), { release: true, tag: 'v1.0.0' });
  assert.deepEqual(plan('stable', '1.0.1', ['v1.0.0']), { release: true, tag: 'v1.0.1' });
  assert.equal(plan('stable', '1.0.0', ['v1.0.0']).release, false);
});

test('a full version on beta releases nothing until it reaches main', () => {
  assert.equal(plan('beta', '1.0.0', ['v1.0.0v1-beta']).release, false);
  assert.throws(() => tagFor('beta', parseVersion('1.0.0')), /A beta needs/);
});

test('a new project releases nothing before a version is chosen', () => {
  for (const channel of ['beta', 'stable']) assert.equal(plan(channel, '0.0.0', []).release, false);
});

test('the previous release is picked by version, not by text', () => {
  const tags = ['v1.9.0', 'v1.10.0', 'v1.10.1v9-beta', 'v1.10.1v10-beta', 'other', 'v1'];
  assert.equal(previousTag(tags, 'v1.10.1v11-beta', 'beta'), 'v1.10.1v10-beta');
  assert.equal(previousTag(tags, 'v1.10.1', 'stable'), 'v1.10.0');
  assert.equal(previousTag([], 'v0.1.0', 'stable'), null);
});

test('issues are sorted into solved and reported', () => {
  const issue = (number, extra) => ({ number, state: 'open', created_at: '2026-01-01T00:00:00Z', ...extra });
  const closed = { state: 'closed', closed_at: '2026-03-01T00:00:00Z' };
  const { solved, reported } = sortIssues([
    issue(9, { created_at: '2026-02-20T00:00:00Z' }),
    issue(1, { ...closed, state_reason: 'completed' }),
    issue(2, { ...closed, state_reason: 'not_planned' }),
    issue(3, { ...closed, state_reason: 'completed', pull_request: {} }),
    issue(4), // Mentioned as fixed in a commit, but GitHub only closes it once that reaches main
    issue(5, { ...closed, state_reason: 'completed', closed_at: '2026-01-15T00:00:00Z' }),
  ], '2026-02-01T00:00:00Z', [4]);
  assert.deepEqual(solved.map(i => i.number), [1, 4]);
  assert.deepEqual(reported.map(i => i.number), [9]);
});

test('fixed issues are read from commit messages', () => {
  assert.deepEqual(fixedIssues('Fixes #12\n\ncloses: #3, resolved #12. See #99, prefix #5'), [12, 3]);
});

test('the changelog section stops at the next version', () => {
  const text = '# Changelog\n\n## 1.1.0\n\n<!-- hint -->\n- New\n\n### Fixed\n- Bug\n\n## 1.0.0\n- Old\n';
  assert.equal(changelogSection(text, '1.1.0'), '- New\n\n### Fixed\n- Bug');
  assert.equal(changelogSection(text, '1.0.0'), '- Old');
  assert.equal(changelogSection(text, '1.1'), '');
});

test('issue titles cannot add mentions, links or formatting', () => {
  assert.equal(plainText('@you [x](http://a) \n<b>'), '@\u200byou \\[x\\](http://a) \\<b\\>');
});

test('the release page has downloads, changes, issues and links', () => {
  const issue = { number: 7, title: 'Crash', html_url: 'https://github.com/a/b/issues/7', state: 'open' };
  const base = { props, changelog: '', commits: ['Add bears'], repoUrl: 'https://github.com/a/b', runUrl: 'https://github.com/a/b/actions/runs/1' };
  const beta = buildNotes({ ...base, channel: 'beta', tag: 'v1.0.0v2-beta', previous: 'v1.0.0v1-beta', solved: [issue], reported: [issue] });
  for (const part of [
    'This is a beta',
    '(https://github.com/a/b/releases/download/v1.0.0v2-beta/ExampleMod-forge-1.20.1-1.0.0v2-beta.jar)',
    'ExampleMod-neoforge-', 'ExampleMod-fabric-', '- Add bears', '- [#7](https://github.com/a/b/issues/7) Crash (solved)',
    'compare/v1.0.0v1-beta...v1.0.0v2-beta', 'issues/new/choose', 'actions/runs/1', '[Modrinth](https://modrinth.com/mod/example)',
  ]) assert.ok(beta.includes(part), part);
  assert.ok(!beta.includes('CurseForge'), 'an empty link must be left out');

  const first = buildNotes({ ...base, channel: 'stable', tag: 'v1.0.0', previous: null, changelog: '- Written by hand', solved: [], reported: [] });
  assert.ok(!first.includes('This is a beta'));
  assert.ok(first.includes('- Written by hand') && !first.includes('Add bears'));
  assert.ok(first.includes('None so far.'));
});

test('properties are read without comments', () => {
  assert.deepEqual(readProperties('# a=b\nx=1\nurl=https://a?b=c\nempty=\n'), { x: '1', url: 'https://a?b=c', empty: '' });
});
