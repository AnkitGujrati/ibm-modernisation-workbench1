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
/* keyed reading and screens */
const { screenDds } = require('./run.js');
const table = (fields, keys) => ({ fields: new Map(fields.map(([n, type]) => [n, { type }])), keys });
const DB = { base: new Map(), tables: new Map([['TAB', table([['KA', 'packed(3:0)'], ['KB', 'packed(3:0)'], ['TX', 'char(4)']], ['KA', 'KB'])]]) };
const ROWS = [[2, 5, 'e'], [1, 9, 'c'], [1, 2, 'a'], [1, 4, 'b'], [3, 1, 'f']].map(([a, b, t]) => ({ KA: String(a), KB: String(b), TX: t }));
const keyed = (a, b, ...calcs) => { const src = ['     FTAB       IF   E           K DISK', D('A', 3, 0), D('B', 3, 0), D('OUT', 3, 0), C('K', 'KLIST', '', ''), C('', 'KFLD', '', 'A'), C('', 'KFLD', '', 'B'), C('', 'Z-ADD', String(a), 'A'), C('', 'Z-ADD', String(b), 'B'), C('K', 'SETLL', 'TAB', ''), ...calcs, C('', 'SETON', '', '').padEnd(70) + 'LR', C('', 'RETURN', '', '')].join('\n'); const m = new Machine(new Map([['T', src]]), DB, new Map([['TAB', ROWS]]), '20261224'); let p; const del = m.progs.delete.bind(m.progs); m.progs.delete = k => { p = m.progs.get(k); return del(k); }; m.call('T', []); return p; };
const READE = C('A', 'READE', 'TAB', '').padEnd(74) + '90';
test('SETLL goes to the first key equal or above; READE reads on while the first key is equal', () => { const seen = n => keyed(1, 3, ...Array(n).fill(READE)); assert.equal(seen(1).v.get('TX').trim(), 'b'); assert.equal(seen(2).v.get('TX').trim(), 'c'); const end = seen(3); assert.equal(end.v.get('*IN90'), '1'); assert.equal(end.v.get('TX').trim(), 'c'); });
test('reading on after a READE that found nothing is refused, not guessed', () => assert.throws(() => keyed(1, 3, READE, READE, READE, READE), /not positioned/));
const F = (n, len, use, more = '') => ('     A            ' + n.padEnd(10) + String(len).padStart(6) + use + '  1  2' + more);
const DSPF = ["     A                                      CA03(03 'Exit')", '     A          R SCR', F('NUM', 8, 'Y 0B'), F('TXT', 5, 'A  B'), F('LOW', 5, 'A  B', 'CHECK(LC)'), F('MSG', 20, 'A  O')].join('\n');
function screen(body, answers) { const seen = [], src = ['**FREE', 'dcl-f DSP workstn indds(ds);', 'dcl-ds ds len(99);', '  exitKey ind pos(3);', 'end-ds;', "dcl-c MONDAY d'2024-01-01';", 'dcl-s day date;', 'dcl-s n packed(5:0);', ...body, '*inlr = *on;', 'return;'].join('\n'), m = new Machine(new Map([['T', src]]), dds, new Map(), '20261224').screenDds(screenDds([{ name: 'DSP', ext: 'dspf', src: DSPF }]), () => answers.shift() || { key: 'F3' }, (f, x) => seen.push(x)); m.call('T', []); return seen; }
test('typed text becomes capitals unless CHECK(LC); untouched fields stay; F3 sends nothing', () => { const s = screen(['dou exitKey;', '  exfmt SCR;', 'enddo;', 'exfmt SCR;'], [{ key: 'ENTER', values: { TXT: 'ab', LOW: 'ab', NUM: '7' } }, { key: 'ENTER', values: { TXT: 'c' } }, { key: 'F3', values: { TXT: 'zz' } }]); assert.deepEqual(s.map(x => [x.NUM, x.TXT, x.LOW].join()), ['0,,', '7,AB,ab', '7,C,ab', '7,C,ab']); });
test('dates: leap days, weekday from a known Monday, end of month', () => {
  const one = (num, ...b) => screen(['NUM = ' + num + ';', ...b, 'exfmt SCR;'], [])[0].MSG, valid = n => one(n, 'test(de) *iso NUM;', 'if %error;', "  MSG = 'bad';", 'else;', "  MSG = 'good';", 'endif;'); assert.deepEqual([20240229, 20260229, 20260431, 0, 20261231].map(valid), ['good', 'bad', 'bad', 'bad', 'good']);
  const weekday = n => one(n, 'day = %date(NUM : *iso);', 'n = %rem(%diff(day : MONDAY : *days) : 7);', 'MSG = %char(n);'); assert.deepEqual([20261228, 20261226, 20261227].map(weekday), ['0', '5', '6']); assert.equal(one(20261231, 'day = %date(NUM : *iso);', 'day += %days(1);', 'n = 0;', 'NUM = %dec(day : *iso);', 'MSG = %char(NUM);'), '20270101');
});
test('a free-format result that does not fit stops the program', () => assert.throws(() => screen(['n = 99999;', 'n += 1;'], []), /RNX0103/));
