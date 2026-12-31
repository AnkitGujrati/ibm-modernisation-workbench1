#!/usr/bin/env node
/* Command-line analyzer for the migration agents. No dependencies; Node 18 or later.
   Run from the repository root: node tools/analyzer/cli.js help */
'use strict';
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
globalThis.RPG = require('./rpg.js');
const Calls = require('./calls.js'), Plan = require('./plan.js'), Ctx = require('./context.js');
const ROOT = process.cwd(), up = s => String(s || '').toUpperCase();
const SKIP = new Set(['.git', '.sources', '.claude', 'node_modules', 'tools', 'migration', 'java', 'target']);
const die = m => { console.error('ERROR: ' + m); process.exit(2); };

/* where the RPG source is: this repository, or another Git repository connected with "connect" */
const LINK = path.join(ROOT, 'migration/source.json');
const link = () => fs.existsSync(LINK) ? readJson(LINK) : null;
function sourceRoot() {
  const l = link(); if (!l) return ROOT; const d = path.join(ROOT, '.sources', l.name);
  if (!fs.existsSync(path.join(d, '.git'))) die('the source repository is not downloaded yet. Run: node tools/analyzer/cli.js refresh'); return d;
}
const git = (args, opt) => { try { return execFileSync('git', args, Object.assign({ encoding: 'utf8', stdio: ['inherit', 'pipe', 'inherit'] }, opt)); } catch (e) { die('git could not finish (its message is above). Check the address, your access to the repository and your Git sign-in.'); } };
function fetchSource(l) {
  const d = path.join(ROOT, '.sources', l.name);
  if (fs.existsSync(path.join(d, '.git'))) { git(['-C', d, 'fetch', '--quiet', '--depth', '1', 'origin', l.branch || 'HEAD']); git(['-C', d, 'checkout', '--quiet', '--force', '--detach', 'FETCH_HEAD']); }
  else { fs.mkdirSync(path.dirname(d), { recursive: true }); git(['clone', '--quiet', '--depth', '1', ...(l.branch ? ['--branch', l.branch] : []), '--', l.url, d]); }
  return git(['-C', d, 'log', '-1', '--format=%h %ad %s', '--date=short']).trim();
}
function load() {
  const list = [], extra = [], files = new Map(), base = sourceRoot();
  (function walk(d) {
    for (const f of fs.readdirSync(d).sort()) {
      const p = path.join(d, f), st = fs.statSync(p);
      if (st.isDirectory()) { if (!SKIP.has(f)) walk(p); continue; }
      const ext = f.split('.').pop(), name = up(f.replace(/\.[^.]*$/, ''));
      if (/^(sqlrpgle|rpgle|rpgleinc)$/i.test(ext)) { if (files.has(name)) die('two members are called ' + name + ': ' + files.get(name) + ' and ' + path.relative(ROOT, p)); files.set(name, path.relative(ROOT, p)); list.push({ name, src: fs.readFileSync(p, 'utf8') }); }
      else if (Plan.SUPPORT.test(f)) extra.push({ name, ext: ext.toLowerCase(), src: fs.readFileSync(p, 'utf8') });
    }
  })(base);
  if (!list.length) die('no RPG source (.rpgle or .sqlrpgle) found in ' + base);
  const G = Calls.build(list), A = Plan.build(G, extra);
  return { G, A, D: Ctx.dds(extra), files, extra };
}
const sets = () => { const p = path.join(ROOT, 'migration/sets.json'); if (!fs.existsSync(p)) die('migration/sets.json is missing'); return JSON.parse(fs.readFileSync(p, 'utf8')); };
function getSet(R, name) {
  const S = sets(), key = Object.keys(S.sets).find(k => k.toLowerCase() === String(name || '').toLowerCase());
  if (!key) return getFlow(R, S, name);
  const F = require('../flows/flows.js'), clash = F.readOrder().filter(o => o.programs.some(p => S.sets[key].programs.includes(p)));
  if (clash.length && !fs.existsSync(path.join(ROOT, 'migration', key, 'scope.md'))) die('part of the set "' + key + '" is migrated as a flow (' + clash.map(o => o.flow).join(', ') + '). Use the flows: node tools/analyzer/cli.js flows');
  return shape(R, S, key, S.sets[key].title, S.sets[key].programs.map(up));
}
/* a flow that the person approved works like a set, with the programs that were fixed at the approval */
function getFlow(R, S, name) {
  const F = require('../flows/flows.js'), id = String(name || '').toLowerCase(), o = F.readOrder().find(x => x.flow === id); if (o) return shape(R, S, o.flow, o.title, o.programs.map(up));
  if (F.build(R).flows.some(f => f.id === id)) die('flow "' + id + '" is not approved. A person approves it first: node tools/analyzer/cli.js flows page');
  die('unknown set or flow "' + name + '". Sets: ' + Object.keys(S.sets).join(', ') + '. Flows: node tools/analyzer/cli.js flows');
}
function shape(R, S, key, title, own) {
  const helpers = new Set(), other = new Set();
  for (const n of own) if (!R.A.progs.has(n)) die(n + ' is in the set but has no source');
  const q = own.slice(); while (q.length) for (const c of R.A.progs.get(q.shift()).callees) if (!own.includes(c) && !helpers.has(c) && !other.has(c)) { if (S.shared.includes(c)) { helpers.add(c); q.push(c); } else other.add(c); }
  const all = [...helpers, ...own], order = all.slice().sort((a, b) => R.A.progs.get(a).level - R.A.progs.get(b).level || a.localeCompare(b));
  return { key, title, own, helpers: [...helpers], other: [...other], all, order, dir: path.join(ROOT, 'migration', key) };
}
/* every decision and calculation line that the source contains: the checklist a rule catalogue must cover */
function mechanical(P) {
  const seen = new Map();
  for (const r of P.rules) seen.set(r.line, { line: r.line, routine: r.routine, kind: 'decision', text: 'When ' + r.condition + ': ' + r.actions.join('; ') + (r.otherwise.length ? '. Otherwise: ' + r.otherwise.join('; ') : '') });
  for (const c of P.calcs) { const d = 'Calculation: ' + c.desc; if (seen.has(c.line)) seen.get(c.line).text += '. ' + d; else seen.set(c.line, { line: c.line, routine: c.routine, kind: 'calculation', text: d }); }
  for (const s of P.stmts) if (s.op === 'EXEC' && !seen.has(s.line)) seen.set(s.line, { line: s.line, routine: s.routine, kind: 'sql', text: s.desc });
  return [...seen.values()].sort((a, b) => a.line - b.line);
}
const readJson = p => { try { return JSON.parse(fs.readFileSync(p, 'utf8')); } catch (e) { die('cannot read ' + path.relative(ROOT, p) + ': ' + e.message); } };
const squash = s => up(s).replace(/\s+/g, ' ').trim();

const cmds = {
  help() { console.log(`Commands (run from the repository root):
  connect <git address> [--branch B]   load the programs from another Git repository
  connect this                  go back to the programs in this repository
  refresh                       get the newest programs from the connected repository
  where                         show which programs are being used
  inventory                     programs, definitions, starters and gaps
  sets                          the functional sets and their programs
  flows                         every start-to-end flow found in the source, smallest and safest first
  flows page [area]             writes migration/flows.html, the dashboard on which a person chooses
  flows approve <flow> --by <name> --words <message>   records a person's approval of one flow
  flows results <flow>|all      runs RPG and Java on the same tests for the Results tab; --github <run id> takes the Java tests from GitHub
  flows check <flow>            passes only if this flow is approved and nothing else was changed
  flows stop <flow> --by <name> --words <message>      ends an approved flow before it is finished
  set <set or flow>             programs, helpers, build order, shared tables and links of a set
  program <PGM>                 facts about one program
  checklist <PGM>...            every decision and calculation line, with line numbers
  context <PGM> [--routine R] [--task explain|rules|java|tests] [--source]   smallest useful context
  source <PGM>                  compact numbered source
  find <words>                  routines that match words
  check-rules <set>             proves that every rule cites real source and that no decision is missed
  render-rules <set>            writes rules.md for people from rules.json
  check-trace <set>             proves that every approved rule has Java code and a test
  run <PGM> <dataDir> <jobDate> [parameters]   execute the RPG source itself on CSV tables (batch programs only)
  status <set>                  which stage a set is in`); },
  connect(url, ...rest) {
    if (!url) die('give a Git address, for example https://github.com/owner/name');
    if (url === 'this') { if (fs.existsSync(LINK)) fs.unlinkSync(LINK); return cmds.where(); }
    if (!/^(https:\/\/|ssh:\/\/|git@)[^\s]+$/.test(url)) die('use an https:// or git@ address');
    if (/^https:\/\/[^/]*@/.test(url)) die('do not put a user name, password or token in the address; Git asks for the sign-in itself');
    const i = rest.indexOf('--branch'), branch = i < 0 ? '' : rest[i + 1] || ''; if (/^-/.test(branch)) die('that is not a branch name');
    const l = { url, name: url.replace(/\/+$/, '').replace(/\.git$/, '').split(/[/:]/).slice(-2).join('__').replace(/[^\w.-]/g, '_'), branch };
    fetchSource(l); fs.writeFileSync(LINK, JSON.stringify(l, null, 1) + '\n'); cmds.where();
    const known = new Set(load().A.progs.keys()), gone = Object.values(sets().sets).flatMap(q => q.programs).filter(n => !known.has(n));
    if (gone.length) console.log('Note: migration/sets.json names programs that are not here (' + gone.slice(0, 8).join(', ') + (gone.length > 8 ? ' ...' : '') + '). Define the sets for this source before migrating.');
  },
  refresh() { const l = link(); if (!l) { console.log('The programs are in this repository. Use: git pull'); return; } console.log('newest: ' + fetchSource(l)); cmds.where(); },
  where() { const l = link(), R = load(); console.log('programs: ' + R.A.list.length + ', tables, screens, CL and SQL files: ' + R.extra.length + '\nfrom: ' + (l ? l.url + (l.branch ? ' (branch ' + l.branch + ')' : '') : 'this repository')); },
  inventory() {
    const { A, G, files } = load(); const o = { programs: A.list.length, definitions: A.S.defs.size, clPrograms: A.S.cl.map(c => c.name), triggers: A.S.triggers, missing: { programs: A.gaps.programs, definitions: A.gaps.definitions, copyMembers: A.gaps.copy }, ibmPrograms: A.gaps.system, starts: A.starts.map(s => ({ program: s.name, startedBy: s.by.length ? s.by : ['NOT FOUND'] })) };
    /* tables that are read but that nothing here fills */
    o.readButNeverInserted = A.tableList.filter(t => t.readers.length && !A.list.some(x => G.progs.get(x.name).P.stmts.some(s => (s.op === 'WRITE' && s.io && (A.S.base.get(s.io.file) || s.io.file) === t.name) || (s.sqlTables || []).some(q => q.name === t.name && q.mode === 'write')))).map(t => t.name);
    o.files = Object.fromEntries(files); console.log(JSON.stringify(o, null, 1));
  },
  sets() { const S = sets(); for (const k in S.sets) console.log(k.padEnd(12) + S.sets[k].programs.length + '  ' + S.sets[k].programs.join(' ')); console.log('shared      ' + S.shared.length + '  ' + S.shared.join(' ')); },
  flows(what, ...ids) {
    const F = require('../flows/flows.js'), R = load(); let M;
if (['approve', 'stop', 'check'].includes(what)) {
      const opt = k => { const i = ids.indexOf('--' + k); return i < 0 ? '' : ids[i + 1] || ''; }, id = ids[0];
      try {
        if (what === 'approve') { const a = F.approve(R, id, opt('by'), opt('words')); console.log('APPROVED by ' + a.by + ': ' + a.flow + ', ' + a.title + '\nOnly these programs are migrated: ' + a.programs.join(' ')); }
        if (what === 'stop') { F.stop(R, id, opt('by'), opt('words')); console.log('STOPPED: ' + id + '. Another flow can be approved now.'); }
        if (what === 'check') { const g = F.gate(R, id); console.log('flow ' + g.approval.flow + ', approved by ' + g.approval.by + ' on ' + g.approval.on + ': ' + g.approval.programs.join(' ') + '\nfiles changed for this flow: ' + g.inside); if (g.merged.length) console.log('merged from another branch, not part of this flow: ' + g.merged.join(', ')); if (g.outside.length) die('changed outside the approved flow:\n  ' + g.outside.join('\n  ')); console.log('RESULT: PASS, nothing outside this flow was changed'); }
      } catch (e) { die(e.message); } return;
    }
    if (what === 'results') {
      const E = require('../results/engine.js'), g = ids.indexOf('--github'), one = ids[0], list = one === 'all' ? E.sets() : [one || die('name a flow, or all')];
      return (async () => { let bad = 0; for (const s of list) { const x = await E.results(R, s, { github: g < 0 ? '' : ids[g + 1] }), n = k => x.rules.filter(r => r.status === k).length, gap = x.rules.filter(r => /^NO TEST/.test(r.reason)); bad += n('different') + x.random.different + gap.length + (x.junit ? x.junit.failed : 0); console.log(s + ': rules with the same result ' + n('same') + ', changed as approved ' + n('changed') + ', different ' + n('different') + ', not compared ' + n('none') + '; random tests ' + (x.random.runs - x.random.different) + ' of ' + x.random.runs + ' as expected' + (x.random.changed ? ' (' + x.random.changed + ' show the approved change)' : '') + ', ' + x.random.compared + ' lines; Java tests ' + (x.junit ? x.junit.passed + ' passed, ' + x.junit.failed + ' failed, ' + x.junit.skipped + ' skipped, ' + x.junit.where : 'not run')); x.scenarios.filter(q => q.verdict === 'different').forEach(q => console.log('  DIFFERENT ' + q.id + ': ' + q.note)); gap.forEach(r => console.log('  NO TEST for ' + r.id)); } console.log(bad ? 'RESULT: FAIL' : 'RESULT: PASS'); process.exitCode = bad ? 1 : 0; })().catch(e => die(e.message));
    }
    M = F.build(R); M.active = (F.active(M) || {}).flow || ''; M.rules = require('../flows/rules.js').collect(R, M);
    if (what === 'page') { const f = path.join(ROOT, 'migration/flows.html'); fs.writeFileSync(f, require('../flows/page.js').page(M, ids[0] || '')); console.log('written: migration/flows.html (' + M.flows.length + ' flows, ' + M.flows.filter(x => x.state === 'done').length + ' done)'); return; }
    if (what) die('use: flows, flows page [area], flows approve, flows stop or flows check <flow>');
    for (const f of M.flows) console.log((f.suggested ? String(f.suggested).padStart(2) : ' -') + ' ' + f.id.padEnd(9) + f.state.padEnd(8) + f.size.padEnd(7) + f.title + '\n             starts: ' + f.starts.map(s => s.text).join('; ') + '\n             ' + f.programs.join(' ') + (f.writes.length ? '   changes ' + f.writes.join(', ') : '   only reads') + f.messages.map(m => '   ' + m.does + ' messages: ' + m.kind + ' ' + (m.queue || '(name set at run time)')).join(''));
    console.log(M.active ? 'Approved now: ' + M.active : 'No flow is approved.');
  },
  set(name) {
    const R = load(), s = getSet(R, name), tables = {};
    for (const n of s.all) { const x = R.A.progs.get(n); for (const t of new Set([...x.r, ...x.w])) { const T = R.A.tables.get(t); tables[t] = { readBy: T.readers.filter(q => s.all.includes(q)), writtenBy: T.writers.filter(q => s.all.includes(q)), alsoWrittenOutside: T.writers.filter(q => !s.all.includes(q)), alsoReadOutside: T.readers.filter(q => !s.all.includes(q)), triggers: T.triggers.map(q => q.name) }; } }
    console.log(JSON.stringify({ set: s.key, title: s.title, programs: s.own, helpers: s.helpers, callsIntoOtherSets: s.other, buildOrder: s.order, tables,
      calledFromOutside: s.own.flatMap(n => R.A.progs.get(n).callers.filter(c => !s.all.includes(c)).map(c => c + ' calls ' + n)), helpersStillNeededBy: Object.fromEntries(s.helpers.map(h => [h, R.A.progs.get(h).callers.filter(c => !s.all.includes(c))])),
      writesSeveralTablesWithoutCommit: R.A.unsafe.filter(x => s.all.includes(x.name)).map(x => x.name + ': ' + [...x.w].join(', ')) }, null, 1));
  },
  program(n) {
    const R = load(), x = R.A.progs.get(up(n)); if (!x) die('no program ' + n); const P = R.G.progs.get(x.name).P;
    console.log(JSON.stringify({ program: x.name, file: R.files.get(x.name), title: x.title, parameters: P.entry.map(e => e.name + ' ' + e.type), reads: [...x.r], writes: [...x.w], callers: x.callers, calls: R.G.links.filter(e => e.prog === x.name).map(e => ({ target: R.G.targetProg(e) || e.name, from: e.routine, lines: e.at.map(a => a.line) })), routines: P.routines.filter(r => r.stmts.length).map(r => ({ name: r.name, kind: r.kind, lines: [r.startLine, r.endLine], calledBy: r.calledBy })), notes: P.notes.map(q => q.title), decisionsAndCalculations: mechanical(P).length }, null, 1));
  },
  checklist(...ns) { const R = load(); for (const n of ns.map(up)) { const g = R.G.progs.get(n); if (!g) die('no program ' + n); for (const m of mechanical(g.P)) console.log(n + ' L' + m.line + ' [' + m.kind + '] ' + m.routine + ': ' + m.text); } },
  context(n, ...rest) {
    const R = load(), P = up(n), opt = k => { const i = rest.indexOf('--' + k); return i < 0 ? null : rest[i + 1]; }; if (!R.A.progs.has(P)) die('no program ' + n);
    const r = opt('routine'), task = opt('task') || 'explain'; if (!Ctx.TASKS[task] || task === 'ask') die('unknown task ' + task); if (r && !R.G.progs.get(P).P.routineMap.has(up(r))) die('no routine ' + r + ' in ' + P);
    const k = Ctx.pack(R.G, R.A, R.D, { program: P, routine: r ? up(r) : '', task, callees: rest.includes('--source') ? 'source' : 'interface', callers: true, comments: true }); console.log(k.text); console.error('estimated tokens: ' + k.total);
  },
  source(n) { const R = load(), g = R.G.progs.get(up(n)); if (!g) die('no program ' + n); console.log(Ctx.compact(g.P)); },
  find(...w) { const R = load(); for (const h of Ctx.search(Ctx.buildIndex(R.G, R.D), w.join(' ')).slice(0, 10)) console.log(h.prog.padEnd(10) + h.routine.padEnd(16) + h.score.toFixed(1)); },
  run(n, dir, jobDate, ...args) {
    if (!n || !dir || !/^\d{8}$/.test(jobDate || '')) die('use: run <PGM> <dataDir> <yyyymmdd> [parameters]');
    const { runPrograms } = require('./tables.js'); const R = load(); runPrograms(R, [[up(n), args]], dir, dir, jobDate); console.log('done');
  },
  'check-rules'(name) {
    const R = load(), s = getSet(R, name), rules = readJson(path.join(s.dir, 'rules.json')), bad = [], ids = new Set(), cited = new Map(s.all.map(n => [n, new Set()]));
    if (!Array.isArray(rules)) die('rules.json must be a list');
    for (const r of rules) {
      const w = r.id || JSON.stringify(r).slice(0, 60), e = m => bad.push(w + ': ' + m);
      if (!/^[A-Z][A-Z0-9]*-R\d{2,}$/.test(r.id || '')) e('id must look like PAYCALC-R01'); if (ids.has(r.id)) e('id used twice'); ids.add(r.id);
      for (const k of ['program', 'title', 'when', 'then', 'kind']) if (!r[k]) e('"' + k + '" is empty');
      if (!['validation', 'calculation', 'data update', 'data access', 'routing', 'output', 'technical'].includes(r.kind)) e('unknown kind "' + r.kind + '"');
      if (!cited.has(r.program)) { e(r.program + ' is not in this set'); continue; }
      const P = R.G.progs.get(r.program).P; if (!Array.isArray(r.lines) || !r.lines.length) { e('no source lines'); continue; }
      for (const l of r.lines) { if (!Number.isInteger(l) || l < 1 || l > P.lines.length) { e('line ' + l + ' does not exist'); continue; } if (P.lineKind[l - 1] === 'blank' || P.lineKind[l - 1] === 'comment') e('line ' + l + ' is not code'); cited.get(r.program).add(l); }
      if (!Array.isArray(r.quote) || !r.quote.length) e('no quote'); else for (const q of r.quote) if (!r.lines.some(l => squash(P.lines[l - 1] || '').includes(squash(q)))) e('quote not found on the cited lines: ' + q);
    }
    let total = 0; const missed = [];
    for (const n of s.all) for (const m of mechanical(R.G.progs.get(n).P)) { total++; if (!cited.get(n).has(m.line)) missed.push(n + ' L' + m.line + ' ' + m.text.slice(0, 110)); }
    console.log('rules: ' + rules.length + ', decision and calculation lines covered: ' + (total - missed.length) + ' of ' + total);
    missed.forEach(m => console.log('NOT COVERED ' + m)); bad.forEach(b => console.log('WRONG ' + b)); console.log(bad.length || missed.length ? 'RESULT: FAIL' : 'RESULT: PASS'); process.exitCode = bad.length || missed.length ? 1 : 0;
  },
  'render-rules'(name) {
    const R = load(), s = getSet(R, name), rules = readJson(path.join(s.dir, 'rules.json')), dp = path.join(s.dir, 'decisions.json'), dec = fs.existsSync(dp) ? readJson(dp) : {}, c = t => String(t == null ? '' : t).replace(/\|/g, '/').replace(/\s*\n\s*/g, ' '), o = ['# ' + s.title + ': business rules', '', rules.length + ' rules recovered from the RPG source. The decision is keep, change or drop.', ''];
    const ask = rules.filter(r => r.question); if (ask.length) { o.push('## Questions for the business', ''); ask.forEach(r => o.push('- **' + r.id + '** ' + c(r.question))); o.push(''); }
    for (const n of s.order) { const l = rules.filter(r => r.program === n); if (!l.length) continue; o.push('## ' + n + ': ' + R.G.progs.get(n).title, '', '| ID | Rule | When | Then | Lines | Decision |', '| --- | --- | --- | --- | --- | --- |'); l.forEach(r => o.push('| ' + [r.id, c(r.title), c(r.when), c(r.then), r.lines.map(x => 'L' + x).join(' '), dec[r.id] ? c(dec[r.id].decision + (dec[r.id].note ? ': ' + dec[r.id].note : '')) : 'open'].join(' | ') + ' |')); o.push(''); }
    fs.writeFileSync(path.join(s.dir, 'rules.md'), o.join('\n')); console.log('wrote ' + path.relative(ROOT, path.join(s.dir, 'rules.md')));
  },
  'check-trace'(name) {
    const R = load(), s = getSet(R, name), rules = readJson(path.join(s.dir, 'rules.json')), dec = readJson(path.join(s.dir, 'decisions.json')), tr = readJson(path.join(s.dir, 'trace.json')), by = new Map(tr.map(t => [t.rule, t])), bad = [], src = new Map();
    const file = (dirs, cls) => { const k = dirs + cls; if (!src.has(k)) { let hit = null; (function w(d) { if (!fs.existsSync(d)) return; for (const f of fs.readdirSync(d)) { const p = path.join(d, f); if (fs.statSync(p).isDirectory()) w(p); else if (f === cls + '.java') hit = fs.readFileSync(p, 'utf8'); } })(path.join(ROOT, 'java', s.key, dirs)); src.set(k, hit); } return src.get(k); };
    const has = (dirs, ref) => { const [c, m] = String(ref).split('#'), t = file(dirs, c); return !!t && !!m && new RegExp('\\b' + m.replace(/\W/g, '') + '\\s*\\(').test(t); };
    for (const r of rules) { const d = dec[r.id]; if (!d) { bad.push(r.id + ': no decision'); continue; } if (d.decision === 'drop') continue; const t = by.get(r.id); if (!t) { bad.push(r.id + ': not traced'); continue; } if (!(t.java || []).length) bad.push(r.id + ': no Java method'); if (!(t.tests || []).length) bad.push(r.id + ': no test'); for (const j of t.java || []) if (!has('src/main', j)) bad.push(r.id + ': Java method not found: ' + j); for (const j of t.tests || []) if (!has('src/test', j)) bad.push(r.id + ': test not found: ' + j); }
    tr.filter(t => t.deferred).forEach(t => console.log('NOT COMPLETE ' + t.rule + ': ' + t.deferred));
    bad.forEach(b => console.log('WRONG ' + b)); console.log(rules.length + ' rules checked\nRESULT: ' + (bad.length ? 'FAIL' : 'PASS')); process.exitCode = bad.length ? 1 : 0;
  },
  status(name) {
    const R = load(), s = getSet(R, name), ex = f => fs.existsSync(path.join(s.dir, f)), ap = ex('approvals.json') ? readJson(path.join(s.dir, 'approvals.json')) : {};
    const st = [['Scope: inventory', ex('scope.md')], ['Scope: dependencies', ex('scope.md') && /build order/i.test(fs.readFileSync(path.join(s.dir, 'scope.md'), 'utf8'))], ['Rules extracted', ex('rules.json')], ['RULES APPROVED BY A PERSON', !!ap.rules], ['Java written', fs.existsSync(path.join(ROOT, 'java', s.key, 'pom.xml'))], ['Tests and trace', ex('trace.json')], ['Review', ex('review.md')], ['RESULT APPROVED BY A PERSON', !!ap.result]]; let next = null;
    for (const [t, d] of st) { console.log((d ? '[x] ' : '[ ] ') + t); if (!d && !next) next = t; } console.log('Next: ' + (next || 'nothing, the set is complete'));
  }
};
if (require.main !== module) module.exports = { load }; else {
const [c, ...a] = process.argv.slice(2); (Object.prototype.hasOwnProperty.call(cmds, c || 'help') ? cmds[c || 'help'] : () => die('unknown command ' + c))(...a);
}
