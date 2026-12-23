/* RPG IV static analyzer. Runs in the browser and in Node (for tests).
   Input: source text of one RPG IV member (fixed-format, free-form or mixed).
   Output: a model of files, data, routines, calls, control flow and rules. */
(function (root) {
'use strict';

const XX = ['EQ', 'NE', 'GT', 'LT', 'GE', 'LE'];
const CMP = { EQ: '=', NE: '<>', GT: '>', LT: '<', GE: '>=', LE: '<=' };
const OPS = new Set(('ACQ ADD ADDDUR ALLOC BEGSR BITOFF BITON CALL CALLB CALLP CAS CAT CHAIN CHECK CHECKR CLEAR CLOSE ' +
  'COMMIT COMP DATA-INTO DATA-GEN DEALLOC DEFINE DELETE DIV DO DOU DOW DSPLY DUMP ELSE ELSEIF END ENDCS ENDDO ENDFOR ' +
  'ENDIF ENDMON ENDSL ENDSR EVAL EVALR EVAL-CORR EXCEPT EXFMT EXSR EXTRCT FEOD FOR FOR-EACH FORCE GOTO IF IN ITER KFLD ' +
  'KLIST LEAVE LEAVESR LOOKUP MHHZO MHLZO MLHZO MLLZO MONITOR MOVE MOVEA MOVEL MULT MVR NEXT OCCUR ON-ERROR ON-EXIT ' +
  'OPEN OTHER OUT PARM PLIST POST READ READC READE READP READPE REALLOC REL RESET RETURN ROLBK SCAN SELECT SETGT SETLL ' +
  'SETOFF SETON SHTDN SORTA SQRT SUB SUBDUR SUBST TAG TEST TESTB TESTN TESTZ TIME UNLOCK UPDATE WHEN WRITE XFOOT XLATE ' +
  'XML-INTO XML-SAX Z-ADD Z-SUB SND-MSG').split(' '));
const XXMAP = {};
for (const b of ['IF', 'DOW', 'DOU', 'WHEN', 'AND', 'OR', 'CAB', 'CAS']) for (const x of XX) { OPS.add(b + x); XXMAP[b + x] = [b, x]; }
const FREE_OPS = new Set([...OPS, 'DCL-F', 'DCL-S', 'DCL-C', 'DCL-DS', 'DCL-PR', 'DCL-PI', 'DCL-PROC', 'DCL-SUBF', 'DCL-PARM',
  'END-DS', 'END-PR', 'END-PI', 'END-PROC', 'CTL-OPT', 'EXEC', 'DCL-ENUM', 'END-ENUM']);
const NEVER_VAR = new Set(['IF', 'ELSEIF', 'DOW', 'DOU', 'FOR', 'FOR-EACH', 'WHEN', 'EVAL', 'EVALR', 'EVAL-CORR', 'CALLP', 'RETURN',
  'DCL-F', 'DCL-S', 'DCL-C', 'DCL-DS', 'DCL-PR', 'DCL-PI', 'DCL-PROC', 'CTL-OPT', 'EXEC', 'EXSR', 'BEGSR', 'DSPLY']);
const EXT_OK = new Set(['READ', 'READE', 'READP', 'READPE', 'READC', 'CHAIN', 'SETLL', 'SETGT', 'WRITE', 'UPDATE', 'DELETE', 'EXFMT',
  'OPEN', 'CLOSE', 'UNLOCK', 'EVAL', 'EVALR', 'CALLP', 'IN', 'OUT', 'TEST', 'DSPLY', 'FEOD', 'COMMIT', 'ROLBK', 'DEALLOC', 'SORTA',
  'EVAL-CORR', 'EXCEPT', 'ALLOC', 'REALLOC', 'XML-INTO', 'DATA-INTO', 'CLEAR', 'RESET', 'OCCUR', 'CALL', 'CALLB']);
const EXT_F2 = new Set(['EVAL', 'EVALR', 'EVAL-CORR', 'IF', 'ELSEIF', 'DOW', 'DOU', 'WHEN', 'CALLP', 'RETURN', 'FOR', 'FOR-EACH', 'ON-ERROR']);
const DEVICES = ['DISK', 'WORKSTN', 'PRINTER', 'SEQ', 'SPECIAL'];
const IO_MODE = { CHAIN: 'read', READ: 'read', READE: 'read', READP: 'read', READPE: 'read', READC: 'read', SETLL: 'position',
  SETGT: 'position', WRITE: 'write', UPDATE: 'update', DELETE: 'delete', EXFMT: 'display', OPEN: 'open', CLOSE: 'close',
  FEOD: 'other', UNLOCK: 'other', EXCEPT: 'print' };
const KEYED_IO = new Set(['CHAIN', 'SETLL', 'SETGT', 'READE', 'READPE', 'DELETE']);
const IND_MEAN = {
  CHAIN: ['no record found', 'I/O error', ''], READ: ['', 'I/O error', 'end of file'], READE: ['', 'I/O error', 'no more records for the key'],
  READP: ['', 'I/O error', 'beginning of file'], READPE: ['', 'I/O error', 'no more records for the key'],
  READC: ['', 'I/O error', 'no more changed records'], SETLL: ['no record found', 'I/O error', 'an exact key match exists'],
  SETGT: ['no record found', 'I/O error', ''], WRITE: ['', 'I/O error', 'subfile full'], UPDATE: ['', 'I/O error', ''],
  DELETE: ['no record found', 'I/O error', ''], EXFMT: ['', 'I/O error', ''], CALL: ['', 'the call failed', 'the called program ended with LR on'],
  LOOKUP: ['a higher entry is found', 'a lower entry is found', 'an equal entry is found'], SCAN: ['', 'error', 'the text is found'],
  CHECK: ['', 'error', 'an invalid character is found'], OPEN: ['', 'error', ''], CLOSE: ['', 'error', ''], IN: ['', 'error', ''], OUT: ['', 'error', ''],
  TEST: ['', 'the value is not valid', ''], TESTN: ['all numeric', 'leading blanks', 'all blanks']
};
for (const o of ['ADD', 'SUB', 'MULT', 'DIV', 'Z-ADD', 'Z-SUB', 'MVR', 'SQRT', 'XFOOT'])
  IND_MEAN[o] = ['the result is positive', 'the result is negative', 'the result is zero'];
for (const o of ['MOVE', 'MOVEL']) IND_MEAN[o] = ['the result is positive', 'the result is negative', 'the result is zero or blank'];
const WRITES_RESULT = new Set(['MOVE', 'MOVEL', 'MOVEA', 'Z-ADD', 'Z-SUB', 'ADD', 'SUB', 'MULT', 'DIV', 'MVR', 'SQRT', 'XFOOT', 'CAT',
  'SUBST', 'XLATE', 'SCAN', 'CHECK', 'CHECKR', 'TIME', 'EXTRCT', 'ADDDUR', 'SUBDUR', 'DO', 'CLEAR', 'RESET', 'IN', 'DSPLY',
  'CHAIN', 'READ', 'READE', 'READP', 'READPE', 'READC', 'BITON', 'BITOFF', 'MHHZO', 'MHLZO', 'MLHZO', 'MLLZO', 'ALLOC', 'REALLOC', 'PARM']);
const NOISE = new Set(['AND', 'OR', 'NOT', 'TO', 'BY', 'DOWNTO', 'IN', 'OF']);

const up = s => (s || '').toUpperCase();
const pad = (s, n) => String(s == null ? '' : s).padEnd(n).slice(0, n);

/* ---------- small text helpers ---------- */
function stripStrings(e) { return String(e || '').replace(/[xXdDtTzZuUgG]?'(?:[^']|'')*'/g, m => ' '.repeat(m.length)); }
function idents(expr) {
  if (!expr) return [];
  const e = stripStrings(expr), out = [], seen = new Set();
  const re = /[%*]?[A-Za-z#$@_][A-Za-z0-9#$@_.]*/g; let m;
  while ((m = re.exec(e))) {
    let t = m[0], pre = '';
    if (t[0] === '%') continue;
    if (t[0] === '*') {
      let j = m.index - 1; while (j >= 0 && e[j] === ' ') j--;
      const prev = j >= 0 ? e[j] : '';
      const isMult = /[A-Za-z0-9_#$@)]/.test(prev) && j === m.index - 1;
      if (isMult) t = t.slice(1); else pre = '*';
    }
    t = t.replace(/\.+$/, '');
    let key = up(t);
    if (pre) {
      if (/^\*IN(\d\d|LR|[A-Z][A-Z0-9])$/.test(key)) { /* indicator */ }
      else if (key === '*IN') { const mm = /^\s*\(\s*(\d+)\s*\)/.exec(e.slice(m.index + m[0].length)); if (!mm) continue; key = '*IN' + mm[1].padStart(2, '0'); t = key; }
      else continue;
    } else if (NOISE.has(key)) continue;
    if (!seen.has(key)) { seen.add(key); out.push(t); }
  }
  return out;
}
function splitTop(s) {
  const out = []; let cur = '', depth = 0, q = false;
  for (const ch of String(s || '')) {
    if (ch === "'") q = !q;
    if (!q) { if (ch === '(') depth++; else if (ch === ')') depth--; }
    if (!q && depth === 0 && /\s/.test(ch)) { if (cur) out.push(cur); cur = ''; } else cur += ch;
  }
  if (cur) out.push(cur);
  return out;
}
/* find a top-level assignment operator; returns {lhs, aop, rhs} or null */
function splitAssign(t) {
  let depth = 0, q = false;
  for (let i = 0; i < t.length; i++) {
    const ch = t[i];
    if (ch === "'") q = !q;
    if (q) continue;
    if (ch === '(') depth++; else if (ch === ')') depth--;
    else if (ch === '=' && depth === 0) {
      const p1 = t[i - 1] || '', p2 = t[i - 2] || '';
      if (p1 === '<' || p1 === '>') return null;
      let aop = '=', cut = i;
      if (p1 === '*' && p2 === '*') { aop = '**='; cut = i - 2; }
      else if ('+-*/'.includes(p1) && p1) { aop = p1 + '='; cut = i - 1; }
      const lhs = t.slice(0, cut).trim(), rhs = t.slice(i + 1).trim();
      if (!lhs) return null;
      return { lhs, aop, rhs };
    }
  }
  return null;
}
function lhsTarget(lhs) {
  const t = lhs.trim();
  if (t[0] === '%') { const ids = idents(t); return { target: ids[0] || t, reads: ids.slice(1) }; }
  if (/^\*IN\s*\(/i.test(t)) { const ids = idents(t); return { target: ids[0] || t, reads: ids.slice(1) }; }
  const i = t.indexOf('(');
  if (i < 0) return { target: t, reads: [] };
  return { target: t.slice(0, i).trim(), reads: idents(t.slice(i)) };
}
function findOutsideQuotes(s, needle) {
  let q = false;
  for (let i = 0; i < s.length; i++) {
    if (s[i] === "'") q = !q;
    if (!q && s.startsWith(needle, i)) return i;
  }
  return -1;
}
function kwArg(kw, name) {
  const m = new RegExp('\\b' + name + '\\s*\\(([^)]*)\\)', 'i').exec(kw || '');
  return m ? m[1].trim() : null;
}
const unq = s => String(s || '').trim().replace(/^'(.*)'$/, '$1');

/* ---------- format detection ---------- */
function saneFixed(line, p) {
  const c = up(line[p] || '');
  if (!c || !'HFDICOP'.includes(c)) return false;
  if (line[p + 1] === '*') return true;
  const d = p - 5, col = (a, b) => line.substring(a - 1 + d, b + d);
  if (c === 'C') {
    if (line[p + 1] === '/' || line[p + 1] === '+') return true;
    if (!/^(|\s{1,2}|L\d|LR|SR|AN|OR)$/.test(up(col(7, 8)))) return false;
    const op = up(col(26, 35).trim()).replace(/\(.*$/, '');
    if (op) return OPS.has(op);
    return col(36, 80).trim() !== '' || col(9, 11).trim() !== '';
  }
  if (line.trimEnd().endsWith(';')) return false;
  const name = col(7, 21).trim();
  if (c === 'D') return ['', 'DS', 'S', 'C', 'PR', 'PI'].includes(up(col(24, 25).trim())) && (!/\s/.test(name) || name.endsWith('...'));
  if (c === 'F') { const nm = col(7, 16).trim(); return nm ? /^[IOUC]$/.test(up(col(17, 17))) : col(44, 80).trim() !== ''; }
  if (c === 'P') return /^[BE]$/.test(up(col(24, 24))) || name.endsWith('...');
  return true;
}
function detect(lines) {
  const nonblank = lines.filter(l => l.trim());
  if (nonblank.length && /^\*\*free/i.test(nonblank[0].trim())) return { full: true, p: 5 };
  let c5 = 0, c0 = 0;
  for (const l of nonblank) { if (saneFixed(l, 5)) c5++; if (saneFixed(l, 0)) c0++; }
  if (c5 >= 2 || (c5 >= 1 && nonblank.length < 10)) { if (c0 > c5 * 2 && c0 >= 3) return { full: false, p: 0 }; return { full: false, p: 5 }; }
  if (c0 >= 3 && c0 >= nonblank.length * 0.3) return { full: false, p: 0 };
  return { full: true, p: 5 };
}

/* ---------- parser ---------- */
function parse(src) {
  const lines = String(src || '').replace(/\r/g, '').split('\n');
  const det = detect(lines);
  const p = det.p, d = p - 5;
  const P = {
    lines, files: [], fileMap: new Map(), vars: new Map(), ds: [], protos: new Map(), klists: new Map(), plists: new Map(),
    entry: [], copybooks: [], ctl: [], routines: [], routineMap: new Map(), stmts: [], lineKind: new Array(lines.length).fill('code'),
    counts: { fixed: 0, free: 0, comment: 0, blank: 0, I: 0, O: 0 }, cycleFiles: [], sqlTables: new Map(), tags: new Map()
  };
  const main = { name: '(main)', kind: 'main', startLine: 0, endLine: 0, stmts: [], params: [] };
  P.routines.push(main); P.routineMap.set(main.name, main);
  let curProc = null, curSr = null, grp = null, fgrp = null, pendName = '', lastD = null, lastFile = null;
  let inFree = false, buf = '', bufStart = 0, bufEnd = 0, sqlBuf = null, sqlStart = 0, lastExt = null, dsDepth = 0;

  const routine = (name, kind, line, parent) => {
    const k = up(name); let r = P.routineMap.get(k);
    if (!r) { r = { name: k, display: name, kind, startLine: line, endLine: line, stmts: [], params: [], parent: parent || null }; P.routines.push(r); P.routineMap.set(k, r); }
    return r;
  };
  const addVar = (name, v) => {
    if (!name || name === '*N' || name === '*n') return null;
    const k = up(name);
    if (!P.vars.has(k)) P.vars.set(k, Object.assign({ name: k, display: name }, v));
    return P.vars.get(k);
  };
  const push = s => {
    const rname = curSr || curProc || '(main)';
    const r = P.routineMap.get(rname) || main;
    s.routine = r.name; s.idx = P.stmts.length;
    if (!r.stmts.length && r.kind === 'main') r.startLine = s.line;
    r.stmts.push(s); r.endLine = Math.max(r.endLine, s.endLine || s.line);
    P.stmts.push(s);
    return s;
  };
  const mkFile = (name, line) => {
    const f = { name: up(name), display: name, line, device: 'DISK', usage: { input: false, output: false, update: false, delete: false, add: false },
      keyed: false, external: true, keywords: '', formats: [], ops: [], designation: '' };
    P.files.push(f); P.fileMap.set(f.name, f); lastFile = f; return f;
  };

  /* --- fixed specs --- */
  function fixedLine(raw, no) {
    const c = up(raw[p]); const col = (a, b) => raw.substring(a - 1 + d, b + d);
    P.counts.fixed++;
    if (c !== 'D') { fgrp = null; pendName = ''; }
    if (c !== 'C') lastExt = null;
    if (c === 'H') { const k = col(7, 80).trim(); if (k) P.ctl.push(k); return; }
    if (c === 'I') { P.counts.I++; return; }
    if (c === 'O') { P.counts.O++; return; }
    if (c === 'F') {
      const name = col(7, 16).trim(), kw = col(44, 80).trim();
      if (!name) { if (lastFile && kw) lastFile.keywords += ' ' + kw; return; }
      const f = mkFile(name, no), t = up(col(17, 17)), des = up(col(18, 18)), add = up(col(20, 20)) === 'A';
      f.designation = des; f.external = up(col(22, 22)) !== 'F'; f.keyed = up(col(34, 34)) === 'K';
      f.device = up(col(36, 42).trim()) || 'DISK'; f.keywords = kw;
      if (t === 'I') f.usage.input = true;
      if (t === 'O') f.usage.output = true;
      if (t === 'U') { f.usage.input = f.usage.update = f.usage.delete = true; }
      if (t === 'C') { f.usage.input = f.usage.output = true; }
      if (add) f.usage.add = f.usage.output = true;
      if (des === 'P' || des === 'S') P.cycleFiles.push(f.name);
      return;
    }
    if (c === 'P') {
      let name = col(7, 21).trim(); const whole = col(7, 80).trim();
      if (whole.endsWith('...')) { pendName += whole.slice(0, -3).trim(); return; }
      if (pendName) { name = pendName + name; pendName = ''; }
      const be = up(col(24, 24));
      if (be === 'B') { const r = routine(name, 'procedure', no); r.exported = /\bEXPORT\b/i.test(col(44, 80)); curProc = r.name; curSr = null; }
      else if (be === 'E') { const r = P.routineMap.get(curProc); if (r) r.endLine = no; curProc = null; curSr = null; }
      return;
    }
    if (c === 'D') return fixedD(raw, no, col);
    if (c === 'C') return fixedC(raw, no, col);
  }
  function typeLabel(from, to, dt, dec, kw, inDs) {
    const like = kwArg(kw, 'LIKE') || kwArg(kw, 'LIKEDS') || kwArg(kw, 'LIKEREC');
    let len = to;
    if (from && to && /^\d+$/.test(from) && /^\d+$/.test(to)) len = String(+to - +from + 1);
    if (!len && !dt) return like ? 'like ' + like : '';
    const names = { A: 'char', P: 'packed', S: 'zoned', I: 'int', U: 'unsigned', D: 'date', T: 'time', Z: 'timestamp', N: 'indicator', B: 'binary', F: 'float', '*': 'pointer', C: 'ucs2', G: 'graphic' };
    let base = names[dt] || (dec !== '' ? (inDs ? 'zoned' : 'packed') : 'char');
    if (['date', 'time', 'timestamp', 'indicator', 'pointer'].includes(base)) return base;
    return base + '(' + (len || '?').replace(/^\+/, '+') + (dec !== '' ? ':' + dec : '') + ')';
  }
  function fixedD(raw, no, col) {
    let name = col(7, 21).trim();
    const dst = up(col(23, 23)), decl = up(col(24, 25).trim());
    const from = col(26, 32).trim(), to = col(33, 39).trim(), dt = up(col(40, 40).trim()), dec = col(41, 42).trim(), kw = col(44, 80).trim();
    const whole = col(7, 80).trim();
    if (whole.endsWith('...') && !decl) { pendName += whole.slice(0, -3).trim(); return; }
    if (pendName) { name = pendName + name; pendName = ''; }
    if (!name && !decl && !to && !dt) { if (lastD && kw) lastD.keywords = ((lastD.keywords || '') + ' ' + kw).trim(); return; }
    if (decl === 'DS') {
      const ds = { name: up(name) || '(unnamed)', display: name || '(unnamed)', line: no, keywords: kw, subfields: [], special: dst === 'S' ? 'PSDS' : dst === 'U' ? 'DTAARA' : '' };
      P.ds.push(ds); fgrp = { kind: 'DS', ds }; lastD = ds;
      if (name) addVar(name, { kind: 'ds', type: 'data structure', line: no, ref: ds });
      return;
    }
    if (decl === 'S') { fgrp = null; lastD = addVar(name, { kind: 'standalone', type: typeLabel(from, to, dt, dec, kw, false), line: no, keywords: kw, routine: curProc }); return; }
    if (decl === 'C') { fgrp = null; lastD = addVar(name, { kind: 'constant', type: 'constant', value: kwArg(kw, 'CONST') || kw, line: no, keywords: kw }); return; }
    if (decl === 'PR') {
      const pr = { name: up(name), display: name, line: no, keywords: kw, params: [], returns: typeLabel(from, to, dt, dec, kw, false) };
      P.protos.set(pr.name, pr); fgrp = { kind: 'PR', pr }; lastD = pr; return;
    }
    if (decl === 'PI') {
      const r = curProc ? P.routineMap.get(curProc) : main;
      r.returns = typeLabel(from, to, dt, dec, kw, false);
      fgrp = { kind: 'PI', r }; lastD = { keywords: kw }; return;
    }
    const ty = typeLabel(from, to, dt, dec, kw, fgrp && fgrp.kind === 'DS');
    if (fgrp && fgrp.kind === 'DS') {
      fgrp.ds.subfields.push({ name: up(name), display: name, type: ty, line: no, keywords: kw });
      lastD = addVar(name, { kind: 'subfield', type: ty, line: no, parent: fgrp.ds.name, keywords: kw }) || {};
    } else if (fgrp && fgrp.kind === 'PR') { const prm = { name, type: ty, keywords: kw }; fgrp.pr.params.push(prm); lastD = prm; }
    else if (fgrp && fgrp.kind === 'PI') {
      const prm = { name, type: ty, line: no, keywords: kw }; fgrp.r.params.push(prm);
      if (fgrp.r === main) P.entry.push(prm);
      lastD = addVar(name, { kind: 'parameter', type: ty, line: no, routine: fgrp.r.name, keywords: kw }) || prm;
    } else lastD = addVar(name, { kind: 'standalone', type: ty, line: no, keywords: kw });
  }
  function fixedC(raw, no, col) {
    const cl = up(col(7, 8).trim()), indRaw = col(9, 11), f1 = col(12, 25).trim(), opRaw = col(26, 35).trim();
    const m = /^([A-Za-z\-]+)\s*(?:\(([^)]*)\))?/.exec(opRaw);
    const op = m ? up(m[1]) : '', ext = m && m[2] ? up(m[2]) : '';
    if (!op) {
      const e = col(36, 80).trim();
      if (lastExt && e && !f1) { lastExt.expr = (lastExt.expr + ' ' + e).trim(); lastExt.endLine = no; if (lastExt.op.startsWith('EVAL')) setAssign(lastExt); }
      return;
    }
    const s = { line: no, endLine: no, op, ext, f1, f2: '', result: '', form: 'fixed', raw: raw.slice(p + 1).trim() };
    if (cl && cl !== 'SR') s.level = cl;
    const ind = indRaw.trim();
    if (ind) s.condInd = { neg: up(indRaw[0]) === 'N', ind: up(ind.replace(/^N/i, '')) };
    if (EXT_F2.has(op)) {
      s.expr = col(36, 80).trim(); lastExt = s;
      if (op.startsWith('EVAL')) setAssign(s);
    } else {
      lastExt = null;
      s.f2 = col(36, 49).trim(); s.result = col(50, 63).trim();
      const len = col(64, 68).trim(), dec = col(69, 70).trim();
      s.hi = up(col(71, 72).trim()); s.lo = up(col(73, 74).trim()); s.eq = up(col(75, 76).trim());
      if (len && s.result && /^\d+$/.test(len) && op !== 'DEFINE')
        addVar(s.result, { kind: 'inline', type: (dec !== '' ? 'packed(' + len + ':' + dec + ')' : 'char(' + len + ')'), line: no, routine: null });
    }
    structural(s);
  }
  function setAssign(s) {
    const a = splitAssign(s.expr || '');
    if (a) { s.target = a.lhs; s.aop = a.aop; s.rhs = a.rhs; }
  }
  /* statements that change parser state (routines, lists) */
  function structural(s) {
    const op = s.op;
    if (op === 'BEGSR') { const nm = s.f1 || s.f2; const r = routine(nm, 'subroutine', s.line, curProc); curSr = r.name; s.srName = r.name; push(s); return; }
    if (op === 'ENDSR') { push(s); curSr = null; return; }
    push(s);
  }

  /* --- free-form --- */
  function freeText(text, no) {
    let t = text; const ci = findOutsideQuotes(t, '//');
    if (ci >= 0) { if (!t.slice(0, ci).trim()) { if (!buf.trim()) P.lineKind[no - 1] = 'comment'; P.counts.comment++; } t = t.slice(0, ci); }
    if (!t.trim()) return;
    P.counts.free++;
    if (!buf.trim()) bufStart = no;
    buf += ' ' + t; bufEnd = no;
    let i;
    while ((i = findOutsideQuotes(buf, ';')) >= 0) {
      const st = buf.slice(0, i); buf = buf.slice(i + 1);
      freeStmt(st, bufStart, no); bufStart = no;
    }
  }
  function flushFree() { if (buf.trim()) freeStmt(buf, bufStart, bufEnd); buf = ''; }
  function freeDecl(W, rest, line) {
    const toks = splitTop(rest), name = toks[0] || '', tail = toks.slice(1).join(' ');
    if (W === 'CTL-OPT') { P.ctl.push(rest); return; }
    if (W === 'DCL-F') {
      const f = mkFile(name, line); f.keywords = tail;
      const dev = toks.slice(1).map(x => up(x.replace(/\(.*$/, ''))).find(x => DEVICES.includes(x));
      f.device = dev || 'DISK'; f.keyed = /\bkeyed\b/i.test(tail);
      const u = kwArg(tail, 'usage');
      if (u) { const U = up(u); f.usage.input = /\*INPUT|\*UPDATE|\*DELETE/.test(U); f.usage.output = /\*OUTPUT/.test(U); f.usage.update = /\*UPDATE|\*DELETE/.test(U); f.usage.delete = /\*DELETE/.test(U); f.usage.add = f.usage.output && f.usage.input; }
      else if (f.device === 'PRINTER') f.usage.output = true;
      else if (f.device === 'WORKSTN') f.usage.input = f.usage.output = true;
      else f.usage.input = true;
      return;
    }
    if (W === 'DCL-S') { addVar(name, { kind: 'standalone', type: toks[1] || '', line, keywords: toks.slice(2).join(' '), routine: curProc }); return; }
    if (W === 'DCL-C') { addVar(name, { kind: 'constant', type: 'constant', value: kwArg(tail, 'const') || tail, line }); return; }
    if (W === 'DCL-DS') {
      const ds = { name: up(name) === '*N' ? '(unnamed)' : up(name), display: name, line, keywords: tail.replace(/\bend-ds\b/i, '').trim(), subfields: [], special: /\bpsds\b/i.test(tail) ? 'PSDS' : /\bdtaara\b/i.test(tail) ? 'DTAARA' : '' };
      ds.qualified = /\bqualified\b/i.test(tail) || /\blikeds\b/i.test(tail);
      P.ds.push(ds); addVar(name, { kind: 'ds', type: 'data structure', line, ref: ds });
      if (!/\bend-ds\b/i.test(tail) && !/\blike(ds|rec)\s*\(/i.test(tail)) { grp = { kind: 'DS', ds }; dsDepth = 1; }
      return;
    }
    if (W === 'DCL-PR') {
      const pr = { name: up(name), display: name, line, keywords: tail.replace(/\bend-pr\b/i, '').trim(), params: [], returns: '' };
      P.protos.set(pr.name, pr);
      if (!/\bend-pr\b/i.test(tail)) grp = { kind: 'PR', pr };
      return;
    }
    if (W === 'DCL-PI') {
      const r = curProc ? P.routineMap.get(curProc) : main;
      const t1 = toks[1] && !/^end-pi$/i.test(toks[1]) && !/^(extpgm|extproc|opdesc)/i.test(toks[1]) ? toks[1] : '';
      r.returns = t1;
      if (!/\bend-pi\b/i.test(tail)) grp = { kind: 'PI', r };
      return;
    }
    if (W === 'DCL-PROC') { const r = routine(name, 'procedure', line); r.exported = /\bexport\b/i.test(tail); curProc = r.name; curSr = null; return; }
    if (W === 'END-PROC') { const r = P.routineMap.get(curProc); if (r) r.endLine = line; curProc = null; curSr = null; return; }
  }
  function groupField(t, line) {
    const toks = splitTop(t); let W = up(toks[0] || '');
    if (W === 'END-' + grp.kind) { if (grp.kind === 'DS' && --dsDepth > 0) return; grp = null; return; }
    if (W === 'DCL-SUBF' || W === 'DCL-PARM') { toks.shift(); }
    if (W === 'DCL-DS') { if (!/\bend-ds\b/i.test(t) && !/\blike(ds|rec)\s*\(/i.test(t)) dsDepth++; toks.shift(); }
    const name = toks[0] || '', ty = toks[1] || '', kw = toks.slice(2).join(' ');
    if (grp.kind === 'DS') {
      grp.ds.subfields.push({ name: up(name), display: name, type: ty, line, keywords: kw });
      const full = grp.ds.qualified && grp.ds.name !== '(unnamed)' ? grp.ds.display + '.' + name : name;
      addVar(full, { kind: 'subfield', type: ty, line, parent: grp.ds.name, keywords: kw });
    } else if (grp.kind === 'PR') grp.pr.params.push({ name, type: ty, keywords: kw });
    else {
      const prm = { name, type: ty, line, keywords: kw }; grp.r.params.push(prm);
      if (grp.r === main) P.entry.push(prm);
      addVar(name, { kind: 'parameter', type: ty, line, routine: grp.r.name, keywords: kw });
    }
  }
  function freeStmt(text, line, endLine) {
    const t = text.trim().replace(/\s+/g, ' ');
    if (!t) return;
    fgrp = null;
    if (grp) return groupField(t, line);
    const s = { line, endLine, form: 'free', raw: t, f1: '', f2: '', result: '', ext: '' };
    const wm = /^[A-Za-z][A-Za-z0-9\-]*/.exec(t);
    let op = null, rest = '';
    if (wm) {
      const W = up(wm[0]); let after = t.slice(wm[0].length);
      if (FREE_OPS.has(W)) {
        const em = /^\(([A-Za-z]{1,3})\)(?=\s|$)/.exec(after);
        if (em && EXT_OK.has(W)) { s.ext = up(em[1]); after = after.slice(em[0].length); }
        rest = after.trim();
        const looksAssign = /^(\*\*|[-+*\/])?=(?!=)/.test(rest);
        if (!(looksAssign && !NEVER_VAR.has(W)) && (after === '' || /^[\s(]/.test(after) || s.ext)) op = W;
      }
    }
    if (op && (op.startsWith('DCL-') || op.startsWith('END-') || op === 'CTL-OPT')) { freeDecl(op, rest, line); return; }
    if (!op) {
      const a = splitAssign(t);
      if (a) { s.op = 'EVAL'; s.expr = t; s.target = a.lhs; s.aop = a.aop; s.rhs = a.rhs; }
      else { s.op = 'CALLP'; s.expr = t; }
      push(s); return;
    }
    s.op = op;
    if (op === 'EXEC') { s.sql = rest.replace(/^sql\s*/i, ''); push(s); return; }
    if (EXT_F2.has(op)) {
      s.expr = rest;
      if (op.startsWith('EVAL')) setAssign(s);
      push(s); return;
    }
    const o = splitTop(rest);
    if (KEYED_IO.has(op)) { if (o.length >= 2) { s.f1 = o[0]; s.f2 = o[1]; s.result = o[2] || ''; } else s.f2 = o[0] || ''; }
    else if (op === 'BEGSR') { s.f1 = o[0] || ''; }
    else if (op === 'IN' || op === 'OUT') { s.f2 = o[o.length - 1] || ''; if (op === 'IN') { s.result = s.f2; s.f2 = ''; } }
    else if (op === 'CLEAR' || op === 'RESET') { s.result = o[o.length - 1] || ''; }
    else if (op === 'DSPLY') { s.f1 = o[0] || ''; s.result = o[2] || ''; }
    else { s.f2 = o[0] || ''; s.result = o.slice(1).join(' '); }
    structural(s);
  }

  /* --- line loop --- */
  for (let i = 0; i < lines.length; i++) {
    const raw = lines[i], no = i + 1;
    if (!raw.trim()) { P.lineKind[i] = 'blank'; P.counts.blank++; continue; }
    if (det.full) {
      const tl = raw.trim();
      if (/^\*\*free/i.test(tl)) { P.lineKind[i] = 'directive'; continue; }
      const dm = /^\/(copy|include)\s+(\S+)/i.exec(tl);
      if (dm) { P.copybooks.push({ name: dm[2], line: no }); P.lineKind[i] = 'directive'; continue; }
      if (/^\/(if|elseif|else|endif|define|undefine|eof|title|eject|space|set|restore|free|end-free)\b/i.test(tl)) { P.lineKind[i] = 'directive'; continue; }
      freeText(raw, no); continue;
    }
    const area = raw.slice(p + 1), at = area.trim().toLowerCase(), specCh = up(raw[p] || '');
    if (sqlBuf != null) {
      P.lineKind[i] = 'sql';
      if (/^\/end-exec/.test(at)) { push({ line: sqlStart, endLine: no, op: 'EXEC', form: 'fixed', sql: sqlBuf.trim(), raw: 'EXEC SQL ' + sqlBuf.trim(), f1: '', f2: '', result: '' }); sqlBuf = null; }
      else sqlBuf += ' ' + (raw[p + 1] === '+' ? raw.slice(p + 2) : area).trim();
      continue;
    }
    if (raw[p + 1] === '/' || (raw.slice(0, p + 1).trim() === '' && at[0] === '/' && at[1] !== '/')) {
      if (/^\/exec sql/.test(at)) { flushFree(); sqlBuf = area.trim().slice(9); sqlStart = no; P.lineKind[i] = 'sql'; continue; }
      P.lineKind[i] = 'directive';
      if (/^\/free\b/.test(at)) inFree = true;
      else if (/^\/end-free\b/.test(at)) { inFree = false; flushFree(); }
      else { const dm = /^\/(copy|include)\s+(\S+)/i.exec(area.trim()); if (dm) P.copybooks.push({ name: dm[2], line: no }); }
      continue;
    }
    if (raw[p + 1] === '*' && (raw.slice(0, p).trim() === '' || 'HFDICOP'.includes(specCh) || /^[\d\s]*$/.test(raw.slice(0, p)))) {
      P.lineKind[i] = 'comment'; P.counts.comment++; continue;
    }
    if (!inFree && saneFixed(raw, p)) { flushFree(); grp = null; fixedLine(raw, no); continue; }
    lastExt = null;
    freeText(raw.slice(0, p + 2).trim() === '' ? raw.slice(p + 2) : raw, no);
  }
  flushFree();
  P.format = det.full ? 'Free-form' : (P.counts.free && P.counts.fixed ? 'Mixed fixed and free-form' : 'Fixed-format');
  finish(P);
  return P;
}

/* ---------- semantic pass ---------- */
function condOf(s) {
  const x = XXMAP[s.op];
  if (x) return (s.f1 || '?') + ' ' + CMP[x[1]] + ' ' + (s.f2 || '?');
  if (s.op === 'DO') return (s.result ? s.result + ' from ' : 'count from ') + (s.f1 || '1') + ' to ' + (s.f2 || '1');
  return s.expr || '';
}
const baseOp = op => (XXMAP[op] ? XXMAP[op][0] : op);
const indName = c => '*IN' + c;

function finish(P) {
  /* prototypes -> program or procedure */
  for (const pr of P.protos.values()) {
    const kw = pr.keywords || '';
    if (/\bEXTPGM\b/i.test(kw)) {
      const arg = (kwArg(kw, 'EXTPGM') || '').trim(), v = arg && arg[0] !== "'" ? P.vars.get(up(arg)) : null;
      if (v && v.kind === 'constant') pr.extpgm = up(unq(v.value));
      else if (v) { pr.extpgm = up(arg); pr.dynamic = true; }
      else pr.extpgm = up(unq(arg) || pr.name);
    }
    else if (/\bEXTPROC\b/i.test(kw)) pr.extproc = unq((kwArg(kw, 'EXTPROC') || '').split(':').pop()) || pr.name;
  }
  /* file keywords */
  P.formatMap = new Map();
  for (const f of P.files) {
    const kw = f.keywords || ''; let m;
    const re = /\bRENAME\s*\(\s*([^:)\s]+)\s*:\s*([^)\s]+)\s*\)/gi;
    while ((m = re.exec(kw))) { P.formatMap.set(up(m[2]), f); f.formats.push(up(m[2])); }
    const rs = /\bSFILE\s*\(\s*([^:)\s]+)\s*:/gi;
    while ((m = rs.exec(kw))) { P.formatMap.set(up(m[1]), f); f.formats.push(up(m[1])); f.subfile = true; }
    f.usropn = /\bUSROPN\b/i.test(kw); f.prefix = kwArg(kw, 'PREFIX'); f.commit = /\bCOMMIT\b/i.test(kw);
  }
  const capable = (f, mode) => f.device === 'WORKSTN' ? true : mode === 'write' ? (f.usage.output || f.usage.add) : (mode === 'update' || mode === 'delete') ? f.usage.update : mode === 'display' ? false : (f.usage.input || f.usage.update);
  const nameMatch = (fn, r) => {
    if (r === fn + 'R' || r === fn + 'REC' || r === fn + 'FMT' || r === 'R' + fn) return true;
    const core = r.replace(/(REC|RCD|FMT|R)$/, '');
    return core.length >= 3 && (fn.startsWith(core) || core.startsWith(fn));
  };
  P.orphans = new Map();
  function resolveFile(name, op, mode) {
    const k = up(name);
    if (P.fileMap.has(k)) return { file: P.fileMap.get(k), format: null };
    if (P.formatMap.has(k)) return { file: P.formatMap.get(k), format: k };
    let cands;
    if (op === 'EXFMT' || op === 'READC') cands = P.files.filter(f => f.device === 'WORKSTN');
    else {
      const pool = P.files.filter(f => capable(f, mode)), disk = pool.filter(f => f.device !== 'WORKSTN');
      cands = pool.filter(f => nameMatch(f.name, k));
      if (cands.length !== 1) cands = disk.filter(f => nameMatch(f.name, k));
      if (cands.length !== 1) cands = disk;
      if (cands.length !== 1) cands = pool;
    }
    if (cands.length === 1) { P.formatMap.set(k, cands[0]); if (!cands[0].formats.includes(k)) cands[0].formats.push(k); cands[0].assumed = cands[0].assumed || []; cands[0].assumed.push(k); return { file: cands[0], format: k, assumed: true }; }
    if (!P.orphans.has(k)) P.orphans.set(k, { name: k, ops: [] });
    return { file: null, format: k };
  }

  const srNames = new Set(P.routines.filter(r => r.kind === 'subroutine').map(r => r.name));
  const procNames = new Set(P.routines.filter(r => r.kind === 'procedure').map(r => r.name));
  P.usage = new Map(); P.calls = []; P.indicators = new Map();
  const use = (name) => {
    const k = up(name);
    if (!P.usage.has(k)) P.usage.set(k, { name: k, display: name, writes: [], reads: [] });
    return P.usage.get(k);
  };
  const isVarName = k => !srNames.has(k) && !procNames.has(k) && !P.protos.has(k) && !P.fileMap.has(k) && !P.klists.has(k) && !P.plists.has(k);

  /* lists first: KLIST / PLIST with following KFLD / PARM */
  let curList = null;
  for (const s of P.stmts) {
    if (s.op === 'KLIST') { curList = { kind: 'K', name: up(s.f1), line: s.line, fields: [] }; P.klists.set(curList.name, curList); continue; }
    if (s.op === 'PLIST') { curList = { kind: 'P', name: up(s.f1), line: s.line, fields: [] }; P.plists.set(curList.name, curList); continue; }
    if (s.op === 'KFLD' && curList && curList.kind === 'K') { curList.fields.push(s.result); continue; }
    if (s.op === 'PARM' && curList && curList.kind === 'P') { curList.fields.push(s.result); s.inList = curList.name; continue; }
    if (s.op === 'CALL' || s.op === 'CALLB') { curList = { kind: 'P', name: null, line: s.line, fields: [], call: s }; s.params = curList.fields; continue; }
    curList = null;
  }
  const entryList = P.plists.get('*ENTRY');
  if (entryList) for (const f of entryList.fields) { const v = P.vars.get(up(f)); if (v) v.kind = 'parameter'; P.entry.push({ name: f, type: v ? v.type : '', line: entryList.line }); }

  const cursors = new Set();
  for (const s of P.stmts) if (s.op === 'EXEC') { const m = /^\s*declare\s+([\w#$@]+)\s+(?:\w+\s+)*?cursor\b/i.exec(s.sql || ''); if (m) cursors.add(up(m[1])); }
  for (const s of P.stmts) {
    const op = s.op, b = baseOp(op), reads = [], writes = [];
    s.calls = []; s.io = null;
    const R = e => { for (const x of idents(e)) reads.push(x); };
    const W = e => { if (!e) return; const t = lhsTarget(e); if (t.target && !/^['\d*]/.test(t.target) || /^\*IN/i.test(t.target)) writes.push(t.target); for (const x of t.reads) reads.push(x); };
    if (s.condInd) reads.push(indName(s.condInd.ind));

    if (IO_MODE[op]) {
      const mode = IO_MODE[op];
      if (op === 'EXCEPT') s.io = { mode, file: null, format: up(s.f2) || '(unnamed output lines)' };
      else if (op === 'CLOSE' && /^\*ALL$/i.test(s.f2)) s.io = { mode, file: null, format: '*ALL' };
      else if (s.f2) {
        const r = resolveFile(s.f2.replace(/\(.*$/, ''), op, mode);
        s.io = { mode, file: r.file ? r.file.name : null, format: r.format, assumed: !!r.assumed };
        const rec = { op, mode, line: s.line, routine: s.routine, format: r.format, key: s.f1 };
        if (r.file) r.file.ops.push(rec); else P.orphans.get(r.format).ops.push(rec);
      }
      if (s.f1) { const kl = P.klists.get(up(s.f1)); if (kl) { s.keyList = kl; kl.fields.forEach(R); } else R(s.f1.replace(/^%kds\s*\(/i, '(')); }
      if (s.result) { if (mode === 'read') W(s.result); else R(s.result); }
    } else if (op === 'EVAL' || op === 'EVALR' || op === 'EVAL-CORR') {
      if (s.target) { W(s.target); R(s.rhs); if (s.aop !== '=') R(lhsTarget(s.target).target); } else R(s.expr);
    } else if (['IF', 'ELSEIF', 'DOW', 'DOU', 'WHEN', 'AND', 'OR'].includes(b) || op === 'ON-ERROR' || op === 'RETURN') {
      if (XXMAP[op]) { R(s.f1); R(s.f2); } else if (op !== 'ON-ERROR') R(s.expr);
    } else if (op === 'FOR' || op === 'FOR-EACH') {
      const a = splitAssign(s.expr || ''); if (a) { W(a.lhs); R(a.rhs); } else { const ids = idents(s.expr); if (ids[0]) writes.push(ids[0]); ids.slice(1).forEach(x => reads.push(x)); }
    } else if (op === 'EXSR') { s.calls.push({ type: 'sr', name: up(s.f2) }); }
    else if (b === 'CAS') { if (XXMAP[op]) { R(s.f1); R(s.f2); } if (s.result) s.calls.push({ type: 'sr', name: up(s.result) }); }
    else if (b === 'CAB') { R(s.f1); R(s.f2); }
    else if (op === 'CALL' || op === 'CALLB') {
      const lit = /^'(.*)'$/.exec(s.f2.trim());
      const list = s.result ? P.plists.get(up(s.result)) : null;
      if (list) s.params = list.fields;
      s.calls.push({ type: op === 'CALL' ? 'pgm' : 'proc', name: up(lit ? lit[1] : s.f2), dynamic: !lit, external: true, params: s.params || [] });
      if (!lit) R(s.f2);
      for (const prm of (s.params || [])) { reads.push(prm); writes.push(prm); }
    } else if (op === 'PARM') {
      if (s.f2) { R(s.f2); } if (s.f1) W(s.f1);
      if (s.inList === '*ENTRY' || s.inList) { /* declaration only */ }
    } else if (op === 'CALLP') {
      const nm = /^([A-Za-z#$@_][\w#$@.]*)/.exec(s.expr || '');
      if (nm) {
        const k = up(nm[1]), pr = P.protos.get(k);
        if (pr && pr.extpgm) s.calls.push({ type: 'pgm', name: pr.extpgm, via: k, external: true, dynamic: !!pr.dynamic });
        else if (procNames.has(k)) s.calls.push({ type: 'proc', name: k, external: false });
        else s.calls.push({ type: 'proc', name: pr && pr.extproc ? up(pr.extproc) : k, via: k, external: true, unresolved: !pr });
        s.callHead = k;
        R((s.expr || '').slice(nm[1].length));
      }
    } else if (op === 'EXEC') {
      const sql = s.sql || '', verb = up((/^\s*([A-Za-z]+)/.exec(sql) || [])[1] || '');
      s.sqlVerb = verb;
      const mode = verb === 'INSERT' ? 'write' : verb === 'UPDATE' || verb === 'MERGE' ? 'update' : verb === 'DELETE' ? 'delete' : ['SELECT', 'DECLARE', 'FETCH', 'VALUES', 'OPEN'].includes(verb) ? 'read' : 'other';
      const bare = stripStrings(sql); let m;
      const tr = /\b(?:from|join|update|table)\s+([A-Za-z#$@_][\w#$@.\/]*)|\binto\s+(?!:)([A-Za-z#$@_][\w#$@.\/]*)/gi;
      s.sqlTables = [];
      while ((m = tr.exec(bare))) {
        const tn = up(m[1] || m[2]); if (['SELECT', 'SET', 'LATERAL', 'TABLE', 'FINAL'].includes(tn) || cursors.has(tn)) continue;
        const kwd = up(m[0].split(/\s+/)[0]);
        const tm = kwd === 'UPDATE' ? 'update' : kwd === 'INTO' ? 'write' : (verb === 'DELETE' && kwd === 'FROM' ? 'delete' : 'read');
        if (!P.sqlTables.has(tn)) P.sqlTables.set(tn, { name: tn, ops: [] });
        P.sqlTables.get(tn).ops.push({ op: 'SQL ' + verb, mode: tm, line: s.line, routine: s.routine });
        s.sqlTables.push({ name: tn, mode: tm });
      }
      const into = /\binto\s+((?:\s*:\s*[A-Za-z#$@_][\w#$@.]*\s*,?)+)/i.exec(bare);
      const intoSet = new Set(); if (into && mode === 'read') idents(into[1].replace(/:/g, ' ')).forEach(x => intoSet.add(up(x)));
      const hv = /:\s*([A-Za-z#$@_][\w#$@.]*)/g;
      while ((m = hv.exec(bare))) { if (intoSet.has(up(m[1]))) writes.push(m[1]); else reads.push(m[1]); }
      s.sqlMode = mode;
    } else if (['SETON', 'SETOFF'].includes(op)) { /* indicators below */ }
    else if (['KFLD', 'KLIST', 'PLIST', 'TAG', 'GOTO', 'BEGSR', 'ENDSR', 'DEFINE', 'ELSE', 'OTHER', 'SELECT', 'MONITOR', 'ITER', 'LEAVE', 'LEAVESR'].includes(op) || op.startsWith('END')) {
      if (op === 'TAG') P.tags.set(up(s.f1), s.line);
      if (op === 'DEFINE' && s.result) { const likeOf = s.f2; if (!P.vars.has(up(s.result))) P.vars.set(up(s.result), { name: up(s.result), display: s.result, kind: 'inline', type: /^\*LIKE$/i.test(s.f1) ? 'like ' + likeOf : 'data area', line: s.line }); }
    } else {
      R(s.f1); R(s.f2);
      if (s.result) { if (WRITES_RESULT.has(op)) { W(s.result); if (!s.f1 && ['ADD', 'SUB', 'MULT', 'DIV'].includes(op)) R(s.result); } else R(s.result); }
      if (s.expr) R(s.expr);
    }
    /* procedure calls inside expressions */
    for (const e of [s.expr, s.rhs, s.f2]) {
      if (!e) continue; const bare = stripStrings(e); let m; const fr = /(%?)([A-Za-z#$@_][\w#$@]*)\s*\(/g;
      while ((m = fr.exec(bare))) {
        if (m[1]) continue; const k = up(m[2]); if (k === s.callHead) continue;
        const pr = P.protos.get(k);
        if (pr && pr.extpgm) s.calls.push({ type: 'pgm', name: pr.extpgm, via: k, external: true, dynamic: !!pr.dynamic });
        else if (procNames.has(k)) s.calls.push({ type: 'proc', name: k, external: false });
        else if (pr) s.calls.push({ type: 'proc', name: k, external: true });
      }
    }
    /* resulting indicators */
    const setInds = [];
    for (const key of ['hi', 'lo', 'eq']) if (s[key]) setInds.push(s[key]);
    s.setInds = setInds;
    for (const c of setInds) writes.push(indName(c));
    if (/^(READ|CHAIN|SETLL|SETGT|DELETE|UPDATE|WRITE)/.test(op) && s.io && s.io.file && s.io.mode === 'read') s.loadsFile = s.io.file;

    s.reads = [...new Set(reads.map(up))].filter(isVarName);
    s.writes = [...new Set(writes.map(up))].filter(isVarName);
    const disp = {}; for (const x of [...reads, ...writes]) if (!disp[up(x)]) disp[up(x)] = x;
    s.desc = describe(s, P);
    for (const k of s.writes) use(disp[k] || k).writes.push({ line: s.line, routine: s.routine, from: s.reads.filter(x => x !== k || s.aop && s.aop !== '='), desc: s.desc, op });
    for (const k of s.reads) use(disp[k] || k).reads.push({ line: s.line, routine: s.routine, op });
    for (const c of s.calls) P.calls.push(Object.assign({ from: s.routine, line: s.line, stmt: s.idx }, c));
  }
  /* program names held in a variable: collect the literal values the source puts there */
  for (const c of P.calls) if (c.dynamic) {
    const vals = new Set(), lit = t => { const m = /^'([^']*)'$/.exec(String(t || '').trim()); if (m && m[1].trim()) vals.add(up(m[1].trim())); };
    for (const s of P.stmts) if (s.writes.includes(c.name)) { if (/^(MOVE|MOVEL)$/.test(s.op)) lit(s.f2); else if (s.op.startsWith('EVAL')) lit(s.rhs); }
    const v = P.vars.get(c.name); if (v) lit(kwArg(v.keywords || '', 'INZ'));
    c.candidates = [...vals];
  }
  /* indicators */
  for (const u of P.usage.values()) if (/^\*IN/.test(u.name)) P.indicators.set(u.name, u);

  /* routines: trees, metrics */
  for (const r of P.routines) {
    r.tree = buildTree(r.stmts);
    r.complexity = 1 + r.stmts.filter(s => ['IF', 'ELSEIF', 'DOW', 'DOU', 'WHEN', 'AND', 'OR', 'CAB', 'CAS'].includes(baseOp(s.op)) || ['DO', 'FOR', 'FOR-EACH', 'ON-ERROR'].includes(s.op) || s.condInd).length;
    r.calls = []; r.files = new Map();
    for (const s of r.stmts) {
      for (const c of s.calls) if (!r.calls.some(x => x.type === c.type && x.name === c.name)) r.calls.push({ type: c.type, name: c.name, external: !!c.external, dynamic: !!c.dynamic });
      if (s.io) { const n = s.io.file || s.io.format; if (!r.files.has(n)) r.files.set(n, new Set()); r.files.get(n).add(s.io.mode); }
      for (const t of (s.sqlTables || [])) { if (!r.files.has(t.name)) r.files.set(t.name, new Set()); r.files.get(t.name).add(t.mode); }
    }
    r.calledBy = [];
    if (r.name === '*INZSR') r.note = 'Runs automatically once, when the program starts.';
    if (r.name === '*PSSR') r.note = 'Program error handler: runs when an unhandled error occurs.';
  }
  for (const c of P.calls) { const t = P.routineMap.get(c.name); if (t && (c.type === 'sr' || (c.type === 'proc' && !c.external))) { if (!t.calledBy.includes(c.from)) t.calledBy.push(c.from); } }
  for (const r of P.routines) markWhen(r.tree.children, [], false);
  for (const c of P.calls) { const s = P.stmts[c.stmt]; c.when = s.when || []; c.loop = !!s.inLoop; }
  P.external = new Map();
  for (const c of P.calls) if (c.external) {
    const key = c.type + ':' + c.name;
    if (!P.external.has(key)) P.external.set(key, { type: c.type, name: c.name, dynamic: !!c.dynamic, candidates: c.candidates || [], lines: [], from: new Set(), params: c.params || [], unresolved: !!c.unresolved });
    const e = P.external.get(key); e.lines.push(c.line); e.from.add(c.from); if (c.params && c.params.length) e.params = c.params;
  }
  /* variable table: declared + used */
  P.varList = [];
  const allKeys = new Set([...P.vars.keys(), ...P.usage.keys()]);
  for (const k of allKeys) {
    const decl = P.vars.get(k), u = P.usage.get(k) || { writes: [], reads: [] };
    let origin = decl ? decl.kind : (/^\*IN/.test(k) ? 'indicator' : 'external');
    if (decl && decl.kind === 'ds') origin = 'data structure';
    P.varList.push({ name: k, display: decl ? decl.display : (/^\*IN/.test(k) ? k : u.display || k), origin, type: decl ? decl.type : (/^\*IN/.test(k) ? 'indicator' : ''), line: decl ? decl.line : null,
      parent: decl && decl.parent, value: decl && decl.value, writes: u.writes, reads: u.reads, routine: decl && decl.routine });
  }
  P.varList.sort((a, b) => a.name.localeCompare(b.name));
  P.rules = extractRules(P);
  P.calcs = P.stmts.filter(isCalc).map(s => ({ line: s.line, routine: s.routine, desc: s.desc }));
  P.kind = P.files.some(f => f.device === 'WORKSTN') ? 'Interactive (screen) program' : P.files.some(f => f.device === 'PRINTER') ? 'Batch program with printed output'
    : (P.files.length || P.sqlTables.size) ? 'Batch / service program logic' : 'Utility logic (no files declared in this source)';
  P.notes = buildNotes(P);
  P.summary = summarize(P);
}
function isCalc(s) {
  if (['ADD', 'SUB', 'MULT', 'DIV', 'MVR', 'SQRT', 'XFOOT', 'Z-SUB', 'ADDDUR', 'SUBDUR'].includes(s.op)) return true;
  if (s.op === 'EVAL' && s.rhs != null) {
    if (s.aop && s.aop !== '=') return true;
    const e = stripStrings(s.rhs).replace(/\*[A-Za-z]+/g, ' ');
    return /[A-Za-z0-9_)]\s*[-+*\/]\s*[A-Za-z0-9_(%]/.test(e);
  }
  return false;
}

/* ---------- plain-language description of one statement ---------- */
function describe(s, P) {
  const op = s.op, f1 = s.f1 || '', f2 = s.f2 || '', r = s.result || '';
  const fileTxt = s.io ? (s.io.file ? s.io.file + (s.io.format && s.io.format !== s.io.file ? ' (format ' + s.io.format + ')' : '') : (s.io.format || f2)) : f2;
  const key = s.keyList ? s.keyList.name + ' (' + s.keyList.fields.join(', ') + ')' : f1;
  const nolock = /N/.test(s.ext || '') ? ' without locking it' : '';
  let d;
  switch (op) {
    case 'CHAIN': d = 'Look up the ' + fileTxt + ' record with key ' + key + nolock; break;
    case 'READ': d = 'Read the next record from ' + fileTxt + nolock; break;
    case 'READP': d = 'Read the previous record from ' + fileTxt; break;
    case 'READE': d = 'Read the next ' + fileTxt + ' record whose key equals ' + (key || 'the current key') + nolock; break;
    case 'READPE': d = 'Read the previous ' + fileTxt + ' record whose key equals ' + (key || 'the current key'); break;
    case 'READC': d = 'Read the next changed row of subfile ' + fileTxt; break;
    case 'SETLL': d = 'Position ' + fileTxt + ' at the first record with key >= ' + key; break;
    case 'SETGT': d = 'Position ' + fileTxt + ' after the records with key ' + key; break;
    case 'WRITE': d = 'Write a new record to ' + fileTxt; break;
    case 'UPDATE': d = 'Update the current record in ' + fileTxt; break;
    case 'DELETE': d = 'Delete the ' + (f1 ? 'record with key ' + key + ' from ' : 'current record of ') + fileTxt; break;
    case 'EXFMT': d = 'Show screen ' + fileTxt + ' and wait for the user'; break;
    case 'OPEN': d = 'Open file ' + f2; break;
    case 'CLOSE': d = 'Close ' + (/^\*ALL$/i.test(f2) ? 'all files' : 'file ' + f2); break;
    case 'EXCEPT': d = 'Print output lines ' + (f2 || '(unnamed)'); break;
    case 'UNLOCK': d = 'Release the record lock on ' + f2; break;
    case 'FEOD': d = 'Force end of data on ' + f2; break;
    case 'EXSR': d = 'Run subroutine ' + f2; break;
    case 'BEGSR': d = 'Start of subroutine ' + (f1 || f2); break;
    case 'ENDSR': d = 'End of subroutine'; break;
    case 'CALL': case 'CALLB': {
      const c = s.calls && s.calls[0];
      d = 'Call ' + (op === 'CALL' ? 'program ' : 'procedure ') + (c ? c.name : f2) + (c && c.dynamic ? ' (name held in a variable)' : '') + (s.params && s.params.length ? ' with ' + s.params.join(', ') : ''); break;
    }
    case 'CALLP': { const c = s.calls && s.calls[0]; d = 'Call ' + (c && c.type === 'pgm' ? 'program ' + c.name + ' as ' : '') + (s.expr || ''); break; }
    case 'PARM': d = 'Parameter ' + r + (f2 ? ' (sent from ' + f2 + ')' : '') + (f1 ? ' (returned into ' + f1 + ')' : ''); break;
    case 'EVAL': case 'EVALR': case 'EVAL-CORR':
      d = s.target ? (s.aop === '=' ? 'Set ' + s.target + ' = ' + s.rhs : s.aop === '+=' ? 'Add ' + s.rhs + ' to ' + s.target : s.aop === '-=' ? 'Subtract ' + s.rhs + ' from ' + s.target : 'Set ' + s.target + ' ' + s.aop + ' ' + s.rhs) : 'Evaluate ' + (s.expr || '');
      if (/H/.test(s.ext || '')) d += ' (rounded half up)'; break;
    case 'MOVE': case 'MOVEL': d = 'Copy ' + f2 + ' into ' + r + (op === 'MOVE' ? ' (right-aligned)' : ' (left-aligned)'); break;
    case 'MOVEA': d = 'Copy ' + f2 + ' into array ' + r; break;
    case 'Z-ADD': d = 'Set ' + r + ' = ' + f2; break;
    case 'Z-SUB': d = 'Set ' + r + ' = -' + f2; break;
    case 'ADD': d = 'Set ' + r + ' = ' + (f1 || r) + ' + ' + f2; break;
    case 'SUB': d = 'Set ' + r + ' = ' + (f1 || r) + ' - ' + f2; break;
    case 'MULT': d = 'Set ' + r + ' = ' + (f1 || r) + ' * ' + f2; break;
    case 'DIV': d = 'Set ' + r + ' = ' + (f1 || r) + ' / ' + f2; break;
    case 'MVR': d = 'Store the remainder of the division in ' + r; break;
    case 'SQRT': d = 'Set ' + r + ' = square root of ' + f2; break;
    case 'XFOOT': d = 'Set ' + r + ' = sum of array ' + f2; break;
    case 'COMP': d = 'Compare ' + f1 + ' with ' + f2; break;
    case 'SETON': d = 'Turn on ' + s.setInds.map(indName).join(', ') + (s.setInds.includes('LR') ? ' (LR: end the program and close files)' : ''); break;
    case 'SETOFF': d = 'Turn off ' + s.setInds.map(indName).join(', '); break;
    case 'GOTO': d = 'Jump to label ' + f2; break;
    case 'TAG': d = 'Label ' + f1; break;
    case 'RETURN': d = 'Return' + (s.expr ? ' ' + s.expr : ' to the caller'); break;
    case 'LEAVE': d = 'Leave the loop'; break;
    case 'ITER': d = 'Skip to the next loop pass'; break;
    case 'LEAVESR': d = 'Leave the subroutine'; break;
    case 'CLEAR': d = 'Clear ' + r; break;
    case 'RESET': d = 'Reset ' + r + ' to its initial value'; break;
    case 'DSPLY': d = 'Display message ' + f1 + (r ? ' and read the reply into ' + r : ''); break;
    case 'IN': d = 'Read data area ' + r + (/\*LOCK/i.test(s.raw || '') ? ' and lock it' : ''); break;
    case 'OUT': d = 'Write data area ' + f2; break;
    case 'COMMIT': d = 'Commit the database changes'; break;
    case 'ROLBK': d = 'Roll back the database changes'; break;
    case 'KLIST': d = 'Key list ' + f1; break;
    case 'KFLD': d = 'Key field ' + r; break;
    case 'PLIST': d = (/^\*ENTRY$/i.test(f1) ? 'Program entry parameter list' : 'Parameter list ' + f1); break;
    case 'DEFINE': d = 'Define ' + r + (/^\*LIKE$/i.test(f1) ? ' like ' + f2 : ' as data area ' + f2); break;
    case 'LOOKUP': d = 'Search ' + f2 + ' for ' + f1; break;
    case 'SCAN': d = 'Find ' + f1 + ' in ' + f2 + (r ? ', position into ' + r : ''); break;
    case 'CAT': d = 'Set ' + r + ' = ' + (f1 || r) + ' joined with ' + f2; break;
    case 'SUBST': d = 'Set ' + r + ' = part of ' + f2 + (f1 ? ' (length ' + f1 + ')' : ''); break;
    case 'XLATE': d = 'Translate characters of ' + f2 + ' into ' + r + ' using ' + f1; break;
    case 'TIME': d = 'Put the current time into ' + r; break;
    case 'ADDDUR': d = 'Set ' + r + ' = ' + (f1 || r) + ' plus duration ' + f2; break;
    case 'SUBDUR': d = 'Set ' + r + ' = ' + (f1 || r) + ' minus ' + f2; break;
    case 'EXTRCT': d = 'Extract ' + f2 + ' into ' + r; break;
    case 'OCCUR': d = 'Select occurrence ' + f1 + ' of data structure ' + f2; break;
    case 'SORTA': d = 'Sort array ' + (f2 || s.expr || ''); break;
    case 'TEST': d = 'Check that ' + (r || f2) + ' holds a valid value'; break;
    case 'EXEC': d = 'SQL: ' + (s.sql || '').slice(0, 160) + ((s.sql || '').length > 160 ? '...' : ''); break;
    case 'MONITOR': d = 'Start of monitored (error-trapped) block'; break;
    case 'ON-ERROR': d = 'On error ' + (s.expr || ''); break;
    default: {
      const b = baseOp(op);
      if (b === 'CAB') d = (XXMAP[op] ? 'If ' + condOf(s) + ', jump' : 'Jump') + ' to label ' + r;
      else if (b === 'CAS') d = (XXMAP[op] ? 'If ' + condOf(s) + ', run' : 'Otherwise run') + ' subroutine ' + r;
      else d = s.raw || op;
    }
  }
  if (/H/.test(s.ext || '') && ['ADD', 'SUB', 'MULT', 'DIV', 'Z-ADD', 'Z-SUB', 'SQRT', 'XFOOT'].includes(op)) d += ' (rounded half up)';
  if (!['SETON', 'SETOFF'].includes(op) && s.setInds && s.setInds.length) {
    const mean = op === 'COMP' ? [f1 + ' > ' + f2, f1 + ' < ' + f2, f1 + ' = ' + f2] : IND_MEAN[op] || ['', '', ''];
    const parts = [];
    [['hi', 0], ['lo', 1], ['eq', 2]].forEach(([k, i]) => { if (s[k]) parts.push(indName(s[k]) + (mean[i] ? ' turns on when ' + mean[i] : ' is set')); });
    d += '; ' + parts.join(', ');
  }
  if (/E/.test(s.ext || '') && s.io) d += ' (errors are trapped, check %ERROR)';
  return d;
}
function condPrefix(s) {
  let t = '';
  if (s.level) t += 'At ' + (s.level === 'LR' ? 'last-record time' : 'control break ' + s.level) + ': ';
  if (s.condInd) t += 'If ' + indName(s.condInd.ind) + ' is ' + (s.condInd.neg ? 'off' : 'on') + ': ';
  return t;
}

/* ---------- control-flow tree ---------- */
function buildTree(stmts) {
  const rootN = { type: 'root', children: [] };
  const stack = [{ node: rootN, list: rootN.children }];
  let lastCond = null;
  const top = () => stack[stack.length - 1];
  const add = n => { const t = top(); if (!t.list) { const br = { kind: 'when', cond: '', children: [] }; t.node.branches.push(br); t.list = br.children; } t.list.push(n); };
  for (const s of stmts) {
    const op = s.op, b = baseOp(op);
    if (b === 'IF') { const br = { kind: 'if', cond: condOf(s), s, children: [] }; const n = { type: 'if', s, branches: [br] }; add(n); stack.push({ node: n, list: br.children }); lastCond = br; }
    else if (op === 'ELSEIF' || op === 'ELSE') {
      const t = top();
      if (t.node.type === 'if') { const br = { kind: op === 'ELSE' ? 'else' : 'elseif', cond: op === 'ELSE' ? '' : condOf(s), s, children: [] }; t.node.branches.push(br); t.list = br.children; lastCond = br; }
      else add({ type: 'stmt', s });
    }
    else if (b === 'DOW' || b === 'DOU' || op === 'DO' || op === 'FOR' || op === 'FOR-EACH') {
      const n = { type: 'loop', loopKind: b === 'DOW' ? 'while' : b === 'DOU' ? 'until' : 'for', cond: condOf(s), s, children: [] };
      add(n); stack.push({ node: n, list: n.children }); lastCond = n;
    }
    else if (op === 'SELECT') { const n = { type: 'select', s, branches: [] }; add(n); stack.push({ node: n, list: null }); }
    else if (b === 'WHEN' || op === 'OTHER') {
      const t = top();
      if (t.node.type === 'select') { const br = { kind: op === 'OTHER' ? 'other' : 'when', cond: op === 'OTHER' ? '' : condOf(s), s, children: [] }; t.node.branches.push(br); t.list = br.children; lastCond = br; }
      else add({ type: 'stmt', s });
    }
    else if (op === 'MONITOR') { const br = { kind: 'try', cond: '', s, children: [] }; const n = { type: 'monitor', s, branches: [br] }; add(n); stack.push({ node: n, list: br.children }); }
    else if (op === 'ON-ERROR') {
      const t = top();
      if (t.node.type === 'monitor') { const br = { kind: 'on-error', cond: s.expr || '', s, children: [] }; t.node.branches.push(br); t.list = br.children; }
      else add({ type: 'stmt', s });
    }
    else if ((b === 'AND' || b === 'OR') && XXMAP[op]) { if (lastCond) lastCond.cond += ' ' + b + ' ' + condOf(s); }
    else if (b === 'CAS') {
      if (top().node.type !== 'case') { const n = { type: 'case', s, children: [] }; add(n); stack.push({ node: n, list: n.children }); }
      add({ type: 'stmt', s });
    }
    else if (['ENDIF', 'ENDDO', 'ENDFOR', 'ENDSL', 'ENDMON', 'ENDCS', 'END'].includes(op)) { if (stack.length > 1) { top().node.endLine = s.line; stack.pop(); } }
    else if (['BEGSR', 'ENDSR', 'KLIST', 'KFLD', 'PLIST'].includes(op) || (op === 'PARM')) { /* structural, not shown as steps */ if (op === 'PARM' && !s.inList) { /* call params folded into CALL */ } }
    else add({ type: 'stmt', s });
  }
  return rootN;
}

/* for every statement: the conditions around it, and whether it sits in a loop */
function markWhen(kids, ctx, loop) {
  const set = (s, extra) => { if (s) { s.when = extra ? ctx.concat(extra) : ctx; s.inLoop = loop; } };
  for (const k of kids) {
    if (k.type === 'stmt') {
      const s = k.s, x = [];
      if (s.condInd) x.push(indName(s.condInd.ind) + ' is ' + (s.condInd.neg ? 'off' : 'on'));
      if (baseOp(s.op) === 'CAS' && XXMAP[s.op]) x.push(condOf(s));
      set(s, x);
    } else if (k.type === 'loop') { set(k.s); markWhen(k.children, ctx, true); }
    else if (k.type === 'case') markWhen(k.children, ctx, loop);
    else for (const br of k.branches) {
      set(br.s);
      const c = br.kind === 'else' ? 'not (' + k.branches.filter(b => b.kind !== 'else').map(b => b.cond).join(') and not (') + ')'
        : br.kind === 'other' ? 'no other case matches' : br.kind === 'on-error' ? 'an error occurs' : br.kind === 'try' ? '' : br.cond;
      markWhen(br.children, c ? ctx.concat(c) : ctx, loop);
    }
  }
}

/* ---------- business rules ---------- */
function shortNode(n) {
  if (n.type === 'stmt') return condPrefix(n.s) + n.s.desc;
  if (n.type === 'if') return 'If ' + n.branches[0].cond + ' ... (L' + n.s.line + ')';
  if (n.type === 'loop') return (n.loopKind === 'while' ? 'Repeat while ' : n.loopKind === 'until' ? 'Repeat until ' : 'Loop ') + n.cond + ' ... (L' + n.s.line + ')';
  if (n.type === 'select') return 'Choose one of ' + n.branches.length + ' cases ... (L' + n.s.line + ')';
  if (n.type === 'monitor') return 'Error-trapped block ... (L' + n.s.line + ')';
  if (n.type === 'case') return 'Run a subroutine by case ... (L' + n.s.line + ')';
  return '';
}
function summarizeKids(kids, max) {
  const out = kids.slice(0, max || 6).map(shortNode).filter(Boolean);
  if (kids.length > (max || 6)) out.push('+ ' + (kids.length - (max || 6)) + ' more steps');
  return out;
}
function categorize(kids, cond) {
  const flat = kids.filter(k => k.type === 'stmt').map(k => k.s);
  const errish = s => (s.writes || []).some(w => /ERR|MSG|INVALID|VALID|WARN|^\*IN/.test(w)) || s.op === 'DSPLY';
  if (flat.some(s => s.io && ['write', 'update', 'delete'].includes(s.io.mode) || ['write', 'update', 'delete'].includes(s.sqlMode))) return 'Data update';
  const exits = flat.some(s => ['GOTO', 'LEAVE', 'ITER', 'RETURN', 'LEAVESR'].includes(s.op));
  if (flat.some(errish) || exits && (/%ERROR|%FOUND|%EOF|\*IN\d\d/i.test(cond) || flat.some(s => (s.writes || []).some(w => /RTN|RC$|CODE|STS|STAT/.test(w))))) return 'Validation';
  if (exits) return 'Early exit';
  if (flat.some(isCalc) || flat.some(s => ['Z-ADD', 'Z-SUB'].includes(s.op))) return 'Calculation';
  if (flat.some(s => s.calls && s.calls.length)) return 'Routing';
  if (flat.some(s => s.io)) return 'Data access';
  return 'Decision';
}
function extractRules(P) {
  const rules = []; let n = 0;
  const idOf = () => 'BR-' + String(++n).padStart(3, '0');
  function walk(kids, routine, ctx) {
    for (const k of kids) {
      if (k.type === 'stmt') {
        const s = k.s;
        const prevR = rules[rules.length - 1];
        if (s.condInd && prevR && prevR.indKey === routine + '|' + s.condInd.ind + '|' + s.condInd.neg && prevR.endLine === s.line - 1) { prevR.actions.push(s.desc); prevR.endLine = s.line; prevR.kids.push(k); prevR.category = categorize(prevR.kids, '*IN00'); }
        else if (s.condInd && !['PARM', 'KFLD'].includes(s.op)) rules.push({ indKey: routine + '|' + s.condInd.ind + '|' + s.condInd.neg, kids: [k], id: idOf(), routine, line: s.line, endLine: s.line, condition: indName(s.condInd.ind) + ' is ' + (s.condInd.neg ? 'off' : 'on'), actions: [s.desc], otherwise: [], category: categorize([k], ''), context: ctx.slice(-2) });
        else if (baseOp(s.op) === 'CAB' && XXMAP[s.op]) rules.push({ id: idOf(), routine, line: s.line, endLine: s.line, condition: condOf(s), actions: ['Jump to label ' + s.result], otherwise: [], category: 'Routing', context: ctx.slice(-2) });
        else if (baseOp(s.op) === 'CAS' && XXMAP[s.op]) rules.push({ id: idOf(), routine, line: s.line, endLine: s.line, condition: condOf(s), actions: ['Run subroutine ' + s.result], otherwise: [], category: 'Routing', context: ctx.slice(-2) });
      } else if (k.type === 'if') {
        const els = k.branches.find(b => b.kind === 'else');
        k.branches.forEach((br, i) => {
          if (br.kind === 'else') return;
          const last = i === k.branches.filter(b => b.kind !== 'else').length - 1;
          rules.push({ id: idOf(), routine, line: br.s.line, endLine: k.endLine || br.s.line, condition: br.cond, actions: summarizeKids(br.children), otherwise: last && els ? summarizeKids(els.children) : [], category: categorize(br.children, br.cond), context: ctx.slice(-2) });
        });
        for (const br of k.branches) walk(br.children, routine, ctx.concat(br.kind === 'else' ? 'not (' + k.branches[0].cond + ')' : br.cond));
      } else if (k.type === 'select') {
        const prior = [];
        for (const br of k.branches) {
          if (br.kind === 'when') rules.push({ id: idOf(), routine, line: br.s.line, endLine: k.endLine || br.s.line, condition: br.cond + (prior.length ? ' (and no earlier case matched)' : ''), actions: summarizeKids(br.children), otherwise: [], category: categorize(br.children, br.cond), context: ctx.slice(-2) });
          else if (br.kind === 'other') rules.push({ id: idOf(), routine, line: br.s.line, endLine: k.endLine || br.s.line, condition: 'none of the cases above matched', actions: summarizeKids(br.children), otherwise: [], category: categorize(br.children, ''), context: ctx.slice(-2) });
          prior.push(br.cond);
          walk(br.children, routine, ctx.concat(br.cond || 'otherwise'));
        }
      } else if (k.type === 'loop') walk(k.children, routine, ctx.concat((k.loopKind === 'until' ? 'until ' : 'while ') + k.cond));
      else if (k.type === 'monitor') for (const br of k.branches) walk(br.children, routine, ctx);
      else if (k.type === 'case') walk(k.children, routine, ctx);
    }
  }
  for (const r of P.routines) walk(r.tree.children, r.name, []);
  return rules;
}

/* ---------- pseudocode ---------- */
function pseudocode(r) {
  const out = [];
  const emit = (lvl, t, line) => out.push({ indent: lvl, text: t, line });
  function walk(kids, lvl) {
    for (const k of kids) {
      if (k.type === 'stmt') { if (!['TAG'].includes(k.s.op)) emit(lvl, condPrefix(k.s) + k.s.desc, k.s.line); else emit(Math.max(0, lvl - 1), k.s.f1 + ':', k.s.line); }
      else if (k.type === 'if') {
        k.branches.forEach(br => { emit(lvl, br.kind === 'if' ? 'IF ' + br.cond + ' THEN' : br.kind === 'elseif' ? 'ELSE IF ' + br.cond + ' THEN' : 'ELSE', br.s.line); walk(br.children, lvl + 1); });
        emit(lvl, 'END IF', k.endLine);
      } else if (k.type === 'select') {
        k.branches.forEach((br, i) => { emit(lvl, br.kind === 'other' ? 'OTHERWISE' : (i === 0 ? 'WHEN ' : 'ELSE WHEN ') + br.cond, br.s && br.s.line); walk(br.children, lvl + 1); });
        emit(lvl, 'END CASES', k.endLine);
      } else if (k.type === 'loop') {
        if (k.loopKind === 'until') { emit(lvl, 'REPEAT', k.s.line); walk(k.children, lvl + 1); emit(lvl, 'UNTIL ' + k.cond, k.endLine); }
        else { emit(lvl, (k.loopKind === 'while' ? 'WHILE ' : 'FOR ') + k.cond, k.s.line); walk(k.children, lvl + 1); emit(lvl, 'END ' + (k.loopKind === 'while' ? 'WHILE' : 'FOR'), k.endLine); }
      } else if (k.type === 'monitor') {
        k.branches.forEach(br => { emit(lvl, br.kind === 'try' ? 'TRY' : 'ON ERROR ' + br.cond, br.s.line); walk(br.children, lvl + 1); });
        emit(lvl, 'END TRY', k.endLine);
      } else if (k.type === 'case') walk(k.children, lvl);
    }
  }
  walk(r.tree.children, 0);
  return out;
}

/* ---------- notes for whoever migrates this ---------- */
function buildNotes(P) {
  const N = []; const L = f => P.stmts.filter(f).map(s => s.line);
  const add = (title, detail, lines) => N.push({ title, detail, lines: (lines || []).slice(0, 12) });
  let l;
  if ((l = L(s => s.op === 'GOTO' || baseOp(s.op) === 'CAB')).length) add('GOTO jumps (' + l.length + ')', 'Jumps break the block structure. Each one needs to become a return, a loop exit or a restructured condition in Java.', l);
  const inds = [...P.indicators.keys()].filter(k => /^\*IN\d\d$/.test(k));
  if (inds.length) add('Numbered indicators (' + inds.length + ')', inds.join(', ') + '. Each needs a meaningful boolean name; the meaning comes from where it is set and from the display or printer file.', []);
  if ((l = L(s => ['MOVE', 'MOVEL', 'MOVEA'].includes(s.op))).length) add('MOVE operations (' + l.length + ')', 'MOVE and MOVEL convert between types and truncate or pad silently. Check the field lengths on both sides before writing the Java assignment.', l);
  if (P.cycleFiles.length || P.stmts.some(s => s.level)) add('RPG program cycle', 'Primary or secondary files (' + (P.cycleFiles.join(', ') || 'level indicators') + ') are read by the built-in cycle, not by explicit READ statements. The loop has to be written out by hand in Java.', []);
  if (P.counts.I || P.counts.O || P.files.some(f => !f.external)) add('Program-described files', 'Record layouts are defined in I/O specifications inside the program (' + P.counts.I + ' input, ' + P.counts.O + ' output lines) instead of in the database definition.', []);
  if ((l = P.calls.filter(c => c.dynamic).map(c => c.line)).length) add('Dynamic program calls', 'The program name is held in a variable, so the target is decided at run time.', l);
  if (P.copybooks.length) add('Copy members (' + P.copybooks.length + ')', P.copybooks.map(c => c.name).join(', ') + '. Their definitions are not in this source; fields and prototypes from them appear here as external.', P.copybooks.map(c => c.line));
  const ext = P.varList.filter(v => v.origin === 'external');
  if (ext.length) add('Fields not declared in this source (' + ext.length + ')', 'They come from externally described files (DDS or SQL tables), display files or copy members. Get those definitions to know types and lengths.', []);
  if ((l = L(s => s.op === 'EXEC')).length) add('Embedded SQL (' + l.length + ' statements)', 'Usually the easiest part to carry over: the statements map to JDBC or JPA queries almost directly.', l);
  if ((l = L(s => s.op === 'IN' || s.op === 'OUT')).length || P.ds.some(d => d.special === 'DTAARA')) add('Data areas', 'Shared values stored on the system outside any file. They need a replacement such as a configuration table.', l);
  if ((l = L(s => s.op === 'COMMIT' || s.op === 'ROLBK')).length || P.files.some(f => f.commit)) add('Commitment control', 'Transaction boundaries are explicit. Map them to transaction demarcation in Java.', l);
  const upd = P.files.filter(f => f.usage.update && f.device === 'DISK');
  if (upd.length) add('Record locking', 'Reading from an update file (' + upd.map(f => f.name).join(', ') + ') locks the record until it is updated, released or another record is read. Decide on optimistic or pessimistic locking in Java.', []);
  if (P.routineMap.has('*PSSR') || P.stmts.some(s => s.op === 'MONITOR') || P.stmts.some(s => /E/.test(s.ext || '')) || P.stmts.some(s => s.lo))
    add('Error handling', 'Uses ' + [P.routineMap.has('*PSSR') && '*PSSR', P.stmts.some(s => s.op === 'MONITOR') && 'MONITOR blocks', P.stmts.some(s => /E/.test(s.ext || '')) && '(E) extenders with %ERROR', P.stmts.some(s => s.lo) && 'error indicators'].filter(Boolean).join(', ') + '. Map each to exceptions.', L(s => s.op === 'MONITOR'));
  const dead = [...P.indicators.values()].filter(u => /^\*IN\d\d$/.test(u.name) && u.writes.length && !u.reads.length);
  if (dead.length) add('Indicators set but never tested (' + dead.length + ')', dead.map(u => u.name).join(', ') + '. The result of the operation is ignored here, unless a display or printer file uses the indicator.', dead.map(u => u.writes[0].line));
  const unused = P.routines.filter(r => r.kind === 'subroutine' && !r.calledBy.length && !/^\*/.test(r.name));
  if (unused.length) add('Subroutines never called (' + unused.length + ')', unused.map(r => r.name).join(', ') + '. Possibly dead code; confirm before migrating.', unused.map(r => r.startLine));
  if (P.stmts.some(s => /H/.test(s.ext || '') && isCalc(s))) add('Half-adjust rounding', 'Some calculations round half up; others truncate. Use BigDecimal with an explicit rounding mode for each.', L(s => /H/.test(s.ext || '') && isCalc(s)));
  if (P.varList.some(v => /packed|zoned/.test(v.type || ''))) add('Decimal fields', 'Packed and zoned fields have fixed precision. Use BigDecimal with the same scale; overflow and truncation behave differently from Java.', []);
  if (!P.stmts.some(s => (s.writes || []).includes('*INLR')) && P.routines[0].stmts.length) add('LR is never set', 'The program stays active between calls and keeps its variable values. Callers may rely on that state.', []);
  if (P.files.some(f => f.subfile) || P.stmts.some(s => s.op === 'READC')) add('Subfiles', 'Screen lists are subfiles. In a web UI they become paged tables.', L(s => s.op === 'READC'));
  return N;
}

/* ---------- one-paragraph summary ---------- */
function summarize(P) {
  const by = mode => P.files.filter(f => f.ops.some(o => o.mode === mode)).map(f => f.name);
  const list = a => a.length > 1 ? a.slice(0, -1).join(', ') + ' and ' + a[a.length - 1] : a[0];
  const parts = [P.kind + '.'];
  const rd = by('read').filter(n => P.fileMap.get(n).device === 'DISK'), wr = [...new Set([...by('write'), ...by('update'), ...by('delete')])].filter(n => P.fileMap.get(n).device === 'DISK');
  const scr = P.files.filter(f => f.device === 'WORKSTN').map(f => f.name), prt = P.files.filter(f => f.device === 'PRINTER').map(f => f.name);
  if (P.entry.length) parts.push('It receives ' + P.entry.length + ' parameter' + (P.entry.length > 1 ? 's' : '') + ' (' + P.entry.map(e => e.name).join(', ') + ').');
  if (rd.length) parts.push('It reads ' + list(rd) + '.');
  if (wr.length) parts.push('It changes ' + list(wr) + '.');
  if (scr.length) parts.push('It talks to the user through display file ' + list(scr) + '.');
  if (prt.length) parts.push('It prints to ' + list(prt) + '.');
  if (P.sqlTables.size) parts.push('It uses SQL on ' + list([...P.sqlTables.keys()]) + '.');
  const pg = [...P.external.values()].filter(e => e.type === 'pgm' && !e.dynamic).map(e => e.name);
  if (pg.length) parts.push('It calls program' + (pg.length > 1 ? 's ' : ' ') + list(pg) + '.');
  for (const e of P.external.values()) if (e.dynamic) parts.push('It also calls a program chosen at run time through ' + e.name + (e.candidates.length ? ' (' + e.candidates.join(', ') + ')' : '') + '.');
  return parts.join(' ');
}

/* ---------- Java mapping suggestions ---------- */
function javaMap(P, pgmName) {
  const rows = []; const cls = n => { const t = String(n).replace(/[^A-Za-z0-9]+/g, ' ').trim().split(' ').map(w => w[0].toUpperCase() + w.slice(1).toLowerCase()).join(''); return t || 'Program'; };
  const meth = n => { const c = cls(n); return c[0].toLowerCase() + c.slice(1); };
  rows.push(['Program ' + (pgmName || ''), 'class ' + cls(pgmName || 'Program') + 'Service', 'One public method for the entry point; state that RPG keeps in global fields becomes method variables or a context object.']);
  if (P.entry.length) rows.push(['Entry parameters ' + P.entry.map(e => e.name).join(', '), 'Method parameters or a request record', 'RPG parameters are passed by reference: any that the program changes must come back in the result.']);
  for (const f of P.files) {
    const modes = new Set(f.ops.map(o => o.mode));
    if (f.device === 'DISK') rows.push(['File ' + f.name + (f.keyed ? ' (keyed)' : ''), '@Entity ' + cls(f.name) + ' + ' + cls(f.name) + 'Repository',
      [modes.has('read') && 'CHAIN becomes findById; SETLL + READE loops become a query by key', modes.has('write') && 'WRITE becomes save(new)', modes.has('update') && 'UPDATE becomes save', modes.has('delete') && 'DELETE becomes delete'].filter(Boolean).join('; ') || 'Declared but not used in this source']);
    else if (f.device === 'WORKSTN') rows.push(['Display file ' + f.name, 'REST controller + request/response DTOs (or a web form)', 'Each record format is a screen; EXFMT is one request and response round trip.' + (f.subfile ? ' Subfiles become paged lists.' : '')]);
    else if (f.device === 'PRINTER') rows.push(['Printer file ' + f.name, 'Report generator (PDF, CSV or a template engine)', 'Overflow indicators and page breaks are handled by the reporting library.']);
    else rows.push(['File ' + f.name + ' (' + f.device + ')', 'Stream or file reader/writer', '']);
  }
  for (const t of P.sqlTables.values()) rows.push(['SQL table ' + t.name, 'Repository query (JPA @Query or JdbcTemplate)', 'Host variables become bind parameters.']);
  for (const r of P.routines) {
    if (r.kind === 'subroutine') rows.push(['Subroutine ' + r.name, 'private void ' + meth(r.name) + '()', 'Subroutines share all program variables. Pass what the method reads and return what it sets.']);
    if (r.kind === 'procedure') rows.push(['Procedure ' + r.display, (r.exported ? 'public ' : 'private ') + (r.returns ? 'T ' : 'void ') + meth(r.display) + '(' + r.params.map(p => meth(p.name)).join(', ') + ')', r.returns ? 'Returns ' + r.returns : '']);
  }
  for (const e of P.external.values()) rows.push([(e.type === 'pgm' ? 'Called program ' : 'External procedure ') + e.name, 'Injected interface ' + cls(e.name) + (e.type === 'pgm' ? 'Client' : ''), e.dynamic ? 'Target chosen at run time: use a strategy lookup.' : 'Until it is migrated, call it through a wrapper (for example JT400 ProgramCall).']);
  for (const d of P.ds) if (d.name !== '(unnamed)' && !d.special) rows.push(['Data structure ' + d.display, 'record or class ' + cls(d.display), d.subfields.length + ' subfields. Overlapping subfields need explicit conversion code.']);
  const inds = [...P.indicators.keys()].filter(k => /^\*IN\d\d$/.test(k));
  if (inds.length) rows.push(['Indicators ' + inds.join(', '), 'Named boolean variables', 'Name each by what it means (recordNotFound, endOfFile, fieldInError).']);
  if (P.indicators.has('*INLR')) rows.push(['*INLR = on, RETURN', 'return from the method', 'No file closing needed; resources are managed by the framework.']);
  if (P.varList.some(v => /packed|zoned/.test(v.type || ''))) rows.push(['Packed and zoned numbers', 'BigDecimal', 'Keep the declared scale and set the rounding mode explicitly.']);
  return rows;
}

/* ---------- reverse-engineered specification (Markdown) ---------- */
function spec(P, pgmName) {
  const name = pgmName || 'Program', o = [];
  const tbl = (head, rows) => { if (!rows.length) return; o.push('| ' + head.join(' | ') + ' |'); o.push('|' + head.map(() => ' --- ').join('|') + '|'); rows.forEach(r => o.push('| ' + r.map(c => String(c == null ? '' : c).replace(/\|/g, '/').replace(/\n/g, ' ')).join(' | ') + ' |')); o.push(''); };
  const usageTxt = f => [f.usage.input && 'read', f.usage.update && 'update', f.usage.delete && 'delete', (f.usage.output || f.usage.add) && 'write'].filter(Boolean).join(', ');
  o.push('# ' + name + ': reverse-engineered specification', '');
  o.push('Recovered from the RPG IV source by static analysis. Statements about meaning and intent need confirmation by someone who knows the application.', '');
  o.push('## 1. Program identity', '');
  tbl(['Item', 'Value'], [['Type', P.kind], ['Source format', P.format], ['Size', P.lines.length + ' lines, ' + P.stmts.length + ' executable statements'],
    ['Structure', P.routines.filter(r => r.kind === 'subroutine').length + ' subroutines, ' + P.routines.filter(r => r.kind === 'procedure').length + ' procedures'], ['Control options', P.ctl.join(' ') || 'none']]);
  o.push('**Summary.** ' + P.summary, '');
  o.push('## 2. Interfaces', '', '### 2.1 Entry parameters', '');
  if (P.entry.length) tbl(['Parameter', 'Type', 'Changed by this program'], P.entry.map(e => { const u = P.usage.get(up(e.name)); return [e.name, e.type || 'see definition', u && u.writes.length ? 'yes (L' + u.writes[0].line + ')' : 'no']; }));
  else o.push('None found.', '');
  o.push('### 2.2 Files and tables', '');
  const frow = [];
  for (const f of P.files) frow.push([f.name, f.device, usageTxt(f) || 'none', f.keyed ? 'yes' : 'no', [...new Set(f.ops.map(x => x.op))].join(', ') || 'not used here', f.formats.join(', ')]);
  for (const t of P.sqlTables.values()) frow.push([t.name, 'SQL', [...new Set(t.ops.map(x => x.mode))].join(', '), '', [...new Set(t.ops.map(x => x.op))].join(', '), '']);
  for (const t of P.orphans.values()) frow.push([t.name, 'record format, file unknown', [...new Set(t.ops.map(x => x.mode))].join(', '), '', [...new Set(t.ops.map(x => x.op))].join(', '), '']);
  if (frow.length) tbl(['Name', 'Device', 'Access', 'Keyed', 'Operations', 'Record formats'], frow); else o.push('None.', '');
  if (P.klists.size) { o.push('### 2.3 Key lists', ''); tbl(['Key list', 'Fields', 'Line'], [...P.klists.values()].map(k => [k.name, k.fields.join(', '), 'L' + k.line])); }
  o.push('### 2.4 Programs and procedures called', '');
  if (P.external.size) tbl(['Target', 'Kind', 'Parameters', 'Called from', 'Lines'], [...P.external.values()].map(e => [e.name, e.type === 'pgm' ? 'program' + (e.dynamic ? ' (dynamic)' : '') : 'procedure', (e.params || []).join(', '), [...e.from].join(', '), e.lines.map(x => 'L' + x).join(' ')]));
  else o.push('None.', '');
  if (P.copybooks.length) { o.push('### 2.5 Copy members', ''); P.copybooks.forEach(c => o.push('- ' + c.name + ' (L' + c.line + ')')); o.push(''); }
  o.push('## 3. Data', '');
  if (P.ds.length) { o.push('### 3.1 Data structures', ''); for (const d of P.ds) { o.push('**' + d.display + '**' + (d.special ? ' (' + d.special + ')' : '') + (d.keywords ? ' `' + d.keywords + '`' : '') + ' L' + d.line, ''); tbl(['Subfield', 'Type', 'Keywords'], d.subfields.map(s => [s.display, s.type, s.keywords])); } }
  const work = P.varList.filter(v => ['standalone', 'inline', 'constant'].includes(v.origin));
  if (work.length) { o.push('### 3.2 Work fields and constants', ''); tbl(['Name', 'Type', 'Set at', 'Read at'], work.map(v => [v.display, v.origin === 'constant' ? 'constant ' + (v.value || '') : v.type, v.writes.slice(0, 6).map(w => 'L' + w.line).join(' '), v.reads.slice(0, 6).map(w => 'L' + w.line).join(' ')])); }
  const extv = P.varList.filter(v => v.origin === 'external');
  if (extv.length) { o.push('### 3.3 Fields from files or copy members', '', 'Not declared in this source. Types come from the file definitions.', ''); tbl(['Name', 'Set at', 'Read at'], extv.map(v => [v.display, v.writes.slice(0, 6).map(w => 'L' + w.line).join(' '), v.reads.slice(0, 6).map(w => 'L' + w.line).join(' ')])); }
  o.push('## 4. Processing logic', '');
  for (const r of P.routines) {
    if (!r.stmts.length) continue;
    o.push('### ' + (r.kind === 'main' ? 'Main line' : (r.kind === 'subroutine' ? 'Subroutine ' : 'Procedure ') + (r.display || r.name)) + ' (L' + r.startLine + ' to L' + r.endLine + ')', '');
    if (r.note) o.push(r.note, '');
    if (r.kind !== 'main') o.push('Called from: ' + (r.calledBy.join(', ') || 'nowhere in this source') + '.', '');
    o.push('```'); for (const l of pseudocode(r)) o.push(String(l.line || '').padStart(5) + '  ' + '  '.repeat(l.indent) + l.text); o.push('```', '');
  }
  o.push('## 5. Business rules', '');
  if (P.rules.length) tbl(['ID', 'Type', 'Where', 'When', 'Then', 'Otherwise'], P.rules.map(r => [r.id, r.category, r.routine + ' L' + r.line, r.condition, r.actions.join('; '), r.otherwise.join('; ')]));
  else o.push('No conditional logic found.', '');
  if (P.calcs.length) { o.push('### Calculations', ''); tbl(['Where', 'Formula'], P.calcs.map(c => [c.routine + ' L' + c.line, c.desc])); }
  o.push('## 6. Indicators', '');
  if (P.indicators.size) tbl(['Indicator', 'Set at', 'Tested at', 'How it is set'], [...P.indicators.values()].map(u => [u.name, u.writes.map(w => 'L' + w.line).join(' '), u.reads.map(w => 'L' + w.line).join(' '), u.writes[0] ? u.writes[0].desc : (u.name === '*INLR' ? '' : 'by the display or printer file, or the RPG cycle')]));
  else o.push('No indicators used.', '');
  o.push('## 7. Migration notes', '');
  if (P.notes.length) P.notes.forEach(n => o.push('- **' + n.title + '.** ' + n.detail + (n.lines.length ? ' ' + n.lines.map(x => 'L' + x).join(' ') : ''))); else o.push('Nothing unusual found.');
  o.push('', '## 8. Suggested Java mapping', '');
  tbl(['RPG element', 'Java counterpart', 'Notes'], javaMap(P, name));
  return o.join('\n');
}

/* facts handed to Claude together with the source */
function facts(P) {
  const o = [P.summary, 'Format: ' + P.format + '.'];
  if (P.files.length) o.push('Files: ' + P.files.map(f => f.name + ' [' + f.device + ', ops: ' + ([...new Set(f.ops.map(x => x.op))].join('/') || 'none') + ']').join('; '));
  o.push('Routines: ' + P.routines.filter(r => r.stmts.length).map(r => r.name + ' (L' + r.startLine + '-L' + r.endLine + ', calls: ' + (r.calls.map(c => c.name).join('/') || 'none') + ')').join('; '));
  if (P.external.size) o.push('External calls: ' + [...P.external.values()].map(e => e.name).join(', '));
  if (P.copybooks.length) o.push('Copy members (not included): ' + P.copybooks.map(c => c.name).join(', '));
  return o.join('\n');
}

/* ---------- samples (built column-exact) ---------- */
const C = (f1, op, f2, res, len, dec, hi, lo, eq, ind) => ('     C  ' + pad(ind, 3) + pad(f1, 14) + pad(op, 10) + pad(f2, 14) + pad(res, 14) + (len != null && len !== '' ? String(len).padStart(5) : '     ') + (dec != null && dec !== '' ? String(dec).padStart(2) : '  ') + pad(hi, 2) + pad(lo, 2) + pad(eq, 2)).trimEnd();
const CX = (op, expr) => '     C' + ' '.repeat(19) + pad(op, 10) + expr;
const F = (name, t, add, keyed, device, kw) => ('     F' + pad(name, 10) + t + (t === 'O' ? ' ' : 'F') + ' ' + (add ? 'A' : ' ') + ' ' + 'E' + ' '.repeat(11) + (keyed ? 'K' : ' ') + ' ' + pad(device, 7) + ' ' + (kw || '')).trimEnd();
const D = (name, decl, len, dt, dec, kw) => ('     D ' + pad(name, 14) + '  ' + pad(decl, 2) + ' '.repeat(7) + String(len == null ? '' : len).padStart(7) + pad(dt, 1) + String(dec == null ? '' : dec).padStart(2) + ' ' + (kw || '')).trimEnd();
const CM = t => '     C* ' + t;
const sampleFixed = [
  '     H DATEDIT(*YMD)',
  '      * ORDPRC - Price an open order, apply discount, check credit, release or hold',
  F('ORDHDR', 'U', false, true, 'DISK'), F('ORDDTL', 'I', false, true, 'DISK'), F('CUSTMAST', 'I', false, true, 'DISK'),
  F('ITEMMAST', 'I', false, true, 'DISK'), F('ORDRPT', 'O', false, false, 'PRINTER', 'OFLIND(*IN90)'),
  D('TotAmt', 'S', 11, 'P', 2), D('DiscPct', 'S', 5, 'P', 2), D('LineAmt', 'S', 11, 'P', 2), D('CreditOk', 'S', 1, 'A', ''),
  D('BigOrder', 'C', '', '', '', 'CONST(10000)'),
  C('*ENTRY', 'PLIST'), C('', 'PARM', '', 'PORDNO', 7, 0), C('', 'PARM', '', 'PRTNCD', 2),
  C('DTLKEY', 'KLIST'), C('', 'KFLD', '', 'OHORDN'),
  CM('Find the order; it must exist and be open'),
  C('', 'MOVE', "'00'", 'PRTNCD'),
  C('PORDNO', 'CHAIN', 'ORDHDR', '', '', '', '99'),
  C('*IN99', 'IFEQ', '*ON'), C('', 'MOVE', "'10'", 'PRTNCD'), C('', 'GOTO', 'ENDPGM'), C('', 'ENDIF'),
  C('OHSTAT', 'IFNE', "'O'"), C('', 'MOVE', "'20'", 'PRTNCD'), C('', 'GOTO', 'ENDPGM'), C('', 'ENDIF'),
  C('OHCUST', 'CHAIN', 'CUSTMAST', '', '', '', '98'),
  C('', 'MOVE', "'30'", 'PRTNCD', '', '', '', '', '', '98'), C('', 'GOTO', 'ENDPGM', '', '', '', '', '', '', '98'),
  C('', 'EXSR', 'CALCTOT'), C('', 'EXSR', 'DISCNT'), C('', 'EXSR', 'CRDCHK'),
  CM('Release the order when credit is fine, otherwise put it on hold'),
  C('CREDITOK', 'IFEQ', "'Y'"), C('', 'Z-ADD', 'TOTAMT', 'OHTOTL'), C('', 'MOVE', "'P'", 'OHSTAT'), C('', 'UPDATE', 'ORDHDRR'), C('', 'WRITE', 'RPTLINE'),
  C('', 'ELSE'), C('', 'MOVE', "'H'", 'OHSTAT'), C('', 'UPDATE', 'ORDHDRR'), C('', 'MOVE', "'40'", 'PRTNCD'), C('', 'ENDIF'),
  C('ENDPGM', 'TAG'), C('', 'SETON', '', '', '', '', 'LR'), C('', 'RETURN'),
  CM('Add up all order lines at current item price'),
  C('CALCTOT', 'BEGSR'), C('', 'Z-ADD', '0', 'TOTAMT'), C('DTLKEY', 'SETLL', 'ORDDTL'),
  C('DTLKEY', 'READE', 'ORDDTL', '', '', '', '', '', '97'),
  C('*IN97', 'DOWEQ', '*OFF'), C('ODITEM', 'CHAIN', 'ITEMMAST', '', '', '', '96'),
  C('*IN96', 'IFEQ', '*OFF'), C('ODQTY', 'MULT(H)', 'IMPRICE', 'LINEAMT'), C('', 'ADD', 'LINEAMT', 'TOTAMT'), C('', 'ENDIF'),
  C('DTLKEY', 'READE', 'ORDDTL', '', '', '', '', '', '97'), C('', 'ENDDO'), C('', 'ENDSR'),
  CM('Volume discount, or wholesale discount'),
  C('DISCNT', 'BEGSR'), C('', 'Z-ADD', '0', 'DISCPCT'), C('', 'SELECT'),
  C('TOTAMT', 'WHENGE', 'BIGORDER'), C('', 'Z-ADD', '10', 'DISCPCT'),
  C('TOTAMT', 'WHENGE', '5000'), C('', 'Z-ADD', '5', 'DISCPCT'),
  C('CMTYPE', 'WHENEQ', "'W'"), C('', 'Z-ADD', '2', 'DISCPCT'), C('', 'ENDSL'),
  CX('EVAL(H)', 'TotAmt = TotAmt - (TotAmt * DiscPct / 100)'), C('', 'ENDSR'),
  CM('Credit check: external checker, then exposure against the limit'),
  C('CRDCHK', 'BEGSR'), C('', 'MOVE', "'Y'", 'CREDITOK'),
  C('', 'CALL', "'CRDCHKR'", '', '', '', '', '95'), C('', 'PARM', '', 'OHCUST'), C('', 'PARM', '', 'TOTAMT'), C('', 'PARM', '', 'CREDITOK'),
  C('CMBAL', 'ADD', 'TOTAMT', 'WRKEXP', 11, 2),
  C('WRKEXP', 'IFGT', 'CMCRLM'), C('', 'MOVE', "'N'", 'CREDITOK'), C('', 'ENDIF'), C('', 'ENDSR')
].join('\n');

const sampleFree = `**FREE
// CUSTMNT - Customer maintenance: look up a customer, change name, credit limit and status
ctl-opt dftactgrp(*no) actgrp(*caller) option(*srcstmt);

dcl-f CUSTDSP workstn indds(dspInd);
dcl-f CUSTMAST usage(*update) keyed;
dcl-f AUDITLOG usage(*output);

dcl-pr logChange extpgm('AUDLOGR');
  custNo packed(7:0) const;
  action char(10) const;
end-pr;

dcl-ds dspInd;
  exitKey ind pos(3);
  cancelKey ind pos(12);
  errFound ind pos(50);
end-ds;

dcl-s done ind inz(*off);
dcl-s oldLimit packed(11:2);
dcl-s openOrders int(10);
dcl-c MAX_LIMIT 500000;

dow not done;
  exfmt PROMPT;
  if exitKey;
    done = *on;
    iter;
  endif;

  chain (SCUSTNO) CUSTMAST;
  if not %found(CUSTMAST);
    errFound = *on;
    SMSG = 'Customer not found';
    iter;
  endif;

  loadScreen();
  exfmt DETAIL;
  if cancelKey;
    unlock CUSTMAST;
    iter;
  endif;

  if validate();
    saveCustomer();
  endif;
enddo;

*inlr = *on;
return;

// Copy the record to the screen and remember the old limit
dcl-proc loadScreen;
  SNAME = CMNAME;
  SLIMIT = CMCRLM;
  SSTAT = CMSTAT;
  oldLimit = CMCRLM;
  errFound = *off;
end-proc;

// All checks must pass before the record is saved
dcl-proc validate;
  dcl-pi *n ind end-pi;

  errFound = *off;
  if SNAME = *blanks;
    SMSG = 'Name is required';
    errFound = *on;
    return *off;
  endif;

  if SLIMIT > MAX_LIMIT;
    SMSG = 'Limit is above the maximum';
    errFound = *on;
    return *off;
  endif;

  if SLIMIT > oldLimit * 1.5 and CMSTAT <> 'A';
    SMSG = 'Increase over 50% needs an active customer';
    errFound = *on;
    return *off;
  endif;

  exec sql select count(*) into :openOrders
             from ORDHDR
            where OHCUST = :SCUSTNO and OHSTAT = 'O';

  if SSTAT = 'C' and openOrders > 0;
    SMSG = 'Cannot close a customer with open orders';
    errFound = *on;
    return *off;
  endif;

  return *on;
end-proc;

// Write the change and an audit record
dcl-proc saveCustomer;
  CMNAME = SNAME;
  CMCRLM = SLIMIT;
  CMSTAT = SSTAT;
  CMCHGD = %date();
  update CUSTREC;

  if SLIMIT <> oldLimit;
    logChange(SCUSTNO : 'LIMIT');
  endif;

  ALCUST = SCUSTNO;
  ALOLD = oldLimit;
  ALNEW = SLIMIT;
  ALDATE = %date();
  write AUDREC;
end-proc;
`;

const RPG = { parse, pseudocode, spec, javaMap, facts, condPrefix, describe, baseOp, condOf, idents,
  samples: { fixed: { name: 'ORDPRC', title: 'Fixed-format sample: order pricing', src: sampleFixed }, free: { name: 'CUSTMNT', title: 'Free-form sample: customer maintenance', src: sampleFree } } };
if (typeof module !== 'undefined' && module.exports) module.exports = RPG;
root.RPG = RPG;
})(typeof window !== 'undefined' ? window : globalThis);
