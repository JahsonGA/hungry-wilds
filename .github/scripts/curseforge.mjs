// Uploads one loader's jar from a GitHub release to CurseForge, with the changes from that release page.
//
//   node curseforge.mjs <tag> <loader>             uploads the jar from the folder "jars"
//   node curseforge.mjs <tag> <loader> --dry-run   prints what would be sent, without sending it
//
// Needs CURSEFORGE_PROJECT_ID and CURSEFORGE_TOKEN. With neither set, it does nothing, so the mod can be released
// on GitHub before it has a CurseForge page.
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';
import { LOADERS, jarName, readProperties } from './release.mjs';

/** The release page from "Changes" up to "Links". The download table stays out: CurseForge forbids links to files elsewhere. */
export function changelogFrom(releasePage) {
  const text = releasePage.replace(/\r\n/g, '\n');
  const start = text.indexOf('## Changes\n');
  if (start < 0) throw new Error('The release page has no "## Changes" section');
  const end = text.indexOf('\n## Links\n', start);
  return text.slice(start, end < 0 ? undefined : end).trim();
}

const list = value => (value ?? '').split(',').map(item => item.trim()).filter(Boolean);

/** Everything CurseForge wants to know about a file. The field names are CurseForge's own. */
export function metadataFor(props, loader, tag, changelog) {
  const loaderName = LOADERS.find(([id]) => id === loader)?.[1];
  if (!loaderName) throw new Error(`Unknown mod loader "${loader}"`);
  const relation = type => slug => ({ slug, type });
  const projects = [
    ...list(props[`curseforge_requires_${loader}`]).map(relation('requiredDependency')),
    ...list(props.curseforge_optional).map(relation('optionalDependency')),
  ];
  return {
    changelog,
    changelogType: 'markdown',
    displayName: jarName(props, loader, tag),
    gameVersionNames: [props.minecraft_version, loaderName, `Java ${props.java_version}`, 'Client', 'Server'],
    releaseType: tag.endsWith('-beta') ? 'beta' : 'release',
    ...(projects.length ? { relations: { projects } } : {}),
  };
}

/** Whether to upload. Half a setup is a mistake worth stopping for, but none at all just means "not yet". */
export function isSetUp(projectId, token) {
  if (!projectId && !token) return false;
  if (!projectId) throw new Error('CURSEFORGE_TOKEN is set, but the variable CURSEFORGE_PROJECT_ID is missing');
  if (!token) throw new Error('CURSEFORGE_PROJECT_ID is set, but the secret CURSEFORGE_TOKEN is missing');
  if (!/^\d+$/.test(projectId)) throw new Error('CURSEFORGE_PROJECT_ID must be the number from the project page');
  return true;
}

async function main([tag, loader, option]) {
  if (!/^v\d+\.\d+\.\d+(v\d+-beta)?$/.test(tag ?? '')) throw new Error(`"${tag}" is not a release tag, such as v1.2.3`);
  const projectId = process.env.CURSEFORGE_PROJECT_ID?.trim();
  const token = process.env.CURSEFORGE_TOKEN?.trim();
  const dryRun = option === '--dry-run';
  if (!dryRun && !isSetUp(projectId, token)) {
    console.log('::notice::Not uploaded to CurseForge: CURSEFORGE_PROJECT_ID and CURSEFORGE_TOKEN are not set yet');
    return;
  }

  const props = readProperties(readFileSync('gradle.properties', 'utf8'));
  const repo = process.env.GITHUB_REPOSITORY ?? props.repo_url.replace('https://github.com/', '');
  const page = execFileSync('gh', ['release', 'view', tag, '--repo', repo, '--json', 'body', '--jq', '.body'], { encoding: 'utf8' });
  const metadata = metadataFor(props, loader, tag, changelogFrom(page));
  if (dryRun) return console.log(JSON.stringify(metadata, null, 2));

  const jar = metadata.displayName;
  const form = new FormData();
  form.set('metadata', JSON.stringify(metadata));
  form.set('file', new Blob([readFileSync(`jars/${jar}`)], { type: 'application/java-archive' }), jar);
  const site = process.env.CURSEFORGE_URL ?? 'https://minecraft.curseforge.com';
  const response = await fetch(`${site}/api/projects/${projectId}/upload-file`, {
    method: 'POST', headers: { 'X-Api-Token': token }, body: form,
  });
  const answer = await response.text();
  if (!response.ok) throw new Error(`CurseForge refused ${jar} (${response.status}): ${answer.slice(0, 1000)}`);
  console.log(`Uploaded ${jar} to CurseForge as a ${metadata.releaseType}: ${answer}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main(process.argv.slice(2)).catch(error => {
    console.log(`::error::${error.message}`);
    process.exitCode = 1;
  });
}
