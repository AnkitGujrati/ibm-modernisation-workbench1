/* What the dashboard runs for payroll: PAYCALC and then PAYREG (with GLPOST), through the RPG source and through the Java.
   expect: lines that both must give, worked out from the RPG source by hand. Week 202651, job date 20261224. */
'use strict';
const fs = require('fs'), path = require('path');
const COLS = { EMPMAST: 'EMEMPN,EMNAME,EMDEPT,EMRATE,EMSTAT,EMTYPE,EMSAL', TIMECARD: 'TCEMPN,TCWEEK,TCHRS,TCOT,TCSTAT', PAYHIST: 'PYEMPN,PYWEEK,PYGROS,PYTAX,PYNET', GLACCT: 'GAACCT,GANAME,GASTAT', GLTRAN: 'GTACCT,GTDATE,GTAMT,GTSRC,GTREF' };
const WEEK = 202651, DATE = '20261224', OUT = ['TIMECARD', 'PAYHIST', 'GLTRAN'], ACCOUNTS = [[600000, 'WAGES', 'A'], [230000, 'TAX PAYABLE', 'A'], [100000, 'BANK', 'A']];
const emp = (n, rate, type = 'H', sal = '0.00', stat = 'A') => [n, 'Person ' + n, 'IT', rate, stat, type, sal], card = (n, hrs, ot = '0.00', stat = 'A', week = WEEK) => [n, week, hrs, ot, stat];
const table = (sc, t) => sc[t] || (t === 'GLACCT' ? ACCOUNTS : []), objects = (t, rows) => rows.map(r => Object.fromEntries(COLS[t].split(',').map((c, i) => [c, String(r[i])])));
const lines = (t, rows) => { const l = rows.map(r => t + '|' + r.join('|')); return t === 'TIMECARD' ? l.sort() : l; };
function rpg(engine, sc) {
  const m = engine.machine(Object.fromEntries(Object.keys(COLS).map(t => [t, objects(t, table(sc, t))])), DATE), { read } = require('../../tools/analyzer/run.js'), week = () => [read(String(WEEK), { len: 6, dec: 0 })]; let error = '';
  try { m.call('PAYCALC', week()); m.call('PAYREG', week()); } catch (e) { error = e.message; }
  const rows = error ? [] : m.spool.filter(l => l.format !== 'REGHDR').map(l => (l.format === 'REGLIN' ? ['LINE', ...['PYEMPN', 'EMNAME', 'PYGROS', 'PYTAX', 'PYNET'].map(f => l.fields[f])] : ['TOTAL', '', l.fields.RPGROS, l.fields.RPTAX, l.fields.RPNET]).join('|'));
  return { rows, error, tables: OUT.flatMap(t => lines(t, m.rows(t).map(r => COLS[t].split(',').map(c => r[c])))) };
}
const read = f => fs.existsSync(f) ? fs.readFileSync(f, 'utf8').replace(/\r/g, '').split('\n').filter(Boolean).slice(1).map(l => l.split(',')) : [];
module.exports = {
  title: 'Payroll', rpg, before: sc => OUT.flatMap(t => lines(t, table(sc, t))),
  javaInput(sc, d) {
    for (const [t, c] of Object.entries(COLS)) fs.writeFileSync(path.join(d, t + '.csv'), [c, ...table(sc, t).map(r => r.join(','))].join('\n') + '\n');
    return ['com.workbench.payroll.cli.PayrollCli', 'payroll', d, String(WEEK), DATE];
  },
  javaOutput: (sc, d) => ({ rows: read(path.join(d, 'REGISTER.csv')).map(r => (r[0] === 'TOTAL' ? r : ['LINE', ...r]).join('|')), tables: OUT.flatMap(t => lines(t, read(path.join(d, t + '.csv')))) }),
  scenarios: [
    { rules: ['PAYCALC-R01', 'PAYCALC-R12'], title: 'Only approved cards of the week are paid, and then marked P', EMPMAST: [emp(1, '20.00'), emp(2, '20.00'), emp(3, '20.00'), emp(4, '20.00')], TIMECARD: [card(1, '10.00'), card(2, '10.00', '0.00', 'N'), card(3, '10.00', '0.00', 'P'), card(4, '10.00', '0.00', 'A', 202650)], expect: ['PAYHIST|1|202651|200.00|0.00|200.00', 'TIMECARD|1|202651|10.00|0.00|P', 'TIMECARD|2|202651|10.00|0.00|N', 'TIMECARD|4|202650|10.00|0.00|A', 'TOTAL||200.00|0.00|200.00'] },
    { rules: ['PAYCALC-R02', 'PAYCALC-R03'], title: 'An unknown person and one who left get status E and no pay', EMPMAST: [emp(1, '20.00'), emp(2, '20.00', 'H', '0.00', 'L')], TIMECARD: [card(1, '10.00'), card(2, '10.00'), card(9, '10.00')], expect: ['TIMECARD|2|202651|10.00|0.00|E', 'TIMECARD|9|202651|10.00|0.00|E', 'TOTAL||200.00|0.00|200.00'] },
    { rules: ['PAYCALC-R04'], title: 'Salary 52,000.26 / 52 = 1,000.005, rounded to 1,000.01; hours do not count', EMPMAST: [emp(1, '99.00', 'S', '52000.26')], TIMECARD: [card(1, '1.00', '9.00')], expect: ['PAYHIST|1|202651|1000.01|140.00|860.01'] },
    { rules: ['PAYCALC-R05', 'PAYCALC-R06'], title: '40 hours at 10.00 and 2 hours overtime at 15.00; a blank type is paid the same way', EMPMAST: [emp(1, '10.00'), emp(2, '10.00', '')], TIMECARD: [card(1, '40.00', '2.00'), card(2, '40.00', '2.00')], expect: ['PAYHIST|1|202651|430.00|26.00|404.00', 'PAYHIST|2|202651|430.00|26.00|404.00'] },
    { rules: ['PAYCALC-R07', 'PAYCALC-R08', 'PAYCALC-R09', 'PAYCALC-R10', 'PAYCALC-R11'], title: 'Tax at 300.00, 301.00, 1,000.00 and 1,001.00', EMPMAST: [emp(1, '300.00'), emp(2, '301.00'), emp(3, '1000.00'), emp(4, '1001.00')], TIMECARD: [1, 2, 3, 4].map(n => card(n, '1.00')), expect: ['PAYHIST|1|202651|300.00|0.00|300.00', 'PAYHIST|2|202651|301.00|0.20|300.80', 'PAYHIST|3|202651|1000.00|140.00|860.00', 'PAYHIST|4|202651|1001.00|140.40|860.60'] },
    { rules: ['PAYREG-R01', 'PAYREG-R02', 'PAYREG-R04', 'PAYREG-R05'], title: 'Earlier pay of this week is listed too, without a name if the person is gone', EMPMAST: [emp(1, '20.00')], TIMECARD: [card(1, '10.00')], PAYHIST: [[7, WEEK, '100.00', '10.00', '90.00'], [1, 202650, '50.00', '0.00', '50.00']], expect: ['LINE|7||100.00|10.00|90.00', 'LINE|1|Person 1|200.00|0.00|200.00', 'TOTAL||300.00|10.00|290.00'] },
    { rules: ['PAYREG-R05', 'GLPOST-R01'], title: 'A week without pay: totals of 0 and nothing posted', EMPMAST: [], TIMECARD: [], expect: ['TOTAL||0.00|0.00|0.00'] },
    { rules: ['PAYREG-R06', 'PAYREG-R07', 'PAYREG-R08', 'PAYREG-R09', 'GLPOST-R02', 'GLPOST-R04', 'GLPOST-R05'], title: 'Gross is debited to wages; tax and net pay are credited', EMPMAST: [emp(1, '10.00')], TIMECARD: [card(1, '40.00')], expect: ['GLTRAN|600000|20261224|400.00|PAY|202651', 'GLTRAN|230000|20261224|-20.00|PAY|202651', 'GLTRAN|100000|20261224|-380.00|PAY|202651'] },
    { rules: ['GLPOST-R03'], title: 'A closed and a missing account go to suspense 999999', EMPMAST: [emp(1, '10.00')], TIMECARD: [card(1, '40.00')], GLACCT: [[600000, 'WAGES', 'C'], [100000, 'BANK', 'A']], expect: ['GLTRAN|999999|20261224|400.00|PAY|202651', 'GLTRAN|999999|20261224|-20.00|PAY|202651', 'GLTRAN|100000|20261224|-380.00|PAY|202651'] },
    { rules: ['PAYREG-R10'], title: 'A week that was posted before is posted again in full', EMPMAST: [emp(1, '10.00')], TIMECARD: [card(1, '40.00', '0.00', 'P')], PAYHIST: [[1, WEEK, '400.00', '20.00', '380.00']], GLTRAN: [[600000, 20261224, '400.00', 'PAY', WEEK], [230000, 20261224, '-20.00', 'PAY', WEEK], [100000, 20261224, '-380.00', 'PAY', WEEK]], expect: ['GLTRAN|600000|20261224|400.00|PAY|202651', 'TOTAL||400.00|20.00|380.00'] }
  ].map((s, i) => Object.assign(s, { id: 'P' + String(i + 1).padStart(2, '0') })),
  notCompared: {
    'PAYCALC-R13': 'Approved change: the pay record and the card are saved together. It shows only when a save fails in between; the Java tests force that.', 'PAYCALC-R14': 'Record locks need two jobs at once; the Java tests check them on H2.', 'PAYREG-R03': 'Page overflow comes from the IBM i printer; the page layout is deferred.', 'PAYREG-R11': 'Approved change: the three postings are saved together. It shows only when a save fails in between; the Java tests force that.', 'GLPOST-R06': 'Whether a program stays loaded has no effect on results.',
    ...Object.fromEntries(['EMPMNT-R01', 'EMPMNT-R02', 'EMPMNT-R03', 'EMPMNT-R04', 'EMPMNT-R05', 'EMPMNT-R06', 'EMPMNT-R07', 'EMPMNT-R08', 'EMPMNT-R09', 'EMPMNT-R10', 'AUDLOGR-R01', 'AUDLOGR-R02', 'AUDLOGR-R03', 'AUDLOGR-R04'].map(r => [r, 'The payroll Java cannot replay the employee screen yet, so only the Java tests check this rule.']))
  },
  describe: sc => ['Week ' + WEEK + ', job date ' + DATE, ...['EMPMAST', 'TIMECARD', 'PAYHIST', 'GLACCT', 'GLTRAN'].filter(t => sc[t]).map(t => t + ': ' + (sc[t].slice(0, 12).map(r => r.join(', ')).join(' / ') || 'empty') + (sc[t].length > 12 ? ' / and ' + (sc[t].length - 12) + ' more' : ''))],
  screens: { TOTAL: 'Register totals' }, titles: { LINE: 'Pay register', TIMECARD: 'Table TIMECARD', PAYHIST: 'Table PAYHIST', GLTRAN: 'Table GLTRAN' },
  columns: { LINE: 'number, name, gross, tax, net', TOTAL: 'blank, gross, tax, net', TIMECARD: 'number, week, hours, overtime, status', PAYHIST: 'number, week, gross, tax, net', GLTRAN: 'account, date, amount, source, reference' },
  forms: [{ id: 'pay', title: 'Pay one person', help: 'Week 202651. All amounts with a point, for example 25.50.', fields: [['type', 'Type: H hourly, S salaried', 'H'], ['rate', 'Hourly rate', '25.00'], ['hours', 'Normal hours', '40.00'], ['ot', 'Overtime hours', '5.00'], ['salary', 'Yearly salary', '52000.00']], build: v => { const a = (n, x) => { if (!/^-?\d+(\.\d{1,2})?$/.test(x)) throw Error(n + ' must be a number with at most two decimals'); return Number(x).toFixed(2); }; return { rules: [], title: 'Your pay slip', EMPMAST: [emp(1, a('Hourly rate', v.rate), v.type, a('Yearly salary', v.salary))], TIMECARD: [card(1, a('Normal hours', v.hours), a('Overtime hours', v.ot))] }; } }],
  random({ rnd, int, pick }) {
    const c = n => (n < 0 ? '-' : '') + Math.floor(Math.abs(n) / 100) + '.' + String(Math.abs(n) % 100).padStart(2, '0'), E = [], T = []; for (let i = 1; i <= int(0, 25); i++) { if (rnd() > .08) E.push([i, pick(['Anna', 'Ben Long Name', '']), pick(['HR', 'IT', '']), c(pick([750, 1000, 2500, 0, 733, int(1, 9999)])), pick(['A', 'A', 'A', 'L']), pick(['H', 'H', 'S', 'X']), c(pick([1560000, 5200000, 5200052, 5200026, int(0, 20000000)]))]); for (const w of [WEEK, WEEK - 1]) if (rnd() < .8) T.push(card(i, c(pick([4000, 3000, 0, 3333, int(0, 6000)])), c(pick([0, 0, 111, int(0, 2000)])), pick(['A', 'A', 'A', 'N', 'P']), w)); }
    return { title: 'Random payroll', EMPMAST: E, TIMECARD: T, GLACCT: ACCOUNTS.map(a => [a[0], a[1], pick(['A', 'A', 'A', 'C'])]) };
  }
};
