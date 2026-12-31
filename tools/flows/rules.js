'use strict';
/* The rules of every flow or set that has them, with their RPG lines, for the Rules tab of the dashboard */
const fs = require('fs'), path = require('path'), ROOT = process.cwd(), json = f => fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : null;
exports.collect = (R, M) => {
  const base = path.join(ROOT, 'migration'), sets = json(path.join(base, 'sets.json')).sets, out = [];
  for (const key of fs.readdirSync(base).sort()) {
    const at = f => path.join(base, key, f), rules = json(at('rules.json')); if (!rules) continue;
    const dec = json(at('decisions.json')) || {}, sug = json(at('suggestions.json')) || {}, ap = json(at('approvals.json')) || {}, flow = M.flows.find(f => f.id === key), src = {};
    for (const r of rules) { const L = (R.G.progs.get(r.program) || { P: { lines: [] } }).P.lines, s = src[r.program] = src[r.program] || {}; for (const n of r.lines) for (const k of [n - 1, n, n + 1]) if (L[k - 1] !== undefined) s[k] = L[k - 1]; }
    const md = f => fs.existsSync(at(f)) ? fs.readFileSync(at(f), 'utf8') : '', open = (/## Not proven\n([\s\S]*?)(\n## |$)/.exec(md('review.md')) || [])[1] || '';
    const results = json(at('results.json')), tokens = json(at('tokens.json')), accepted = ap.result ? { by: ap.result.by, on: ap.result.on } : null;
    out.push({ key, title: sets[key] ? sets[key].title : flow ? flow.title : key, approved: ap.rules ? { by: ap.rules.by, on: ap.rules.on } : null, src, results, tokens, accepted, reviewed: !!md('review.md'), open: open.split('\n').filter(l => l.startsWith('- ')).map(l => l.slice(2)), rules: rules.map(r => ({ id: r.id, program: r.program, lines: r.lines, title: r.title, when: r.when, then: r.then, kind: r.kind, question: r.question || '', decision: dec[r.id] || null, suggestion: sug[r.id] || null })) });
  }
  return out;
};
