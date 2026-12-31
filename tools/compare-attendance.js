#!/usr/bin/env node
/* Differential test for attendance: ATTRPT with ATTCNT from the RPG source (through the emulator) and the Java report get
   the same random tables; every heading, person, month and total line must be equal, in the same order.
   Run 0 uses the sample data of qsqlsrc/ATTDATA.sql. Page breaks, page numbers and the print layout are not compared,
   and the screen programs ATTENT, ATTINQ and ATTMNU cannot run in the emulator.
   Usage: node tools/compare-attendance.js [runs] [seed]      needs compiled classes in java/attendance/target/classes or target/local/main */
'use strict';
const fs = require('fs'), os = require('os'), path = require('path'), { spawnSync } = require('child_process');
const { load } = require('./analyzer/cli.js'), { runPrograms } = require('./analyzer/tables.js');
const runs = +(process.argv[2] || 40), seed0 = +(process.argv[3] || 1), R = load(), DATE = '20261231';
const cp = ['java/attendance/target/classes', 'java/attendance/target/local/main'].find(d => fs.existsSync(path.join(d, 'com/workbench/attendance/cli/AttendanceCli.class'))); if (!cp) { console.error('compile the Java first'); process.exit(2); }
let S = 0; const rnd = () => { S = (S + 0x6D2B79F5) | 0; let t = Math.imul(S ^ S >>> 15, 1 | S); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1)), pick = a => a[int(0, a.length - 1)];
const shuffle = a => { for (let i = a.length - 1; i > 0; i--) { const j = int(0, i); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const PEOPLE = 'AEEMPN,AENAME,AEDEPT', DAYS = 'ADEMPN,ADDATE,ADTYPE,ADREAS', REPORT = 'FORMAT,FROM,TO,NUMBER,NAME,DEPT,PEOPLE,LEAVE,WFH';
const csv = (d, n, head, rows) => fs.writeFileSync(path.join(d, n + '.csv'), [head, ...rows.map(r => r.join(','))].join('\n') + '\n');
const seen = { peopleWithoutDays: 0, emptyPeopleList: 0, daysOfUnlistedPeople: 0, otherTypes: 0, weekendDays: 0, datesNotInTheCalendar: 0, daysJustOutside: 0, monthsSkipped: 0, oneMonth: 0, fromAfterTo: 0, acrossAYear: 0, highestNumber: 0 };
function sample(d) {
  const sql = fs.readFileSync('qsqlsrc/ATTDATA.sql', 'utf8'), P = [...sql.matchAll(/\((\d+), '([^']*)', '([^']*)'\)/g)].map(m => m.slice(1)), D = [...sql.matchAll(/\((\d+), (\d{8}), '(.)', '([^']*)'\)/g)].map(m => m.slice(1));
  if (P.length !== 10 || D.length !== 243) throw Error('ATTDATA.sql: expected 10 people and 243 days, read ' + P.length + ' and ' + D.length);
  csv(d, 'ATEMP', PEOPLE, P); csv(d, 'ATDAY', DAYS, D); return [202604, 202612];
}
function data(d, empty) {
  const period = pick(['all', 'all', 'part', 'part', 'one', 'reversed', 'years']), a = int(202604, 202612), b = int(202604, 202612);
  const [from, to] = period === 'all' ? [202604, 202612] : period === 'part' ? [Math.min(a, b), Math.max(a, b)] : period === 'one' ? [a, a] : period === 'reversed' ? [202600 + int(8, 12), 202600 + int(4, 7)] : [int(202610, 202612), int(202701, 202703)];
  if (from === to) seen.oneMonth++; if (from > to) seen.fromAfterTo++; if (to > 202699 && from < 202700) seen.acrossAYear++;
  const all = Array.from({ length: int(1, 12) }, (_, i) => i * int(1, 3) + 1000 + i); if (rnd() < .2) { all.push(9999999); seen.highestNumber++; } if (rnd() < .2) all.push(1);
  const numbers = [...new Set(all)], listed = empty ? [] : numbers.filter(() => rnd() > .1), D = [];
  for (const n of numbers) {
    const dates = new Set(); if (rnd() > .15) for (let i = int(1, 40); i > 0; i--) dates.add(int(202603, period === 'years' ? 202704 : 202613) * 100 + int(1, 31));
    /* on and next to the limits FRMDAT = month * 100 and TODAT = month * 100 + 99 */
    for (const x of [from * 100, from * 100 - 1, from * 100 + 1, to * 100 + 99, to * 100 + 100, to * 100 + 31]) if (rnd() < .3) dates.add(x);
    for (const x of dates) D.push([n, x, pick(['L', 'L', 'W', 'W', 'L', 'W', 'l', 'w', '', 'D', 'X']), pick(['', 'FAMILY', 'Work from home'])]);
  }
  for (const [n, x, t] of D) {
    const y = Math.floor(x / 10000), m = Math.floor(x / 100) % 100, g = x % 100, c = new Date(Date.UTC(y, m - 1, g)), real = c.getUTCMonth() === m - 1 && c.getUTCDate() === g, inside = x >= from * 100 && x <= to * 100 + 99;
    if (!listed.includes(n)) seen.daysOfUnlistedPeople++; else if (inside && t !== 'L' && t !== 'W') seen.otherTypes++; else if (inside && !real) seen.datesNotInTheCalendar++; else if (inside && c.getUTCDay() % 6 === 0) seen.weekendDays++; if (x === from * 100 - 1 || x === to * 100 + 100) seen.daysJustOutside++;
  }
  if (!listed.length) seen.emptyPeopleList++;
  csv(d, 'ATEMP', PEOPLE, shuffle(listed.map(n => [n, pick(['Asha Rao', 'BEN', '', 'A name of exactly thirty chars']), pick(['HR', 'FIN', ''])]))); csv(d, 'ATDAY', DAYS, shuffle(D)); return [from, to];
}
/* the lines that the RPG printed, in the form of REPORT.csv */
const line = ({ format: f, fields: x }) => { switch (f) {
  case 'ATHDR': return [f, x.RFROM, x.RTO, '', '', '', '', '', '']; case 'ATPER': return [f, '', '', x.AEEMPN, x.AENAME, x.AEDEPT, '', x.RLEAV, x.RWFH];
  case 'ATMON': return [f, x.RMON, x.RMON, '', '', '', '', x.RMLEAV, x.RMWFH]; case 'ATTOT': return [f, '', '', '', '', '', x.TPEOP, x.TLEAV, x.TWFH]; default: throw Error('unknown report format ' + f); } };
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'attendance-')), env = Object.assign({}, process.env); delete env.JAVA_TOOL_OPTIONS; let lines = 0, bad = 0;
for (let k = 0; k < runs && bad < 3; k++) {
  S = seed0 * 100003 + k; const a = path.join(tmp, k + 'r'), b = path.join(tmp, k + 'j'); fs.mkdirSync(a); fs.mkdirSync(b); const [from, to] = k === 0 ? sample(a) : data(a, k % 25 === 24);
  for (const f of ['ATEMP.csv', 'ATDAY.csv']) fs.copyFileSync(path.join(a, f), path.join(b, f));
  const before = fs.readFileSync(path.join(b, 'ATDAY.csv'), 'utf8'), rpg = [REPORT, ...runPrograms(R, [['ATTRPT', [String(from), String(to)]]], a, a, DATE).spool.map(l => line(l).join(','))];
  const j = spawnSync('java', ['-Xshare:auto', '-cp', cp, 'com.workbench.attendance.cli.AttendanceCli', 'attrpt', b, String(from), String(to)], { encoding: 'utf8', env }); if (j.status !== 0) { console.error('Java stopped in run ' + k + ', data ' + a + ':\n' + j.stderr); process.exit(1); }
  const java = fs.readFileSync(path.join(b, 'REPORT.csv'), 'utf8').replace(/\r/g, '').trimEnd().split('\n'); lines += rpg.length - 1;
  if (rpg.join('\n') !== java.join('\n')) { bad++; const n = Math.max(rpg.length, java.length); let i = 0; while (i < n && rpg[i] === java[i]) i++; console.log('DIFFERENT run ' + k + ' line ' + (i + 1) + ', months ' + from + ' to ' + to + '\n  RPG  ' + rpg[i] + '\n  Java ' + java[i] + '\n  data ' + a); }
  if (fs.readFileSync(path.join(b, 'ATDAY.csv'), 'utf8') !== before) { bad++; console.log('DIFFERENT run ' + k + ': the Java report changed ATDAY'); }
  const people = rpg.filter(l => l.startsWith('ATPER')), months = rpg.filter(l => l.startsWith('ATMON')).length; seen.peopleWithoutDays += people.filter(l => l.endsWith(',0,0')).length; if (from <= to) seen.monthsSkipped += people.length * (to - from + 1) - months;
}
if (!bad) fs.rmSync(tmp, { recursive: true, force: true });
console.log(runs + ' reports, ' + lines + ' lines, seed ' + seed0 + '. Covered: ' + JSON.stringify(seen)); const never = runs >= 100 ? Object.keys(seen).filter(x => !seen[x]) : []; if (never.length) console.log('NEVER REACHED ' + never.join(', '));
console.log(bad || never.length ? 'RESULT: FAIL' : 'RESULT: PASS'); process.exitCode = bad || never.length ? 1 : 0;
