'use strict';
/* Runs the planned and random tests of one flow or set through the RPG source (emulator) and through the Java, and compares every line.
   A flow takes part when it has migration/<flow>/scenarios.js; migration/README.md says what that file holds. The result goes to migration/<flow>/results.json,
   which the Results tab of the dashboard shows.   node tools/analyzer/cli.js flows results <flow>|all [--github <run id>] */
const fs = require('fs'), os = require('os'), path = require('path'), { spawn, spawnSync } = require('child_process');
const { Machine, reportDds } = require('../analyzer/run.js'), ROOT = process.cwd(), json = f => JSON.parse(fs.readFileSync(f, 'utf8')), dir = set => path.join(ROOT, 'migration', set);
const env = Object.assign({}, process.env); delete env.JAVA_TOOL_OPTIONS; delete env._JAVA_OPTIONS;
const walk = d => fs.existsSync(d) ? fs.readdirSync(d, { withFileTypes: true }).flatMap(f => f.isDirectory() ? walk(path.join(d, f.name)) : [path.join(d, f.name)]) : [];
const sets = () => fs.readdirSync(path.join(ROOT, 'migration')).filter(s => fs.existsSync(path.join(dir(s), 'scenarios.js')));

class Engine {
  constructor(set, R) {
    if (!sets().includes(set)) throw Error('migration/' + set + '/scenarios.js is missing'); this.set = set; this.R = R; this.mod = require(path.join(dir(set), 'scenarios.js'));
    this.rules = json(path.join(dir(set), 'rules.json')); const ids = new Set(this.rules.map(r => r.id));
    for (const r of [...this.mod.scenarios.flatMap(s => s.rules), ...Object.keys(this.mod.notCompared)]) if (!ids.has(r)) throw Error('scenarios.js names an unknown rule ' + r);
  }
  /* always from the current source, into a folder of its own */
  compile() {
    const src = path.join(ROOT, 'java', this.set, 'src/main/java'); this.classes = fs.mkdtempSync(path.join(os.tmpdir(), 'results-java-')); const list = path.join(this.classes, 'sources.txt');
    fs.writeFileSync(list, walk(src).filter(f => f.endsWith('.java')).map(f => '"' + f.replace(/\\/g, '/') + '"').join('\n'));
    const j = spawnSync('javac', ['--release', '17', '-d', this.classes, '@' + list], { encoding: 'utf8', env }); if (j.status !== 0) throw Error('the Java does not compile: ' + (j.stderr || j.error)); return this;
  }
  close() { if (this.classes) fs.rmSync(this.classes, { recursive: true, force: true }); }
  machine(tables, jobDate) { return new Machine(new Map([...this.R.G.progs].map(([n, g]) => [n, g.src])), this.R.D, new Map(Object.entries(tables)), jobDate, reportDds(this.R.extra)); }
  rpg(sc) { try { return Object.assign({ error: '' }, this.mod.rpg(this, sc)); } catch (e) { return { rows: [], tables: [], error: e.message }; } }
  java(sc) {
    const d = fs.mkdtempSync(path.join(os.tmpdir(), 'results-'));
    return new Promise((ok, no) => {
      const p = spawn('java', ['-Xshare:auto', '-XX:TieredStopAtLevel=1', '-cp', this.classes, ...this.mod.javaInput(sc, d)], { env }), out = []; let err = ''; const t = setTimeout(() => p.kill(), 60000);
      p.stdout.on('data', x => out.push(x)); p.stderr.on('data', x => err += x); p.on('error', no);
      p.on('close', (code, signal) => { clearTimeout(t); const error = code || signal ? err.trim().split('\n')[0] || 'exit code ' + (code || signal) : ''; try { ok(Object.assign({ error }, this.mod.javaOutput(sc, d, Buffer.concat(out).toString('utf8')))); } catch (e) { ok({ rows: [], tables: [], error: error || e.message }); } });
    }).finally(() => fs.rmSync(d, { recursive: true, force: true }));
  }
  /* [RPG line, Java line, equal]; equal lines are lined up, everything else is a difference */
  align(a, b) {
    const out = [], tail = []; let s = 0, n = a.length, m = b.length; while (s < n && s < m && a[s] === b[s]) { out.push([a[s], b[s], true]); s++; } while (n > s && m > s && a[n - 1] === b[m - 1]) { n--; m--; tail.unshift([a[n], b[m], true]); }
    const A = a.slice(s, n), B = b.slice(s, m); if (A.length * B.length > 4e6) { for (let i = 0; i < Math.max(A.length, B.length); i++) out.push([A[i] ?? null, B[i] ?? null, false]); return out.concat(tail); }
    const L = Array.from({ length: A.length + 1 }, () => new Int32Array(B.length + 1)); for (let i = A.length - 1; i >= 0; i--) for (let j = B.length - 1; j >= 0; j--) L[i][j] = A[i] === B[j] ? L[i + 1][j + 1] + 1 : Math.max(L[i + 1][j], L[i][j + 1]);
    for (let i = 0, j = 0; i < A.length || j < B.length;) if (i < A.length && j < B.length && A[i] === B[j]) out.push([A[i++], B[j++], true]); else if (j >= B.length || i < A.length && L[i + 1][j] >= L[i][j + 1]) out.push([A[i++], null, false]); else out.push([null, B[j++], false]);
    return out.concat(tail);
  }
  async run(sc) {
    const r = this.rpg(sc), j = await this.java(sc), lines = this.align(r.rows, j.rows), tables = this.align(r.tables, j.tables), bad = [...lines, ...tables].filter(x => !x[2]).length;
    /* an approved change: scenarios.js works out from the RPG output what Java must give instead; Java must give exactly that */
    const want = bad && !r.error && !j.error && this.mod.approved ? this.mod.approved(r.rows, sc) : null, changed = !!want && this.align(want, j.rows).every(x => x[2]) && tables.every(x => x[2]);
    const lack = (o, n, own) => [...(sc.expect || []), ...(own || [])].filter(w => ![...o.rows, ...o.tables].includes(w)).map(x => n + ' does not give: ' + x), missing = [...lack(r, 'RPG', sc.expectRpg), ...lack(j, 'Java', sc.expectJava)], clean = !r.error && !j.error && !missing.length;
    /* a planned test says itself whether it shows an approved change; a random test may or may not */
    const verdict = !clean ? 'different' : !bad ? sc.changed ? 'different' : 'same' : changed && (sc.changed || !sc.rules.length) ? 'changed' : 'different', same = verdict !== 'different';
    const cut = l => { if (l.length <= 40) return { lines: l, hidden: 0 }; const q = l.filter((x, i) => !x[2] || i < 6 || i >= l.length - 6).slice(0, 80); return { lines: q, hidden: l.length - q.length }; };
    /* of the tables only the rows that the run added or changed, and every difference */
    const old = new Set(this.mod.before(sc)), moved = tables.filter(x => !x[2] || !old.has(x[0]));
    return { id: sc.id, rules: sc.rules, title: sc.title, input: this.mod.describe(sc), verdict, note: same ? '' : clean && !bad ? 'Both give the same result, but the approved change should show here' : missing.length ? missing.slice(0, 5).join('; ') : r.error || j.error ? 'RPG: ' + (r.error || 'ended normally') + ' / Java: ' + (j.error || 'ended normally') : bad + ' line(s) differ', output: cut(lines), tables: Object.assign(cut(moved), { unchanged: tables.length - moved.length }), compared: lines.length + tables.length, page: sc.page && j.page || '' };
  }
  async runAll(list) { const out = Array(list.length); let i = 0; const n = Math.max(1, Math.min(4, os.cpus().length - 1)); await Promise.all(Array.from({ length: n }, async () => { while (i < list.length) { const k = i++; out[k] = await this.run(list[k]); } })); return out; }
  async random(runs, seed) {
    const list = Array.from({ length: runs }, (_, k) => { let S = (seed * 100003 + k) | 0; const rnd = () => { S = (S + 0x6D2B79F5) | 0; let t = Math.imul(S ^ S >>> 15, 1 | S); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }, int = (a, b) => a + Math.floor(rnd() * (b - a + 1)); return Object.assign({ id: 'random ' + seed + '/' + (k + 1), rules: [], title: 'Random test ' + (k + 1) }, this.mod.random({ rnd, int, pick: a => a[int(0, a.length - 1)] })); });
    const r = await this.runAll(list), bad = r.filter(x => x.verdict === 'different'), chg = r.filter(x => x.verdict === 'changed'); return { runs, seed, changed: chg.length, compared: r.reduce((n, x) => n + x.compared, 0), different: bad.length, samples: (bad.length ? bad : [...chg.slice(0, 1), ...r.filter(x => x.verdict === 'same')]).slice(0, 3) };
  }
  async full(runs, seed, junit) {
    const done = await this.runAll(this.mod.scenarios), random = await this.random(runs, seed), f = path.join(dir(this.set), 'trace.json'), trace = new Map((fs.existsSync(f) ? json(f) : []).map(t => [t.rule, t]));
    const df = path.join(dir(this.set), 'decisions.json'), dec = fs.existsSync(df) ? json(df) : {}, rules = this.rules.map(r => { const mine = done.filter(x => x.rules.includes(r.id)), why = this.mod.notCompared[r.id] || ''; return { id: r.id, status: mine.some(x => x.verdict === 'different') ? 'different' : mine.some(x => x.verdict === 'changed') && (dec[r.id] || {}).decision === 'change' ? 'changed' : mine.length ? 'same' : 'none', partly: mine.length ? why : '', reason: mine.length ? '' : why || 'NO TEST: nothing compares this rule yet', scenarios: mine.map(x => x.id), tests: ((trace.get(r.id) || {}).tests || []).length }; });
    return { set: this.set, when: new Date().toISOString().slice(0, 10), rules, scenarios: done, random, junit, columns: this.mod.columns, titles: this.mod.titles };
  }
}
/* the Java tests: from a finished GitHub run when its Java is the Java of this folder, otherwise run here without the database tests */
function junit(set, runId) {
  if (runId) {
    const gh = a => { const r = spawnSync('gh', a, { encoding: 'utf8', maxBuffer: 1 << 28 }); if (r.status !== 0) throw Error('gh: ' + (r.stderr || r.error)); return r.stdout; }, run = JSON.parse(gh(['run', 'view', runId, '--json', 'headSha,url,createdAt']));
    if (spawnSync('git', ['diff', '--quiet', run.headSha, '--', 'java/' + set]).status !== 0) throw Error('the Java of ' + set + ' is not the Java that run ' + runId + ' tested');
    const m = [...gh(['run', 'view', runId, '--log']).matchAll(new RegExp('^' + set + '\\t.*Tests run: (\\d+), Failures: (\\d+), Errors: (\\d+), Skipped: (\\d+)\\s*$', 'gm'))].pop(); if (!m) throw Error('run ' + runId + ' has no Java tests of ' + set);
    const [all, f, e, s] = m.slice(1).map(Number); return { passed: all - f - e - s, failed: f + e, skipped: s, where: 'on GitHub, with a test database', url: run.url, on: run.createdAt.slice(0, 10) };
  }
  const r = spawnSync('bash', ['tools/java-check.sh', set], { encoding: 'utf8', env }), m = /run (\d+), passed (\d+), failed (\d+), skipped (\d+)/.exec(r.stdout || ''); return m ? { passed: +m[2], failed: +m[3], skipped: +m[4], where: 'on this computer', on: new Date().toISOString().slice(0, 10) } : null;
}
async function results(R, set, o = {}) {
  const e = new Engine(set, R); try { e.compile(); const x = await e.full(o.runs || 100, o.seed || 1, junit(set, o.github)); fs.writeFileSync(path.join(dir(set), 'results.json'), JSON.stringify(x) + '\n'); return x; } finally { e.close(); }
}
module.exports = { Engine, sets, results };
