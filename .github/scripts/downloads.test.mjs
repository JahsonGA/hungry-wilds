import assert from 'node:assert/strict';
import { test } from 'node:test';
import { HEADER, addReading, hoursSinceLast, readingFrom } from './downloads.mjs';

const body = total => ({ downloads: { monthly: 0, total } });

test('a reading has the time CurseForge was read, not the time of the run', () => {
  const now = new Date('2026-12-29T17:00:56.325Z');
  assert.deepEqual(readingFrom(body(72), 'Tue, 29 Dec 2026 16:36:55 GMT', now), { time: '2026-12-29T16:36:55Z', total: 72 });
  assert.equal(readingFrom(body(72), null, now).time, '2026-12-29T17:00:56Z');
});

test('an answer without a total is refused, so it is never saved as 0', () => {
  for (const bad of [{}, null, body(undefined), body('72'), body(-1)]) assert.throws(() => readingFrom(bad, null), /no download total/);
  assert.equal(readingFrom(body(0), null).total, 0);
});

test('readings are added in order, and the same one only once', () => {
  const first = addReading('', { time: '2026-12-29T16:36:55Z', total: 72 });
  assert.equal(first, `${HEADER}\n2026-12-29T16:36:55Z,72\n`);
  assert.equal(addReading(first, { time: '2026-12-29T16:36:55Z', total: 72 }), first);
  assert.equal(addReading(first, { time: '2026-12-29T15:00:00Z', total: 60 }), first);
  // An hour without downloads still counts, so the chart shows it
  assert.equal(addReading(first, { time: '2026-12-29T17:37:00Z', total: 72 }), `${first}2026-12-29T17:37:00Z,72\n`);
});

test('a file that is something else is left alone', () => {
  assert.throws(() => addReading('name,size\na,1\n', { time: '2026-12-29T16:36:55Z', total: 72 }), /must start with/);
});

test('the time since the last reading', () => {
  const csv = `${HEADER}\n2026-12-28T12:00:00Z,1\n2026-12-29T12:00:00Z,72\n`;
  assert.equal(hoursSinceLast(csv, new Date('2026-12-30T13:00:00Z')), 25);
  assert.equal(hoursSinceLast(''), 0);
  assert.equal(hoursSinceLast(`${HEADER}\n`), 0);
});
