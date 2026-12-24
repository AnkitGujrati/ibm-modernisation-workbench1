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
