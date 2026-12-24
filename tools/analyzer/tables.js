/* CSV tables in and out for the emulator: header line with DDS column names, no quoting. */
'use strict';
const fs = require('fs'), path = require('path'), { Machine, reportDds, read, type } = require('./run.js');
const readCsv = f => { const [h, ...l] = fs.readFileSync(f, 'utf8').replace(/\r/g, '').split('\n').filter((x, i, a) => i < a.length - 1 || x); const c = h.split(','); return l.map(x => { const v = x.split(','); if (v.length !== c.length) throw Error(f + ': wrong number of columns in ' + x); return Object.fromEntries(c.map((k, i) => [k, v[i]])); }); };
function runPrograms(R, steps, inDir, outDir, jobDate) {
  const src = new Map([...R.G.progs].map(([n, g]) => [n, g.src])), tables = new Map();
  for (const f of fs.readdirSync(inDir)) { const n = f.replace(/\.csv$/, ''); if (/\.csv$/.test(f) && R.D.tables.has(n)) tables.set(n, readCsv(path.join(inDir, f))); }
  const m = new Machine(src, R.D, tables, jobDate, reportDds(R.extra));
  for (const [n, a] of steps) { const e = R.G.progs.get(n).P.entry; m.call(n, a.map((x, i) => read(x, type(e[i].type)))); }
  for (const n of tables.keys()) { const c = [...R.D.tables.get(n).fields.keys()]; fs.writeFileSync(path.join(outDir, n + '.csv'), [c.join(','), ...m.rows(n).map(r => c.map(k => r[k]).join(','))].join('\n') + '\n'); }
  if (m.spool.length) fs.writeFileSync(path.join(outDir, 'SPOOL.json'), JSON.stringify(m.spool, null, 1));
  return m;
}
module.exports = { runPrograms, readCsv };
