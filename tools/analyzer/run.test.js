/* Checks the emulator against results worked out by hand from the RPG language rules. node --test tools/analyzer/run.test.js */
'use strict';
const test = require('node:test'), assert = require('node:assert');
const { Machine } = require('./run.js');
const C = (f1, op, f2, res, ind = '') => ('     C  ' + ind.padEnd(3) + f1.padEnd(14) + op.padEnd(10) + f2.padEnd(14) + res.padEnd(14)).trimEnd();
const X = (op, e) => '     C' + ' '.repeat(19) + op.padEnd(10) + e;
const D = (n, len, dec) => '     D ' + n.padEnd(14) + '  S ' + ' '.repeat(7) + String(len).padStart(7) + (dec == null ? 'A  ' : 'P' + String(dec).padStart(2));
const dds = { base: new Map(), tables: new Map() };
function run(defs, calcs) {
  const src = [...defs.map(d => D(...d)), ...calcs, C('', 'SETON', '', '').padEnd(70) + 'LR', C('', 'RETURN', '', '')].join('\n');
  const m = new Machine(new Map([['T', src]]), dds, new Map(), '20261224'); let p; const del = m.progs.delete.bind(m.progs); m.progs.delete = k => { p = m.progs.get(k); return del(k); }; m.call('T', []);
  return n => { const v = p.v.get(n), t = p.t.get(n); return t.char ? v : require('./run.js').show(v, t); };
}
test('fixed MULT without (H) cuts, with (H) rounds half away from zero', () => { const g = run([['A', 9, 2], ['B', 9, 2], ['N', 9, 2]], [C('1.25', 'MULT', '0.5', 'A'), C('1.25', 'MULT(H)', '0.5', 'B'), C('-1.25', 'MULT(H)', '0.5', 'N')]); assert.deepEqual([g('A'), g('B'), g('N')], ['0.62', '0.63', '-0.63']); });
test('EVAL(H) rounds once at the end', () => { const g = run([['A', 9, 2]], [X('EVAL(H)', 'A = (300.02 - 300) * 0.20 + 0.001')]); assert.equal(g('A'), '0.01'); });
test('each stored result is rounded separately', () => { const g = run([['A', 9, 2], ['B', 9, 2]], [C('0.333', 'MULT(H)', '1', 'A'), X('EVAL(H)', 'B = 0.333'), C('', 'ADD', 'B', 'A')]); assert.equal(g('A'), '0.66'); });
test('fixed operations drop high digits, EVAL stops', () => { const g = run([['A', 5, 2]], [C('1234.56', 'MULT', '1', 'A')]); assert.equal(g('A'), '234.56'); assert.throws(() => run([['A', 5, 2]], [X('EVAL', 'A = 1234.56')]), /RNX0103/); });
test('DIV keeps exact value until it is stored', () => { const g = run([['A', 9, 2], ['B', 9, 2]], [C('52000.26', 'DIV(H)', '52', 'A'), C('10', 'DIV', '3', 'B')]); assert.deepEqual([g('A'), g('B')], ['1000.01', '3.33']); });
test('MOVE is right aligned and keeps the rest', () => { const g = run([['A', 4], ['B', 2]], [C('', 'MOVE', "'WXYZ'", 'A'), C('', 'MOVE', "'12'", 'A'), C('', 'MOVE', 'A', 'B')]); assert.deepEqual([g('A'), g('B')], ['WX12', '12']); });
test('GOTO skips to the tag', () => { const g = run([['A', 3, 0]], [C('', 'Z-ADD', '1', 'A'), C('', 'GOTO', 'FIN', ''), C('', 'Z-ADD', '2', 'A'), C('FIN', 'TAG', '', '')]); assert.equal(g('A'), '1'); });
test('SELECT takes the first match only', () => { const g = run([['A', 5, 0], ['B', 5, 0]], [C('', 'Z-ADD', '300', 'A'), C('', 'SELECT', '', ''), C('A', 'WHENLE', '300', ''), C('', 'Z-ADD', '1', 'B'), C('A', 'WHENLE', '1000', ''), C('', 'Z-ADD', '2', 'B'), C('', 'ENDSL', '', '')]); assert.equal(g('B'), '1'); });
test('an operation it does not know stops the run', () => { assert.throws(() => run([['A', 5, 0]], [C('', 'SQRT', '9', 'A')]), /not supported/); });
/* SETLL with a key list and READE, on a table with the key G + N */
const keyed = { base: new Map(), tables: new Map([['T1', { fields: new Map([['G', { type: 'packed(3:0)' }], ['N', { type: 'packed(3:0)' }], ['V', { type: 'char(1)' }]]), keys: ['G', 'N'] }]]) };
const ROWS = [[2, 1, 'd'], [1, 9, 'c'], [1, 5, 'b'], [3, 1, 'e'], [1, 2, 'a']].map(([G, N, V]) => ({ G: String(G), N: String(N), V }));
function keyedRun(calcs, file = '     FT1        IF   E           K DISK', rows = ROWS) {
  const src = [file, D('KG', 3, 0), D('KN', 3, 0), D('CNT', 3, 0), D('SUM', 5, 0), C('KEY', 'KLIST', '', ''), C('', 'KFLD', '', 'KG'), C('', 'KFLD', '', 'KN'), ...calcs, C('', 'SETON', '', '').padEnd(70) + 'LR', C('', 'RETURN', '', '')].join('\n');
  const m = new Machine(new Map([['T', src]]), keyed, new Map([['T1', rows]]), '20261224'); let p; const del = m.progs.delete.bind(m.progs); m.progs.delete = k => { p = m.progs.get(k); return del(k); }; m.call('T', []);
  return n => { const v = p.v.get(n), t = p.t.get(n); return !t ? v : t.char ? v : require('./run.js').show(v, t); };
}
const E90 = (f1, op) => C(f1, op, 'T1', '').padEnd(74) + '90';
const group = (g, n) => [C('', 'Z-ADD', String(g), 'KG'), C('', 'Z-ADD', String(n), 'KN'), C('KEY', 'SETLL', 'T1', ''), E90('KG', 'READE'), C('*IN90', 'DOWEQ', '*OFF', ''), C('', 'ADD', '1', 'CNT'), C('', 'ADD', 'N', 'SUM'), E90('KG', 'READE'), C('', 'ENDDO', '', '')];
test('SETLL with a key list starts at the equal key, READE stops at the end of the group', () => { const g = keyedRun(group(1, 5)); assert.deepEqual([g('CNT'), g('SUM'), g('*IN90')], ['2', '14', '1']); });
test('SETLL without an equal key starts at the next higher one', () => { const g = keyedRun(group(1, 3)); assert.deepEqual([g('CNT'), g('SUM')], ['2', '14']); });
test('READE finds nothing when the next record is of another group, and keeps the fields', () => { const g = keyedRun([...group(1, 9), ...group(1, 10)]); assert.deepEqual([g('CNT'), g('SUM'), g('*IN90'), g('V')], ['1', '9', '1', 'c']); });
test('READE finds nothing after the last record and in an empty table', () => { assert.equal(keyedRun(group(3, 2))('CNT'), '0'); assert.equal(keyedRun(group(4, 0))('CNT'), '0'); assert.equal(keyedRun(group(1, 0), undefined, [])('*IN90'), '1'); });
test('a new SETLL reads the group again', () => { const g = keyedRun([...group(1, 0), ...group(1, 0)]); assert.deepEqual([g('CNT'), g('SUM')], ['6', '32']); });
test('reading on after a READE that found nothing stops the run instead of guessing the position', () => { assert.throws(() => keyedRun([...group(1, 0), E90('', 'READ')]), /position is unknown/); assert.throws(() => keyedRun([...group(1, 0), E90('KG', 'READE')]), /position is unknown/); });
test('SETLL and READE by key need a file opened by key', () => { assert.throws(() => keyedRun(group(1, 0), '     FT1        IF   E             DISK'), /not opened by key/); });

/* ---- views, text order and dates ---- */
const Ctx = require('./context.js');
const VIEW = Ctx.dds([{ name: 'M', ext: 'pf', src: ['     A          R MREC', '     A            NUM            7P 0', '     A            REG            3A', '     A            CHG             L', '     A          K NUM'].join('\n') }, { name: 'MV', ext: 'lf', src: ['     A          R MREC                      PFILE(M)', '     A          K REG', '     A          K NUM'].join('\n') }]);
function viewRun(body, rows) { const src = ['     FMV        IF   E           K DISK', '     D OUT             S             30A', ...body, C('', 'SETON', '', '').padEnd(70) + 'LR'].join('\n'), m = new Machine(new Map([['T', src]]), VIEW, new Map([['M', rows]]), '20261224'); m.call('T', []); return m; }
const M = (NUM, REG, CHG = '2026-12-31') => ({ NUM: String(NUM), REG, CHG });
test('a view is read in the order of its own key, with text in the order of the IBM i', () => { const m = new Machine(new Map([['T', '     FMV        IF   E           K DISK']]), VIEW, new Map([['M', [M(1, '9'), M(2, 'B'), M(3, 'b'), M(5, ''), M(4, 'B')]]]), '20261224'), P = m.progs; const del = P.delete.bind(P); let p; P.delete = k => { p = P.get(k); return del(k); }; m.sources.set('T', ['     FMV        IF   E           K DISK', C('*LOVAL', 'SETLL', 'MV', ''), C('', 'SETON', '', '').padEnd(70) + 'LR'].join('\n')); m.call('T', []); assert.deepEqual([...p.files.values()][0].order.map(r => m.rows('MV')[m.tables.get('M').indexOf(r)].NUM), ['5', '3', '2', '4', '1']); });
test('a date is kept in the record; a program that uses it stops', () => { assert.equal(viewRun([], [M(1, 'A', '2026-02-28')]).rows('M')[0].CHG, '2026-02-28'); assert.throws(() => viewRun([C('CHG', 'IFEQ', "'x'", ''), C('', 'ENDIF', '', '')], [M(1, 'A')]), /dates are not supported/); });

/* ---- text functions, start values and data queues ---- */
test('a message is built with text functions and put on a data queue', () => {
  const src = ["     D MSG             S             40A   INZ('ab')", "     D N               S              5P 0 INZ(42)", "     D LEN             S              5P 0", "     D Q               S             10A   INZ('MYQ')", "     D L               S             10A   INZ('*LIBL')",
    '     C                   EVAL      MSG = %TRIM(MSG) + %EDITC(N:\'X\') +', "     C                             %SUBST('xyz':2:1)", '     C                   EVAL      LEN = %LEN(%TRIMR(MSG))', C('', 'CALL', "'QSNDDTAQ'", ''), C('', 'PARM', '', 'Q'), C('', 'PARM', '', 'L'), C('', 'PARM', '', 'LEN'), C('', 'PARM', '', 'MSG'), C('', 'SETON', '', '').padEnd(70) + 'LR'].join('\n');
  const m = new Machine(new Map([['T', src]]), dds, new Map(), '20261224'); m.call('T', []); assert.deepEqual(m.queued, [{ queue: 'MYQ', library: '*LIBL', text: 'ab00042y' }]);
  const bad = new Machine(new Map([['T', src.replace("'xyz':2:1", "'xyz':3:2")]]), dds, new Map(), '20261224'); assert.throws(() => bad.call('T', []), /RNX0100/);
});

test('*DATE follows DATEDIT; without it the order is month, day, year', () => {
  for (const [h, want] of [['', '12242026'], ['     H DATEDIT(*YMD)', '20261224'], ['     H DATEDIT(*DMY)', '24122026']]) { const src = [h, '     D D8              S              8P 0', C('', 'Z-ADD', '*DATE', 'D8'), C('', 'SETON', '', '').padEnd(70) + 'LR'].filter(Boolean).join('\n'), m = new Machine(new Map([['T', src]]), dds, new Map(), '20261224'); let p; const del = m.progs.delete.bind(m.progs); m.progs.delete = k => { p = m.progs.get(k); return del(k); }; m.call('T', []); assert.equal(require('./run.js').show(p.v.get('D8'), p.t.get('D8')), want); }
});
