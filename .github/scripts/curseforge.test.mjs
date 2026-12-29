// Run with: node --test .github/scripts/*.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { changelogFrom, isSetUp, metadataFor } from './curseforge.mjs';
import { buildNotes } from './release.mjs';

const props = {
  mod_name: 'Example Mod', minecraft_version: '1.20.1', java_version: '17',
  curseforge_requires_fabric: 'fabric-api', curseforge_optional: 'one, two',
};

test('the changelog is taken from the real release page, without the downloads', () => {
  const issue = { number: 7, title: 'Crash', html_url: 'https://github.com/a/b/issues/7', state: 'open' };
  const page = buildNotes({
    channel: 'beta', props, tag: 'v1.0.0v2-beta', previous: null, changelog: '- Bears', commits: [],
    solved: [issue], reported: [], repoUrl: 'https://github.com/a/b', runUrl: 'https://github.com/a/b/actions',
  });
  const text = changelogFrom(page);
  assert.ok(text.startsWith('## Changes') && text.includes('- Bears') && text.includes('Crash'));
  assert.ok(!text.includes('/releases/download/') && !text.includes('## Links'));
  assert.equal(changelogFrom(page.replace(/\n/g, '\r\n')), text);
  assert.throws(() => changelogFrom('nothing here'), /Changes/);
});

test('each file says which loader, Minecraft version and kind of release it is', () => {
  const beta = metadataFor(props, 'neoforge', 'v1.0.0v2-beta', 'x');
  assert.deepEqual(beta.gameVersionNames, ['1.20.1', 'NeoForge', 'Java 17', 'Client', 'Server']);
  assert.equal(beta.releaseType, 'beta');
  assert.equal(beta.displayName, 'ExampleMod-neoforge-1.20.1-1.0.0v2-beta.jar');
  assert.equal(metadataFor(props, 'forge', 'v1.0.0', 'x').releaseType, 'release');
  assert.throws(() => metadataFor(props, 'quilt', 'v1.0.0', 'x'), /Unknown mod loader/);
});

test('only Fabric requires Fabric API', () => {
  const slugs = (loader, type) => metadataFor(props, loader, 'v1.0.0', 'x').relations.projects.filter(p => p.type === type).map(p => p.slug);
  assert.deepEqual(slugs('fabric', 'requiredDependency'), ['fabric-api']);
  assert.deepEqual(slugs('forge', 'requiredDependency'), []);
  assert.deepEqual(slugs('forge', 'optionalDependency'), ['one', 'two']);
  assert.equal(metadataFor({ ...props, curseforge_optional: '' }, 'forge', 'v1.0.0', 'x').relations, undefined);
});

test('no setup means skip, half a setup is an error', () => {
  assert.equal(isSetUp('', undefined), false);
  assert.equal(isSetUp('123', 'token'), true);
  assert.throws(() => isSetUp('123', ''), /CURSEFORGE_TOKEN is missing/);
  assert.throws(() => isSetUp('', 'token'), /CURSEFORGE_PROJECT_ID is missing/);
  assert.throws(() => isSetUp('hungry-wilds', 'token'), /must be the number/);
});
