'use strict';
/* Reads how many tokens the agents used from Claude Code's own session logs and writes migration/tokens.json. Only numbers are saved, never text.
     node tools/tokens.js [folder with the logs]
   A token test is a message that starts with "Token test: <task>, with rules" or "... without rules": what follows it is counted for the test and not for a migration.
   An agent belongs to the set named in its first message ("Functional set: attendance" or "Set attendance"). Agents that are already in the file and not in the logs are kept. */
const fs = require('fs'), path = require('path'), os = require('os');
const ROOT = path.join(__dirname, '..'), OUT = path.join(ROOT, 'migration', 'tokens.json');
/* price of one token compared with a new input token; list prices of the model used here, December 2026 */
const RATE = { fresh: 1, write5m: 1.25, write1h: 2, reused: 0.05, output: 5 };
const TAG = /Token test: (\w+), (with|without) rules/;
const walk = d => !fs.existsSync(d) ? [] : fs.readdirSync(d, { withFileTypes: true }).flatMap(f => f.isDirectory() ? walk(path.join(d, f.name)) : f.name.endsWith('.jsonl') ? [path.join(d, f.name)] : []);

function measure(text) {
  const calls = new Map(); let agent = '', first = '', report = 0, date = '';
  for (const l of text.split('\n')) {
    let o; try { o = JSON.parse(l); } catch { continue; } const m = o.message || {}, c = m.content; if (o.attributionAgent) agent = o.attributionAgent; date = date || (o.timestamp || '').slice(0, 10);
    if (o.type === 'user' && !first) first = typeof c === 'string' ? c : JSON.stringify(c || '');
    if (m.id && m.usage) calls.set(m.id, m.usage); /* one answer is logged in several lines; the last line has the final numbers */
    if (Array.isArray(c)) for (const b of c) if (b.type === 'tool_use' && b.name === 'SubagentHandback') report += String(b.input.message || '').length;
  }
  const r = { agent, date, calls: calls.size, fresh: 0, write5m: 0, write1h: 0, reused: 0, output: 0, largest: 0, resent: 0, report }; let i = 0;
  for (const u of calls.values()) {
    const w = u.cache_creation_input_tokens || 0, h = (u.cache_creation || {}).ephemeral_1h_input_tokens || 0, re = u.cache_read_input_tokens || 0, f = u.input_tokens || 0;
    r.fresh += f; r.write1h += h; r.write5m += w - h; r.reused += re; r.output += u.output_tokens || 0;
    if (i++ && !re && w > 20000) r.resent += Math.min(w, r.largest); /* the stored context had expired, so everything was sent again */
    r.largest = Math.max(r.largest, f + w + re);
  }
  return { ...r, set: (/\b(?:functional )?set:? (\w+)/i.exec(first) || [])[1] || '' };
}
/* splits a log at the token test message; the work before it belongs to the migration, the rest to the test */
function split(text) {
  const lines = text.split('\n'), i = lines.findIndex(l => { let o; try { o = JSON.parse(l); } catch { return false; } const c = (o.message || {}).content; return o.type === 'user' && !/"tool_result"/.test(l) && TAG.test(typeof c === 'string' ? c : JSON.stringify(c || '')); });
  if (i < 0) return { work: text, test: null }; const m = TAG.exec(lines[i]); return { work: lines.slice(0, i).join('\n'), test: { task: m[1], rules: m[2] === 'with', woken: measure(lines.slice(0, i).join('\n')).calls > 0, ...measure(lines.slice(i).join('\n')) } };
}
const input = r => r.fresh + r.write5m + r.write1h + r.reused, cost = r => r.fresh * RATE.fresh + r.write5m * RATE.write5m + r.write1h * RATE.write1h + r.reused * RATE.reused;
const total = r => cost(r) + r.output * RATE.output; /* input and written tokens together */
const add = l => l.reduce((a, r) => { for (const k of ['calls', 'fresh', 'write5m', 'write1h', 'reused', 'output', 'resent', 'report']) a[k] = (a[k] || 0) + r[k]; a.largest = Math.max(a.largest || 0, r.largest); return a; }, {});
const summary = r => ({ input: input(r), output: r.output, reusedPercent: Math.round(1000 * r.reused / input(r)) / 10, cheaperPercent: Math.round(1000 * (1 - cost(r) / input(r))) / 10 });

if (require.main === module) {
  const dir = process.argv[2] || path.join(os.homedir(), '.claude', 'projects', ROOT.replace(/[^A-Za-z0-9]/g, '-')), old = fs.existsSync(OUT) ? JSON.parse(fs.readFileSync(OUT, 'utf8')) : { agents: [], lead: [] };
  const agents = new Map(old.agents.map(a => [a.id, a])), lead = new Map(old.lead.map(a => [a.id, a])), tests = new Map((old.tests || []).map(a => [a.id, a])); let n = 0;
  for (const f of walk(dir)) { const sub = /subagents/.test(f), text = fs.readFileSync(f, 'utf8'), parts = sub ? split(text) : { work: text, test: null }, r = measure(parts.work), id = path.basename(f, '.jsonl').replace('agent-', '').slice(0, 12); if (parts.test && parts.test.calls) { const { set, ...x } = parts.test; tests.set(id, { ...tests.get(id), id, ...x }); n++; } if (!r.calls) continue; n++; if (sub) { if (r.agent && r.set) agents.set(id, { id, ...r }); } else { delete r.agent; delete r.set; lead.set(id, { id, ...r }); } }
  if (!n) { console.error('no logs found in ' + dir); process.exitCode = 1; return; }
  const out = { rate: RATE, agents: [...agents.values()], lead: [...lead.values()], tests: [...tests.values()] }; fs.writeFileSync(OUT, JSON.stringify(out, null, 1) + '\n');
  for (const s of new Set(out.agents.map(a => a.set))) console.log(s, summary(add(out.agents.filter(a => a.set === s))), 'sent again after a pause:', add(out.agents.filter(a => a.set === s)).resent); console.log('manager', summary(add(out.lead)));
  for (const t of out.tests) console.log('test', t.task, t.rules ? 'with' : 'without', 'rules:', input(t), 'read,', input(t) - t.reused, 'of them sent,', t.output, 'written, cost', Math.round(total(t)));
}
module.exports = { split, total, measure, input, cost, add, summary };
