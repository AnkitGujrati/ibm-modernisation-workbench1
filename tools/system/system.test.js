'use strict';
const test = require('node:test'), assert = require('assert'), fs = require('fs'), os = require('os'), path = require('path'); process.chdir(path.join(__dirname, '..', '..'));
const { build, readUsage } = require('./model.js'), key = require('../token-test/answers.json'), M = build(), sort = l => [...l].sort();
test('calls, tables and starters match the answers read from the source by hand', () => {
  for (const s of Object.values(key)) for (const [n, w] of Object.entries(s)) { const x = M.items[n], T = Object.entries(x.tables);
    assert.deepStrictEqual(sort(Object.keys(x.calls)), sort(w.calls), n + ' calls'); assert.deepStrictEqual(sort(T.filter(([, a]) => a.read).map(([t]) => t)), sort(w.reads), n + ' reads');
    assert.deepStrictEqual(Object.fromEntries(T.map(([t, a]) => [t, sort(Object.keys(a).filter(k => k !== 'read'))]).filter(([, a]) => a.length).sort()), Object.fromEntries(Object.entries(w.changes).map(([t, a]) => [t, sort(a)]).sort()), n + ' changes');
    assert.deepStrictEqual(sort(Object.values(M.items).filter(y => y.kind !== 'job' && y.kind !== 'command' && y.calls && y.calls[n]).map(y => y.name)), sort(w.startedBy), n + ' started by'); }
});
test('jobs, commands, data area and trigger', () => {
  const j = M.items['JOB APPAY']; assert.deepStrictEqual([j.starts, j.day, j.time, j.line], ['APPAYC', '*FRI', '18:00', 9]); assert.strictEqual(M.items.TRFSTK.starts, 'TRFSTKC'); assert.strictEqual(M.items.APCASH.kind, 'data area'); assert.deepStrictEqual(M.items.APPAYC.areas, { APCASH: [6] }); assert.deepStrictEqual([M.items.ITMPRCTRG.on, M.items.ITMPRCTRG.writes], ['ITEMMAST', ['PRCHIST']]);
});
test('usage export', () => {
  const f = path.join(os.tmpdir(), 'usage-' + process.pid + '.csv'); fs.writeFileSync(f, 'OBJECT,TYPE,LAST_USED,DAYS_USED\nITMMNT,*PGM,2026-12-01,210\nVNDLST,*PGM,,0\n');
  try { const u = readUsage(f); assert.deepStrictEqual(u['PGM ITMMNT'], { last: '2026-12-01', days: 210 }); const m = build({ usageFile: f }); assert.strictEqual(m.items.ITMMNT.use.days, 210); assert.strictEqual(m.items.POCRT.use.missing, true); } finally { fs.unlinkSync(f); }
  assert.strictEqual(build({ usageFile: '/none' }).items.ITMMNT.use, null);
});
