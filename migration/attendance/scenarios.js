/* What the Results tab runs for attendance: the report ATTRPT with ATTCNT, through the RPG source and through the Java.
   The screen programs cannot run in the emulator. expect: lines that both must give, worked out from the RPG source by hand. */
'use strict';
const fs = require('fs'), path = require('path'), { read } = require('../../tools/analyzer/run.js');
const COLS = { ATEMP: ['AEEMPN', 'AENAME', 'AEDEPT'], ATDAY: ['ADEMPN', 'ADDATE', 'ADTYPE', 'ADREAS'] }, DATE = '20261231', day = (n, d, t = 'L') => [n, d, t, ''], P1 = [1001, 'Asha', 'HR'], P2 = [1002, 'Ben', 'FIN'];
const row = { ATHDR: x => ['PERIOD', x.RFROM, x.RTO], ATPER: x => ['PERSON', x.AEEMPN, x.AENAME, x.AEDEPT, x.RLEAV, x.RWFH], ATMON: x => ['MONTH', x.RMON, x.RMLEAV, x.RMWFH], ATTOT: x => ['TOTAL', x.TPEOP, x.TLEAV, x.TWFH] };
const csv = { ATHDR: r => ['PERIOD', r[1], r[2]], ATPER: r => ['PERSON', r[3], r[4], r[5], r[7], r[8]], ATMON: r => ['MONTH', r[1], r[7], r[8]], ATTOT: r => ['TOTAL', r[6], r[7], r[8]] };
const tables = f => Object.keys(COLS).flatMap(t => f(t).map(r => t + '|' + r.join('|')).sort()), lines = f => fs.readFileSync(f, 'utf8').replace(/\r/g, '').trimEnd().split('\n').slice(1).map(l => l.split(','));
const screen = 'This is a screen program. The emulator on this branch has no screens, so only the Java tests check this rule.';
module.exports = {
  title: 'Leave and WFH days', before: sc => tables(t => sc[t]),
  rpg(engine, sc) {
    const m = engine.machine(Object.fromEntries(Object.keys(COLS).map(t => [t, sc[t].map(r => Object.fromEntries(COLS[t].map((c, i) => [c, String(r[i])])))])), DATE); m.call('ATTRPT', [sc.from, sc.to].map(x => read(String(x), { len: 6, dec: 0 })));
    return { rows: m.spool.map(l => row[l.format](l.fields).join('|')), tables: tables(t => m.rows(t).map(r => COLS[t].map(c => r[c]))) };
  },
  javaInput(sc, d) { for (const t in COLS) fs.writeFileSync(path.join(d, t + '.csv'), [COLS[t], ...sc[t]].map(r => r.join(',')).join('\n') + '\n'); return ['com.workbench.attendance.cli.AttendanceCli', 'attrpt', d, String(sc.from), String(sc.to)]; },
  javaOutput: (sc, d) => ({ rows: lines(path.join(d, 'REPORT.csv')).map(r => csv[r[0]](r).join('|')), tables: tables(t => lines(path.join(d, t + '.csv'))) }),
  describe: sc => ['Months ' + sc.from + ' to ' + sc.to, 'People: ' + (sc.ATEMP.map(r => r.slice(0, 2).join(' ')).join(' / ') || 'none'), 'Days: ' + (sc.ATDAY.slice(0, 8).map(r => r[0] + ' ' + r[1] + ' ' + (r[2] || 'blank')).join(' / ') || 'none') + (sc.ATDAY.length > 8 ? ' / and ' + (sc.ATDAY.length - 8) + ' more' : '')],
  scenarios: [
    { rules: ['ATTCNT-R01', 'ATTCNT-R02', 'ATTRPT-R01'], title: 'The first and the last day of the period count; the days just outside do not', from: 202604, to: 202606, ATEMP: [P1], ATDAY: [day(1001, 20260331), day(1001, 20260401), day(1001, 20260630), day(1001, 20260701), day(1002, 20260501)], expect: ['PERIOD|202604|202606', 'PERSON|1001|Asha|HR|2|0', 'TOTAL|1|2|0'] },
    { rules: ['ATTCNT-R03', 'ATTCNT-R04', 'ATTCNT-R05'], title: 'L is leave, W is work from home; a blank or small letter is not counted', from: 202604, to: 202604, ATEMP: [P1], ATDAY: [day(1001, 20260401), day(1001, 20260402, 'W'), day(1001, 20260403, 'W'), day(1001, 20260406, ''), day(1001, 20260407, 'l')], expect: ['PERSON|1001|Asha|HR|1|2', 'MONTH|202604|1|2'] },
    { rules: ['ATTRPT-R02', 'ATTRPT-R03', 'ATTRPT-R04', 'ATTCNT-R06', 'ATTRPT-R09', 'ATTRPT-R10'], title: 'Everyone is printed, also without days; counts start again for each person', from: 202604, to: 202612, ATEMP: [P2, P1, [1003, 'Chitra', 'IT']], ATDAY: [day(1001, 20260401), day(1001, 20260501, 'W'), day(1003, 20261231)], expect: ['PERSON|1002|Ben|FIN|0|0', 'PERSON|1003|Chitra|IT|1|0', 'TOTAL|3|2|1'] },
    { rules: ['ATTRPT-R05', 'ATTRPT-R06'], title: 'Only months with days are printed, also across a new year', from: 202611, to: 202702, ATEMP: [P1], ATDAY: [day(1001, 20261110), day(1001, 20270104, 'W'), day(1001, 20270105, 'W')], expect: ['MONTH|202611|1|0', 'MONTH|202701|0|2', 'PERSON|1001|Asha|HR|1|2'] }
  ].map((s, i) => Object.assign(s, { id: 'A' + String(i + 1).padStart(2, '0') })),
  notCompared: Object.fromEntries([...JSON.parse(fs.readFileSync(path.join(__dirname, 'rules.json'), 'utf8')).filter(r => !/^ATT(CNT|RPT)$/.test(r.program)).map(r => [r.id, screen]),
    ['ATTRPT-R07', 'It needs someone to enter days while the report prints. The Java tests check it.'], ['ATTRPT-R08', 'The emulator has no printed pages, and the page layout was left for later.'], ['ATTRPT-R10', 'The values are compared. The print form, such as 2026-04, was left for later.']]),
  titles: { PERIOD: 'Heading', PERSON: 'Person', MONTH: 'Month', TOTAL: 'Total', ATEMP: 'Table ATEMP', ATDAY: 'Table ATDAY' }, columns: { PERIOD: 'from, to', PERSON: 'number, name, department, leave, WFH', MONTH: 'month, leave, WFH', TOTAL: 'people, leave, WFH', ATEMP: 'number, name, department', ATDAY: 'number, date, type, reason' },
  random({ rnd, int, pick }) { const E = [], D = []; for (let n = 1001; n <= 1000 + int(0, 8); n++) { if (rnd() > .1) E.push([n, pick(['Asha', 'Ben', '']), pick(['HR', 'IT', ''])]); const s = new Set(); for (let i = int(0, 25); i > 0; i--) s.add(int(202603, 202613) * 100 + int(1, 31)); for (const d of s) D.push(day(n, d, pick(['L', 'W', 'L', 'W', '', 'l', 'X']))); } const a = int(202604, 202612), b = int(202604, 202612); return { from: rnd() < .1 ? Math.max(a, b) : Math.min(a, b), to: Math.max(a, b), ATEMP: E, ATDAY: D }; }
};
