/* Modernization approach: classifies every loaded program and proposes the order of work. */
(function (root) {
'use strict';
const up = s => String(s || '').toUpperCase();
const SUPPORT = /\.(pf|lf|dspf|prtf|clle|clp|cl|cmd|sql)$/i;
const WAVES = [['Calculations and checks', 'They change nothing, so they are the safest start and prove the way of working.'], ['Reports', 'They only read, so old and new output can be compared line by line.'],
  ['Shared update services', 'Two or more programs call them, so later waves need them ready.'], ['Business transactions', 'The highest value and risk. Move programs that write the same tables together.'],
  ['Screens', 'They sit on top of the services from the earlier waves.'], ['Menus and batch drivers', 'They only start other programs, so they go last.']];
const CLASS = { none: 'No Db2', R: 'Reads only', W: 'Writes only', RW: 'Reads and writes' };

/* definitions, CL and triggers that came with the programs */
function support(list) {
  const S = { defs: new Map(), base: new Map(), cl: [], triggers: [], count: list.length };
  for (const f of list) {
    const name = up(f.name), ext = f.ext.toLowerCase();
    if (/^(pf|lf|dspf|prtf)$/.test(ext)) {
      S.defs.set(name, ext);
      if (ext === 'lf') { const m = /\b(?:PFILE|JFILE)\(\s*([^\s)]+)/i.exec(f.src); if (m) S.base.set(name, up(m[1]).split('/').pop()); }
    } else if (/^cl/.test(ext)) {
      const t = f.src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/[+-][ \t]*\r?\n\s*/g, ' '), c = { name, calls: [], schedule: [] };
      for (const l of t.split('\n')) {
        const m = [...l.matchAll(/\bCALL\s+(?:PGM\()?\s*([\w#$@\/*]+)/gi)].map(x => up(x[1]).split('/').pop());
        if (/\bADDJOBSCDE\b/i.test(l)) { const g = k => (new RegExp('\\b' + k + '\\(([^)]*)\\)', 'i').exec(l) || [])[1] || ''; m.forEach(p => c.schedule.push({ pgm: p, days: (g('SCDDAY') || g('SCDDATE')).replace(/\s+/g, ' '), time: g('SCDTIME').replace(/^(\d\d)(\d\d).*$/, '$1:$2') })); }
        else c.calls.push(...m);
      }
      S.cl.push(c);
    } else if (ext === 'sql') {
      const m = /\bTRIGGER\s+([\w.\/]+)[\s\S]*?\bON\s+([\w.\/]+)/i.exec(f.src.replace(/--.*$/gm, ''));
      if (m) S.triggers.push({ name: up(m[1]), table: up(m[2]).split(/[.\/]/).pop(), writes: [...new Set([...f.src.replace(/--.*$/gm, '').matchAll(/\b(?:INSERT\s+INTO|UPDATE|DELETE\s+FROM)\s+(?!OF\b)([\w.\/]+)/gi)].map(x => up(x[1]).split(/[.\/]/).pop()))] });
    }
  }
  return S;
}

function build(G, list) {
  const S = support(list || []), A = { S, progs: new Map(), tables: new Map() };
  const base = n => S.base.get(n) || n;
  const tab = n => { if (!A.tables.has(n)) A.tables.set(n, { name: n, readers: [], writers: [], triggers: S.triggers.filter(t => t.table === n) }); return A.tables.get(n); };
  for (const [name, g] of G.progs) {
    const P = g.P; if (!P.stmts.length) continue;
    const r = new Set(), w = new Set(), has = f => P.stmts.some(f), dev = d => P.files.some(f => f.device === d);
    for (const f of P.files) if (f.device === 'DISK') for (const o of f.ops) { if (o.mode === 'read' || o.mode === 'position') r.add(base(f.name)); else if (['write', 'update', 'delete'].includes(o.mode)) w.add(base(f.name)); }
    for (const o of P.orphans.values()) for (const x of o.ops) if (['write', 'update', 'delete'].includes(x.mode)) w.add(o.name + ' (file unknown)');
    for (const t of P.sqlTables.values()) for (const o of t.ops) { if (o.mode === 'read') r.add(base(t.name)); else if (o.mode !== 'other') w.add(base(t.name)); }
    const el = {
      'Native file access (CHAIN, READ, WRITE)': P.files.some(f => f.device === 'DISK' && f.ops.length), 'Embedded SQL': has(s => s.op === 'EXEC'), 'Screens': dev('WORKSTN'), 'Subfiles': P.files.some(f => f.subfile),
      'Printer files': dev('PRINTER'), 'Numbered indicators': [...P.indicators.keys()].some(k => /^\*IN\d\d$/.test(k)), 'GOTO jumps': has(s => s.op === 'GOTO'), 'MOVE operations': has(s => /^MOVE/.test(s.op)),
      'Packed or zoned decimals': P.varList.some(v => /packed|zoned/.test(v.type || '')), 'Subroutines': P.routines.some(x => x.kind === 'subroutine'), 'Procedures': P.routines.some(x => x.kind === 'procedure'),
      'Records locked for update': P.files.some(f => f.device === 'DISK' && f.usage.update && f.ops.some(o => o.mode === 'read')), 'Commit and rollback': has(s => s.op === 'COMMIT' || s.op === 'ROLBK' || /^(COMMIT|ROLLBACK)$/.test(s.sqlVerb || '')),
      'Error handling (MONITOR)': has(s => s.op === 'MONITOR'), 'Program name chosen at run time': P.calls.some(c => c.dynamic), 'RPG cycle': P.cycleFiles.length > 0, 'Data areas': has(s => s.op === 'IN' || s.op === 'OUT')
    };
    const cx = P.routines.reduce((a, x) => a + x.complexity - 1, 1);
    for (const t of r) tab(t).readers.push(name); for (const t of w) tab(t).writers.push(name);
    A.progs.set(name, { name, title: g.title, r, w, el, cx, rules: P.rules.length, calcs: P.calcs.length, size: cx > 10 || P.stmts.length > 80 ? 'Large' : cx > 5 || P.stmts.length > 35 ? 'Medium' : 'Small', own: r.size ? (w.size ? 'RW' : 'R') : w.size ? 'W' : 'none' });
  }
  for (const x of A.progs.values()) {
    const others = [...G.reach(x.name)].filter(n => n !== x.name && A.progs.has(n)).map(n => A.progs.get(n));
    x.through = others.filter(o => o.w.size).map(o => o.name); x.readsThrough = others.some(o => o.r.size);
    x.callers = (G.callers.get(x.name) || []).filter(n => n !== x.name); x.callees = (G.callees.get(x.name) || []).filter(n => n !== x.name && A.progs.has(n));
    x.changes = x.w.size > 0 || x.through.length > 0;
    x.hidden = [...x.w].flatMap(t => S.triggers.filter(q => q.table === t).map(q => q.name + ' writes ' + q.writes.join(', ')));
  }
  const lv = new Map(), level = (n, seen) => { if (lv.has(n)) return lv.get(n); if (seen.includes(n)) return 0; const v = Math.max(0, ...A.progs.get(n).callees.map(c => 1 + level(c, seen.concat(n)))); lv.set(n, v); return v; };
  for (const x of A.progs.values()) {
    x.level = level(x.name, []);
    x.wave = x.callees.length >= 5 && !x.w.size ? 6 : x.el.Screens ? 5 : !x.changes ? (x.el['Printer files'] ? 2 : 1) : x.callers.length >= 2 && !x.el['Printer files'] ? 3 : 4;
  }
  /* nothing may move before a program it calls */
  for (let i = 0; i < 6; i++) for (const x of A.progs.values()) for (const c of x.callees) { const y = A.progs.get(c); if (y.wave > x.wave && y.wave < 5) x.wave = y.wave; }
  for (const x of A.progs.values()) {
    x.target = x.wave === 6 ? (x.el.Screens ? 'Web menu' : 'Scheduled batch job') : x.el.Screens ? (x.w.size ? 'Web page and update API' : 'Web page and query API') : x.w.size && x.el['Printer files'] ? 'Transactional service plus report' : x.w.size ? 'Transactional service'
      : x.el['Printer files'] ? 'Report job' : x.changes ? 'Transactional service over other services' : x.r.size ? 'Read-only query service' : 'Plain class, no database';
    x.test = x.changes ? 'Same starting data, run both, compare every changed row' : x.el['Printer files'] ? 'Compare the reports line by line' : x.r.size ? 'Same inputs, compare the results' : 'Same inputs, same outputs';
    x.risks = [x.w.size > 1 && !x.el['Commit and rollback'] ? 'Writes ' + x.w.size + ' tables without commit' : '', !x.w.size && x.through.length ? 'Changes data only through ' + x.through.slice(0, 3).join(', ') + (x.through.length > 3 ? ' and ' + (x.through.length - 3) + ' more' : '') : '', x.hidden.length ? 'Trigger ' + x.hidden.join('; ') : '', x.el['GOTO jumps'] ? 'GOTO' : '', x.el['Program name chosen at run time'] ? 'Run-time program name' : '', x.el['RPG cycle'] ? 'RPG cycle' : ''].filter(Boolean);
  }
  A.list = [...A.progs.values()].sort((a, b) => a.wave - b.wave || a.level - b.level || a.name.localeCompare(b.name));
  A.starts = A.list.filter(x => !x.callers.length).map(x => {
    const by = [];
    for (const c of S.cl) if (c.calls.includes(x.name)) { const sch = S.cl.flatMap(q => q.schedule).filter(q => q.pgm === c.name); by.push(c.name + (sch.length ? ', scheduled ' + sch.map(q => q.days + ' ' + q.time).join('; ') : '')); }
    return { name: x.name, title: x.title, by };
  });
  const undef = new Set(), copy = new Set();
  for (const [n, g] of G.progs) { if (!g.P.stmts.length) continue; for (const f of g.P.files) if (!S.defs.has(f.name)) undef.add(f.name); for (const t of g.P.sqlTables.keys()) if (!S.defs.has(t)) undef.add(t); for (const c of g.P.copybooks) { const m = up(c.name).split(/[,\/]/).pop(); if (!G.progs.has(m)) copy.add(c.name); } }
  A.gaps = { programs: [...G.missing.keys()].filter(n => !/^Q/.test(n)), system: [...G.missing.keys()].filter(n => /^Q/.test(n)), definitions: [...undef].sort(), copy: [...copy] };
  for (const t of A.tables.values()) { t.readers.sort(); t.writers.sort(); }
  A.tableList = [...A.tables.values()].sort((a, b) => b.writers.length - a.writers.length || b.readers.length - a.readers.length || a.name.localeCompare(b.name));
  A.elements = Object.keys(A.list[0] ? A.list[0].el : {}).map(k => ({ name: k, progs: A.list.filter(x => x.el[k]).map(x => x.name).sort() })).filter(e => e.progs.length);
  A.count = k => A.list.filter(x => x.own === k).length;
  A.quiet = A.list.filter(x => !x.changes);
  A.unsafe = A.list.filter(x => x.w.size > 1 && !x.el['Commit and rollback']);
  A.pilot = A.list.filter(x => x.wave === 1 && x.r.size).sort((a, b) => (b.calcs > 0) - (a.calcs > 0) || a.cx - b.cx || b.rules - a.rules)[0] || A.list[0];
  return A;
}
const HOW = { 'Native file access (CHAIN, READ, WRITE)': 'Repository queries; a SETLL and READE loop becomes one query', 'Embedded SQL': 'Keep most of the SQL', 'Screens': 'Web pages over APIs', 'Subfiles': 'Paged lists', 'Printer files': 'PDF, Excel or CSV reports',
  'Numbered indicators': 'Named true/false values', 'GOTO jumps': 'Early return or restructured IF', 'MOVE operations': 'Assignment with an explicit length and type check', 'Packed or zoned decimals': 'BigDecimal with fixed scale and rounding', 'Subroutines': 'Private methods with parameters', 'Procedures': 'Methods',
  'Records locked for update': 'Row lock or version check', 'Commit and rollback': 'Transaction boundary', 'Error handling (MONITOR)': 'Exceptions', 'Program name chosen at run time': 'Lookup of services by name', 'RPG cycle': 'Explicit read loop', 'Data areas': 'Configuration or a sequence' };
function csv(A) {
  const q = v => { v = String(v == null ? '' : v); if (/^[=+@-]/.test(v)) v = "'" + v; return '"' + v.replace(/"/g, '""') + '"'; };
  const rows = [['Wave', 'Program', 'What it does', 'Own Db2 use', 'Tables read', 'Tables written', 'Writes through', 'Called by', 'Calls', 'Size', 'Decision rules', 'Java target', 'How to test', 'Watch for', 'RPG elements']];
  for (const x of A.list) rows.push([x.wave, x.name, x.title, CLASS[x.own], [...x.r].join(', '), [...x.w].join(', '), x.through.join(', '), x.callers.join(', '), x.callees.join(', '), x.size, x.rules, x.target, x.test, x.risks.join('; '), Object.keys(x.el).filter(k => x.el[k]).join(', ')]);
  return rows.map(r => r.map(q).join(',')).join('\r\n');
}
root.RPGPlan = { build, csv, WAVES, CLASS, HOW, SUPPORT };
if (typeof module !== 'undefined' && module.exports) module.exports = root.RPGPlan;
})(typeof window !== 'undefined' ? window : globalThis);
