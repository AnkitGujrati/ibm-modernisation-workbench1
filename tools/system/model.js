'use strict';
/* The whole system as one set of facts, each with the source line it comes from: programs, tables, jobs, commands, other objects, documents, rules and use.
     node tools/analyzer/cli.js ask "who changes ITEMMAST?"    an answer with its sources, in the terminal
   Real use is only known to the IBM i. migration/README.md says how to export it to migration/usage.csv; without that file the model says "not known". */
const fs = require('fs'), path = require('path'), { load } = require('../analyzer/cli.js');
const ROOT = path.join(__dirname, '..', '..'), KIND = { pf: 'table', lf: 'view', dspf: 'screen', prtf: 'report' }, json = f => JSON.parse(fs.readFileSync(f, 'utf8'));
const lineOf = (src, re) => src.split('\n').findIndex(l => re.test(l)) + 1;
/* the title in the first comment: "NAME - what it is" or "NAME: what it is" */
const header = (src, name) => { for (const l of src.split('\n').slice(0, 6)) { const m = new RegExp(name + '\\s*(?:-|:)\\s*(.+?)\\s*(?:\\*/)?\\s*$', 'i').exec(l); if (m) return m[1].replace(/\.$/, ''); } return ''; };

/* what a program does to each table: { TABLE: { read: [lines], insert: [...], update: [...], delete: [...] } } */
function access(P, base, kind) {
  const o = {}, put = (t, a, l) => { if (/^(dspf|prtf)$/.test(kind(t) || '')) return; const q = (o[t] = o[t] || {}), x = (q[a] = q[a] || []); if (!x.includes(l)) x.push(l); };
  for (const s of P.stmts) {
    if (s.io && s.io.file) { const t = base.get(s.io.file) || s.io.file, a = { WRITE: 'insert', UPDATE: 'update', DELETE: 'delete' }[s.op] || (/^(CHAIN|READ|READE|READP|READPE)$/.test(s.op) ? 'read' : ''); if (a) put(t, a, s.line); }
    for (const q of s.sqlTables || []) { const t = base.get(q.name) || q.name, text = String(s.raw), v = /\b(insert\s+into|update|delete\s+from)\s+([\w./]+)/i.exec(text), target = v && v[2].split(/[./]/).pop().toUpperCase(); if (v && target === q.name.toUpperCase()) { put(t, v[1].slice(0, 6).toLowerCase(), s.line); if (new RegExp('\\b(from|join)\\s+' + q.name + '\\b', 'i').test(text.replace(v[0], ''))) put(t, 'read', s.line); } else put(t, 'read', s.line); }
  }
  /* a SETLL without a READ only checks whether the row exists */
  for (const s of P.stmts) if (s.op === 'SETLL' && s.io && s.io.file) { const t = base.get(s.io.file) || s.io.file; if (!o[t] || !o[t].read) put(t, 'read', s.line); }
  return o;
}
function documents(dir, l, own) {
  if (!fs.existsSync(dir)) return; for (const f of fs.readdirSync(dir).sort()) { if (!/\.(md|txt)$/i.test(f)) continue; const file = path.relative(ROOT, path.join(dir, f)); let cur = null; fs.readFileSync(path.join(dir, f), 'utf8').split('\n').forEach((t, i) => { const h = /^#+\s+(.*)/.exec(t); if (h || !cur) { cur = { file, title: h ? h[1] : f, line: i + 1, text: h ? '' : t, own }; l.push(cur); } else cur.text += (cur.text ? '\n' : '') + t; }); }
}
/* the export of QSYS2.OBJECT_STATISTICS: a header line, then OBJECT,TYPE,LAST_USED,DAYS_USED */
function readUsage(f) {
  if (!fs.existsSync(f)) return null; const [h, ...rows] = fs.readFileSync(f, 'utf8').replace(/^\uFEFF/, '').split(/\r?\n/).filter(x => x.trim()).map(l => l.split(/[,;]/).map(c => c.trim().replace(/^"|"$/g, ''))), at = n => h.findIndex(x => x.toUpperCase() === n), [o, t, u, d] = ['OBJECT', 'TYPE', 'LAST_USED', 'DAYS_USED'].map(at);
  if ([o, t, u, d].includes(-1)) throw Error('usage.csv needs the columns OBJECT, TYPE, LAST_USED and DAYS_USED');
  return Object.fromEntries(rows.map(r => { if (r[u] && !/^\d{4}-\d{2}-\d{2}/.test(r[u])) throw Error('usage.csv: LAST_USED must look like 2026-12-31, not ' + r[u]); return [r[t].replace('*', '').toUpperCase() + ' ' + r[o].toUpperCase(), { last: (r[u] || '').slice(0, 10), days: +r[d] || 0 }]; }));
}
function build({ usageFile = path.join(ROOT, 'migration/usage.csv') } = {}) {
  const R = load(), { A, G, D, extra, files } = R, src = {}, items = {}, add = x => (items[x.name] && items[x.name].kind !== x.kind ? items[x.name + ' (' + x.kind + ')'] = x : items[x.name] = x);
  const S = json(path.join(ROOT, 'migration/sets.json')), setOf = n => S.shared.includes(n) ? 'shared' : Object.keys(S.sets).find(k => S.sets[k].programs.includes(n)) || '';
  /* where each other file is, for its source and line numbers */
  const where = new Map(); (function walk(d) { for (const f of fs.readdirSync(d)) { if (/^(\.|node_modules$|tools$|migration$|java$)/.test(f)) continue; const p = path.join(d, f); if (fs.statSync(p).isDirectory()) walk(p); else where.set(f.toUpperCase(), path.relative(ROOT, p)); } })(ROOT);
  const usage = readUsage(usageFile), used = (type, n) => usage ? usage[type + ' ' + n] || { last: '', days: 0, missing: true } : null;
  for (const n of A.progs.keys()) {
    const x = A.progs.get(n), P = G.progs.get(n).P, file = files.get(n); src[file] = P.lines.join('\n'); const calls = {}; for (const l of G.links.filter(l => l.prog === n)) { const c = (calls[l.name] = calls[l.name] || []); for (const a of l.at) if (!c.includes(a.line)) c.push(a.line); }
    add({ name: n, kind: 'program', title: x.title, file, line: Math.max(1, P.lines.findIndex(l => l.includes(String(x.title).slice(0, 25))) + 1), set: setOf(n), lines: P.lines.length, calls, tables: access(P, A.S.base, t => A.S.defs.get(t)), forms: (P.files || []).map(f => f.name).filter(f => /^(dspf|prtf)$/.test(A.S.defs.get(f) || '')), hidden: x.hidden, use: used('PGM', n) });
  }
  for (const e of extra) {
    const file = where.get(e.name + '.' + e.ext.toUpperCase()) || e.name + '.' + e.ext, t = header(e.src, e.name); src[file] = e.src; const o = { name: e.name, file, title: t };
    if (KIND[e.ext]) { const d = D.tables.get(e.name), pick = d ? d.fields : new Map(); add({ ...o, kind: KIND[e.ext], over: A.S.base.get(e.name) || '', keys: d ? d.keys : [], fields: [...pick].map(([f, v]) => [f, v.type, v.text || '', lineOf(e.src, new RegExp('\\b' + f + '\\b'))]), use: used('FILE', e.name) }); }
    else if (/^cl/.test(e.ext)) { const calls = {}, areas = {}; let text = ''; e.src.split('\n').forEach((l, i) => { const c = /^\s*(?:\w+:\s*)?CALL\s+PGM\((?:\w+\/)?(\w+)\)/i.exec(l), a = /DTAARA\((?:\w+\/)?(\w+)/i.exec(l); if (c) (calls[c[1].toUpperCase()] = calls[c[1].toUpperCase()] || []).push(i + 1); if (a) (areas[a[1].toUpperCase()] = areas[a[1].toUpperCase()] || []).push(i + 1); text += l; }); add({ ...o, kind: 'CL program', calls, areas, use: used('PGM', e.name) });
      for (const m of e.src.replace(/\+\s*\n\s*/g, ' ').split('\n')) { const j = /ADDJOBSCDE\s+JOB\((\w+)\)\s+CMD\(CALL PGM\((?:\w+\/)?(\w+)\)/i.exec(m); if (!j) continue; const g = k => ((new RegExp('\\b' + k + '\\(([^)]*)\\)', 'i').exec(m) || [])[1] || '').replace(/\s+/g, ' ').trim(), line = lineOf(e.src, new RegExp('JOB\\(' + j[1] + '\\)')), tm = g('SCDTIME'); items['JOB ' + j[1]] = { name: 'JOB ' + j[1], kind: 'job', title: 'Scheduled job ' + j[1], file, line, starts: j[2].toUpperCase(), often: g('FRQ').replace('*', '').toLowerCase(), day: g('SCDDAY') && g('SCDDAY') !== '*NONE' ? g('SCDDAY') : g('SCDDATE'), time: tm.slice(0, 2) + ':' + tm.slice(2, 4) }; } }
    else if (e.ext === 'cmd') { const m = /processing program:\s*(\w+)/i.exec(e.src), p = /PROMPT\('([^']+)'\)/.exec(e.src); add({ ...o, kind: 'command', title: p ? p[1] : t, line: m ? lineOf(e.src, /processing program/i) : 1, starts: m ? m[1].toUpperCase() : '', use: used('CMD', e.name) }); }
    else if (e.ext === 'sql') { const tr = A.S.triggers.find(q => q.name === e.name); if (tr) add({ ...o, kind: 'trigger', title: t.replace(/^Trigger:\s*/i, ''), line: lineOf(e.src, /TRIGGER/), on: tr.table, writes: tr.writes, use: null }); let m; if ((m = /CRTDTAARA\s+DTAARA\((?:\w+\/)?(\w+)\)/i.exec(e.src))) items[m[1].toUpperCase()] = { ...o, name: m[1].toUpperCase(), kind: 'data area', title: t.replace(/^Data area with /i, ''), line: lineOf(e.src, /CRTDTAARA/i), use: used('DTAARA', m[1].toUpperCase()) }; }
  }
  /* triggers write behind the program's back */
  const L = Object.values(items), docs = []; documents(ROOT, docs, false); documents(path.join(ROOT, 'migration/documents'), docs, true); for (const d of docs) src[d.file] = src[d.file] || fs.readFileSync(path.join(ROOT, d.file), 'utf8');
  const rules = [], sets = Object.keys(S.sets).map(k => { const d = path.join(ROOT, 'migration', k), has = f => fs.existsSync(path.join(d, f)), ap = has('approvals.json') ? json(path.join(d, 'approvals.json')) : {}, l = has('rules.json') ? json(path.join(d, 'rules.json')) : []; for (const r of l) if (!rules.some(q => q.id === r.id)) rules.push({ id: r.id, program: r.program, title: r.title, when: r.when, then: r.then, lines: r.lines, set: k, approved: !!ap.rules }); return { name: k, title: S.sets[k].title, programs: S.sets[k].programs, state: ap.result ? 'Java accepted' : ap.rules ? 'Rules approved' : l.length ? 'Rules drafted' : 'Not started' }; });
  /* started: a job, a command or a CL program that a person starts leads to it */
  const roots = L.filter(x => x.kind === 'job' || x.kind === 'command' || x.kind === 'CL program' && !L.some(y => y.starts === x.name || y.calls && y.calls[x.name])), seen = new Map(), q = roots.map(r => [r.name, r.name]);
  while (q.length) { const [n, from] = q.shift(), x = items[n]; if (!x) continue; const s = seen.get(n) || new Set(); if (s.has(from)) continue; s.add(from); seen.set(n, s); for (const c of x.starts ? [x.starts] : Object.keys(x.calls || {})) q.push([c, from]); }
  for (const x of L) if (x.kind === 'program' || x.kind === 'CL program') x.startedFrom = [...(seen.get(x.name) || [])].filter(r => r !== x.name || x.kind === 'CL program');
  return { when: new Date().toISOString(), items, rules, docs, sets, src, usage: !!usage };
}
module.exports = { build, readUsage };
