/* What the dashboard runs for attendance: one or more scenarios for each rule, through the RPG source and through the Java.
   expect: lines that both must give, worked out from the RPG source by hand. expectRpg and expectJava: where an approved change makes them differ.
   With changed: expectRpg and expectJava name every line that only that side gives; one line more or less is an unexpected difference. */
'use strict';
const fs = require('fs'), path = require('path');
const sql = fs.readFileSync(path.join(__dirname, '../../qsqlsrc/ATTDATA.sql'), 'utf8');
const person = (n, a, d) => ({ AEEMPN: String(n), AENAME: a, AEDEPT: d }), day = (n, d, t, r = '') => ({ ADEMPN: String(n), ADDATE: String(d), ADTYPE: t, ADREAS: r });
const PEOPLE = [...sql.matchAll(/\((\d+), '([^']*)', '([^']*)'\)/g)].map(m => person(m[1], m[2], m[3])), DAYS = [...sql.matchAll(/\((\d+), (\d{8}), '(.)', '([^']*)'\)/g)].map(m => day(m[1], m[2], m[3], m[4]));
const TWO = [person(1001, 'Asha Rao', 'FIN'), person(1002, 'Ben Carter', 'FIN')];
const csv = (d, n, cols, rows) => fs.writeFileSync(path.join(d, n + '.csv'), [cols.join(','), ...rows.map(r => cols.map(c => r[c]).join(','))].join('\n') + '\n');
const readCsv = f => fs.readFileSync(f, 'utf8').replace(/\r/g, '').split('\n').filter(Boolean).slice(1).map(l => l.split(','));
const people = sc => sc.people || PEOPLE, days = sc => sc.days || DAYS, period = sc => sc.period || ['202604', '202612'];
const dayLines = rows => rows.sort((a, b) => a[0] - b[0] || a[1] - b[1]).map(r => 'ATDAY|' + r.join('|'));

/* ---- screens: one action is [screen, key, ...values]; an empty value was not touched, *CLEAR was emptied ---- */
const FORMAT = { MENU: ['MENU', 'MOPT'], ENTRY: ['ENTRY', 'NEMPN', 'NFROM', 'NTO', 'NTYPE', 'NREAS'], PEOPLE: ['PEOCTL', 'QFROM', 'QTO'], MONTHS: ['MONCTL'] };
function report(l) { const f = l.fields; return { ATHDR: () => ['ATHDR', f.RFROM, f.RTO], ATPER: () => ['ATPER', f.AEEMPN, f.AENAME, f.AEDEPT, f.RLEAV, f.RWFH], ATMON: () => ['ATMON', f.RMON, f.RMLEAV, f.RMWFH], ATTOT: () => ['ATTOT', f.TPEOP, f.TLEAV, f.TWFH] }[l.format]().join('|'); }
function rpg(engine, sc) {
  const rows = [], script = (sc.session || []).slice(); let footer = null, m = null, seen = 0; const print = () => { while (seen < m.spool.length) rows.push(report(m.spool[seen++])); };
  const show = (format, f, list) => {
    print();
    if (format === 'PEOFTR') footer = f; else if (format === 'MENU') rows.push(['MENU', f.MOPT, f.MMSG].join('|')); else if (format === 'ENTRY') rows.push(['ENTRY', f.NEMPN, f.NNAME, f.NFROM, f.NTO, f.NTYPE, f.NREAS, f.NMSG].join('|'));
    else if (format === 'PEOCTL') { for (const r of list) rows.push(['PERSON', r.PEMPN, r.PNAME, r.PDEPT, r.PLEAV, r.PWFH].join('|')); rows.push(['PEOPLE', f.QFROM, f.QTO, footer.TLEAV, footer.TWFH, footer.QMSG].join('|')); }
    else if (format === 'MONCTL') { for (const r of list) rows.push(['MONTH', r.MMON, r.MLEAV, r.MWFH].join('|')); rows.push(['MONTHS', f.PEMPN, f.PNAME].join('|')); }
    else if (format !== 'MONFTR') throw Error('unknown screen format ' + format);
  };
  const ask = (format, f, list) => {
    if (!script.length) return { key: 'F3' }; const [screen, key, ...v] = script.shift(), [want, ...names] = FORMAT[screen]; if (want !== format) throw Error('The ' + ({ MENU: 'menu', ENTRY: 'entry', PEOPLE: 'inquiry', MONTHS: 'months' })[screen] + ' screen did not open');
    const values = {}; names.forEach((n, i) => { if (v[i]) values[n] = v[i] === '*CLEAR' ? (/^(NTYPE|NREAS)$/.test(n) ? '' : '0') : v[i]; });
    const rows = screen === 'PEOPLE' && v[2] ? v[2].split(';').map(o => { const [n, x] = o.split('='), index = list.findIndex(r => r.PEMPN === n); if (index < 0) throw Error('person ' + n + ' is not in the list'); return { index, values: { POPT: x } }; }) : []; return { key, values, rows };
  };
  m = engine.machine({ ATEMP: people(sc), ATDAY: days(sc) }, '20261228', ask, show); if (sc.locked) m.locked = new Set(sc.locked.map(k => 'ATDAY|' + k.join('|')));
  const { read } = require('../../tools/analyzer/run.js'), num = (v, n) => read(v, { len: n, dec: 0 }), text = v => String(v.n); let error = '';
  try {
    if (sc.kind === 'count') for (const [e, a, b] of sc.calls) { const r = m.call('ATTCNT', [num(e, 7), num(a, 6), num(b, 6), num('0', 5), num('0', 5)]); if (sc.twice) r.splice(0, 5, ...m.call('ATTCNT', r)); rows.push(['COUNT', ...r.map(text)].join('|')); }
    else if (sc.kind === 'report') { m.call('ATTRPT', sc.months.map(x => num(x, 6))); print(); }
    else { m.call(sc.program, []); print(); }
  } catch (e) { print(); error = e.message; }
  return { rows, error, tables: sc.kind === 'session' ? dayLines(m.rows('ATDAY').map(r => [r.ADEMPN, r.ADDATE, r.ADTYPE, r.ADREAS])) : [] };
}
const MAIN = 'com.workbench.attendance.cli.AttendanceCli';
function javaInput(sc, d) {
  csv(d, 'ATEMP', ['AEEMPN', 'AENAME', 'AEDEPT'], people(sc)); csv(d, 'ATDAY', ['ADEMPN', 'ADDATE', 'ADTYPE', 'ADREAS'], days(sc));
  if (sc.kind === 'count') return [MAIN, 'attcnt', d, ...sc.calls[0]]; if (sc.kind === 'report') return [MAIN, 'attrpt', d, ...sc.months];
  fs.writeFileSync(path.join(d, 'SESSION.tsv'), sc.session.map(a => a.join('\t')).join('\n') + '\n'); if (sc.locked) csv(d, 'LOCKED', ['ADEMPN', 'ADDATE'], sc.locked.map(([a, b]) => ({ ADEMPN: a, ADDATE: b }))); return [MAIN, 'session', d, sc.program.toLowerCase(), ...period(sc)];
}
function javaOutput(sc, d) {
  if (sc.kind === 'count') return { rows: readCsv(path.join(d, 'COUNT.csv')).map(r => ['COUNT', ...r].join('|')), tables: [] };
  if (sc.kind === 'report') return { rows: readCsv(path.join(d, 'REPORT.csv')).map(([f, a, b, n, name, dept, p, l, w]) => (f === 'ATHDR' ? [f, a, b] : f === 'ATPER' ? [f, n, name, dept, l, w] : f === 'ATMON' ? [f, a, l, w] : [f, p, l, w]).join('|')), tables: [] };
  return { rows: fs.readFileSync(path.join(d, 'SCREENS.tsv'), 'utf8').replace(/\r/g, '').split('\n').filter(Boolean).map(l => l.split('\t').join('|')), tables: dayLines(readCsv(path.join(d, 'ATDAY.csv'))) };
}
/* differences on the screens that two approved changes cause everywhere */
function approved(r, j) {
  const but = i => r.length === j.length && r.every((x, k) => k === i || x === j[k]);
  if (r[0] === 'ENTRY' && j[5] === '' && / days (saved|deleted)$/.test(r[7]) && but(5)) return 'ATTENT-R01: the type is cleared';
  if (r[0] === 'MENU' && j[1] === '0' && but(1)) return 'ATTMNU-R01: the option is cleared'; return null;
}
const E = (...v) => ['ENTRY', 'ENTER', ...v.map(String)], P = (...v) => ['PEOPLE', 'ENTER', ...v.map(String)], M = o => ['MENU', 'ENTER', String(o)];
const entry = (rules, title, session, expect, more) => ({ rules, title, kind: 'session', program: 'ATTENT', session, expect, ...more }), inq = (rules, title, session, expect, more) => ({ ...entry(rules, title, session, expect, more), program: 'ATTINQ' }), menu = (rules, title, session, expect, more) => ({ ...entry(rules, title, session, expect, more), program: 'ATTMNU' });
const count = (rules, title, call, expect, d) => ({ rules, title, kind: 'count', calls: [call], expect, days: d }), rpt = (rules, title, months, expect, more) => ({ rules, title, kind: 'report', months, expect, ...more });
const many = n => Array.from({ length: n }, (_, i) => person(i + 1, 'Person ' + (i + 1), 'ALL'));
/* more than 99999 leave days: 113 people with a row on each number from yyyymm01 to yyyymm99 in nine months. Not real dates, but the counting takes plain numbers */
const huge = () => { const d = []; for (let p = 1; p <= 113; p++) for (let m = 4; m <= 12; m++) for (let x = 1; x <= 99; x++) d.push(day(p, 20260000 + m * 100 + x, 'L')); return d; };
const lazy = (sc, k, f) => Object.defineProperty(sc, k, { enumerable: false, get: f });
const MIX = [day(1001, 20260504, 'L'), day(1001, 20260505, 'W'), day(1001, 20260506, 'L'), day(1001, 20260507, 'X'), day(1001, 20260508, ''), day(1001, 20260511, 'l')];

/* the lines of the inquiry, counted here straight from the sample rows, without the RPG or the Java */
const total = (n, t, a, b) => DAYS.filter(d => (!n || d.ADEMPN === n) && d.ADTYPE === t && +d.ADDATE >= a * 100 + 1 && +d.ADDATE <= b * 100 + 99).length;
const list = (a, b) => PEOPLE.map(p => ['PERSON', p.AEEMPN, p.AENAME, p.AEDEPT, total(p.AEEMPN, 'L', a, b), total(p.AEEMPN, 'W', a, b)].join('|')), sum = (a, b) => total('', 'L', a, b) + '|' + total('', 'W', a, b);

const scenarios = [
  count(['ATTCNT-R01'], 'One month, both ends included', ['1001', '202605', '202605'], ['COUNT|1001|202605|202605|3|1'], [day(1001, 20260430, 'L'), day(1001, 20260501, 'L'), day(1001, 20260515, 'L'), day(1001, 20260529, 'L'), day(1001, 20260531, 'W'), day(1001, 20260601, 'L')]),
  count(['ATTCNT-R01'], 'A month that does not exist is used as a plain number', ['1001', '202600', '202612'], ['COUNT|1001|202600|202612|9|10']),
  count(['ATTCNT-R01'], 'First month after the last gives 0', ['1001', '202612', '202604'], ['COUNT|1001|202612|202604|0|0']),
  count(['ATTCNT-R02'], 'Only the days of the person asked for', ['1002', '202604', '202612'], ['COUNT|1002|202604|202612|1|0'], [day(1001, 20260504, 'L'), day(1002, 20260504, 'L'), day(1003, 20260504, 'L')]),
  count(['ATTCNT-R02'], 'An unknown person has 0 days', ['9999', '202604', '202612'], ['COUNT|9999|202604|202612|0|0']),
  count(['ATTCNT-R03', 'ATTCNT-R04', 'ATTCNT-R05'], 'Codes X, blank and small l are not counted', ['1001', '202605', '202605'], ['COUNT|1001|202605|202605|2|1'], MIX),
  { ...count(['ATTCNT-R06'], 'The RPG program counts twice; the second count starts again from 0', ['1001', '202604', '202612'], ['COUNT|1001|202604|202612|9|10']), twice: true },

  entry(['ATTENT-R01'], 'F3 ends without saving what was typed', [['ENTRY', 'F3', '1001', '20260601', '20260601', 'L']], ['ENTRY|0||0|0|||']),
  entry(['ATTENT-R01'], 'A D left from the previous person', [E(1001, 20260414, 20260414, 'D'), E(1002, 20260416, 20260416)], [], { changed: 'ATTENT-R01: the type is cleared after each save, so the days of the next person are safe', expectRpg: ['ENTRY|1002|Ben Carter|20260416|20260416|D||1 days deleted'], expectJava: ['ENTRY|1002|Ben Carter|20260416|20260416|||Type must be L, W or D', 'ATDAY|1002|20260416|L|Family'] }),
  entry(['ATTENT-R02'], 'An unknown person is refused, also for delete', [E(9999, 20260414, 20260414, 'L'), E(9998, 20260414, 20260414, 'D')], ['ENTRY|9999||20260414|20260414|L||Employee not found', 'ENTRY|9998||20260414|20260414|D||Employee not found']),
  entry(['ATTENT-R03'], 'The name is shown, also when a later check fails', [E(1002, 20260414, 20260414)], ['ENTRY|1002|Ben Carter|20260414|20260414|||Type must be L, W or D']),
  entry(['ATTENT-R04'], 'First day 0, 31 April and 29 February 2027', [E(1001, 0, 20260414, 'L'), E(1001, 20260431, 20260504, 'L'), E(1001, 20270229, 20270301, 'L')], ['ENTRY|1001|Asha Rao|0|20260414|L||From date is not a valid date', 'ENTRY|1001|Asha Rao|20260431|20260504|L||From date is not a valid date', 'ENTRY|1001|Asha Rao|20270229|20270301|L||From date is not a valid date']),
  entry(['ATTENT-R05'], 'Last day empty and 31 June', [E(1001, 20260601, '', 'L'), E(1001, 20260601, 20260631, 'L')], ['ENTRY|1001|Asha Rao|20260601|0|L||To date is not a valid date', 'ENTRY|1001|Asha Rao|20260601|20260631|L||To date is not a valid date']),
  entry(['ATTENT-R06'], 'The day before, the first, the last and the day after the period', [E(1001, 20260331, 20260401, 'L'), E(1001, 20260401, 20260401, 'L'), E(1001, 20261231, 20261231, 'L'), E(1001, 20261231, 20270101, 'L')], ['ENTRY|1001|Asha Rao|20260331|20260401|L||Dates must be from 20260401 to 20261231', 'ENTRY|1001|Asha Rao|20261231|20270101|L||Dates must be from 20260401 to 20261231', 'ATDAY|1001|20260401|L|', 'ATDAY|1001|20261231|L|']),
  entry(['ATTENT-R06'], 'The period setting runs into 2027', [E(1001, 20270104, 20270104, 'L')], [], { period: ['202604', '202712'], changed: 'ATTENT-R06: the period is a setting; here April 2026 to December 2027', expectRpg: ['ENTRY|1001|Asha Rao|20270104|20270104|L||Dates must be from 20260401 to 20261231'], expectJava: ['ENTRY|1001|Asha Rao|20270104|20270104|||1 days saved', 'ATDAY|1001|20270104|L|'] }),
  entry(['ATTENT-R07'], 'First day after last day, inside and outside the period', [E(1001, 20260602, 20260601, 'L'), E(1001, 20270101, 20260601, 'L'), E(1001, 20260501, 20260301, 'L'), E(1001, 20270101, 20260301, 'L')], ['ENTRY|1001|Asha Rao|20260602|20260601|L||From date is after to date', 'ENTRY|1001|Asha Rao|20270101|20260601|L||From date is after to date', 'ENTRY|1001|Asha Rao|20260501|20260301|L||From date is after to date', 'ENTRY|1001|Asha Rao|20270101|20260301|L||From date is after to date']),
  entry(['ATTENT-R08'], 'Blank and X are refused, a small w becomes W', [E(1001, 20260601, 20260601, 'X'), E(1001, 20260601, 20260601, '*CLEAR'), E(1001, 20260601, 20260601, 'w')], ['ENTRY|1001|Asha Rao|20260601|20260601|X||Type must be L, W or D', 'ENTRY|1001|Asha Rao|20260601|20260601|||Type must be L, W or D', 'ATDAY|1001|20260601|W|']),
  entry(['ATTENT-R09', 'ATTENT-R11'], 'Friday to Monday gives two days, with the reason in capitals', [E(1001, 20260605, 20260608, 'L', 'Family')], ['ATDAY|1001|20260605|L|FAMILY', 'ATDAY|1001|20260608|L|FAMILY'], { people: TWO, days: [] }),
  entry(['ATTENT-R09'], 'The whole period holds 197 working days', [E(1001, 20260401, 20261231, 'W')], ['ATDAY|1001|20260401|W|', 'ATDAY|1001|20261231|W|'], { people: TWO, days: [], expectRpg: ['ENTRY|1001|Asha Rao|20260401|20261231|W||197 days saved'], expectJava: ['ENTRY|1001|Asha Rao|20260401|20261231|||197 days saved'] }),
  entry(['ATTENT-R10'], 'An existing day is replaced; a blank reason erases the old one', [E(1001, 20260417, 20260417, 'W')], ['ATDAY|1001|20260417|W|']),
  entry(['ATTENT-R12'], 'Delete removes leave and WFH days alike', [E(1001, 20260414, 20260417, 'D')], ['ATDAY|1001|20260421|L|Vacation'], { people: TWO, expectRpg: ['ENTRY|1001|Asha Rao|20260414|20260417|D||2 days deleted'], expectJava: ['ENTRY|1001|Asha Rao|20260414|20260417|||2 days deleted'] }),
  entry(['ATTENT-R13'], 'Deleting a day that was never recorded', [E(1001, 20260415, 20260415, 'D')], ['ATDAY|1001|20260414|W|Work from home', 'ATDAY|1001|20260417|L|Family'], { expectRpg: ['ENTRY|1001|Asha Rao|20260415|20260415|D||0 days deleted'], expectJava: ['ENTRY|1001|Asha Rao|20260415|20260415|||0 days deleted'] }),
  entry(['ATTENT-R14'], 'The message counts 0, 1 and several days', [E(1001, 20260606, 20260607, 'L'), E(1001, 20260608, 20260608, 'L'), E(1001, 20260608, 20260612, 'W'), E(1001, 20260608, 20260612, 'D')], [], { people: TWO, days: [], expectRpg: ['ENTRY|1001|Asha Rao|20260606|20260607|L||0 days saved', 'ENTRY|1001|Asha Rao|20260608|20260608|L||1 days saved', 'ENTRY|1001|Asha Rao|20260608|20260612|W||5 days saved', 'ENTRY|1001|Asha Rao|20260608|20260612|D||5 days deleted'], expectJava: ['ENTRY|1001|Asha Rao|20260606|20260607|||0 days saved', 'ENTRY|1001|Asha Rao|20260608|20260608|||1 days saved', 'ENTRY|1001|Asha Rao|20260608|20260612|||5 days saved', 'ENTRY|1001|Asha Rao|20260608|20260612|||5 days deleted'] }),
  entry(['ATTENT-R15'], 'Someone else holds the second of three days', [E(1001, 20260420, 20260422, 'L', 'Trip')], ['ATDAY|1001|20260421|W|Old'], { people: TWO, days: [day(1001, 20260421, 'W', 'Old')], locked: [['1001', '20260421']], changed: 'ATTENT-R15: all days of an entry are saved, or none', expectRpg: ['ERROR RNX1218', 'ATDAY|1001|20260420|L|TRIP'], expectJava: ['ENTRY|1001|Asha Rao|20260420|20260422|L|TRIP|Nothing saved, days in use. Try again'] }),

  inq(['ATTINQ-R01'], 'Months outside the period and in the wrong order', [P(202603, 202612), P(202604, 202701), P(202608, 202605), P(202605, 202606), P(202612, 202701, '1001=5')], ['PEOPLE|202604|202612|96|147|Months must be from 202604 to 202612']),
  inq(['ATTINQ-R01', 'ATTINQ-R02'], 'The period setting runs into 2027', [P(202612, 202701)], [], { period: ['202604', '202712'], changed: 'ATTINQ-R01 and R02: the months follow the period setting', expectRpg: ['PEOPLE|202604|202612|96|147|', ...list(202604, 202612), 'PEOPLE|202604|202612|96|147|Months must be from 202604 to 202612'], expectJava: ['PEOPLE|202604|202712|96|147|', ...list(202612, 202701), 'PEOPLE|202612|202701|' + sum(202612, 202701) + '|'] }),
  inq(['ATTINQ-R02'], 'The list starts with the whole period and follows new months', [P(202605, 202605), P()], ['PEOPLE|202604|202612|96|147|']),
  inq(['ATTINQ-R03'], '501 people', [], [], { people: many(501), days: [day(501, 20260504, 'L')], changed: 'ATTINQ-R03: the limit of 500 people is gone', expectRpg: ['PEOPLE|202604|202612|0|0|'], expectJava: ['PERSON|501|Person 501|ALL|1|0', 'PEOPLE|202604|202612|1|0|'] }),
  inq(['ATTINQ-R03'], '500 people, and an empty list', [], ['PERSON|500|Person 500|ALL|0|0', 'PEOPLE|202604|202612|0|0|'], { people: many(500), days: [] }),
  inq(['ATTINQ-R03'], 'Nobody on the list', [P(202605, 202606)], ['PEOPLE|202604|202612|0|0|', 'PEOPLE|202605|202606|0|0|'], { people: [], days: [] }),
  inq(['ATTINQ-R04'], 'Each line, also with 0 days', [], ['PERSON|1001|Asha Rao|FIN|9|10', 'PERSON|1002|Ben Carter|FIN|0|0'], { people: TWO, days: DAYS.filter(d => d.ADEMPN === '1001') }),
  inq(['ATTINQ-R05'], 'Totals of the list; days of an unknown person are left out', [], ['PEOPLE|202604|202612|2|1|'], { people: TWO, days: [day(1001, 20260504, 'L'), day(1001, 20260505, 'W'), day(1002, 20260504, 'L'), day(1003, 20260504, 'L')] }),
  lazy(inq(['ATTINQ-R05'], 'More than 99,999 days of leave', [], [], { people: many(113), changed: 'ATTINQ-R05: larger totals', expectRpg: ['ERROR RNX0103'], expectJava: [...many(113).map(p => 'PERSON|' + p.AEEMPN + '|' + p.AENAME + '|ALL|891|0'), 'PEOPLE|202604|202612|100683|0|'] }), 'days', huge),
  inq(['ATTINQ-R06', 'ATTINQ-R08'], 'Option 5 for three people; Enter and F12 go on to the next', [P('', '', '1003=5;1001=5;1002=5'), ['MONTHS', 'F12'], ['MONTHS', 'ENTER'], ['MONTHS', 'ENTER']], ['MONTHS|1001|Asha Rao', 'MONTHS|1002|Ben Carter', 'MONTHS|1003|Chen Li']),
  inq(['ATTINQ-R07'], 'A line for every month, also without days', [P(202605, 202607, '1001=5'), ['MONTHS', 'ENTER']], ['MONTH|202605|2|1', 'MONTH|202606|0|0', 'MONTH|202607|0|1', 'MONTHS|1001|Asha Rao'], { people: TWO, days: [day(1001, 20260504, 'L'), day(1001, 20260505, 'L'), day(1001, 20260506, 'W'), day(1001, 20260701, 'W')] }),
  inq(['ATTINQ-R07'], 'Months across a year end', [P(202612, 202701, '1001=5'), ['MONTHS', 'ENTER']], [], { period: ['202604', '202712'], days: [...DAYS, day(1001, 20270201, 'L')], changed: 'ATTINQ-R07: after December comes January', expectRpg: ['ERROR The months screen did not open', 'PERSON|1001|Asha Rao|FIN|9|10', 'PEOPLE|202604|202612|96|147|', ...list(202604, 202612), 'PEOPLE|202604|202612|96|147|Months must be from 202604 to 202612'], expectJava: ['PERSON|1001|Asha Rao|FIN|10|10', 'PEOPLE|202604|202712|97|147|', 'MONTH|202612|0|0', 'MONTH|202701|0|0', 'MONTHS|1001|Asha Rao', ...list(202612, 202701), 'PEOPLE|202612|202701|' + sum(202612, 202701) + '|'] }),
  inq(['ATTINQ-R09'], 'F3 on the months screen ends everything', [P('', '', '1001=5;1002=5'), ['MONTHS', 'F3']], ['MONTHS|1001|Asha Rao']),
  inq(['ATTINQ-R09'], 'F3 on the list', [['PEOPLE', 'F3']], ['PEOPLE|202604|202612|96|147|']),
  inq(['ATTINQ-R10'], 'F12 on the list sends nothing that was typed', [P(202605, 202606), ['PEOPLE', 'F12', '202607', '202608', '1001=5']], ['PEOPLE|202604|202612|96|147|']),

  rpt(['ATTRPT-R01', 'ATTRPT-R02', 'ATTRPT-R03', 'ATTRPT-R04', 'ATTRPT-R05'], 'Sample data, the whole period', ['202604', '202612'], ['ATHDR|202604|202612', 'ATPER|1001|Asha Rao|FIN|9|10', 'ATTOT|10|96|147']),
  rpt(['ATTRPT-R01'], 'First month after the last: everyone with 0 days', ['202612', '202604'], ['ATHDR|202612|202604', 'ATPER|1001|Asha Rao|FIN|0|0', 'ATTOT|10|0|0']),
  rpt(['ATTRPT-R02'], 'Nobody on the list', ['202604', '202612'], ['ATTOT|0|0|0'], { people: [] }),
  rpt(['ATTRPT-R02'], 'Days of someone who is not on the list are left out', ['202604', '202612'], ['ATPER|1002|Ben Carter|FIN|1|0', 'ATTOT|2|1|0'], { people: TWO, days: [day(1002, 20260504, 'L'), day(1003, 20260504, 'L')] }),
  rpt(['ATTRPT-R04'], 'No line for a month without days; across a year end', ['202611', '202702'], ['ATMON|202612|1|0', 'ATMON|202701|0|1', 'ATTOT|2|1|1'], { people: TWO, days: [day(1001, 20261201, 'L'), day(1001, 20270104, 'W')] }),
  rpt(['ATTRPT-R04'], 'A stored month 13, which does not exist', ['202612', '202701'], ['ATPER|1001|Asha Rao|FIN|1|0'], { people: TWO, days: [day(1001, 20261301, 'L')], changed: 'ATTRPT-R04: months follow the calendar', expectRpg: ['ATMON|202613|1|0'], expectJava: [] }),
  lazy(rpt(['ATTRPT-R05'], 'More than 99,999 days of leave', ['202604', '202612'], [], { people: many(113), changed: 'ATTRPT-R05: larger totals', expectRpg: ['ATTOT|113|683|0'], expectJava: ['ATTOT|113|100683|0'] }), 'days', huge),
  rpt(['ATTRPT-R08'], 'The whole report, line by line', ['202604', '202612'], ['ATTOT|10|96|147']),

  menu(['ATTMNU-R01'], 'Enter again after an option', [M(3), ['MENU', 'ENTER']], [], { people: TWO, days: [], changed: 'ATTMNU-R01: the option is cleared, so Enter does not repeat it', expectRpg: ['ATHDR|202604|202612', 'ATPER|1001|Asha Rao|FIN|0|0', 'ATPER|1002|Ben Carter|FIN|0|0', 'ATTOT|2|0|0', 'MENU|3|Report printed'], expectJava: ['MENU|0|Choose an option from the list'] }),
  menu(['ATTMNU-R01', 'ATTMNU-R02'], 'Option 1, enter a day, F3 back to the menu, F3 to end', [M(1), E(1001, 20260601, 20260601, 'L'), ['ENTRY', 'F3'], ['MENU', 'F3']], ['ENTRY|0||0|0|||', 'ATDAY|1001|20260601|L|']),
  menu(['ATTMNU-R03'], 'Option 2 opens the inquiry', [M(2), ['PEOPLE', 'F3']], ['PEOPLE|202604|202612|96|147|']),
  menu(['ATTMNU-R04'], 'Option 3 prints April to December 2026', [M(3)], ['ATHDR|202604|202612', 'ATTOT|10|96|147']),
  menu(['ATTMNU-R04'], 'Option 3 with the period running into 2027', [M(3)], [], { period: ['202604', '202712'], changed: 'ATTMNU-R04: the report follows the period setting', expectRpg: ['ATHDR|202604|202612'], expectJava: ['ATHDR|202604|202712'] }),
  menu(['ATTMNU-R05'], 'Enter after printing', [M(3), ['MENU', 'ENTER']], [], { people: [], days: [], changed: 'ATTMNU-R05: Enter alone no longer prints a second report', expectRpg: ['ATHDR|202604|202612', 'ATTOT|0|0|0', 'MENU|3|Report printed'], expectJava: ['MENU|0|Choose an option from the list'] }),
  menu(['ATTMNU-R06'], 'Options 0 and 9', [M('*CLEAR'), M(9)], ['MENU|0|Choose an option from the list'])
].map((s, i) => { s.id = 'A' + String(i + 1).padStart(2, '0'); return s; });

module.exports = {
  before: sc => sc.kind === 'session' ? dayLines(days(sc).map(r => [r.ADEMPN, r.ADDATE, r.ADTYPE, r.ADREAS])) : [],
  title: 'Leave and WFH days', scenarios, rpg, javaInput, javaOutput, approved,
  notCompared: {
    'ATTINQ-R11': 'It is about someone saving while the inquiry is open. Neither side can be shown that way here; the Java also counts in separate steps.',
    'ATTRPT-R04': 'The RPG loop that never ends with month 999999 is not run here; the Java tests check that the Java ends.',
    'ATTRPT-R05': 'More than 99,999 people are not run here; the Java tests cover them.',
    'ATTMNU-R01': 'The Java side has no real menu screen yet. The cleared option is an agreement that the later screen must follow.',
    'ATTMNU-R05': 'The Java side has no real menu screen yet. The cleared option is an agreement that the later screen must follow.',
    'ATTRPT-R06': 'Page overflow comes from the IBM i printer. The Java returns lines without pages; page layout is still to be built.',
    'ATTRPT-R07': 'Page overflow comes from the IBM i printer. The Java returns lines without pages; page layout is still to be built.',
    'ATTRPT-R01': 'The page number is not compared: the Java has no pages yet.',
    'ATTRPT-R08': 'The lines are compared, not saving while the report runs. The Java report has no way to change a table.',
    'ATTCNT-R06': 'The Java count keeps nothing between calls by design; only the RPG program is called twice.'
  },
  describe: sc => { const p = []; if (sc.kind === 'count') p.push('Count for person ' + sc.calls[0][0] + ', months ' + sc.calls[0][1] + ' to ' + sc.calls[0][2]); else if (sc.kind === 'report') p.push('Report for months ' + sc.months.join(' to ')); else p.push(sc.program, ...sc.session.map(([s, k, ...v]) => s + ' ' + k + (v.length ? ': ' + v.map(x => x === '' ? '(as shown)' : x).join(', ') : ''))); if (sc.locked) p.push('Held by another job: ' + sc.locked.map(l => l.join(' on ')).join(', ')); if (sc.period) p.push('Java period setting: ' + sc.period.join(' to ')); return p; },
  /* the kinds shown as one screen or box; all others are shown as lines of a table */
  screens: { MENU: 'Menu screen', ENTRY: 'Entry screen', PEOPLE: 'Inquiry: months, totals and message', MONTHS: 'Months screen of', COUNT: 'Result of the count', ATHDR: 'Report heading', ATTOT: 'Report totals' },
  typed: sc => (sc.session || []).map(([s, k, ...v]) => { const names = { MENU: ['option'], ENTRY: ['number', 'from', 'to', 'type', 'reason'], PEOPLE: ['from', 'to', 'options'], MONTHS: [] }[s], t = v.map((x, i) => x === '' ? '' : names[i] + ' ' + (x === '*CLEAR' ? '(emptied)' : x)).filter(Boolean); return { kind: s, text: (t.length ? 'types ' + t.join(', ') + ' and ' : '') + 'presses ' + (k === 'ENTER' ? 'Enter' : k) }; }),
  columns: { ENTRY: 'number, name, from, to, type, reason, message', PERSON: 'number, name, department, leave, WFH', PEOPLE: 'from, to, total leave, total WFH, message', MONTH: 'month, leave, WFH', MONTHS: 'number, name', MENU: 'option, message', COUNT: 'person, from, to, leave, WFH', ATHDR: 'from, to', ATPER: 'number, name, department, leave, WFH', ATMON: 'month, leave, WFH', ATTOT: 'people, leave, WFH', ATDAY: 'person, date, type, reason' }, titles: { PERSON: 'List of people', MONTH: 'Months', ATPER: 'Report: person', ATMON: 'Report: month', ATDAY: 'Table ATDAY' },
  forms: [
    { id: 'entry', title: 'Enter or delete days', help: 'Uses the 10 sample people, 1001 to 1010.', fields: [['number', 'Employee number', '1001'], ['from', 'From date yyyymmdd', '20260601'], ['to', 'To date yyyymmdd', '20260605'], ['type', 'Type: L, W or D', 'L'], ['reason', 'Reason', 'Vacation']], build: v => entry([], 'Your entry', [E(v.number, v.from, v.to, v.type, v.reason)], []) },
    { id: 'inquiry', title: 'Who took how many days', help: 'The months of one person are opened with option 5; leave the number empty for the list only.', fields: [['from', 'From month yyyymm', '202604'], ['to', 'To month yyyymm', '202612'], ['number', 'Employee number for option 5', '1001']], build: v => inq([], 'Your inquiry', v.number ? [P(v.from, v.to, v.number + '=5')] : [P(v.from, v.to)], []) },
    { id: 'report', title: 'Print the report', help: '', fields: [['from', 'From month yyyymm', '202604'], ['to', 'To month yyyymm', '202612']], build: v => rpt([], 'Your report', [v.from, v.to], []) }
  ],
  random({ rnd, int, pick }) {
    const ppl = Array.from({ length: int(0, 12) }, (_, i) => person(i * 7 + int(1, 7), pick(['Anna', 'Ben Long Name', '']), pick(['HR', 'IT', ''])));
    const ds = new Map(), date = () => pick([20260400, 20260500, 20261200, 20260600 + int(0, 6) * 100]) + int(1, 28); for (let i = int(0, 60); i > 0; i--) { const n = pick([1, ...ppl.map(p => p.AEEMPN), 999]), d = pick([date(), 20260331, 20270101]); ds.set(n + '|' + d, day(n, d, pick(['L', 'L', 'W', 'W', 'X', '']), pick(['', 'Trip', 'Sick']))); }
    const who = () => ppl.length && rnd() < .9 ? pick(ppl).AEEMPN : '777', base = { people: ppl, days: [...ds.values()] };
    if (rnd() < .2) return rpt([], undefined, pick([['202604', '202612'], ['202605', '202607'], ['202612', '202604'], ['202600', '202612'], ['202611', '202702']]), [], { ...base, title: 'Random report' });
    /* the type is always typed and the option too, because the approved changes clear them */
    const entries = () => Array.from({ length: int(1, 5) }, () => { const a = date(), b = rnd() < .6 ? a : date(); return E(who(), pick([a, a, a, a, a, 20260431, 0, 20260331, 20270101]), pick([b, b, b, b, b, a, 20261231, 20260631, 20270104]), pick(['L', 'W', 'D', 'l', 'w', 'd', 'X', '*CLEAR']), pick(['*CLEAR', 'New reason', ''])); });
    const asks = () => { const s = []; for (let i = int(1, 3); i > 0; i--) { const c = [...new Set(Array.from({ length: int(0, 3) }, who))].filter(n => n !== '777'), [a, b] = pick([[202604, 202612], [202605, 202606], [202607, 202607], [202603, 202612], [202609, 202605], [202612, 202701]]), ok = a >= 202604 && b <= 202612 && a <= b; s.push(P(a, b, c.map(n => n + '=5').join(';'))); if (ok) for (let k = 0; k < c.length; k++) { const key = pick(['ENTER', 'ENTER', 'F12', 'F3']); s.push(['MONTHS', key]); if (key === 'F3') return { s, ended: true }; } if (rnd() < .2) s.push(['PEOPLE', 'F12']); } return { s, ended: false }; };
    const kind = rnd(); if (kind < .4) return entry([], 'Random entries', entries(), [], base); if (kind < .7) return inq([], 'Random inquiry', asks().s, [], base);
    const s = []; for (let i = int(1, 4); i > 0; i--) { const o = pick([1, 2, 3, 9, '*CLEAR']); s.push(M(o)); if (o === 1) s.push(...entries(), ['ENTRY', 'F3']); if (o === 2) { const q = asks(); s.push(...q.s); if (!q.ended) s.push(['PEOPLE', 'F3']); } } return menu([], 'Random day at the menu', s, [], base);
  }
};
