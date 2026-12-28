#!/usr/bin/env node
/* The migration dashboard: every rule of a set, tested through the RPG source and through the Java side by side.
     node tools/dashboard/server.js                 open http://localhost:4173 and test there
     node tools/dashboard/server.js check <set>     the same in the terminal; ends with RESULT: PASS or FAIL
     node tools/dashboard/server.js export <set>    writes migration/<set>/dashboard.html, a page with the results that opens anywhere
     node tools/dashboard/server.js export all      writes migration/dashboard.html with every set, to publish as one web page
   Needs Node 18 and a Java 17 JDK; Maven only for the button that runs the Java tests. */
'use strict';
const http = require('http'), fs = require('fs'), path = require('path'), { Engine, sets, ROOT } = require('./engine.js'), { build } = require('../system/model.js');
const safe = x => JSON.stringify(x).replace(/</g, '\\u003c'), part = f => fs.readFileSync(path.join(__dirname, '../system', f), 'utf8');
/* the page of all sets and the live page also hold the original system: the tab "Ask the system" */
const page = (data, system) => fs.readFileSync(path.join(__dirname, 'page.html'), 'utf8').replace('/*DATA*/null', () => safe(data)).replace('/*SYSTEM*/null', () => system ? safe(system) : 'null').replace('/*ANSWER*/', () => system ? part('answer.js') : '').replace('/*VIEW*/', () => system ? part('view.js') : 'const drawSystem = () => {};');
const withEngine = async (set, f) => { const e = new Engine(set); try { e.compile(); return await f(e); } finally { e.close(); } };
const passes = d => !d.rules.some(r => r.status === 'different' || /^NO SCENARIO/.test(r.reason) || /^change/.test(r.decision) && r.status === 'same') && !d.random.different.length && !(d.junit && d.junit.failed);
const seed = () => Math.floor(Date.now() / 1000) % 100000;

function serve(port) {
  /* the compiled Java is kept until a source file changes */
  const kept = new Map(), stamp = d => fs.readdirSync(d, { withFileTypes: true }).map(f => { const p = path.join(d, f.name); if (f.isDirectory()) return stamp(p); const s = fs.statSync(p); return p + s.mtimeMs + '/' + s.size; }).join('|');
  const using = async (set, f) => { if (!sets().includes(set)) throw Error('no scenarios for set ' + set); const now = stamp(path.join(ROOT, 'java', set, 'src/main/java')), old = kept.get(set); if (!old || old.now !== now) { if (old) { old.e.close(); kept.delete(set); } const e = new Engine(set); try { e.compile(); } catch (x) { e.close(); throw x; } kept.set(set, { now, e }); } return f(kept.get(set).e); };
  const stop = () => { for (const k of kept.values()) k.e.close(); process.exit(0); }; process.on('SIGINT', stop); process.on('SIGTERM', stop);
  let busy = Promise.resolve(); const queue = f => { const p = busy.then(f); busy = p.catch(() => {}); return p; };
  const api = {
    sets: () => sets(), all: b => using(b.set, e => e.full(b.runs, b.seed)), random: b => using(b.set, e => e.random(b.runs, seed())), junit: b => using(b.set, async e => { await e.runJunit(); return true; }),
    scenarios: b => using(b.set, e => { const l = e.mod.scenarios.filter(x => (b.ids || []).includes(x.id)); if (!l.length) throw Error('no such test'); return e.runAll(l); }),
    form: b => using(b.set, e => { const f = (e.mod.forms || []).find(x => x.id === b.form); if (!f) throw Error('no form ' + b.form); const v = {}; for (const [n, label, first] of f.fields) { v[n] = String((b.values || {})[n] ?? first).trim(); if (v[n].length > 30 || /[,;\t\r\n|=]/.test(v[n])) throw Error(label + ': at most 30 characters, without , ; | or ='); } return e.run({ id: 'yours', rules: [], ...f.build(v) }); })
  };
  const s = http.createServer((q, r) => {
    const send = (c, t, b) => { r.writeHead(c, { 'content-type': t, 'cache-control': 'no-store', 'x-content-type-options': 'nosniff' }); r.end(b); };
    /* only pages from this computer may ask it to run something */
    if (!/^(localhost|127\.0\.0\.1):\d+$/.test(q.headers.host || '')) return send(403, 'text/plain', 'open this page as localhost');
    if (q.method === 'GET' && q.url === '/') return send(200, 'text/html; charset=utf-8', page(null, build()));
    const n = q.url.replace(/^\/api\//, ''); if (q.method !== 'POST' || !Object.hasOwn(api, n) || !/^application\/json/.test(q.headers['content-type'] || '')) return send(404, 'text/plain', 'not found');
    let t = ''; q.on('data', x => { t += x; if (t.length > 1e5) q.destroy(); }); q.on('end', () => queue(async () => { const b = JSON.parse(t || '{}'); b.runs = Math.max(1, Math.min(300, +b.runs || 40)); b.seed = +b.seed || 1; return api[n](b); }).then(x => send(200, 'application/json', JSON.stringify(x)), e => send(400, 'application/json', JSON.stringify({ error: e.message }))));
  });
  s.listen(port, '127.0.0.1', () => console.log('Dashboard: http://localhost:' + port + '   (Ctrl+C stops it)')); s.on('error', e => { console.error(e.code === 'EADDRINUSE' ? 'port ' + port + ' is in use; set PORT to another number' : e.message); process.exit(1); });
}
async function main([cmd, set, runs, sd]) {
  if (!cmd) return serve(+process.env.PORT || 4173); if (!['check', 'export'].includes(cmd) || !set) { console.error('use: server.js [check|export <set> [random runs] [seed]]'); process.exitCode = 2; return; }
  if (cmd === 'export' && set === 'all') { const l = []; for (const s of sets()) l.push(await withEngine(s, e => e.full(+runs || 40, +sd || 1))); const f = path.join(ROOT, 'migration', 'dashboard.html'), ok = l.every(passes); fs.writeFileSync(f, page(l, build())); console.log('wrote ' + path.relative(ROOT, f) + ' with ' + l.map(d => d.set).join(', ')); console.log(ok ? 'RESULT: PASS' : 'RESULT: FAIL'); process.exitCode = ok ? 0 : 1; return; }
  const d = await withEngine(set, e => e.full(+runs || 40, +sd || 1)), n = k => d.rules.filter(r => r.status === k).length;
  for (const r of d.rules) if (r.status === 'different' || /^NO SCENARIO/.test(r.reason) || /^change/.test(r.decision) && r.status === 'same') console.log('PROBLEM ' + r.id + ' ' + (r.reason || (r.status === 'same' ? 'approved as a change, but no scenario shows it' : d.scenarios.filter(s => s.verdict === 'different' && s.rules.includes(r.id)).map(s => s.title + ': ' + s.note).join('; '))));
  for (const x of d.random.different.slice(0, 3)) console.log('PROBLEM ' + x.id + ' ' + x.note + ' ' + JSON.stringify(x.input));
  console.log(d.rules.length + ' rules: ' + n('same') + ' the same, ' + n('changed') + ' changed as approved, ' + n('different') + ' different, ' + n('none') + ' not compared (' + d.rules.filter(r => r.status === 'none').map(r => r.id).join(', ') + ')');
  console.log(d.scenarios.length + ' scenarios; ' + d.random.runs + ' random tests, ' + d.random.compared + ' lines compared, ' + d.random.different.length + ' different' + (d.junit ? '; Java tests ' + d.junit.passed + ' passed, ' + d.junit.failed + ' failed, ' + d.junit.skipped + ' skipped' : ''));
  if (cmd === 'export') { const f = path.join(ROOT, 'migration', set, 'dashboard.html'); fs.writeFileSync(f, page(d)); console.log('wrote ' + path.relative(ROOT, f)); }
  console.log(passes(d) ? 'RESULT: PASS' : 'RESULT: FAIL'); process.exitCode = passes(d) ? 0 : 1;
}
if (require.main === module) main(process.argv.slice(2)).catch(e => { console.error(e.message); process.exitCode = 1; });
module.exports = { passes };
