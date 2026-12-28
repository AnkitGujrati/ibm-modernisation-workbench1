#!/usr/bin/env node
/* Differential test for payroll: the RPG source (through the emulator) and the Java get the same random tables;
   every resulting row and report line must be equal.
   Usage: node tools/compare-payroll.js [runs] [seed]      needs compiled classes in java/payroll/target/classes or target/local/main */
'use strict';
const fs = require('fs'), os = require('os'), path = require('path'), { spawnSync } = require('child_process');
const { load } = require('./analyzer/cli.js'), { runPrograms, readCsv } = require('./analyzer/tables.js');
const runs = +(process.argv[2] || 40), seed0 = +(process.argv[3] || 1), R = load();
const cp = ['java/payroll/target/classes', 'java/payroll/target/local/main'].find(d => fs.existsSync(path.join(d, 'com/workbench/payroll/cli/PayrollCli.class'))); if (!cp) { console.error('compile the Java first'); process.exit(2); }
let S = 0; const rnd = () => { S = (S + 0x6D2B79F5) | 0; let t = Math.imul(S ^ S >>> 15, 1 | S); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1)), pick = a => a[int(0, a.length - 1)], cents = c => (c < 0 ? '-' : '') + Math.floor(Math.abs(c) / 100) + '.' + String(Math.abs(c) % 100).padStart(2, '0');
const csv = (d, n, head, rows) => fs.writeFileSync(path.join(d, n + '.csv'), [head, ...rows.map(r => r.join(','))].join('\n') + '\n');
/* one run in 25 has nobody to pay */
function data(d, empty) {
  const N = empty ? 0 : int(1, 60), week = 202651, E = [], T = [];
  /* rates and salaries that land on and next to the tax limits of 300 and 1000, and on half cents */
  for (let i = 1; i <= N; i++) if (rnd() > .07) E.push([i, pick(['ANNA', 'BEN', '', 'LONG NAME WITH BLANKS']), pick(['HR', 'IT', '']), cents(pick([750, 1000, 2500, 0, 733, int(1, 9999), int(-500, 0)])), pick(['A', 'A', 'A', 'A', 'L', '']), pick(['H', 'H', 'S', 'S', '', 'X']), cents(pick([1560000, 1560052, 5200000, 5200052, 5200026, 0, int(0, 20000000), -5200000]))]);
  for (let i = 1; i <= N; i++) for (const w of [week, week - 1, week + 1]) if (rnd() < (w === week ? .95 : .3)) T.push([i, w, cents(pick([4000, 3000, 0, 3333, int(0, 6000), -int(0, 800)])), cents(pick([0, 0, 111, 500, int(0, 2000)])), pick(['A', 'A', 'A', 'A', 'N', 'P', 'E'])]);
  /* amounts too large for the gross pay field: once in the multiplication, once in the addition */
  if (!empty && rnd() < .3) { E.push([900001, 'HUGE HOURS', 'IT', '99999.99', 'A', 'H', '0.00'], [900002, 'HUGE SUM', 'IT', '99999.99', 'A', 'H', '0.00']); T.push([900001, week, '999.99', '0.00', 'A'], [900002, week, '50.00', '40.00', 'A']); }
  for (let i = T.length - 1; i > 0; i--) { const j = int(0, i); [T[i], T[j]] = [T[j], T[i]]; }
  const H = []; if (!empty) for (let i = int(0, 5); i > 0; i--) { const g = int(0, 99999), x = int(0, g); H.push([int(1, N + 2), pick([week, week - 1]), cents(g), cents(x), cents(g - x)]); }
  csv(d, 'EMPMAST', 'EMEMPN,EMNAME,EMDEPT,EMRATE,EMSTAT,EMTYPE,EMSAL', E); csv(d, 'TIMECARD', 'TCEMPN,TCWEEK,TCHRS,TCOT,TCSTAT', T); csv(d, 'PAYHIST', 'PYEMPN,PYWEEK,PYGROS,PYTAX,PYNET', H);
  csv(d, 'GLACCT', 'GAACCT,GANAME,GASTAT', [[600000, 'WAGES'], [230000, 'TAX PAYABLE'], [100000, 'BANK']].filter(() => rnd() > .1).map(x => [...x, pick(['A', 'A', 'A', 'A', 'C'])])); csv(d, 'GLTRAN', 'GTACCT,GTDATE,GTAMT,GTSRC,GTREF', rnd() < .5 ? [] : [[400000, 20261201, '-10.00', 'AR', 7]]);
  return week;
}
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'payroll-')), env = Object.assign({}, process.env); delete env.JAVA_TOOL_OPTIONS;
let cards = 0, bad = 0; const seen = { paid: 0, rejected: 0, untaxed: 0, band20: 0, band40: 0, suspense: 0, weeksWithoutPay: 0, runTwice: 0, tooLargeForField: 0, totalTooLarge: 0, stoppedRuns: 0 };
for (let k = 0; k < runs && bad < 3; k++) {
  S = seed0 * 100003 + k; const a = path.join(tmp, k + 'r'), b = path.join(tmp, k + 'j'); fs.mkdirSync(a); fs.mkdirSync(b); const empty = k % 25 === 24, week = data(a, empty); for (const f of fs.readdirSync(a)) fs.copyFileSync(path.join(a, f), path.join(b, f));
  /* now and then a register total above its field, and a card whose overtime pay stops the program */
  const stop = !empty && rnd() < .08, bigTotal = !empty && !stop && rnd() < .08;
  if (bigTotal) for (const d of [a, b]) fs.appendFileSync(path.join(d, 'PAYHIST.csv'), Array.from({ length: 101 }, () => '900009,' + week + ',9999999.99,0.00,9999999.99\n').join(''));
  if (stop) { seen.stoppedRuns++; for (const d of [a, b]) { fs.appendFileSync(path.join(d, 'EMPMAST.csv'), '900003,HUGE OVERTIME,IT,50000.00,A,H,0.00\n'); fs.appendFileSync(path.join(d, 'TIMECARD.csv'), '900003,' + week + ',40.00,200.00,A\n'); } }
  if (bigTotal) seen.totalTooLarge++;
  const times = stop ? 1 : rnd() < .25 ? 2 : 1; if (times === 2) seen.runTwice++; let sp = [];
  if (stop) {
    /* both must refuse; what is left behind differs by the approved change PAYCALC-R13, so only the refusal is compared */
    let rpg = ''; try { runPrograms(R, [['PAYCALC', [String(week)]]], a, a, '20261224'); } catch (e) { rpg = e.message; }
    const j = spawnSync('java', ['-cp', cp, 'com.workbench.payroll.cli.PayrollCli', 'payroll', b, String(week), '20261224'], { encoding: 'utf8', env });
    if (!/RNX0103/.test(rpg) || j.status === 0 || !/OTPAY/i.test(j.stderr)) { bad++; console.log('DIFFERENT run ' + k + ': RPG ' + (rpg || 'did not stop') + ' / Java ' + (j.stderr.trim().split('\n').filter(l => !/Picked up/.test(l))[0] || 'did not stop')); } else if (readCsv(path.join(b, 'GLTRAN.csv')).some(g => g.GTSRC === 'PAY')) { bad++; console.log('DIFFERENT run ' + k + ': Java posted to the ledger after a stop'); }
    continue;
  }
  for (let t = 0; t < times; t++) { sp = runPrograms(R, [['PAYCALC', [String(week)]], ['PAYREG', [String(week)]]], a, a, '20261224').spool; const j = spawnSync('java', ['-Xshare:auto', '-cp', cp, 'com.workbench.payroll.cli.PayrollCli', 'payroll', b, String(week), '20261224'], { encoding: 'utf8', env }); if (j.status !== 0) { console.error('Java stopped in run ' + k + ':\n' + j.stderr); process.exit(1); } }
  const line = l => l.format === 'REGLIN' ? ['PYEMPN', 'EMNAME', 'PYGROS', 'PYTAX', 'PYNET'].map(f => l.fields[f]).join(',') : ['TOTAL', '', l.fields.RPGROS, l.fields.RPTAX, l.fields.RPNET].join(',');
  fs.writeFileSync(path.join(a, 'REGISTER.csv'), ['PYEMPN,EMNAME,PYGROS,PYTAX,PYNET', ...sp.filter(l => l.format !== 'REGHDR').map(line)].join('\n') + '\n');
  for (const f of ['TIMECARD', 'PAYHIST', 'GLTRAN', 'EMPMAST', 'REGISTER']) {
    let x = fs.readFileSync(path.join(a, f + '.csv'), 'utf8').trimEnd().split('\n'), y = fs.readFileSync(path.join(b, f + '.csv'), 'utf8').replace(/\r/g, '').trimEnd().split('\n'); if (f === 'TIMECARD' || f === 'EMPMAST') { x.sort(); y.sort(); }
    if (x.join('\n') !== y.join('\n')) { bad++; const i = x.findIndex((l, i) => l !== y[i]); console.log('DIFFERENT run ' + k + ' ' + f + ' line ' + (i + 1) + '\n  RPG  ' + x[i] + '\n  Java ' + y[i] + '\n  data ' + a); break; }
  }
  const T = readCsv(path.join(a, 'TIMECARD.csv')), H = readCsv(path.join(a, 'PAYHIST.csv')).filter(h => +h.PYWEEK === week); cards += T.length; seen.paid += H.length; seen.rejected += T.filter(t => +t.TCWEEK === week && t.TCSTAT === 'E').length; seen.tooLargeForField += H.filter(h => +h.PYEMPN === 900001 || +h.PYEMPN === 900002).length; for (const h of H) { const g = +h.PYGROS; seen[g <= 300 ? 'untaxed' : g <= 1000 ? 'band20' : 'band40']++; } seen.suspense += readCsv(path.join(a, 'GLTRAN.csv')).filter(g => g.GTACCT === '999999').length; if (!H.length) seen.weeksWithoutPay++;
}
console.log(runs + ' random payrolls, ' + cards + ' time cards. Covered: ' + JSON.stringify(seen)); const never = runs >= 100 ? Object.keys(seen).filter(x => !seen[x]) : []; if (never.length) console.log('NEVER REACHED ' + never.join(', '));
console.log(bad || never.length ? 'RESULT: FAIL' : 'RESULT: PASS'); process.exitCode = bad || never.length ? 1 : 0;
