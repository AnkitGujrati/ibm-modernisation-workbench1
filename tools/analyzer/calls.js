/* Calls between programs: links several analyzed members and walks the call chain from start to end. */
(function (root) {
'use strict';
const RPG = root.RPG || require('./rpg.js');
const up = s => String(s || '').toUpperCase();
const bare = n => up(n).split('/').pop().trim();
const LIMIT = 4000;

/* programs: [{ name, src }] */
function build(list) {
  const progs = new Map();
  for (const it of list) { const name = up(it.name), P = RPG.parse(it.src); progs.set(name, { name, src: it.src, P, title: titleOf(P, name) }); }
  /* prototypes and exported procedures of every member can resolve calls in the others */
  const protos = new Map(), exported = new Map();
  for (const g of progs.values()) {
    for (const pr of g.P.protos.values()) if (pr.extpgm && !pr.dynamic && !protos.has(pr.name)) protos.set(pr.name, pr.extpgm);
    for (const r of g.P.routines) if (r.kind === 'procedure' && r.exported && !exported.has(r.name)) exported.set(r.name, g.name);
  }
  const G = { progs, cache: new Map() };

  function targets(c) {
    if (!c.external) return [{ kind: 'routine', name: c.name }];
    if (c.dynamic) return c.candidates && c.candidates.length ? c.candidates.map(n => ({ kind: 'pgm', name: bare(n), through: c.name })) : [{ kind: 'unknown', name: c.name }];
    if (c.type === 'pgm') return [{ kind: 'pgm', name: bare(c.name) }];
    for (const n of [c.name, c.via]) {
      const k = up(n);
      if (exported.has(k)) return [{ kind: 'proc', name: k, module: exported.get(k) }];
      if (protos.has(k)) return [{ kind: 'pgm', name: bare(protos.get(k)) }];
    }
    return [{ kind: 'proc', name: c.name, module: null }];
  }
  /* calls made by one routine of one program, in source order, repeated calls to one target joined */
  G.edges = (prog, routine) => {
    const key = prog + '|' + routine; if (G.cache.has(key)) return G.cache.get(key);
    const g = progs.get(prog), out = [], idx = new Map();
    if (g) {
      if (routine === '(main)') for (const r of g.P.routines) if (r.name === '*INZSR' && r.stmts.length) out.push({ kind: 'routine', name: r.name, prog, routine, at: [], auto: 'runs automatically when the program starts' });
      for (const c of g.P.calls) if (c.from === routine) for (const t of targets(c)) {
        const k = t.kind + ':' + (t.module || '') + ':' + t.name;
        let e = idx.get(k);
        if (!e) { e = Object.assign({ prog, routine, at: [] }, t); idx.set(k, e); out.push(e); }
        if (!e.at.some(a => a.line === c.line)) e.at.push({ line: c.line, when: c.when, loop: c.loop, params: c.params && c.params.length ? c.params : argsOf(g.P, c) });
      }
      if (routine === '(main)') for (const r of g.P.routines) if (r.name === '*PSSR' && !r.calledBy.length && r.stmts.length) out.push({ kind: 'routine', name: r.name, prog, routine, at: [], auto: 'runs when an error is not handled' });
    }
    G.cache.set(key, out); return out;
  };
  const reachRoutines = prog => {
    const seen = new Map([['(main)', []]]), q = ['(main)'];
    while (q.length) { const r = q.shift(); for (const e of G.edges(prog, r)) if (e.kind === 'routine' && !seen.has(e.name)) { seen.set(e.name, seen.get(r).concat(r)); q.push(e.name); } }
    return seen;
  };
  /* every program-to-program call; path = routines run on the way to the call */
  G.links = [];
  for (const g of progs.values()) {
    const reach = reachRoutines(g.name);
    for (const r of g.P.routines) for (const e of G.edges(g.name, r.name)) if (e.kind !== 'routine' && !(e.kind === 'proc' && e.module === g.name))
      G.links.push(Object.assign({}, e, { path: reach.has(r.name) ? reach.get(r.name) : null, unreached: !reach.has(r.name) && !r.exported }));
  }
  const targetProg = e => e.kind === 'proc' ? e.module : e.name;
  G.targetProg = targetProg;
  G.callers = new Map(); G.callees = new Map(); G.missing = new Map();
  const addTo = (m, k, v) => { if (!m.has(k)) m.set(k, []); if (!m.get(k).includes(v)) m.get(k).push(v); };
  for (const e of G.links) {
    const t = targetProg(e) || e.name;
    addTo(G.callers, t, e.prog); addTo(G.callees, e.prog, t);
    if (!progs.has(t)) addTo(G.missing, t, e.prog);
  }
  G.reach = (start, back) => {
    const m = back ? G.callers : G.callees, seen = new Set([start]), q = [start];
    while (q.length) for (const n of m.get(q.shift()) || []) if (!seen.has(n)) { seen.add(n); q.push(n); }
    return seen;
  };
  const real = [...progs.keys()].filter(n => progs.get(n).P.stmts.length);
  G.starts = real.filter(n => !(G.callers.get(n) || []).some(c => c !== n)).sort((a, b) => G.reach(b).size - G.reach(a).size || a.localeCompare(b));
  G.best = G.starts[0] || real.slice().sort((a, b) => G.reach(b).size - G.reach(a).size)[0] || null;

  /* full call tree. routines=true also shows subroutines and procedures as levels */
  G.tree = (start, routines) => {
    let count = 0; G.cut = false;
    const make = (kind, name, prog, routine, edge, trail) => {
      count++;
      const id = kind === 'routine' ? prog + '|' + routine : kind === 'proc' ? prog + '|' + routine : name + '|(main)';
      const n = { kind, name, prog, routine, edge, children: [], loaded: kind === 'unknown' ? false : !!(prog && progs.has(prog)) };
      if (trail.includes(id)) { n.repeat = true; return n; }
      if (!n.loaded) return n;
      const next = trail.concat(id);
      const list = routines ? G.edges(prog, routine) : flat(prog, routine);
      for (const e of list) {
        if (count >= LIMIT) { G.cut = true; break; }
        if (e.kind === 'routine') n.children.push(make('routine', e.name, prog, e.name, e, next));
        else if (e.kind === 'proc') n.children.push(make('proc', e.name, e.module, e.name, e, next));
        else n.children.push(make(e.kind, e.name, e.name, '(main)', e, next));
      }
      return n;
    };
    const flat = (prog, from) => {
      const out = [], seen = new Set();
      const go = (r, path) => { if (seen.has(r)) return; seen.add(r); for (const e of G.edges(prog, r)) if (e.kind === 'routine') go(e.name, path.concat(r)); else out.push(Object.assign({}, e, { path })); };
      go(from, []); return out;
    };
    return make('pgm', start, start, '(main)', null, []);
  };
  return G;
}
function argsOf(P, c) {
  const s = P.stmts[c.stmt], k = c.via || c.name;
  const m = new RegExp('(?:^|[^\\w#$@%])' + k.replace(/[$.*+?^()[\]{}|\\]/g, '\\$&') + '\\s*\\(', 'i').exec(s.expr || s.rhs || s.f2 || '');
  if (!m) return [];
  const t = (s.expr || s.rhs || s.f2).slice(m.index + m[0].length), out = []; let cur = '', d = 0, q = false;
  for (const ch of t) {
    if (ch === "'") q = !q;
    if (!q) { if (ch === '(') d++; else if (ch === ')') { if (d === 0) break; d--; } else if (ch === ':' && d === 0) { out.push(cur.trim()); cur = ''; continue; } }
    cur += ch;
  }
  if (cur.trim()) out.push(cur.trim());
  return out;
}
function titleOf(P, name) {
  for (let i = 0; i < Math.min(12, P.lines.length); i++) {
    if (!/^\s*(?:[HFDC]?\*(?!\*)|\/\/)/i.test(P.lines[i])) continue;
    const t = P.lines[i].replace(/^\s*(?:[HFDC]?\*|\/\/)[\s*\/=-]*/i, '').trim(); if (!t) continue;
    return up(t).startsWith(name) ? t.slice(name.length).replace(/^[\s:-]+/, '') : t;
  }
  return '';
}
const label = (g, r) => r === '(main)' ? 'main line' : (() => { const x = g && g.P.routineMap.get(r); return (x && x.kind === 'procedure' ? 'procedure ' : 'subroutine ') + (x ? x.display || x.name : r); })();
const whenText = a => a.when && a.when.length ? a.when.slice(-2).join(' and ') : '';
/* indented text version of the tree, for copying */
function text(G, t) {
  const out = [];
  const go = (n, pre, last, top) => {
    const e = n.edge, what = n.kind === 'routine' ? label(G.progs.get(n.prog), n.routine) : n.kind === 'proc' ? 'procedure ' + n.name + (n.prog ? ' in ' + n.prog : '') : n.name;
    const from = e ? '  <- ' + (e.auto || e.prog + ', ' + label(G.progs.get(e.prog), e.routine) + ', ' + e.at.map(a => 'L' + a.line).join(' ') + (whenText(e.at[0]) ? ', when ' + whenText(e.at[0]) : '')) : '';
    out.push(pre + (top ? '' : last ? '└─ ' : '├─ ') + what + from + (n.repeat ? '  (calls itself again: stops here)' : n.kind === 'unknown' ? '  (name decided at run time)' : !n.loaded ? '  (source not loaded)' : ''));
    n.children.forEach((c, i) => go(c, pre + (top ? '' : last ? '   ' : '│  '), i === n.children.length - 1, false));
  };
  go(t, '', true, true); return out.join('\n');
}
function csv(G) {
  const q = v => { v = String(v == null ? '' : v); if (/^[=+@-]/.test(v)) v = "'" + v; return '"' + v.replace(/"/g, '""') + '"'; };
  const rows = [['Calling program', 'Called from', 'Line', 'Called program', 'Procedure', 'When', 'In a loop', 'Parameters', 'Source loaded']];
  for (const e of G.links) for (const a of e.at) rows.push([e.prog, label(G.progs.get(e.prog), e.routine), a.line, G.targetProg(e) || (e.kind === 'unknown' ? 'run-time value of ' + e.name : ''), e.kind === 'proc' ? e.name : '', (a.when || []).join(' and '), a.loop ? 'yes' : 'no', (a.params || []).join(', '), G.progs.has(G.targetProg(e)) ? 'yes' : 'no']);
  return rows.map(r => r.map(q).join(',')).join('\r\n');
}
root.RPGCalls = { build, text, csv, label, whenText };
if (typeof module !== 'undefined' && module.exports) module.exports = root.RPGCalls;
})(typeof window !== 'undefined' ? window : globalThis);
