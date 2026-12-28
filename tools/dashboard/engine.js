/* Runs the scenarios of a set through the RPG source (emulator) and through the Java, and compares every line of output.
   A set takes part when it has migration/<set>/scenarios.js; see migration/README.md for what that file holds. */
'use strict';
const fs = require('fs'), os = require('os'), path = require('path'), { spawn, spawnSync } = require('child_process');
const { load } = require('../analyzer/cli.js'), { Machine, reportDds, screenDds } = require('../analyzer/run.js');
const ROOT = path.join(__dirname, '..', '..'), json = f => JSON.parse(fs.readFileSync(f, 'utf8')), dir = set => path.join(ROOT, 'migration', set);
const sets = () => fs.readdirSync(path.join(ROOT, 'migration')).filter(s => fs.existsSync(path.join(dir(s), 'scenarios.js')));
const env = Object.assign({}, process.env); delete env.JAVA_TOOL_OPTIONS; delete env._JAVA_OPTIONS;
const walk = d => !fs.existsSync(d) ? [] : fs.readdirSync(d, { withFileTypes: true }).flatMap(f => f.isDirectory() ? walk(path.join(d, f.name)) : [path.join(d, f.name)]);

class Engine {
  constructor(set) {
    if (!sets().includes(set)) throw Error('no scenarios for set ' + set); this.set = set; this.mod = require(path.join(dir(set), 'scenarios.js')); this.R = load();
    this.rules = json(path.join(dir(set), 'rules.json')); this.decisions = json(path.join(dir(set), 'decisions.json')); this.reports = reportDds(this.R.extra); this.screens = screenDds(this.R.extra);
    const ids = new Set(this.rules.map(r => r.id)); for (const r of [...this.mod.scenarios.flatMap(s => s.rules), ...Object.keys(this.mod.notCompared)]) if (!ids.has(r)) throw Error('scenarios.js names an unknown rule ' + r);
  }
  /* always from the current source, into a folder of its own */
  compile() {
    const out = path.join(ROOT, 'java', this.set, 'target', 'dashboard'); fs.mkdirSync(path.dirname(out), { recursive: true }); this.classes = fs.mkdtempSync(out + '-');
    const list = path.join(this.classes, 'sources.txt'); fs.writeFileSync(list, walk(path.join(ROOT, 'java', this.set, 'src/main/java')).filter(f => f.endsWith('.java')).map(f => '"' + f.replace(/\\/g, '/') + '"').join('\n'));
    const j = spawnSync('javac', ['--release', '17', '-d', this.classes, '@' + list], { encoding: 'utf8', env }); if (j.status !== 0) throw Error('the Java does not compile: ' + (j.stderr || j.error)); return this;
  }
  close() { if (this.classes) fs.rmSync(this.classes, { recursive: true, force: true }); this.classes = null; }
  /* a machine on the tables of the scenario; ask and show only for screen programs */
  machine(tables, jobDate, ask, show) { return Object.assign(new Machine(new Map([...this.R.G.progs].map(([n, g]) => [n, g.src])), this.R.D, new Map(Object.entries(tables)), jobDate, this.reports).screenDds(this.screens, ask, show), { deadline: Date.now() + 15000 }); }
  rpg(sc) { try { return Object.assign({ error: '' }, this.mod.rpg(this, sc)); } catch (e) { return { rows: [], tables: [], error: e.message }; } }
  java(sc) {
    const d = fs.mkdtempSync(path.join(os.tmpdir(), 'dashboard-'));
    return new Promise((ok, no) => {
      const args = this.mod.javaInput(sc, d), p = spawn('java', ['-Xshare:auto', '-XX:TieredStopAtLevel=1', '-cp', this.classes, ...args], { env }); let err = '', killed = false; const t = setTimeout(() => { killed = true; p.kill(); }, 60000);
      p.stderr.on('data', x => err += x); p.on('error', no); p.on('close', (code, signal) => { clearTimeout(t); try { ok(Object.assign({ error: killed ? 'stopped after 60 seconds' : code || signal ? err.trim().split('\n')[0] || (signal ? 'the Java process was ended from outside (' + signal + ')' : 'exit code ' + code) : '' }, this.mod.javaOutput(sc, d))); } catch (e) { ok({ rows: [], tables: [], error: err.trim() || (signal ? 'the Java process was ended from outside (' + signal + ')' : e.message) }); } });
    }).finally(() => fs.rmSync(d, { recursive: true, force: true }));
  }
  /* lines up both outputs; a difference that an approved change explains is named, anything else is DIFFERENT */
  align(a, b) {
    const why = (x, y) => x === y ? '' : (this.mod.approved && this.mod.approved(x.split('|'), y.split('|'))) || null, out = [], n = a.length, m = b.length;
    let s = 0; while (s < n && s < m && why(a[s], b[s]) !== null) { out.push([a[s], b[s], why(a[s], b[s])]); s++; }
    const tail = []; let p = n, q = m; while (p > s && q > s && why(a[p - 1], b[q - 1]) !== null) { p--; q--; tail.unshift([a[p], b[q], why(a[p], b[q])]); }
    const A = a.slice(s, p), B = b.slice(s, q); if (A.length * B.length > 4e6) { for (let i = 0; i < Math.max(A.length, B.length); i++) out.push([A[i] ?? null, B[i] ?? null, null]); return out.concat(tail); }
    const L = Array.from({ length: A.length + 1 }, () => new Int32Array(B.length + 1)), W = A.map(x => B.map(y => why(x, y)));
    for (let i = A.length - 1; i >= 0; i--) for (let j = B.length - 1; j >= 0; j--) L[i][j] = W[i][j] !== null ? L[i + 1][j + 1] + 1 : Math.max(L[i + 1][j], L[i][j + 1]);
    for (let i = 0, j = 0; i < A.length || j < B.length;) if (i < A.length && j < B.length && W[i][j] !== null) { out.push([A[i], B[j], W[i][j]]); i++; j++; } else if (j >= B.length || i < A.length && L[i + 1][j] >= L[i][j + 1]) out.push([A[i++], null, null]); else out.push([null, B[j++], null]);
    return out.concat(tail);
  }
  async run(sc) {
    const timed = async f => { const t = Date.now(), x = await f(); x.ms = Date.now() - t; return x; }, [r, j] = [await timed(async () => this.rpg(sc)), await timed(() => this.java(sc))], lines = this.align(r.rows, j.rows), tables = this.align(r.tables, j.tables), bad = [...lines, ...tables].filter(x => x[2] === null).length;
    const has = (o, want) => (want || []).filter(w => !(w.startsWith('ERROR ') ? o.error.includes(w.slice(6)) : [...o.rows, ...o.tables].includes(w))), missing = [...has(r, sc.expect), ...has(r, sc.expectRpg)].map(x => 'RPG does not give: ' + x).concat([...has(j, sc.expect), ...has(j, sc.expectJava)].map(x => 'Java does not give: ' + x));
    /* an approved change must show exactly these lines on one side only, no more and no fewer */
    const only = (k, want) => { const w = (want || []).filter(x => !x.startsWith('ERROR ')), extra = []; for (const l of [...lines, ...tables]) if (l[2] === null && l[k] !== null) { const i = w.indexOf(l[k]); if (i < 0) extra.push(l[k]); else w.splice(i, 1); } return [extra, w]; };
    if (sc.changed) for (const [k, n, want, o] of [[0, 'RPG', sc.expectRpg, r], [1, 'Java', sc.expectJava, j]]) { const [extra, gone] = only(k, want); extra.slice(0, 5).forEach(x => missing.push(n + ' has a difference that was not approved: ' + x)); gone.slice(0, 5).forEach(x => missing.push(n + ' should differ here but does not: ' + x)); if (o.error && !(want || []).some(x => x.startsWith('ERROR '))) missing.push(n + ' stopped: ' + o.error); }
    const same = !bad && !r.error === !j.error, stops = sc.expectRpg && sc.expectRpg.some(x => x.startsWith('ERROR ')); let verdict, note = '';
    if (missing.length) { verdict = 'different'; note = 'Not as expected. ' + missing.join('; '); }
    else if (sc.changed) { verdict = same ? 'different' : 'changed'; if (same) note = 'Both give the same result, but an approved change should show here.'; }
    else if (sc.bothStop) { verdict = r.error && j.error && !bad ? 'same' : 'different'; }
    else verdict = same && !r.error && !j.error ? 'same' : 'different';
    if (verdict === 'different' && !note) note = r.error || j.error ? 'RPG: ' + (r.error || 'ended normally') + ' / Java: ' + (j.error || 'ended normally') : bad + ' line(s) differ';
    const cut = l => { if (l.length <= 60) return { lines: l, hidden: 0 }; const q = l.filter((x, i) => x[2] !== '' || i < 25 || i >= l.length - 15).slice(0, 200); return { lines: q, hidden: l.length - q.length }; };
    /* of the tables only what the run added, changed or deleted, and every difference between the two */
    const saved = l => {
      const old = this.mod.before(sc), left = side => { const m = new Map(); old.forEach(x => m.set(x, (m.get(x) || 0) + 1)); return l.map(x => { const n = m.get(x[side]) || 0; if (n) m.set(x[side], n - 1); return n > 0; }).concat([m]); }, a = left(0), b = left(1), q = l.filter((x, i) => x[2] !== '' || !a[i] || !b[i]).slice(0, 200), gone = [];
      const A = a[l.length], B = b[l.length]; for (const x of new Set(old)) for (let i = Math.max(A.get(x), B.get(x)); i > 0; i--) gone.push([A.get(x) >= i ? 'deleted: ' + x : null, B.get(x) >= i ? 'deleted: ' + x : null, A.get(x) >= i && B.get(x) >= i ? '' : null]);
      return { lines: q.concat(gone.slice(0, 200)), hidden: l.length - q.length };
    };
    return { id: sc.id, rules: sc.rules, title: sc.title, input: this.mod.describe(sc), verdict, note, changed: sc.changed || '', rpgError: r.error, javaError: j.error, rpgMs: r.ms, javaMs: j.ms, typed: this.mod.typed ? this.mod.typed(sc) : [], output: cut(lines), tables: saved(tables), compared: lines.length + tables.length, stops: !!stops };
  }
  /* a few Java programs at a time, so that the computer stays usable */
  async runAll(list) { const out = Array(list.length); let i = 0; const n = Math.max(1, Math.min(4, os.cpus().length - 1)); await Promise.all(Array.from({ length: n }, async () => { while (i < list.length) { const k = i++; out[k] = await this.run(list[k]); } })); return out; }
  random(runs, seed) {
    const list = Array.from({ length: runs }, (_, k) => { let S = (seed * 100003 + k) | 0; const rnd = () => { S = (S + 0x6D2B79F5) | 0; let t = Math.imul(S ^ S >>> 15, 1 | S); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; const int = (a, b) => a + Math.floor(rnd() * (b - a + 1)); return Object.assign({ id: 'random ' + seed + '/' + (k + 1), rules: [], title: 'Random test ' + (k + 1) }, this.mod.random({ rnd, int, pick: a => a[int(0, a.length - 1)] })); });
    return this.runAll(list).then(r => ({ runs, seed, compared: r.reduce((n, x) => n + x.compared, 0), different: r.filter(x => x.verdict !== 'same'), samples: r.slice(0, 3) }));
  }
  /* results of the last mvn test, and the tests that trace.json names for each rule */
  junit() {
    const d = path.join(ROOT, 'java', this.set, 'target', 'surefire-reports'), files = fs.existsSync(d) ? fs.readdirSync(d).filter(f => /^TEST-.*\.xml$/.test(f)) : []; if (!files.length) return null; const res = new Map(); let when = 0;
    for (const f of files) { const p = path.join(d, f); when = Math.max(when, fs.statSync(p).mtimeMs); for (const m of fs.readFileSync(p, 'utf8').matchAll(/<testcase\b([^>]*?)(\/>|>([\s\S]*?)<\/testcase>)/g)) { const a = k => (new RegExp('\\b' + k + '="([^"]*)"').exec(m[1]) || [])[1] || '', k = a('classname').split('.').pop() + '#' + a('name').replace(/\[.*$/, ''), s = /<(failure|error)\b/.test(m[3] || '') ? 'failed' : /<skipped\b/.test(m[3] || '') ? 'skipped' : 'passed'; const l = res.get(k) || []; l.push(s); res.set(k, l); } }
    if (walk(path.join(ROOT, 'java', this.set, 'src')).some(f => fs.statSync(f).mtimeMs > when)) return null; /* the source is newer than the results */
    const all = [...res.values()].flat(); return { when: new Date(when).toISOString(), passed: all.filter(x => x === 'passed').length, failed: all.filter(x => x === 'failed').length, skipped: all.filter(x => x === 'skipped').length, of: t => { const l = res.get(t); return !l ? 'not run' : l.includes('failed') ? 'failed' : l.includes('passed') ? 'passed' : 'skipped'; } };
  }
  runJunit() { return new Promise((ok, no) => { const p = spawn(process.platform === 'win32' ? 'mvn.cmd' : 'mvn', ['-q', '-B', '-f', path.join(ROOT, 'java', this.set, 'pom.xml'), 'test'], { env: process.env, shell: process.platform === 'win32' }); p.on('error', () => no(Error('Maven (mvn) is not installed'))); p.on('close', () => ok(this.junit())); }); }
  /* one line per rule: what the scenarios and the Java tests say */
  rows(results) {
    const j = this.junit(), tf = path.join(dir(this.set), 'trace.json'), trace = new Map((fs.existsSync(tf) ? json(tf) : []).map(t => [t.rule, t]));
    const list = this.rules.map(r => {
      const mine = results.filter(x => x.rules.includes(r.id)), d = this.decisions[r.id] || {}, tests = (trace.get(r.id) || {}).tests || [], t = tests.map(x => ({ name: x, result: j ? j.of(x) : 'not run' }));
      const status = mine.some(x => x.verdict === 'different') ? 'different' : mine.some(x => x.verdict === 'changed') ? 'changed' : mine.length ? 'same' : 'none';
      return { id: r.id, program: r.program, title: r.title, when: r.when, then: r.then, lines: r.lines, decision: d.decision || 'open', note: d.note || '', status, partly: mine.length ? this.mod.notCompared[r.id] || '' : '', reason: mine.length ? '' : this.mod.notCompared[r.id] || 'NO SCENARIO: nothing compares this rule yet', scenarios: mine.map(x => x.id), tests: t };
    });
    return { rows: list, junit: j && { when: j.when, passed: j.passed, failed: j.failed, skipped: j.skipped } };
  }
  /* what the agents of this set used, from migration/tokens.json (tools/tokens.js) */
  tokens() {
    const f = path.join(ROOT, 'migration', 'tokens.json'), { input, cost, add, summary } = require('../tokens.js'), d = fs.existsSync(f) ? json(f) : { agents: [] }, l = d.agents.filter(a => a.set === this.set); if (!l.length) return null;
    const all = add(l), by = [...new Set(l.map(a => a.agent))].map(n => { const x = add(l.filter(a => a.agent === n)); return { agent: n, input: input(x), reused: x.reused, sent: input(x) - x.reused, output: x.output, resent: x.resent }; }).sort((a, b) => b.input - a.input);
    return { ...summary(all), by, resent: all.resent, resentPercent: Math.round(100 * all.resent * (d.rate.write5m - d.rate.reused) / cost(all)), contexts: l.reduce((n, a) => n + a.largest, 0), report: Math.round(all.report / 4), agents: l.length };
  }
  /* the same task with and without the saving rules: tools/token-test */
  tokenTest() {
    const f = path.join(ROOT, 'migration', 'tokens.json'), g = path.join(__dirname, '..', 'token-test', 'results.json'); if (!fs.existsSync(f) || !fs.existsSync(g)) return null;
    const { input, total } = require('../tokens.js'), tests = json(f).tests || [], side = (task, rules) => { const l = tests.filter(t => t.task === task && t.rules === rules), n = l.length; return n ? { runs: n, cost: l.reduce((s, t) => s + total(t), 0) / n, input: l.reduce((s, t) => s + input(t), 0) / n, output: l.reduce((s, t) => s + t.output, 0) / n } : null; };
    const less = (a, b) => Math.round(100 * (1 - a / b)), groups = json(g).groups.map(x => { const rows = Object.entries(x.tasks).map(([k, t]) => ({ name: t.name, w: side(k, true), o: side(k, false), qw: t.with, qo: t.without })).filter(r => r.w && r.o).map(r => ({ ...r, less: less(r.w.cost, r.o.cost) })), sum = s => rows.reduce((n, r) => n + r[s].cost, 0); return { title: x.title, rule: x.rule, rows, less: less(sum('w'), sum('o')) }; }).filter(x => x.rows.length);
    return groups.length ? { groups, runs: tests.length } : null;
  }
  async full(runs = 40, seed = 1) {
    const results = await this.runAll(this.mod.scenarios), random = await this.random(runs, seed), x = this.rows(results);
    return { set: this.set, tokens: this.tokens(), tokenTest: this.tokenTest(), title: this.mod.title, when: new Date().toISOString(), rules: x.rows, junit: x.junit, scenarios: results, random, forms: (this.mod.forms || []).map(({ build, ...f }) => f), columns: this.mod.columns || {}, screens: this.mod.screens || {}, titles: this.mod.titles || {} };
  }
}
module.exports = { Engine, sets, ROOT };
