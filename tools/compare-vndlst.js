#!/usr/bin/env node
/* Differential test for the vendor listing: VNDLST from the RPG source (through the emulator) and the Java get the same
   random VENDMAST, within the field sizes of the DDS, and the same choice; every vendor line and the total must be equal,
   in the same order. Values from the RPG are laid out here with the columns and edit codes of qddssrc/VNDRPT.prtf.
   The emulator does not model pages: page breaks, headings, job date, page numbers and line positions are not compared.
   Usage: node tools/compare-vndlst.js [cases] [seed]      needs compiled classes in java/vndlst/target/classes or target/local/main */
'use strict';
const fs = require('fs'), os = require('os'), path = require('path'), { spawnSync } = require('child_process');
const { load } = require('./analyzer/cli.js'), { runPrograms } = require('./analyzer/tables.js');
const cases = +(process.argv[2] || 40), seed0 = +(process.argv[3] || 1), R = load(), DATE = '20261231';
if (!Number.isInteger(cases) || cases < 1 || !Number.isInteger(seed0)) { console.error('usage: node tools/compare-vndlst.js [cases] [seed]'); process.exit(2); }
const cp = ['java/vndlst/target/classes', 'java/vndlst/target/local/main'].find(d => fs.existsSync(path.join(d, 'com/workbench/vndlst/cli/VendorListingCli.class'))); if (!cp) { console.error('compile the Java first'); process.exit(2); }
let S = 0; const rnd = () => { S = (S + 0x6D2B79F5) | 0; let t = Math.imul(S ^ S >>> 15, 1 | S); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; };
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1)), pick = a => a[int(0, a.length - 1)];
const money = c => (c < 0 ? '-' : '') + Math.floor(Math.abs(c) / 100) + '.' + String(Math.abs(c) % 100).padStart(2, '0');
const MAX = 99999999999, LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789 .-&/\'';
const seen = { choiceN: 0, choiceY: 0, choiceLowerY: 0, choiceBlank: 0, choiceOther: 0, emptyTable: 0, nobodyListed: 0, active: 0, hold: 0, lowerCaseA: 0, blankStatus: 0, otherStatus: 0, zeroBalance: 0, negativeBalance: 0, largestBalance: 0, negativeTotal: 0, totalLostDigits: 0, negativeTotalLostDigits: 0, lostDigitsThenOtherSign: 0, name30Long: 0, blankName: 0, numberZero: 0, negativeNumber: 0, largestNumber: 0, moreThanOnePage: 0 };
/* cases ending in 9 have over 100 very large balances of one sign, so that the total does not fit. In every second one the
   last vendors have the other sign and bring the total back: cutting the digits only at the end then gives another total.
   Case 19 is 101 x 999,999,999.99 and then 2 x -999,999,999.99, which must give 1,000,000,000.99- */
function data(k, choice) {
  const huge = k === 19 ? 1 : k % 10 === 9 ? pick([1, -1]) : 0, over = k % 20 !== 19 ? 0 : k === 19 ? 1 : int(1, 5), back = !over ? 0 : k === 19 ? 2 : over + int(1, 8);
  const count = over ? 100 + over + back : k % 25 === 24 ? 0 : huge ? int(101, 230) : pick([int(1, 12), int(1, 60), int(50, 130)]), numbers = new Set();
  if (count && rnd() < .2) numbers.add(0); if (count && rnd() < .2) numbers.add(99999); if (count && rnd() < .1) numbers.add(-int(1, 99999)); while (numbers.size < count) numbers.add(rnd() < .5 ? int(1, 300) : int(1, 99999));
  const noneActive = !huge && k % 25 === 12, sign = pick([1, 1, -1]), byNumber = [...numbers].sort((x, y) => x - y), last = new Set(back ? byNumber.slice(-back) : []); let sum = 0n;
  const rows = [...numbers].map(n => {
    const st = over ? 'A' : noneActive ? pick(['H', '', 'a']) : huge && rnd() < .97 ? 'A' : pick(['A', 'A', 'A', 'H', 'H', '', 'a', 'X', '1']);
    const cents = huge ? (last.has(n) ? -huge : huge) * (MAX - (k === 19 || rnd() < .5 ? 0 : int(0, 1000))) : sign * pick([0, 1, -1, MAX, -MAX, int(1, 99), int(1, 9999999), int(1, 9999999), -int(1, 9999999), int(1, MAX)]);
    const len = pick([0, 1, 30, int(2, 29), int(2, 29)]), name = Array.from({ length: len }, () => pick([...LETTERS])).join('');
    seen[st === 'A' ? 'active' : st === 'H' ? 'hold' : st === 'a' ? 'lowerCaseA' : st === '' ? 'blankStatus' : 'otherStatus']++;
    if (cents === 0) seen.zeroBalance++; if (cents < 0) seen.negativeBalance++; if (Math.abs(cents) === MAX) seen.largestBalance++; if (name.trimEnd().length === 30) seen.name30Long++; if (!name.trim()) seen.blankName++; if (n === 0) seen.numberZero++; if (n < 0) seen.negativeNumber++; if (n === 99999) seen.largestNumber++;
    if (st === 'A' || choice === 'Y') sum += BigInt(cents); return [n, name, st, money(cents)];
  });
  /* the digits are lost at every ADD, in order of number */
  const cut = [...rows].sort((x, y) => x[0] - y[0]).filter(r => r[2] === 'A' || choice === 'Y').reduce((t, r) => (t + BigInt(r[3].replace('.', ''))) % 10n ** 13n, 0n); if (cut !== sum % 10n ** 13n) seen.lostDigitsThenOtherSign++;
  if (!rows.length) seen.emptyTable++; if (sum < 0n) seen.negativeTotal++; if (sum >= 10n ** 13n) seen.totalLostDigits++; if (sum <= -(10n ** 13n)) seen.negativeTotalLostDigits++;
  return rows;
}
/* VNDRPT.prtf: edit codes Z and J, columns 2, 18, 51 and 60, and 2 and 14 for the total */
const editZ = t => t.replace('-', '').replace(/^0+/, '').padStart(5);
const editJ = (t, width) => { const [w, d] = t.replace('-', '').split('.'); return (w.replace(/^0+/, '').replace(/\B(?=(\d{3})+$)/g, ',') + '.' + d + (/^-.*[1-9]/.test(t) ? '-' : ' ')).padStart(width); };
const line = ({ format: f, fields: x }) => f === 'VNDLIN' ? (' ' + editZ(x.VMVEND) + ' '.repeat(11) + x.VMNAME.padEnd(33) + x.VMSTAT.padEnd(9) + editJ(x.VMBAL, 15)).trimEnd() : (' Total owed  ' + editJ(x.RNTOT, 18)).trimEnd();
/* the Java text without the six heading lines of each page and without the empty line above the total */
function javaLines(text) {
  const out = []; for (const p of text.split('\f')) { const l = p.split('\n'); if (l.pop() !== '' || !l[2].startsWith(' Vendor listing') || !l[4].startsWith(' Vendor number')) throw Error('unexpected page:\n' + p); out.push(...l.slice(6)); }
  const total = out.pop(); if (out.pop() !== '') throw Error('no empty line above the total'); return [...out, total];
}
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'vndlst-')), env = Object.assign({}, process.env); delete env.JAVA_TOOL_OPTIONS; let vendors = 0, bad = 0, done = 0;
for (let k = 0; k < cases && bad < 3; k++) {
  S = seed0 * 100003 + k; const a = path.join(tmp, k + 'r'), b = path.join(tmp, k + 'j'); fs.mkdirSync(a); fs.mkdirSync(b);
  const choice = pick(['N', 'N', 'N', 'Y', 'Y', 'Y', 'y', '', 'X', '1']), rows = data(k, choice), csv = ['VMVEND,VMNAME,VMSTAT,VMBAL', ...rows.map(r => r.join(','))].join('\n') + '\n';
  seen[{ N: 'choiceN', Y: 'choiceY', y: 'choiceLowerY', '': 'choiceBlank' }[choice] || 'choiceOther']++;
  fs.writeFileSync(path.join(a, 'VENDMAST.csv'), csv); fs.writeFileSync(path.join(b, 'VENDMAST.csv'), csv);
  const out = path.join(tmp, k + 'o'); fs.mkdirSync(out); const spool = runPrograms(R, [['VNDLST', [choice]]], a, out, DATE).spool, last = spool[spool.length - 1];
  if (spool[0].format !== 'VNDHDR' || last.format !== 'VNDTOT' || spool.slice(1, -1).some(x => x.format !== 'VNDLIN')) throw Error('unexpected formats from the RPG in case ' + k);
  const rpg = spool.slice(1).map(line);
  const j = spawnSync('java', ['-Xshare:auto', '-cp', cp, 'com.workbench.vndlst.cli.VendorListingCli', b, choice, '--date', DATE], { encoding: 'utf8', env, maxBuffer: 1 << 26 }); if (j.status !== 0) { console.error('Java stopped in case ' + k + ', data ' + b + ':\n' + j.stderr); process.exit(1); }
  const java = javaLines(j.stdout); done++; vendors += rpg.length - 1; if (rows.length && rpg.length === 1) seen.nobodyListed++; if (j.stdout.includes('\f')) seen.moreThanOnePage++;
  if (rpg.join('\n') !== java.join('\n')) { bad++; let i = 0; while (rpg[i] === java[i]) i++; console.log('DIFFERENT case ' + k + ' line ' + (i + 1) + ", choice '" + choice + "'\n  RPG  " + rpg[i] + '\n  Java ' + java[i] + '\n  data ' + b); }
  if (fs.readFileSync(path.join(b, 'VENDMAST.csv'), 'utf8') !== csv) { bad++; console.log('DIFFERENT case ' + k + ': the Java changed VENDMAST'); }
}
if (!bad) fs.rmSync(tmp, { recursive: true, force: true });
console.log(done + ' of ' + cases + ' cases, ' + vendors + ' vendor lines and ' + done + ' totals compared, seed ' + seed0 + '. Covered: ' + JSON.stringify(seen));
console.log('NOT COMPARED, because the emulator has no pages: page breaks, headings, job date, page numbers, line positions. Also not: a missing choice.');
const never = cases >= 100 ? Object.keys(seen).filter(x => !seen[x]) : []; if (never.length) console.log('NEVER REACHED ' + never.join(', '));
console.log(bad || never.length ? 'RESULT: FAIL' : 'RESULT: PASS'); process.exitCode = bad || never.length ? 1 : 0;
