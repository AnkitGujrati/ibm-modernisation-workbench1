/* Builds the smallest useful context for an AI model: compact source, only the fields used, interfaces instead of full called programs. */
(function (root) {
'use strict';
const RPG = root.RPG || require('./rpg.js');
const up = s => String(s || '').toUpperCase();
/* Estimate only: the real count depends on the model's tokenizer. The same estimate is used on both sides of every comparison. */
function tokens(t) {
  let n = 0;
  for (const m of String(t || '').matchAll(/[A-Za-z]+|\d+|\n|[ \t]{2,}|[^\sA-Za-z0-9]/g)) {
    const w = m[0], c = w[0];
    if (/[A-Za-z]/.test(c)) n += /^[A-Z]?[a-z]+$/.test(w) ? Math.max(1, Math.ceil(w.length / 7)) : Math.ceil(w.length / 3);
    else if (/\d/.test(c)) n += Math.ceil(w.length / 3); else n += 1;
  }
  return n;
}
const LEGEND = 'Source notes: each line starts with its original line number. Fixed-format calculations are rewritten as "[if indicator] factor1 OPCODE factor2 => result (type) HI/LO/EQ=indicator"; HI, LO and EQ are the resulting indicators in columns 71-76. Extra spaces are removed. Nothing else is changed.';

/* one normalized line per source line; lines = optional set of line numbers to keep */
function compact(P, opt) {
  const o = Object.assign({ comments: true, lines: null }, opt), byLine = new Map(), skip = new Set(), out = [];
  for (const s of P.stmts) if (s.form === 'fixed' && s.op !== 'EXEC') { byLine.set(s.line, s); for (let l = s.line + 1; l <= s.endLine; l++) if (P.lineKind[l - 1] === 'code') skip.add(l); }
  const defs = new Map(); for (const v of P.vars.values()) if (v.line && (v.kind === 'inline' || v.kind === 'parameter')) defs.set(v.line + '|' + v.name, v.type);
  P.lines.forEach((raw, i) => {
    const n = i + 1, k = P.lineKind[i]; if (k === 'blank' || skip.has(n) || o.lines && !o.lines.has(n)) return;
    if (k === 'comment') { if (o.comments) { const t = raw.replace(/^\s*[A-Z]?\*+\s?|^\s*\/\/\s?/i, '').trim(); if (/[A-Za-z0-9]/.test(t)) out.push(n + ' // ' + t); } return; }
    const s = byLine.get(n);
    if (s) {
      let t = s.level ? s.level + ' ' : ''; if (s.condInd) t += '[if ' + (s.condInd.neg ? 'not ' : '') + s.condInd.ind + '] ';
      t += (s.f1 ? s.f1 + ' ' : '') + s.op + (s.ext ? '(' + s.ext + ')' : '') + (s.expr ? ' ' + s.expr : '') + (s.f2 ? ' ' + s.f2 : '') + (s.result ? ' => ' + s.result : '');
      const d = defs.get(n + '|' + up(s.result)); if (d) t += ' (' + d + ')';
      for (const x of ['hi', 'lo', 'eq']) if (s[x]) t += ' ' + x.toUpperCase() + '=' + s[x];
      out.push(n + ' ' + t); return;
    }
    /* I and O specifications depend on columns: keep them as they are */
    if (/^.{5}[IO]/i.test(raw) && P.format !== 'Free-form' && (P.counts.I || P.counts.O)) { out.push(n + ' ' + raw.slice(5).trimEnd()); return; }
    let t = '', q = false, sp = false; for (const c of raw.trim()) { if (c === "'") q = !q; if (!q && /\s/.test(c)) { sp = true; continue; } if (sp) { t += ' '; sp = false; } t += c; }
    out.push(n + ' ' + t);
  });
  return out.join('\n');
}
/* the lines one routine needs: itself, the routines it runs, and only the declarations those use */
function slice(P, name, withCalled) {
  const L = new Set(), rs = new Set(), q = [name];
  while (q.length) { const r = q.shift(); if (rs.has(r)) continue; const R = P.routineMap.get(r); if (!R) continue; rs.add(r); if (withCalled !== false) R.calls.forEach(c => { if (!c.external) q.push(c.name); }); }
  const use = new Set(), files = new Set(), via = new Set(), range = (a, b) => { for (let i = a; i <= b; i++) L.add(i); };
  for (const r of rs) {
    const R = P.routineMap.get(r);
    if (R.kind === 'main') R.stmts.forEach(s => range(s.line, s.endLine)); else range(R.startLine, R.endLine);
    for (const s of R.stmts) {
      s.reads.concat(s.writes).forEach(x => use.add(x)); if (s.io && s.io.file) files.add(s.io.file); (s.calls || []).forEach(c => via.add(c.via || c.name));
      if (s.f1) use.add(up(s.f1)); if (s.keyList) P.stmts.forEach(k => { if (k.op === 'KLIST' && up(k.f1) === s.keyList.name || k.op === 'KFLD' && s.keyList.fields.includes(k.result) && k.line > s.keyList.line) L.add(k.line); });
      for (const x of P.plists.values()) if (up(s.result) === x.name) P.stmts.forEach(k => { if (k.op === 'PLIST' && up(k.f1) === x.name || k.op === 'PARM' && k.inList === x.name) L.add(k.line); });
    }
  }
  for (const v of P.vars.values()) if (v.line && (use.has(v.name) || use.has(v.name.split('.')[0]))) L.add(v.line);
  for (const d of P.ds) if (use.has(d.name) || d.subfields.some(f => use.has(f.name) || use.has(d.name + '.' + f.name))) { L.add(d.line); d.subfields.forEach(f => L.add(f.line)); }
  for (const f of P.files) if (files.has(f.name)) L.add(f.line);
  for (const p of P.protos.values()) if (via.has(p.name)) { L.add(p.line); for (let i = p.line; i <= p.line + p.params.length + 1 && i <= P.lines.length; i++) { L.add(i); if (/end-pr/i.test(P.lines[i - 1])) break; } }
  /* a comment directly above a kept line belongs to it */
  for (const n of [...L]) for (let i = n - 1; i >= 1 && P.lineKind[i - 1] === 'comment'; i--) L.add(i);
  return { lines: L, routines: rs };
}
/* table fields from DDS */
function dds(extra) {
  const T = new Map(), base = new Map(), views = new Map(), N = { A: 'char', P: 'packed', S: 'zoned', B: 'binary', L: 'date', T: 'time', Z: 'timestamp' };
  for (const f of extra || []) {
    if (f.ext === 'lf') { const m = /\bPFILE\(\s*([^\s)]+)/i.exec(f.src); if (m) base.set(up(f.name), up(m[1]).split('/').pop()); const a = f.src.replace(/\r/g, '').split('\n').filter(l => up(l[5]) === 'A' && l[6] !== '*'), k = a.filter(l => up(l[16]) === 'K'); views.set(up(f.name), { keys: k.map(l => up(l.slice(18, 28).trim())), special: a.some(l => /[SO]/.test(up(l[16]))) || /\bDESCEND\b|\bABSVAL\b/i.test(k.join(' ')) }); continue; }
    if (f.ext !== 'pf') continue;
    const fl = new Map(), keys = [];
    for (const l of f.src.replace(/\r/g, '').split('\n')) {
      if (up(l[5]) !== 'A' || l[6] === '*') continue; const t = up(l[16]), n = up(l.slice(18, 28).trim()); if (!n) continue;
      if (t === 'K') { keys.push(n); continue; } if (t && t !== ' ') continue;
      const len = l.slice(29, 34).trim(), dt = up((l[34] || '').trim()), dec = l.slice(35, 37).trim(), txt = (/TEXT\('((?:[^']|'')*)'\)/i.exec(l) || [])[1] || '';
      const ty = N[dt] || (dec ? 'packed' : 'char'); fl.set(n, { type: len ? ty + '(' + len + (dec && dt !== 'A' ? ':' + dec : '') + ')' : ty, text: txt });
    }
    T.set(up(f.name), { fields: fl, keys });
  }
  return { tables: T, base, views };
}
const iface = (G, A, n) => { const g = G.progs.get(n), x = A.progs.get(n); if (!g) return n + ' (source not loaded)'; return n + '(' + g.P.entry.map(e => e.name + ' ' + (e.type || '?')).join(', ') + ')' + (g.title ? ': ' + g.title : '') + (x && x.w.size ? '. Writes ' + [...x.w].join(', ') : ''); };
const TASKS = {
  explain: ['Explain the program', 'Explain what this program does for someone who does not read RPG: purpose, steps in execution order, and anything unclear.'],
  rules: ['List the business rules', 'List every business rule as a table: ID, rule in business terms, condition, action, source lines. Mark rules whose meaning needs confirming.'],
  java: ['Rewrite in Java', 'Rewrite this in Java 17. Use BigDecimal with the declared scale, make rounding and truncation explicit, inject called programs as interfaces and tables as repositories. After the code, list each RPG line range and the Java method that covers it, and every behaviour you could not determine.'],
  tests: ['Write test cases', 'Write characterisation test cases that pin down current behaviour: a table with case, inputs and table rows before, expected outputs and table rows after, and the source lines each case covers. Include boundaries, not-found cases and rounding.'],
  ask: ['Answer my own question', '']
};
const RULES = 'You are analysing IBM i RPG IV source for a migration. Use only what is given below. Cite source lines as PROGRAM L123. If the answer depends on something not included, name it and say so; do not guess.';

function fieldsText(P, D, lines) {
  const out = [], text = up(lines ? P.lines.filter((_, i) => lines.has(i + 1)).join('\n') : P.lines.join('\n')), words = new Set(text.match(/[A-Z#$@][A-Z0-9_#$@]*/g) || []), seen = new Set();
  for (const f of [...P.files.filter(f => f.device === 'DISK').map(f => f.name), ...P.sqlTables.keys()]) {
    const b = D.base.get(f) || f, t = D.tables.get(b); if (!t || seen.has(b)) continue; seen.add(b);
    const u = [...t.fields].filter(([n]) => words.has(n)); if (u.length) out.push(b + (t.keys.length ? ' (key ' + t.keys.join(', ') + ')' : '') + ': ' + u.map(([n, x]) => n + ' ' + x.type + (x.text ? ' "' + x.text + '"' : '')).join('; '));
  }
  return out.join('\n');
}
/* opt: program, routine, task, question, callees (none|interface|source), callers, index, comments, budget */
function pack(G, A, D, opt) {
  const parts = [], g = G.progs.get(opt.program), P = g.P, sl = opt.routine ? slice(P, opt.routine) : null;
  const used = sl ? new Set(P.calls.filter(c => c.external && sl.routines.has(c.from)).flatMap(c => c.dynamic ? c.candidates : [c.name])) : null;
  const callees = (G.callees.get(opt.program) || []).filter(n => n !== opt.program && (!used || used.has(n)));
  const add = (id, title, text, keep) => { if (text) parts.push({ id, title, text: '## ' + title + '\n' + text, tokens: 0, keep }); };
  add('rules', 'Instructions', RULES + '\n' + LEGEND, true);
  if (opt.index) add('index', 'All programs in the application', A.list.map(x => iface(G, A, x.name)).join('\n'));
  add('source', 'Source of ' + opt.program + (sl ? ', only what ' + (opt.routine === '(main)' ? 'the main line' : opt.routine) + ' needs' : ''), compact(P, { comments: opt.comments, lines: sl && sl.lines }), true);
  if (opt.fields !== false) add('fields', 'Table fields this code uses', fieldsText(P, D, sl && sl.lines));
  if (opt.callees !== 'none') add('ifaces', 'Programs it calls: interface only', callees.map(n => iface(G, A, n)).join('\n'));
  if (opt.callers) add('callers', 'Programs that call it', G.links.filter(e => G.targetProg(e) === opt.program && e.prog !== opt.program).map(e => e.prog + ' ' + e.at.map(a => 'L' + a.line + (a.when && a.when.length ? ' when ' + a.when.slice(-2).join(' and ') : '')).join('; ')).join('\n'));
  if (opt.callees === 'source') for (const n of callees) if (G.progs.has(n)) add('src:' + n, 'Source of called program ' + n, compact(G.progs.get(n).P, { comments: opt.comments }));
  add('task', 'Task', opt.task === 'ask' ? 'Answer this question: ' + (opt.question || '') : TASKS[opt.task][1], true);
  return fit(parts, opt.budget);
}
function fit(parts, budget) {
  parts.forEach(p => { p.tokens = tokens(p.text) + 1; });
  const dropped = []; let total = parts.reduce((a, p) => a + p.tokens, 0);
  for (let i = parts.length - 1; budget && total > budget && i >= 0; i--) if (!parts[i].keep) { total -= parts[i].tokens; dropped.push(parts[i]); parts.splice(i, 1); }
  return { parts, dropped, total, over: !!(budget && total > budget), text: parts.map(p => p.text).join('\n\n') };
}
/* index of every routine for finding the code behind a question */
const STOP = new Set('a an and are as at be by can do does for from how i if in into is it its many much of on or our that the their then there they this to under used use uses was we what when where which who why will with happen happens program programs'.split(' '));
const stem = w => { let x = w.length > 3 ? w.replace(/(?:s|es)$/, '') : w; if (x.length > 4) x = x.replace(/(?:ation|ion|ment|ing|ed|er)$/, ''); return x.length > 4 ? x.replace(/e$/, '') : x; };
const words = t => (String(t).replace(/([a-z])([A-Z])/g, '$1 $2').toLowerCase().match(/[a-z][a-z0-9#$@]*/g) || []).filter(w => w.length > 1 && !STOP.has(w)).map(stem);
function buildIndex(G, D) {
  const docs = [], text = new Map();
  for (const t of D.tables.values()) for (const [n, f] of t.fields) text.set(n, f.text);
  for (const [name, g] of G.progs) for (const r of g.P.routines) {
    if (!r.stmts.length) continue;
    const L = slice(g.P, r.name, false).lines, tf = new Map(), put = (w, k) => tf.set(w, (tf.get(w) || 0) + k), ids = new Set();
    const lo = r.kind === 'main' ? null : [r.startLine, r.endLine];
    g.P.lines.forEach((l, i) => { const own = lo ? i + 1 >= lo[0] && i + 1 <= lo[1] || g.P.lineKind[i] === 'comment' && L.has(i + 1) : L.has(i + 1); if (own) words(l).forEach(w => put(w, g.P.lineKind[i] === 'comment' || /'/.test(l) ? 2 : 1)); });
    r.stmts.forEach(s => s.reads.concat(s.writes).forEach(x => ids.add(x))); ids.forEach(x => words(text.get(x) || '').forEach(w => put(w, 1)));
    words(g.title).forEach(w => put(w, 4)); put(name.toLowerCase(), 8); if (r.kind !== 'main') words(r.display || r.name).forEach(w => put(w, 3));
    let len = 0; tf.forEach(v => { len += v; }); docs.push({ prog: name, routine: r.name, tf, len });
  }
  const df = new Map(); docs.forEach(d => d.tf.forEach((_, w) => df.set(w, (df.get(w) || 0) + 1)));
  return { docs, df, avg: docs.reduce((a, d) => a + d.len, 0) / (docs.length || 1) };
}
function search(I, q) {
  const qs = [...new Set(words(q))], N = I.docs.length;
  return I.docs.map(d => { let s = 0; for (const w of qs) { const f = d.tf.get(w); if (f) s += Math.log(1 + (N - I.df.get(w) + .5) / (I.df.get(w) + .5)) * f * 2.2 / (f + 1.2 * (.25 + .75 * d.len / I.avg)); } return { prog: d.prog, routine: d.routine, score: s }; }).filter(x => x.score > 0).sort((a, b) => b.score - a.score);
}
/* context for a question about the whole application */
function askPack(G, A, D, I, opt) {
  const hits = search(I, opt.question), top = hits.length ? hits[0].score : 0, picked = [], byProg = new Map();
  const head = [{ title: 'Instructions', text: '## Instructions\n' + RULES + '\n' + LEGEND }, { title: 'All programs in the application', text: '## All programs in the application\n' + A.list.map(x => iface(G, A, x.name)).join('\n') }];
  const tail = { title: 'Task', text: '## Task\nThe source below the index was selected by a word search, so relevant code may be missing. If the index suggests another program is needed, name it. Answer this question: ' + (opt.question || '') };
  let left = (opt.budget || 8000) - [...head, tail].reduce((a, p) => a + tokens(p.text) + 1, 0); const out = [];
  for (const h of hits.slice(0, 12)) {
    if (h.score < top * .35) break; const P = G.progs.get(h.prog).P, sl = slice(P, h.routine, false), have = byProg.get(h.prog) || new Set(), joined = new Set([...have, ...sl.lines]);
    const t = compact(P, { lines: joined }), cost = tokens(t) - (have.size ? tokens(compact(P, { lines: have })) : 0) + 12; if (cost > left) { h.skipped = true; picked.push(h); continue; } left -= cost; byProg.set(h.prog, joined); picked.push(h);
  }
  for (const [n, L] of byProg) { const P = G.progs.get(n).P, f = fieldsText(P, D, L), t = compact(P, { lines: L }); out.push({ title: 'Source from ' + n, text: '## Source from ' + n + '\n' + t }); if (f && tokens(f) + 8 < left) { left -= tokens(f) + 8; out.push({ title: 'Table fields used by ' + n, text: '## Table fields used by ' + n + '\n' + f }); } }
  const r = fit([...head, ...out, tail].map(p => Object.assign({ keep: true }, p)), opt.budget); r.hits = picked; return r;
}
function sizes(G, extra) {
  const raw = new Map(), cmp = new Map(); for (const [n, g] of G.progs) { raw.set(n, tokens(g.src)); cmp.set(n, tokens(compact(g.P))); }
  return { raw, cmp, all: [...raw.values()].reduce((a, b) => a + b, 0) + (extra || []).reduce((a, f) => a + tokens(f.src), 0), reach: n => { const ps = [...G.reach(n)], fs = new Set(ps.flatMap(p => G.progs.has(p) ? [...G.progs.get(p).P.files.map(f => f.name), ...G.progs.get(p).P.sqlTables.keys()] : [])); return ps.reduce((a, p) => a + (raw.get(p) || 0), 0) + (extra || []).reduce((a, f) => a + (fs.has(up(f.name)) ? tokens(f.src) : 0), 0); } };
}
function hash(s) { let a = 2166136261, b = 5381; for (let i = 0; i < s.length; i++) { const c = s.charCodeAt(i); a = Math.imul(a ^ c, 16777619); b = Math.imul(b, 33) ^ c; } return (a >>> 0).toString(36) + (b >>> 0).toString(36) + s.length.toString(36); }
root.RPGContext = { tokens, compact, slice, dds, pack, askPack, buildIndex, search, sizes, hash, TASKS, LEGEND };
if (typeof module !== 'undefined' && module.exports) module.exports = root.RPGContext;
})(typeof window !== 'undefined' ? window : globalThis);
