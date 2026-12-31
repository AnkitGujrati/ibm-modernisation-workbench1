'use strict';
/* Reverse engineering from the outside in: every place where a person or a job starts something, followed through the calls to the tables it changes.
   One such path is a flow. A person chooses which flow is migrated first; see page.js for the dashboard. */
const fs = require('fs'), path = require('path');
const ROOT = process.cwd(), ORDER = path.join(ROOT, 'migration/flow-approvals.json'), json = f => JSON.parse(fs.readFileSync(f, 'utf8')), uniq = a => [...new Set(a)];
const cont = src => src.replace(/\+\s*\r?\n\s*/g, ' ').split(/\r?\n/);
const headline = (src, name) => { for (const l of src.split(/\r?\n/).slice(0, 6)) { const m = new RegExp('\\b' + name + '\\s*[-:]\\s*(.+?)\\s*(?:\\*/)?\\s*$', 'i').exec(l); if (m) return m[1].replace(/\.$/, ''); } return ''; };

/* CL programs, commands and the job schedule: who starts which program */
function starters(extra) {
  const cl = {}, jobs = [], cmds = [];
  for (const e of extra) {
    if (/^cl/.test(e.ext)) {
      const calls = []; e.src.split(/\r?\n/).forEach((l, i) => { const m = /^\s*(?:\w+:\s*)?CALL\s+PGM\((?:\w+\/)?(\w+)\)/i.exec(l); if (m) calls.push({ name: m[1].toUpperCase(), line: i + 1 }); });
      cl[e.name] = { calls, title: headline(e.src, e.name) };
      for (const l of cont(e.src)) { const m = /ADDJOBSCDE\s+JOB\((\w+)\)\s+CMD\(CALL PGM\((?:\w+\/)?(\w+)\)/i.exec(l); if (!m) continue; const g = k => ((new RegExp('\\b' + k + '\\(([^)]*)\\)', 'i').exec(l) || [])[1] || '').replace(/\s+/g, ' ').trim(); jobs.push({ job: m[1].toUpperCase(), cl: m[2].toUpperCase(), freq: g('FRQ'), day: g('SCDDAY'), date: g('SCDDATE'), time: g('SCDTIME') }); }
    } else if (e.ext === 'cmd') { const m = /processing program:\s*(\w+)/i.exec(e.src), p = /PROMPT\('([^']+)'\)/.exec(e.src); if (m) cmds.push({ cmd: e.name, cl: m[1].toUpperCase(), title: p ? p[1] : '' }); }
  }
  return { cl, jobs, cmds };
}
const DAYS = { '*MON': 'Mon', '*TUE': 'Tue', '*WED': 'Wed', '*THU': 'Thu', '*FRI': 'Fri', '*SAT': 'Sat', '*SUN': 'Sun', '*ALL': 'every day' };
function when(j) {
  const t = /^\d{6}$/.test(j.time) ? ' at ' + j.time.slice(0, 2) + ':' + j.time.slice(2, 4) : '', d = j.day.split(' ').filter(Boolean).map(x => DAYS[x] || x);
  return (j.freq === '*MONTHLY' ? (j.date === '*MONTHSTR' ? 'first day of the month' : 'every month') : d.length > 2 && d.length === 5 && d[0] === 'Mon' ? 'Mon to Fri' : d.join(', ') || j.freq) + t;
}
/* how a program that no RPG program calls is started */
function outside(name, X) {
  const out = [], via = Object.entries(X.cl).filter(([, c]) => c.calls.some(k => k.name === name));
  for (const [c, o] of via) {
    const j = X.jobs.filter(x => x.cl === c), m = X.cmds.filter(x => x.cl === c), line = o.calls.find(k => k.name === name).line;
    for (const x of j) out.push({ how: 'job', text: 'Job ' + x.job + ', ' + when(x), from: c, line });
    for (const x of m) out.push({ how: 'command', text: 'Command ' + x.cmd + (x.title ? ' (' + x.title.toLowerCase() + ')' : ''), from: c, line });
    if (!j.length && !m.length) out.push({ how: 'person', text: 'Started by hand with ' + c, from: c, line });
  }
  return out;
}
const condition = w => { const m = /^\w*OPT\w*\s*=\s*'?(\w+)'?$/i.exec(w[0] || ''); return m ? 'option ' + m[1] : w.length ? 'when ' + w.join(' and ') : ''; };

/* programs of the IBM i that put a message on a queue or take one from it: the flow goes on in another job or another system */
const QUEUES = { QSNDDTAQ: ['sends', 'data queue'], QRCVDTAQ: ['receives', 'data queue'], MQPUT: ['sends', 'IBM MQ queue'], MQPUT1: ['sends', 'IBM MQ queue'], MQGET: ['receives', 'IBM MQ queue'] };
function messages(name, P) {
  const text = v => { const m = /^'(.*)'$/.exec(String(v || '').trim()); return m ? m[1].trim() : ''; };
  return P.calls.filter(c => c.external && QUEUES[String(c.name).toUpperCase()]).map(c => {
    const [does, kind] = QUEUES[c.name.toUpperCase()], first = String((c.params || [])[0] || ''), x = P.vars.get(first.toUpperCase());
    /* the queue name: written in the call, the start value of the field, or the only text that the program puts into it */
    const set = P.stmts.filter(s => s.op === 'EVAL' && String(s.target).toUpperCase() === first.toUpperCase()).map(s => text(s.rhs)), inz = x && (/INZ\(('.*?')\)/i.exec(x.keywords || '') || [])[1];
    return { program: name, line: c.line, does, kind: kind, queue: does && kind === 'data queue' ? text(first) || (set.length ? set.length === 1 ? set[0] : '' : text(inz)) : '' };
  });
}
/* which programs are finished: everything in a set or flow whose result a person accepted */
function finished(S, order) {
  const done = new Map(), started = new Set(), look = (key, programs) => { const d = path.join(ROOT, 'migration', key); if (!fs.existsSync(path.join(d, 'scope.md'))) return; started.add(key); const a = path.join(d, 'approvals.json'); if (fs.existsSync(a) && json(a).result) for (const p of programs) done.set(p, key); };
  for (const [k, v] of Object.entries(S.sets)) look(k, v.programs); for (const o of order) look(o.flow, o.programs);
  return { done, started };
}
const readOrder = () => fs.existsSync(ORDER) ? json(ORDER).approvals.filter(a => !a.stopped) : [];

function build(R) {
  const S = json(path.join(ROOT, 'migration/sets.json')), X = starters(R.extra), P = R.A.progs, shared = new Set(S.shared), links = n => R.G.links.filter(l => l.prog === n && !l.unreached), order = readOrder(), F = finished(S, order);
  const areaOf = n => shared.has(n) ? 'Shared helpers' : (Object.values(S.sets).find(s => s.programs.includes(n)) || {}).title || 'Other', areaKey = n => Object.keys(S.sets).find(k => S.sets[k].programs.includes(n)) || '';
  /* a menu or a batch driver only passes control on: nobody starts it for its own sake, so each thing it starts is a flow */
  const drivers = [...P.values()].filter(p => !p.callers.length && !p.w.size && p.callees.filter(c => !shared.has(c)).length >= 3).map(p => p.name), roots = new Map();
  const root = (names, start) => { const k = names[0]; if (!roots.has(k)) roots.set(k, { roots: names, starts: [] }); const r = roots.get(k); r.roots = uniq([...r.roots, ...names]); r.starts.push(...start); };
  for (const d of drivers) {
    const groups = new Map(), up = outside(d, X), P0 = P.get(d);
    for (const l of links(d)) { if (shared.has(l.name) || !P.has(l.name)) continue; const a = l.at[0], c = condition(a.when), k = /^option /.test(c) ? c : l.name; if (!groups.has(k)) groups.set(k, { names: [], c, line: a.line }); groups.get(k).names.push(l.name); }
    for (const g of groups.values()) {
      const j = up.find(u => u.how === 'job'), menu = /^option /.test(g.c);
      root(g.names, [{ how: menu ? 'menu' : j ? 'job' : 'person', text: menu ? (/^main menu/i.test(P0.title) ? 'Main menu' : 'Menu ' + d) + ', ' + g.c : (j ? j.text : 'Driver ' + d) + (g.c ? ', a step that depends on the data' : ''), from: d, line: g.line }]);
    }
  }
  for (const p of P.values()) if (!drivers.includes(p.name)) { const o = outside(p.name, X); if (o.length) root([p.name], o); else if (!p.callers.length) root([p.name], [{ how: 'unknown', text: 'No start found in the source', from: '', line: 0 }]); }
  const tableTitle = n => { const e = R.extra.find(x => x.name === n && x.ext === 'pf'); return e ? headline(e.src, n) : ''; }, kind = n => R.A.S.defs.get(n) || '';
  const flows = [...roots.values()].map(r => {
    const steps = [], seen = new Set();
    const walk = (n, depth, c, line, from) => { const again = seen.has(n); steps.push({ name: n, depth, when: c, line, from, again, title: P.get(n).title }); if (again) return; seen.add(n); for (const l of links(n)) if (P.has(l.name)) walk(l.name, depth + 1, condition(l.at[0].when), l.at[0].line, n); };
    for (const n of r.roots) walk(n, 0, '', 0, '');
    const progs = [...seen], main = P.get(r.roots[0]), files = progs.flatMap(n => R.G.progs.get(n).P.files.map(f => ({ n: f.name, k: kind(f.name) })));
    const reads = uniq(progs.flatMap(n => [...P.get(n).r.keys()])).sort(), writes = uniq(progs.flatMap(n => [...P.get(n).w.keys(), ...R.A.S.triggers.filter(t => P.get(n).w.has(t.table)).flatMap(t => t.writes)])).sort();
    const lines = progs.reduce((a, n) => a + R.G.progs.get(n).P.lines.length, 0), risks = uniq(progs.flatMap(n => P.get(n).risks)).sort();
    return { id: r.roots[0].toLowerCase(), title: main.title, area: areaOf(r.roots[0]), areaKey: areaKey(r.roots[0]), roots: r.roots, starts: r.starts, steps, programs: progs, reads, writes, screens: uniq(files.filter(f => f.k === 'dspf').map(f => f.n)), reports: uniq(files.filter(f => f.k === 'prtf').map(f => f.n)), messages: progs.flatMap(n => messages(n, R.G.progs.get(n).P)), lines, decisions: progs.reduce((a, n) => a + P.get(n).rules + P.get(n).calcs, 0), risks };
  });
  const T = {}; for (const f of flows) for (const t of [...f.reads, ...f.writes]) T[t] = tableTitle(t);
  /* logs, number tables and postings that only the shared helpers write are not a reason to move two flows together */
  const technical = new Set([...R.A.tables.values()].filter(t => t.writers.length && t.writers.every(w => shared.has(w))).map(t => t.name));
  for (const f of flows) {
    f.shares = flows.filter(g => g !== f).map(g => ({ id: g.id, programs: f.programs.filter(p => g.programs.includes(p) && !shared.has(p)) })).filter(x => x.programs.length);
    /* data coupling: until both are migrated, old and new programs change the same table */
    f.together = f.writes.filter(t => !technical.has(t)).map(t => ({ table: t, flows: flows.filter(g => g !== f && g.writes.includes(t)).map(g => g.id) })).filter(x => x.flows.length);
    f.feeds = uniq(f.writes.filter(t => !technical.has(t)).flatMap(t => flows.filter(g => g !== f && g.reads.includes(t)).map(g => g.id)));
    f.needs = uniq(f.reads.filter(t => !f.writes.includes(t) && !technical.has(t)).flatMap(t => flows.filter(g => g !== f && g.writes.includes(t)).map(g => g.id)));
    const own = f.programs.filter(p => !F.done.has(p) && !shared.has(p)); f.left = own; f.state = !own.length ? 'done' : F.started.has(f.id) ? 'started' : 'open';
    f.effort = own.reduce((a, n) => a + 2 + P.get(n).rules + P.get(n).calcs, 0); f.coupling = f.together.reduce((a, x) => a + 1 + Math.min(3, x.flows.length), 0) + f.shares.length * 2; f.score = f.effort + f.coupling * 3 + f.messages.length * 6;
    f.size = f.effort <= 10 ? 'Small' : f.effort <= 25 ? 'Medium' : 'Large';
    f.why = [f.writes.some(t => !technical.has(t)) ? (f.together.length ? 'changes ' + f.together.length + (f.together.length === 1 ? ' table' : ' tables') + ' that other flows change too' : 'the only flow that changes its tables') : f.writes.length ? 'only writes logs or postings through the shared helpers' : 'only reads, so it cannot damage data', own.length + (own.length === 1 ? ' program' : ' programs') + ' to move', f.shares.length ? 'shares programs with ' + f.shares.length + (f.shares.length === 1 ? ' other flow' : ' other flows') : 'shares no program with another flow', ...(f.messages.length ? ['exchanges messages with another system, which must be tested too'] : [])];
  }
  flows.sort((a, b) => (a.state === 'done') - (b.state === 'done') || a.score - b.score || a.id.localeCompare(b.id)); flows.filter(f => f.state !== 'done').forEach((f, i) => f.suggested = i + 1);
  const inFlow = new Set(flows.flatMap(f => f.programs)), facts = Object.fromEntries([...P.values()].map(p => [p.name, { title: p.title, area: areaOf(p.name), shared: shared.has(p.name), done: F.done.get(p.name) || '', effort: 2 + p.rules + p.calcs }]));
  return { flows, drivers: drivers.map(d => ({ name: d, title: P.get(d).title, done: F.done.has(d) })), notReached: [...P.keys()].filter(n => !inFlow.has(n) && !drivers.includes(n)), programs: facts, tables: T, order: order.map(o => o.flow), shared: [...shared], active: '' };
}
const git = (...a) => { const r = require('child_process').spawnSync('git', a, { cwd: ROOT, encoding: 'utf8', maxBuffer: 1e8 }); if (r.status !== 0) throw Error('git: ' + (r.stderr || 'not available').trim()); return r.stdout; };
/* what the migration of one flow may change: its own folders, its comparison script, the record of approvals and the automatic checks */
const mayChange = (id, f) => f.startsWith('migration/' + id + '/') || f.startsWith('java/' + id + '/') || ['migration/flow-approvals.json', 'migration/flows.html', 'tools/compare-' + id + '.js', '.github/workflows/migration-checks.yml'].includes(f);
const dirty = () => git('-c', 'core.quotepath=off', 'status', '--porcelain', '-uall', '--no-renames').split('\n').filter(Boolean).map(l => l.slice(3).replace(/^"|"$/g, ''));
const record = () => fs.existsSync(ORDER) ? json(ORDER) : { approvals: [] }, write = r => fs.writeFileSync(ORDER, JSON.stringify(r, null, 1) + '\n');
const active = M => { const a = readOrder().find(o => !o.programs.every(p => M.programs[p] && M.programs[p].done)); return a || null; };
/* one person approves one flow; its programs are fixed here, and the next flow waits until this one is accepted or stopped */
function approve(R, id, by, words) {
  const M = build(R), f = M.flows.find(x => x.id === String(id || '').toLowerCase()), now = active(M);
  if (!f) throw Error('unknown flow "' + id + '". List them with: node tools/analyzer/cli.js flows');
  if (!String(by || '').trim() || !String(words || '').trim()) throw Error('an approval needs who approved it and what they wrote: flows approve <flow> --by "<name>" --words "<their message>"');
  if (now && now.flow === f.id) throw Error(f.id + ' is already approved');
  if (now) throw Error('the flow ' + now.flow + ' is approved and not finished. Only one flow is migrated at a time: finish it, or stop it with: flows stop ' + now.flow);
  if (!f.left.length) throw Error(f.id + ' has nothing left to move');
  const d = dirty().filter(x => !mayChange(f.id, x)); if (d.length) throw Error('commit these changes first, so that the work on this flow can be told apart: ' + d.slice(0, 8).join(', '));
  const r = record(), a = { flow: f.id, title: f.title, programs: f.left, by: by.trim(), on: new Date().toISOString().slice(0, 10), words: words.trim(), from: git('rev-parse', 'HEAD').trim() }; r.approvals.push(a); write(r); return a;
}
function stop(R, id, by, words) {
  const r = record(), now = active(build(R)), a = now && r.approvals.find(x => x.flow === now.flow && !x.stopped); if (!a || a.flow !== String(id || '').toLowerCase()) throw Error('"' + id + '" is not the approved flow' + (now ? ': that is ' + now.flow : ''));
  if (!String(by || '').trim() || !String(words || '').trim()) throw Error('stopping needs --by and --words, like an approval'); a.stopped = { by: by.trim(), on: new Date().toISOString().slice(0, 10), words: words.trim() }; write(r); return a;
}
/* the gate: passes only for the approved flow, and only when nothing outside it was changed since the approval */
function gate(R, id) {
  const M = build(R), a = readOrder().find(o => o.flow === String(id || '').toLowerCase()), now = active(M);
  if (!a) throw Error('the flow "' + id + '" is not approved. A person approves it first: node tools/analyzer/cli.js flows page');
  if (now && now.flow !== a.flow) throw Error('the approved flow is ' + now.flow + ', not ' + a.flow);
  if (!now) throw Error(a.flow + ' is finished. The next flow needs its own approval');
  /* files that came in by merging another branch were changed there, not by this flow: they are named, not refused */
  const lines = t => t.split('\n').filter(Boolean), q = ['-c', 'core.quotepath=off'], fresh = git('ls-files', '-z', '--others', '--exclude-standard').split('\0').filter(Boolean);
  const own = new Set([...fresh, ...lines(git(...q, 'diff', '--name-only', '--no-renames', 'HEAD')), ...lines(git(...q, 'log', '--first-parent', '--no-merges', '--no-renames', '--name-only', '--format=', a.from + '..HEAD'))]), changed = uniq([...lines(git(...q, 'diff', '--name-only', '--no-renames', a.from)), ...fresh]), out = changed.filter(f => !mayChange(a.flow, f)).sort();
  return { approval: a, outside: out.filter(f => own.has(f)), merged: out.filter(f => !own.has(f)), inside: changed.filter(f => mayChange(a.flow, f)).length };
}
module.exports = { build, approve, stop, gate, active, readOrder, ORDER };
