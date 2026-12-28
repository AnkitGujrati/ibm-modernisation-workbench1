'use strict';
const test = require('node:test'), assert = require('node:assert'), { measure, summary, split } = require('./tokens.js');
const line = (id, f, w, r, o) => JSON.stringify({ type: 'assistant', attributionAgent: 'java-builder', message: { id, usage: { input_tokens: f, cache_creation_input_tokens: w, cache_read_input_tokens: r, output_tokens: o } } });
test('counts each answer once, finds the set and what was sent again', () => {
  const r = measure([JSON.stringify({ type: 'user', message: { content: 'Functional set: stock. Step 5' } }), line('a', 100, 30000, 0, 5), line('a', 100, 30000, 0, 50), line('b', 0, 1000, 30100, 10), line('c', 0, 32000, 0, 10)].join('\n'));
  assert.deepStrictEqual([r.set, r.agent, r.calls, r.fresh, r.write5m, r.reused, r.output, r.largest, r.resent], ['stock', 'java-builder', 3, 100, 63000, 30100, 70, 32000, 31100]);
  /* by hand: input 93200; cost 100 + 63000 x 1.25 + 30100 x 0.05 = 80355; 1 - 80355 / 93200 = 13.8 % */
  assert.deepStrictEqual(summary(r), { input: 93200, output: 70, reusedPercent: 32.3, cheaperPercent: 13.8 });
});
test('a token test is counted apart from the work before it', () => {
  const user = t => JSON.stringify({ type: 'user', message: { content: t } }), p = split([user('Functional set: stock'), line('a', 1, 30000, 0, 5), user('x'), user('y'), user('z'), user('z'), user('Token test: fix, without rules. Go'), line('b', 2, 40000, 0, 7)].join('\n'));
  assert.strictEqual(measure(p.work).write5m, 30000); assert.deepStrictEqual([p.test.task, p.test.rules, p.test.woken, p.test.write5m, p.test.output], ['fix', false, true, 40000, 7]);
});
