/* A small RPG IV emulator: executes programs straight from their source, on tables held as rows.
   Screen programs get their input from a script: see Machine.ask. The screen itself is modelled from the display file DDS.
   It supports only the operations listed in OPS and stops with an error on anything else, so it never guesses.
   It is a model of RPG written from the language rules. It is not IBM's compiler; final proof needs an IBM i. */
'use strict';
globalThis.RPG = globalThis.RPG || require('./rpg.js');
const up = s => String(s || '').toUpperCase();
const abs = x => x < 0n ? -x : x, gcd = (a, b) => { a = abs(a); b = abs(b); while (b) [a, b] = [b, a % b]; return a || 1n; };
/* exact fractions, so that rounding happens only where RPG stores a value */
const fr = (n, d = 1n) => { if (d === 0n) throw Error('RNX0102 divide by zero'); if (d < 0n) { n = -n; d = -d; } const g = gcd(n, d); return { n: n / g, d: d / g }; };
const parseNum = t => { const m = /^([+-]?)(\d*)(?:\.(\d*))?$/.exec(String(t).trim()); if (!m || !(m[2] || m[3])) throw Error('not a number: ' + t); const v = BigInt(m[2] + (m[3] || '') || '0'); return fr(m[1] === '-' ? -v : v, 10n ** BigInt((m[3] || '').length)); };
const add = (a, b) => fr(a.n * b.d + b.n * a.d, a.d * b.d), neg = a => ({ n: -a.n, d: a.d }), mul = (a, b) => fr(a.n * b.n, a.d * b.d), div = (a, b) => fr(a.n * b.d, a.d * b.n), cmp = (a, b) => { const x = a.n * b.d - b.n * a.d; return x < 0n ? -1 : x > 0n ? 1 : 0; };
function type(t) { if (/^ind$/i.test(String(t).trim())) return { char: 1, ind: true }; if (/^date$/i.test(String(t).trim())) return { date: true };
  const m = /^(packed|zoned|char)\((\d+)(?::(\d+))?\)$/i.exec(String(t).trim()); if (!m) throw Error('type not supported: ' + t); return m[1].toLowerCase() === 'char' ? { char: +m[2] } : { len: +m[2], dec: +(m[3] || 0) }; }
/* round or cut to the scale of the field, then apply its size: fixed-format operations drop high digits, EVAL fails */
function fit(v, t, half, evalOp, name) {
  const s = 10n ** BigInt(t.dec), x = abs(v.n) * s; let q = x / v.d; if (half && (x % v.d) * 2n >= v.d) q += 1n;
  const max = 10n ** BigInt(t.len); if (q >= max) { if (evalOp) throw Error('RNX0103 result too large for ' + name); q %= max; }
  return fr(v.n < 0n ? -q : q, s);
}
const show = (v, t) => { if (t.char) return v.replace(/ +$/, ''); const s = 10n ** BigInt(t.dec), q = v.n * s / v.d, a = abs(q).toString().padStart(t.dec + 1, '0'); return (q < 0n ? '-' : '') + (t.dec ? a.slice(0, -t.dec) + '.' + a.slice(-t.dec) : a); };
const read = (text, t) => t.char ? String(text).padEnd(t.char).slice(0, t.char) : fit(parseNum(text), t, false, true, 'input');

/* dates are held as a number of days */
const DAY = 86400000, isoDate = (y, m, d) => { const x = new Date(0); x.setUTCFullYear(y, m - 1, d); return y >= 1 && y <= 9999 && x.getUTCMonth() === m - 1 && x.getUTCDate() === d ? { date: Math.round(x / DAY) } : null; };
const fromNumber = v => { const n = Number(v.n / v.d); return n < 0 ? null : isoDate(Math.floor(n / 10000), Math.floor(n / 100) % 100, n % 100); };
const toNumber = v => { const x = new Date(v.date * DAY); return fr(BigInt(x.getUTCFullYear() * 10000 + (x.getUTCMonth() + 1) * 100 + x.getUTCDate())); };
const flag = b => typeof b === 'boolean' ? (b ? '1' : '0') : b;

class Machine {
  /* sources: Map name -> source; dds: tables and logical files; tables: Map name -> [{FIELD: text}] */
  constructor(sources, dds, tables, jobDate, reports) { Object.assign(this, { sources, dds, jobDate, reports: reports || new Map(), progs: new Map(), spool: [], steps: 0, order: new Map() }); this.tables = new Map([...tables].map(([n, rows]) => [n, rows.map(r => this.toRow(n, r))])); }
  /* screens: Map display file -> formats, from screenDds. ask(format, fields, rows) returns { key: 'ENTER' | 'F3' | 'F12', values: { FIELD: text }, rows: [{ index, values }] }.
     show(format, fields, rows) is told of every format that is written or displayed. locked: Set of 'TABLE|key|key' held by another job. */
  screenDds(screens, ask, show) { Object.assign(this, { screens, ask, shown: show }); return this; }
  def(n) { const b = this.dds.base.get(n) || n, t = this.dds.tables.get(b); if (!t) throw Error('no definition for table ' + n); return { base: b, fields: t.fields, keys: t.keys }; }
  toRow(n, r) { const o = {}; for (const [f, x] of this.def(n).fields) { if (r[f] == null) throw Error(n + ' has no column ' + f); o[f] = read(r[f], type(x.type)); } return o; }
  rows(n) { const d = this.def(n); return this.tables.get(d.base).map(r => Object.fromEntries([...d.fields].map(([f, x]) => [f, show(r[f], type(x.type))]))); }
  call(name, args) {
    let p = this.progs.get(name); if (!p) { if (!this.sources.has(name)) throw Error('no source for program ' + name); p = new Program(this, name, this.sources.get(name)); }
    this.progs.set(name, p); const out = p.run(args); if (p.lr) this.progs.delete(name); return out;
  }
}
const FLOW = { GOTO: 1, LEAVE: 2, ITER: 3, RETURN: 4, LEAVESR: 5 };
class Program {
  constructor(m, name, src) {
    this.m = m; this.name = name; this.P = RPG.parse(src); this.v = new Map(); this.t = new Map(); this.files = new Map(); this.lr = false;
    for (const x of this.P.vars.values()) if (x.kind !== 'constant' && x.kind !== 'ds') this.declare(x.name, type(x.type));
    for (const f of this.P.files) if (f.device === 'DISK') { const d = m.def(f.name); for (const [n, x] of d.fields) this.declare(n, type(x.type)); this.files.set(f.name, { d, keyed: f.keyed, pos: 0, cur: null, order: null }); }
    else if (f.device === 'PRINTER') { const r = m.reports.get(f.name); if (!r) throw Error('no definition for report ' + f.name); for (const l of r.values()) for (const x of l) this.declare(x.name, x.type); }
    else if (f.device === 'WORKSTN') { const d = m.screens && m.screens.get(f.name); if (!d) throw Error('no definition for screen ' + f.name); for (const l of d.formats.values()) for (const x of l.fields) this.declare(x.name, x.type); this.files.set(f.name, { screen: d, sfl: new Map(), changed: new Map() }); }
    else throw Error(name + ': device ' + f.device + ' is not supported');
  }
  /* INZ and the indicators of the screen */
  start() {
    this.indds = new Map(); for (const x of this.P.vars.values()) { if (x.kind === 'subfield' && /^ind$/i.test(x.type)) { const p = /pos\((\d+)\)/i.exec(x.keywords || ''); if (p) this.indds.set(+p[1], x.name); this.v.set(x.name, '0'); } const z = x.kind === 'standalone' && /\binz\(([^()]*)\)/i.exec(x.keywords || ''); if (z) this.assign({ line: x.line, op: 'INZ' }, x.name, this.expr(z[1])); }
  }
  declare(n, t) { if (!this.t.has(n)) { this.t.set(n, t); this.v.set(n, t.date ? isoDate(1, 1, 1) : t.char ? ' '.repeat(t.char) : fr(0n)); } }
  fail(s, why) { throw Error(this.name + ' L' + s.line + ' ' + s.op + ': ' + why); }
  run(args) {
    if (!this.indds) this.start();
    const e = this.P.entry; if (args.length !== e.length) throw Error(this.name + ' expects ' + e.length + ' parameters');
    e.forEach((p, i) => { const n = up(p.name); this.v.set(n, args[i]); }); this.lr = false; this.routine('(main)');
    return e.map(p => this.v.get(up(p.name)));
  }
  routine(n) {
    const g = this.P.routineMap.get(n), proc = g && g.kind === 'procedure'; if (!g) throw Error(this.name + ': no routine ' + n); if (proc && g.params && g.params.length) throw Error(this.name + ': procedure parameters are not supported');
    const kids = g.tree.children; let i = 0;
    while (i < kids.length) {
      try { this.block(kids.slice(i)); return; } catch (x) {
        if (x.flow === FLOW.RETURN && (n === '(main)' || proc)) return x.value; if (x.flow === FLOW.LEAVESR && n !== '(main)') return;
        if (x.flow === FLOW.GOTO) { const j = kids.findIndex(k => k.type === 'stmt' && k.s.op === 'TAG' && up(k.s.f1) === x.label); if (j >= 0) { i = j + 1; continue; } } throw x;
      }
    }
  }
  block(kids) {
    for (const k of kids) {
      if (++this.m.steps > 5e7) throw Error('too many steps: probably an endless loop'); if (this.m.deadline && this.m.steps % 1024 === 0 && Date.now() > this.m.deadline) throw Error('stopped after 15 seconds: too long or an endless loop');
      if (k.type === 'stmt') this.stmt(k.s);
      else if (k.type === 'if' || k.type === 'select') { const b = k.branches.find(b => b.kind === 'else' || b.kind === 'other' || this.test(b.cond)); if (b) this.block(b.children); }
      else if (k.type === 'loop' && k.loopKind !== 'for') { const u = k.loopKind === 'until'; if (u || this.test(k.cond)) do { try { this.block(k.children); } catch (x) { if (x.flow === FLOW.LEAVE) break; if (x.flow !== FLOW.ITER) throw x; } } while (u ? !this.test(k.cond) : this.test(k.cond)); }
      else throw Error(this.name + ': ' + k.type + ' is not supported');
    }
  }
  /* ---- expressions ---- */
  tokens(e) { const out = []; const re = /\s*(?:(?:d('\d{4}-\d\d-\d\d'))|('(?:[^']|'')*')|(\d+(?:\.\d*)?|\.\d+)|(\*(?:IN\w\w|ON|OFF|BLANKS?|ZEROS?|DATE|ISO|DAYS)\b)|(%?[A-Za-z#$@][\w#$@]*)|(<>|<=|>=|[-+*\/()=<>:]))/giy; let m, at = 0; while (at < e.length && e.slice(at).trim()) { re.lastIndex = at; m = re.exec(e); if (!m) throw Error(this.name + ': cannot read expression ' + e); at = re.lastIndex; out.push(m[1] ? { v: isoDate(+m[1].slice(1, 5), +m[1].slice(6, 8), +m[1].slice(9, 11)) } : m[2] ? { s: m[2].slice(1, -1).replace(/''/g, "'") } : m[3] ? { n: parseNum(m[3]) } : m[4] ? { w: up(m[4]) } : m[5] ? { w: up(m[5]) } : { o: m[6] }); } return out; }
  value(w) {
    if (/^\*IN\w\w$/.test(w)) return this.v.get(w) || '0'; if (w === '*ON') return '1'; if (w === '*OFF') return '0'; if (/^\*BLANK/.test(w)) return ''; if (/^\*ZERO/.test(w)) return fr(0n); if (w === '*DATE') return fr(BigInt(this.m.jobDate));
    const c = this.P.vars.get(w); if (c && c.kind === 'constant') return this.expr(c.value); if (!this.v.has(w)) throw Error(this.name + ': unknown field ' + w); return this.v.get(w);
  }
  bool(r) { if (typeof r === 'boolean') return r; if (r === '1' || r === '0') return r === '1'; throw Error(this.name + ': not a condition'); }
  builtin(n, a, e) {
    const bad = () => { throw Error(this.name + ': %' + n + ' is not supported in ' + e); }, num = x => x && x.n != null, iso = x => x && x.w === '*ISO', date = x => x && x.date != null;
    switch (n) {
      case 'FOUND': case 'EOF': { const f = a.length === 1 && a[0].w && this.files.get(a[0].w); if (!f) bad(); return !!f[n]; }
      case 'ERROR': if (a.length) bad(); return !!this.error;
      case 'DATE': { if (!num(a[0]) || !iso(a[1])) bad(); const d = fromNumber(a[0]); if (!d) throw Error('RNX0112 ' + this.name + ': not a valid date in ' + e); return d; }
      case 'DEC': if (!date(a[0]) || !iso(a[1])) bad(); return toNumber(a[0]);
      case 'DAYS': if (!num(a[0])) bad(); return { days: Number(a[0].n / a[0].d) };
      case 'DIFF': if (!date(a[0]) || !date(a[1]) || !a[2] || a[2].w !== '*DAYS') bad(); return fr(BigInt(a[0].date - a[1].date));
      case 'REM': if (!num(a[0]) || !num(a[1]) || a[0].d !== 1n || a[1].d !== 1n || !a[1].n) bad(); return fr(a[0].n % a[1].n);
      case 'CHAR': if (a.length !== 1 || !num(a[0]) || a[0].d !== 1n) bad(); return String(a[0].n);
      default: return bad();
    }
  }
  assign(s, n, r) {
    n = up(n); const t = this.t.get(n); r = flag(r); if (/^\*IN/.test(n)) { this.v.set(n, r); if (n === '*INLR') this.lr = r === '1'; return; }
    if (!t) this.fail(s, 'unknown field ' + n); if (t.date) { if (!r || r.date == null) this.fail(s, n + ' needs a date'); this.v.set(n, r); return; }
    if (t.char) { if (typeof r !== 'string') this.fail(s, n + ' needs text'); this.v.set(n, r.padEnd(t.char).slice(0, t.char)); return; }
    if (!r || r.n == null) this.fail(s, n + ' needs a number'); this.put(s, n, r, true);
  }
  expr(e) {
    const bool = r => this.bool(r);
    const t = this.tokens(e); let i = 0; const op = o => t[i] && t[i].o === o ? (i++, true) : false, word = w => t[i] && t[i].w === w ? (i++, true) : false;
    /* each argument with its value, or only its word when it names a file or a unit */
    const args = () => { const a = []; if (!op('(')) return a; if (op(')')) return a; do { const x = t[i], one = t[i + 1] && /^[:)]$/.test(t[i + 1].o || ''); if (one && x.w && (this.files.has(x.w) || /^\*(ISO|DAYS)$/.test(x.w))) { i++; a.push({ w: x.w }); } else a.push(or()); } while (op(':')); if (!op(')')) throw Error('missing ) in ' + e); return a; };
    const atom = () => { const x = t[i++]; if (!x) throw Error('incomplete expression ' + e); if (x.o === '(') { const v = or(); if (!op(')')) throw Error('missing ) in ' + e); return v; } if (x.o === '-') return neg(atom()); if (x.o === '+') return atom(); if (x.o) throw Error('unexpected ' + x.o + ' in ' + e); if (x.v) return x.v; if (x.w && x.w[0] === '%') return this.builtin(x.w.slice(1), args(), e); if (x.w && t[i] && t[i].o === '(' && this.P.routineMap.has(x.w)) { if (args().length) throw Error(this.name + ': procedure parameters are not supported'); return this.routine(x.w); } return x.s != null ? x.s : x.n || this.value(x.w); };
    const term = () => { let a = atom(); for (;;) { if (op('*')) a = mul(a, atom()); else if (op('/')) a = div(a, atom()); else return a; } };
    const sum = () => { let a = term(); for (;;) { if (op('+')) { const b = term(); a = typeof a === 'string' && typeof b === 'string' ? a + b : add(a, b); } else if (op('-')) a = add(a, neg(term())); else return a; } };
    const rel = () => { const a = sum(); for (const o of ['=', '<>', '<=', '>=', '<', '>']) if (op(o)) { const c = this.compare(a, sum(), e); return { '=': c === 0, '<>': c !== 0, '<=': c <= 0, '>=': c >= 0, '<': c < 0, '>': c > 0 }[o]; } return a; };
    const not = () => word('NOT') ? !bool(not()) : rel(), and = () => { let a = not(); while (word('AND')) { const b = bool(not()); a = bool(a) && b; } return a; }, or = () => { let a = and(); while (word('OR')) { const b = bool(and()); a = bool(a) || b; } return a; };
    const r = or(); if (i < t.length) throw Error('cannot read all of ' + e); return r;
  }
  compare(a, b, e) { a = flag(a); b = flag(b); if (a.date != null && b.date != null) return Math.sign(a.date - b.date); const s = typeof a === 'string'; if (s !== (typeof b === 'string')) throw Error(this.name + ': compares text with a number in ' + e); if (!s) return cmp(a, b); const n = Math.max(a.length, b.length); a = a.padEnd(n); b = b.padEnd(n); return a < b ? -1 : a > b ? 1 : 0; }
  test(c) { const r = this.expr(c); if (typeof r !== 'boolean' && r !== '0' && r !== '1') throw Error(this.name + ': not a condition: ' + c); return this.bool(r); }
  num(x) { const r = this.expr(x); if (typeof r !== 'object') throw Error(this.name + ': not a number: ' + x); return r; }
  put(s, n, v, evalOp) { n = up(n); const t = this.t.get(n); if (!t || t.char) this.fail(s, n + ' is not a number field'); this.v.set(n, fit(v, t, /H/.test(s.ext || ''), evalOp, n)); }
  /* ---- files ---- */
  file(s) { const f = s.io && this.files.get(s.io.file); if (!f) this.fail(s, 'file not found'); return f; }
  /* sorted once and kept until the table changes */
  sorted(f) {
    const all = this.m.tables.get(f.d.base); if (!f.keyed) return all; const c = this.m.order, id = f.d.base + '|' + f.d.keys.join('|'), ks = f.d.keys; if (c.has(id)) return c.get(id);
    const rows = all.slice().sort((a, b) => { for (const k of ks) { const c = this.compare(a[k], b[k], k); if (c) return c; } return 0; }); c.set(id, rows); return rows;
  }
  /* index of the first record with a key equal to or above kv */
  seek(f, kv) { let a = 0, b = f.order.length; while (a < b) { const m = (a + b) >> 1; if (this.keyCompare(f, f.order[m], kv) < 0) a = m + 1; else b = m; } return a; }
  keyFields(s) { return s.keyList ? s.keyList.fields : /^\(.*\)$/.test(s.f1 || '') ? s.f1.slice(1, -1).split(':').map(k => k.trim()) : [s.f1]; }
  keys(s, f) { const ks = this.keyFields(s); if (!this.P.fileMap.get(s.io.file).keyed || ks.length > f.d.keys.length) this.fail(s, 'the key does not fit the file'); return ks.map(k => this.expr(k)); }
  keyCompare(f, r, kv) { for (let j = 0; j < kv.length; j++) { const c = this.compare(r[f.d.keys[j]], kv[j], 'key'); if (c) return c; } return 0; }
  lock(s, f, r) { if (this.m.locked && this.P.fileMap.get(s.io.file).usage.update && this.m.locked.has([f.d.base, ...f.d.keys.map(k => show(r[k], type(f.d.fields.get(k).type)))].join('|'))) throw Error('RNX1218 ' + this.name + ' L' + s.line + ': record in use by another job'); }
  /* ---- screens ---- */
  fields(l) { return Object.fromEntries(l.fields.map(x => [x.name, show(this.v.get(x.name), x.type)])); }
  on(f, l, k) { const c = l.when[k]; return !!c && c.every(x => { const n = this.indds.get(x.ind); if (!n) throw Error(this.name + ': no name for screen indicator ' + x.ind); return (this.v.get(n) === '1') !== x.not; }); }
  screenWrite(s, f) {
    const l = f.screen.formats.get(s.io.format); if (!l) this.fail(s, 'no screen format ' + s.io.format);
    if (l.sfl) { const n = up((new RegExp('sfile\\(\\s*' + s.io.format + '\\s*:\\s*(\\w+)', 'i').exec(this.P.fileMap.get(s.io.file).keywords) || [])[1]), rows = f.sfl.get(s.io.format) || [], at = this.value(n); if (Number(at.n) !== rows.length + 1) this.fail(s, 'subfile records must be written one after another'); rows.push(this.fields(l)); f.sfl.set(s.io.format, rows); return; }
    if (l.control && this.on(f, l, 'SFLCLR')) { f.sfl.set(l.control, []); return; }
    this.m.shown(s.io.format, this.fields(l), null);
  }
  screenAsk(s, f) {
    const l = f.screen.formats.get(s.io.format); if (!l || l.sfl) this.fail(s, 'cannot display format ' + s.io.format); const rows = l.control ? this.on(f, l, 'SFLDSP') ? f.sfl.get(l.control) || [] : [] : null;
    this.m.shown(s.io.format, this.fields(l), rows); const a = this.m.ask(s.io.format, this.fields(l), rows); if (l.control) f.changed.set(l.control, []);
    const typed = (x, v) => { if (x.values && !x.values.includes(String(v).trim())) throw Error('the screen refuses ' + v + ' in ' + x.name); if (x.type.char && String(v).length > x.type.char) throw Error('the text does not fit in ' + x.name); return read(x.type.char && !x.lower ? [...String(v)].map(c => up(c).length === c.length ? up(c) : c).join('') : v, x.type); };
    for (const [k, i] of f.screen.keys) { const n = this.indds.get(i); if (n) this.v.set(n, a.key === k ? '1' : '0'); }
    if (a.key !== 'ENTER') { if (!f.screen.keys.has(a.key)) throw Error('the screen has no key ' + a.key); return; } /* CA keys send no data */
    for (const [n, v] of Object.entries(a.values || {})) { const x = l.fields.find(x => x.name === n && x.input); if (!x) throw Error('no input field ' + n + ' on ' + s.io.format); this.v.set(n, typed(x, v)); }
    if (a.rows && a.rows.length) { const c = f.screen.formats.get(l.control); f.changed.set(l.control, a.rows.slice().sort((p, q) => p.index - q.index).map(r => { if (!rows[r.index]) throw Error('no line ' + r.index + ' on ' + s.io.format); const o = Object.fromEntries(c.fields.map(x => [x.name, read(rows[r.index][x.name], x.type)])); for (const [n, v] of Object.entries(r.values)) o[n] = typed(c.fields.find(x => x.name === n && x.input), v); return o; })); }
  }
  load(f, r) { f.cur = r; for (const n of f.d.fields.keys()) this.v.set(n, r[n]); }
  ind(c, on) { if (c) this.v.set('*IN' + c, on ? '1' : '0'); }
  stmt(s) {
    if (s.condInd && (this.value('*IN' + s.condInd.ind) === '1') === s.condInd.neg) return;
    const f1 = s.f1 || s.result, op = s.op;
    switch (op) {
      /* position before the first record with a key equal to or above the search key; a key list may be shorter than the key of the file */
      case 'SETLL': {
        const f = this.file(s); if (s.hi || s.lo || s.eq) this.fail(s, 'result indicators are not supported'); f.EOF = false; f.order = this.sorted(f); f.pos = 0; if (up(s.f1) === '*LOVAL') return;
        f.pos = this.seek(f, this.keys(s, f)); return;
      }
      /* the next record if its key equals the search key; otherwise end of file, and the program must position again before it reads on */
      case 'READE': {
        const f = this.file(s); if (!s.eq) this.fail(s, 'an end of file indicator is needed'); if (!f.order || f.pos < 0) this.fail(s, 'the file is not positioned');
        const kv = this.keys(s, f), r = f.order[f.pos], hit = r && this.keyCompare(f, r, kv) === 0; this.ind(s.eq, !hit); f.EOF = !hit; if (hit) { f.pos++; this.load(f, r); } else f.pos = -1; return;
      }
      case 'READ': { const f = this.file(s); if (!f.order) f.order = this.sorted(f); if (f.pos < 0) this.fail(s, 'the file is not positioned'); const r = f.order[f.pos]; this.ind(s.eq, !r); f.EOF = !r; if (r) { f.pos++; this.load(f, r); } return; }
      case 'CHAIN': { const f = this.file(s), ks = this.keyFields(s), kv = ks.map(k => this.expr(k)); f.order = this.sorted(f); const i = f.order.findIndex(r => kv.every((k, j) => this.compare(r[f.d.keys[j]], k, 'key') === 0)); this.ind(s.hi, i < 0); f.FOUND = i >= 0; if (i >= 0) { f.EOF = false; this.lock(s, f, f.order[i]); f.pos = i + 1; this.load(f, f.order[i]); } return; }
      case 'UPDATE': { const f = this.file(s); if (!f.cur) this.fail(s, 'no record was read'); for (const n of f.d.fields.keys()) f.cur[n] = this.v.get(n); f.cur = null; this.m.order.clear(); return; }
      case 'WRITE': {
        const pf = this.P.fileMap.get(s.io.file); if (pf && pf.device === 'PRINTER') { const r = this.m.reports.get(pf.name).get(s.io.format); if (!r) this.fail(s, 'no report format ' + s.io.format); this.m.spool.push({ program: this.name, report: pf.name, format: s.io.format, fields: Object.fromEntries(r.map(x => [x.name, show(this.v.get(x.name), this.t.get(x.name))])) }); return; }
        const f = this.file(s), r = {}; if (f.screen) { this.screenWrite(s, f); return; } for (const n of f.d.fields.keys()) r[n] = this.v.get(n); this.m.tables.get(f.d.base).push(r); this.m.order.clear(); return;
      }
      case 'DELETE': { const f = this.file(s); if (!f.cur) this.fail(s, 'no record was read'); const t = this.m.tables.get(f.d.base); t.splice(t.indexOf(f.cur), 1); f.cur = null; this.m.order.clear(); return; }
      case 'EXFMT': { const f = this.file(s); if (!f.screen) this.fail(s, 'not a screen'); this.screenAsk(s, f); return; }
      case 'READC': { const f = this.file(s), r = (f.changed.get(s.io.format) || []).shift(); f.EOF = !r; if (r) for (const [n, v] of Object.entries(r)) this.v.set(n, v); return; }
      case 'TEST': { if (!/^D?E?D?$/i.test(s.ext || '') || !/D/i.test(s.ext) || !/E/i.test(s.ext) || !/^\*iso$/i.test(s.f2)) this.fail(s, 'only TEST(DE) *ISO is supported'); const v = this.value(up(s.result)); if (v.n == null) this.fail(s, 'only number fields are supported'); this.error = !fromNumber(v); return; }
      case 'CALLP': {
        const c = s.calls && s.calls[0], m = /^[^(]*\((.*)\)\s*$/.exec(s.expr || ''), a = m && m[1].trim() ? m[1].split(':').map(x => up(x.trim())) : []; if (!c || s.calls.length !== 1 || !m) this.fail(s, 'cannot read this call');
        if (c.type === 'proc') { if (a.length) this.fail(s, 'procedure parameters are not supported'); this.routine(up(c.name)); return; }
        if (a.some(n => !this.v.has(n))) this.fail(s, 'only fields can be passed to a program'); const back = this.m.call(c.name, a.map(n => this.v.get(n))); a.forEach((n, i) => this.v.set(n, back[i])); return;
      }
      case 'EXSR': this.routine(up(s.f2)); return;
      case 'Z-ADD': this.put(s, s.result, this.num(s.f2)); return; case 'Z-SUB': this.put(s, s.result, neg(this.num(s.f2))); return;
      case 'ADD': this.put(s, s.result, add(this.num(f1), this.num(s.f2))); return; case 'SUB': this.put(s, s.result, add(this.num(f1), neg(this.num(s.f2)))); return;
      case 'MULT': this.put(s, s.result, mul(this.num(f1), this.num(s.f2))); return; case 'DIV': this.put(s, s.result, div(this.num(f1), this.num(s.f2))); return;
      case 'EVAL': {
        const n = up(s.target); let r = this.expr(s.rhs); if (s.aop === '+=') { const o = this.value(n); if (r.days != null && o.date != null) r = { date: o.date + r.days }; else if (o.n != null && r.n != null) r = add(o, r); else this.fail(s, 'this += is not supported'); } else if (s.aop !== '=') this.fail(s, 'only = and += are supported');
        this.assign(s, n, r); return;
      }
      case 'MOVE': { const n = up(s.result), r = this.expr(s.f2), t = this.t.get(n); if (/^\*IN/.test(n)) { this.v.set(n, r); return; } if (!t || !t.char || typeof r !== 'string') this.fail(s, 'only text to text is supported'); if (/^\*BLANK/i.test(s.f2)) this.v.set(n, ' '.repeat(t.char)); else this.v.set(n, r.length >= t.char ? r.slice(-t.char) : this.v.get(n).slice(0, t.char - r.length) + r); return; }
      case 'SETON': case 'SETOFF': for (const c of s.setInds) { this.ind(c, op === 'SETON'); if (c === 'LR') this.lr = op === 'SETON'; } return;
      case 'CALL': { const c = s.calls[0], ns = c.params.map(up), back = this.m.call(c.name, ns.map(n => this.v.get(n))); ns.forEach((n, i) => this.v.set(n, back[i])); return; }
      case 'GOTO': throw { flow: FLOW.GOTO, label: up(s.f2) }; case 'LEAVE': case 'ITER': case 'LEAVESR': throw { flow: FLOW[op] }; case 'RETURN': throw { flow: FLOW.RETURN, value: s.expr ? this.expr(s.expr) : undefined };
      case 'TAG': case 'PARM': case 'PLIST': case 'KLIST': case 'KFLD': if (op === 'PARM' && (s.f1 || s.f2)) this.fail(s, 'PARM with factor 1 or 2 is not supported'); return;
      default: this.fail(s, 'this operation is not supported by the emulator');
    }
  }
}
/* report formats and their fields from printer file DDS */
function reportDds(extra) {
  const R = new Map();
  for (const f of extra) if (f.ext === 'prtf') { const m = new Map(); let cur = null; for (const l of f.src.replace(/\r/g, '').split('\n')) { if (up(l[5]) !== 'A' || l[6] === '*') continue; const n = up(l.slice(18, 28).trim()), t = l[16]; if (!n) continue; if (up(t) === 'R') { cur = []; m.set(n, cur); continue; } const len = +l.slice(29, 34), dt = up((l[34] || '').trim()), dec = l.slice(35, 37).trim(); cur.push({ name: n, type: dt === 'A' || !dt && !dec ? { char: len } : { len, dec: +dec } }); } R.set(up(f.name), m); }
  return R;
}
/* screen formats, their fields, subfiles and function keys from display file DDS; Map screen -> { formats, keys } */
function screenDds(extra) {
  const S = new Map();
  for (const f of extra) if (f.ext === 'dspf') {
    const formats = new Map(), keys = new Map(); let cur = null, field = null;
    for (const l of f.src.replace(/\r/g, '').split('\n')) {
      if (up(l[5]) !== 'A' || l[6] === '*') continue; const n = up(l.slice(18, 28).trim()), w = l.slice(44).trim(), when = [...l.slice(6, 16).matchAll(/(N?)(\d\d)/gi)].map(x => ({ ind: +x[2], not: !!x[1] })), key = /^C[AF](\d\d)\((\d\d)/i.exec(w);
      if (key) { if (/^CF/i.test(w)) throw Error('CF keys are not supported'); keys.set('F' + +key[1], +key[2]); continue; }
      if (up(l[16]) === 'R') { cur = { fields: [], when: {}, sfl: /^SFL$/i.test(w), control: up((/SFLCTL\((\w+)\)/i.exec(w) || [])[1]) || null }; field = null; formats.set(n, cur); continue; }
      if (n) { const len = +l.slice(29, 34), dt = up((l[34] || '').trim()), dec = l.slice(35, 37).trim(); field = { name: n, type: dt === 'A' || !dt && !dec ? { char: len } : { len, dec: +dec }, input: /[BI]/i.test(l[37] || '') }; cur.fields.push(field); }
      else if (l.slice(38, 44).trim()) field = null;
      const k = /^(SFL\w+)/i.exec(w); if (k && cur && !n) cur.when[up(k[1])] = when; if (field && /CHECK\(LC\)/i.test(w)) field.lower = true; const v = field && /VALUES\(([^)]*)\)/i.exec(w); if (v) field.values = [...v[1].matchAll(/'([^']*)'/g)].map(x => x[1].trim());
    }
    S.set(up(f.name), { formats, keys });
  }
  return S;
}
module.exports = { Machine, reportDds, screenDds, parseNum, read, type, show };
