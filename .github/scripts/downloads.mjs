// Adds the mod's total CurseForge downloads to a CSV file, for a chart of downloads over time.
//
//   node downloads.mjs <file.csv>
//
// Needs CURSEFORGE_PROJECT_ID. CurseForge only gives the current total, so the history has to be collected as it happens.
// The total comes from cfwidget.com, which reads CurseForge about once an hour and needs no key.
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

export const HEADER = 'time_utc,downloads';

/** 2026-12-29T16:36:55Z, without the milliseconds */
const stamp = date => date.toISOString().replace(/\.\d+Z$/, 'Z');

/**
 * The time and total in one cfwidget answer. The time is when cfwidget read CurseForge, from the Last-Modified header,
 * because the answer can be up to an hour old.
 */
export function readingFrom(body, lastModified, now = new Date()) {
  const total = body?.downloads?.total;
  if (!Number.isInteger(total) || total < 0) throw new Error('The answer has no download total');
  const measured = new Date(lastModified ?? NaN);
  return { time: stamp(Number.isNaN(measured.getTime()) ? now : measured), total };
}

/** The CSV with the reading added. It stays the same if that reading, or a newer one, is already there. */
export function addReading(csv, { time, total }) {
  const lines = csv.replace(/\r\n/g, '\n').trim().split('\n').filter(Boolean);
  if (!lines.length) lines.push(HEADER);
  if (lines[0] !== HEADER) throw new Error(`The file must start with "${HEADER}"`);
  const last = lines.length > 1 ? lines.at(-1).split(',')[0] : '';
  // These times all have the same format, so comparing them as text puts them in order
  if (time > last) lines.push(`${time},${total}`);
  return lines.join('\n') + '\n';
}

/** Hours since the last reading, or 0 for a file without any */
export function hoursSinceLast(csv, now = new Date()) {
  const last = csv.trim().split(/\r?\n/).slice(1).at(-1)?.split(',')[0];
  return last ? (now - new Date(last)) / 3_600_000 : 0;
}

async function fetchReading(projectId) {
  const response = await fetch(`https://api.cfwidget.com/${projectId}`, { signal: AbortSignal.timeout(20_000) });
  // 202 means that cfwidget is still collecting the project
  if (response.status !== 200) throw new Error(`cfwidget answered ${response.status}`);
  return readingFrom(await response.json(), response.headers.get('last-modified'));
}

async function main([file]) {
  const projectId = process.env.CURSEFORGE_PROJECT_ID;
  if (!file || !/^\d+$/.test(projectId ?? '')) throw new Error('Usage: CURSEFORGE_PROJECT_ID=123 node downloads.mjs <file.csv>');
  const before = existsSync(file) ? readFileSync(file, 'utf8') : '';
  let reading;
  for (let attempt = 1; !reading; attempt++) {
    try {
      reading = await fetchReading(projectId);
    } catch (error) {
      if (attempt < 3) {
        await new Promise(resolve => setTimeout(resolve, 10_000));
        continue;
      }
      // One missed hour is only a gap in the chart. GitHub emails about failed runs, so fail only after a whole day
      if (hoursSinceLast(before) > 24) throw new Error(`No reading for over a day: ${error.message}`);
      console.log(`::warning::No reading this time: ${error.message}`);
      return;
    }
  }
  const after = addReading(before, reading);
  if (after !== before) writeFileSync(file, after);
  console.log(`${reading.total} downloads at ${reading.time}${after === before ? ', already in the file' : ''}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main(process.argv.slice(2)).catch(error => {
    console.error(`::error::${error.message}`);
    process.exit(1);
  });
}
