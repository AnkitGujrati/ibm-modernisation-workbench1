'use strict';
/* node tools/token-test/grade.js <folder with <set>-with.json and <set>-without.json>
   Compares the answers with answers.json, which was read from the source by hand. "refuses" is a matter of judgement and is not scored. */
const fs = require('fs'), path = require('path'), key = require('./answers.json');
const flat = a => { const s = new Set(); for (const k of ['calls', 'reads', 'startedBy']) for (const x of a[k] || []) s.add(k + ' ' + String(x).toUpperCase()); for (const [t, l] of Object.entries(a.changes || {})) for (const x of l) s.add('changes ' + t.toUpperCase() + ' ' + x); return s; };
/* a command object that starts the CL program is also a fair answer for startedBy, so it is not counted as wrong */
const COMMAND = /^startedBy (TRFSTK|CHGITMPRC|RCVPO)$/;
function grade(set, answer) {
  let right = 0, total = 0; const wrong = [];
  for (const [p, want] of Object.entries(key[set])) { const w = flat(want), g = flat(answer[p] || {}); for (const x of w) { total++; if (g.has(x)) right++; else wrong.push(p + ' missing: ' + x); } for (const x of g) if (!w.has(x) && !COMMAND.test(x)) wrong.push(p + ' extra: ' + x); }
  return { right, total, extra: wrong.filter(x => / extra: /.test(x)).length, wrong };
}
if (require.main === module) for (const set of Object.keys(key)) for (const side of ['with', 'without']) { const f = path.join(process.argv[2] || '.', set + '-' + side + '.json'); if (fs.existsSync(f)) { const r = grade(set, JSON.parse(fs.readFileSync(f, 'utf8'))); console.log(set, side, r.right + ' of ' + r.total + ' right,', r.extra, 'extra', r.wrong); } }
module.exports = { grade };
