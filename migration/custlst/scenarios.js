/* What the RPG and Java tab runs for the customer listing: CUSTLST through the RPG source and through the Java.
   expect: lines that both must give; expectRpg and expectJava: lines of one side where the approved change shows. All are worked out by hand from the RPG source. */
'use strict';
const fs = require('fs'), path = require('path');
const COLS = ['CMCUST', 'CMNAME', 'CMTYPE', 'CMSTAT', 'CMCRLM', 'CMBAL', 'CMREGN', 'CMTERM', 'CMSLSP', 'CMCHGD'], DATE = '20261231', MAX = '999999999.99', NONE = 'No region';
/* number, name, region, balance, status; the listing does not print the other columns */
const C = (n, name, region, bal, st = 'A') => [n, name, 'R', st, '50000.00', bal, region, 30, 12, '2026-12-01'], many = (from, count, region) => Array.from({ length: count }, (_, i) => C(from + i, 'Customer ' + (from + i), region, MAX));
/* edit codes Z and J of CUSRPT.prtf */
const z = t => t.replace('-', '').replace(/^0+/, ''), j = t => { const [w, d] = t.replace('-', '').split('.'); return w.replace(/^0+/, '').replace(/\B(?=(\d{3})+$)/g, ',') + '.' + d + (/^-.*[1-9]/.test(t) ? '-' : ''); };
const table = rows => rows.map(r => 'CUSTMAST|' + r.join('|')).sort();
/* ADD into 13 digits with 2 decimals, in cents: the digits in front are lost and the sign stays (CUSTLST lines 5, 6, 25 and 39) */
const cents = t => BigInt(t.replace(/[,.-]/g, '')) * (t.endsWith('-') ? -1n : 1n), add = (a, b) => (a + b) % 10n ** 13n, money = v => j((v < 0n ? '-' : '') + String(v < 0n ? -v : v).padStart(3, '0').replace(/(..)$/, '.$1'));
module.exports = {
  title: 'Customer listing with region subtotals', before: sc => table(sc.rows),
  rpg(engine, sc) {
    const m = engine.machine({ CUSTMAST: sc.rows.map(r => Object.fromEntries(COLS.map((c, i) => [c, String(r[i])]))) }, DATE); m.call('CUSTLST', []);
    const line = { CUSLIN: x => ['CUSTOMER', z(x.CMCUST), x.CMNAME, x.CMREGN, x.CMSTAT, j(x.CMBAL)], CUSRGN: x => ['REGION', x.RCREGN, j(x.RCRTOT)], CUSTOT: x => ['TOTAL', j(x.RCTOT)] };
    return { rows: m.spool.filter(l => l.format !== 'CUSHDR').map(l => line[l.format](l.fields).join('|')), tables: table(m.rows('CUSTMAST').map(r => COLS.map(c => r[c]))) };
  },
  /* the approved change of CUSTLST-R08, from the RPG lines alone: the customers without a region, which the RPG lists first, get a total of their own;
     the first region that follows has only its own customers; and the final total is the sum of all region totals */
  approved(rows) {
    const of = (l, kind) => l.startsWith(kind + '|'), region = l => l.split('|')[3], sum = ls => ls.reduce((t, l) => add(t, cents(l.split('|').pop())), 0n), none = rows.filter(l => of(l, 'CUSTOMER') && !region(l)); if (!none.length) return rows;
    const rest = rows.slice(none.length, -1), at = rest.findIndex(l => of(l, 'REGION')); if (at >= 0) rest[at] = 'REGION|' + rest[at].split('|')[1] + '|' + money(sum(rest.slice(0, at)));
    const out = [...none, 'REGION|' + NONE + '|' + money(sum(none)), ...rest]; return [...out, 'TOTAL|' + money(sum(out.filter(l => of(l, 'REGION'))))];
  },
  javaInput(sc, d) { fs.writeFileSync(path.join(d, 'CUSTMAST.csv'), [COLS.join(','), ...sc.rows.map(r => r.join(','))].join('\n') + '\n'); return ['com.workbench.custlst.cli.CustomerListingCli', d, '--date', DATE]; },
  /* by the columns of CUSRPT.prtf; the two heading lines are left out, and any other line that is not known stays as it is, so that it shows as a difference */
  javaOutput(sc, d, text) {
    const rows = [], cut = (l, a, b) => l.slice(a - 1, b).trimEnd(); for (const p of text.split('\f')) p.split('\n').forEach((l, i) => {
      if (!l || i === 2 && l.startsWith(' Customer listing ') || i === 4 && l.startsWith(' Customer number ')) return;
      if (/^ (Region  ...|No region  )   Region total /.test(l)) rows.push(['REGION', l.startsWith(' No region') ? NONE : cut(l, 10, 12), cut(l, 30, 47).trim()].join('|')); else if (l.startsWith(' Total ')) rows.push('TOTAL|' + cut(l, 9, 26).trim());
      else if (/^ [ \d]{7} /.test(l)) rows.push(['CUSTOMER', cut(l, 2, 8).trim(), cut(l, 20, 49), cut(l, 53, 55), cut(l, 68, 68), cut(l, 77, 91).trim()].join('|')); else rows.push('UNKNOWN|' + l);
    });
    return { rows, page: text, tables: table(fs.readFileSync(path.join(d, 'CUSTMAST.csv'), 'utf8').trimEnd().split('\n').slice(1).map(l => l.split(','))) };
  },
  describe: sc => [sc.rows.length ? 'Customers: ' + sc.rows.slice(0, 8).map(r => r[0] + ' ' + r[1] + ' (region ' + (r[6] || 'blank') + ', status ' + (r[3] || 'blank') + ') ' + r[5]).join(' / ') + (sc.rows.length > 8 ? ' / and ' + (sc.rows.length - 8) + ' more' : '') : 'No customers'],
  scenarios: [
    { rules: ['CUSTLST-R02', 'CUSTLST-R03', 'CUSTLST-R04', 'CUSTLST-R05', 'CUSTLST-R06', 'CUSTLST-R07', 'CUSTLST-R10', 'CUSTLST-R17'], page: true, title: 'Two regions: each region gets its total, and the final total adds them up', rows: [C(1003, 'Kashi Packaging', 'WST', '4300.25'), C(1002, 'Gupta Traders', 'EST', '8000.00'), C(1001, 'Sharma Steel', 'EST', '125000.50')], expect: ['CUSTOMER|1001|Sharma Steel|EST|A|125,000.50', 'REGION|EST|133,000.50', 'CUSTOMER|1003|Kashi Packaging|WST|A|4,300.25', 'REGION|WST|4,300.25', 'TOTAL|137,300.75'] },
    { rules: ['CUSTLST-R01'], title: 'Customers on hold, closed or without a status are listed and counted too', rows: [C(1, 'Active', 'EST', '1.00'), C(2, 'On hold', 'EST', '20.00', 'H'), C(3, 'Closed', 'EST', '300.00', 'C'), C(4, 'No status', 'EST', '4000.00', ''), C(5, 'Owes nothing', 'EST', '0.00')], expect: ['CUSTOMER|2|On hold|EST|H|20.00', 'CUSTOMER|3|Closed|EST|C|300.00', 'CUSTOMER|4|No status|EST||4,000.00', 'CUSTOMER|5|Owes nothing|EST|A|.00', 'REGION|EST|4,321.00', 'TOTAL|4,321.00'] },
    { rules: ['CUSTLST-R02', 'CUSTLST-R05'], title: 'Regions come in the order of the IBM i: signs, small letters, capitals, then digits', rows: [C(1, 'Digits', '001', '1.00'), C(2, 'Capitals', 'EST', '2.00'), C(3, 'Small letters', 'est', '4.00'), C(4, 'Sign', '-A1', '8.00'), C(5, 'Blank in front', ' A', '16.00')], expect: ['REGION| A|16.00', 'REGION|-A1|8.00', 'REGION|est|4.00', 'REGION|EST|2.00', 'REGION|001|1.00', 'TOTAL|31.00'] },
    { rules: ['CUSTLST-R02'], title: 'Within a region customers come by number, not in the order in which they were added', rows: [C(1000000, 'Third', 'EST', '3.00'), C(200, 'Second', 'EST', '2.00'), C(30, 'First', 'EST', '1.00')], expect: ['REGION|EST|6.00', 'TOTAL|6.00'] },
    { rules: ['CUSTLST-R03'], title: 'The widest values, a zero balance and number 0', rows: [C(0, 'Number zero', 'EST', '0.00'), C(7, '', 'EST', '0.05'), C(9999999, 'A name of thirty characters...', 'EST', MAX)], expect: ['CUSTOMER||Number zero|EST|A|.00', 'CUSTOMER|7||EST|A|.05', 'CUSTOMER|9999999|A name of thirty characters...|EST|A|999,999,999.99', 'TOTAL|1,000,000,000.04'] },
    { rules: ['CUSTLST-R06'], title: 'With one region, its total is the final total', rows: [C(1, 'One', 'EST', '1.00'), C(2, 'Two', 'EST', '2.00')], expect: ['REGION|EST|3.00', 'TOTAL|3.00'] },
    { rules: ['CUSTLST-R11'], title: 'A negative balance lowers the totals, also below zero', rows: [C(1, 'Owes us', 'EST', '10.00'), C(2, 'We owe them', 'EST', '-30.10'), C(3, 'We owe them too', 'WST', '-5.00')], expect: ['CUSTOMER|2|We owe them|EST|A|30.10-', 'REGION|EST|20.10-', 'REGION|WST|5.00-', 'TOTAL|25.10-'] },
    { rules: ['CUSTLST-R12'], title: '101 customers of 999,999,999.99 in one region: the totals lose their first digits in both', rows: many(1, 101, 'EST'), expect: ['REGION|EST|999,999,998.99', 'TOTAL|999,999,998.99'] },
    { rules: ['CUSTLST-R12'], title: 'Two large regions: each region total fits, but the final total loses its first digits in both', rows: [...many(1, 60, 'EST'), ...many(61, 60, 'WST')], expect: ['REGION|EST|59,999,999,999.40', 'REGION|WST|59,999,999,999.40', 'TOTAL|19,999,999,998.80'] },
    { rules: ['CUSTLST-R12', 'CUSTLST-R11'], title: 'The digits are lost at each step, so a negative balance after that gives a negative total in both', rows: [...many(1, 100, 'EST'), C(101, 'One more', 'EST', '1.00'), C(102, 'We owe them', 'EST', '-5.00')], expect: ['REGION|EST|5.00-', 'TOTAL|5.00-'] },
    { rules: ['CUSTLST-R12', 'CUSTLST-R07'], title: 'The final total also loses its digits at each step, region by region, in both', rows: [...many(1, 100, 'EST'), C(101, 'One more', 'WST', '1.00'), C(102, 'We owe them', '001', '-5.00')], expect: ['REGION|EST|99,999,999,999.00', 'REGION|WST|1.00', 'REGION|001|5.00-', 'TOTAL|5.00-'] },
    { rules: ['CUSTLST-R16'], page: true, title: 'No customers at all: only a total of zero', rows: [], expect: ['TOTAL|.00'] },
    { rules: ['CUSTLST-R08', 'CUSTLST-R05', 'CUSTLST-R07'], changed: true, page: true, title: 'Customers without a region get their own total and no longer count in the next region', rows: [C(1, 'No region one', '', '40.00'), C(2, 'No region two', '', '2.50'), C(3, 'Sharma Steel', 'EST', '100.00')], expect: ['TOTAL|142.50'], expectRpg: ['REGION|EST|142.50'], expectJava: ['REGION|No region|42.50', 'REGION|EST|100.00'] },
    { rules: ['CUSTLST-R09', 'CUSTLST-R06', 'CUSTLST-R08'], changed: true, page: true, title: 'Only customers without a region: the final total is no longer zero', rows: [C(1, 'No region one', '', '40.00'), C(2, 'No region two', '', '2.50')], expectRpg: ['TOTAL|.00'], expectJava: ['REGION|No region|42.50', 'TOTAL|42.50'] },
    { rules: ['CUSTLST-R08', 'CUSTLST-R05'], changed: true, title: 'Customers without a region before two regions: only the first of the two changes', rows: [C(4, 'Kashi Packaging', 'WST', '5.00'), C(3, 'Sharma Steel', 'EST', '100.00'), C(2, 'We owe them', '', '-50.00'), C(1, 'No region', '', '7.50')], expect: ['REGION|WST|5.00', 'TOTAL|62.50'], expectRpg: ['REGION|EST|57.50'], expectJava: ['REGION|No region|42.50-', 'REGION|EST|100.00'] },
    { rules: ['CUSTLST-R08', 'CUSTLST-R12'], changed: true, title: 'Very large balances without a region no longer make the next region lose its first digits', rows: [...many(1, 100, ''), C(101, 'No region', '', '0.99'), C(102, 'Sharma Steel', 'EST', '1.00'), C(103, 'We owe them', 'EST', '-5.00')], expectRpg: ['REGION|EST|4.01-', 'TOTAL|4.01-'], expectJava: ['REGION|No region|99,999,999,999.99', 'REGION|EST|4.00-', 'TOTAL|99,999,999,995.99'] },
    { rules: ['CUSTLST-R08'], changed: true, page: true, title: 'Balances without a region that add up to zero: their total line is still printed, with .00', rows: [C(1, 'Owes us', '', '40.00'), C(2, 'We owe them', '', '-40.00'), C(3, 'Sharma Steel', 'EST', '100.00')], expect: ['REGION|EST|100.00', 'TOTAL|100.00'], expectJava: ['REGION|No region|.00'] },
    { rules: ['CUSTLST-R09', 'CUSTLST-R06'], changed: true, title: 'Only customers without a region, adding up to zero: their total line is still printed, with .00', rows: [C(1, 'Owes us', '', '40.00'), C(2, 'We owe them', '', '-40.00')], expect: ['TOTAL|.00'], expectJava: ['REGION|No region|.00'] }
  ].map((s, i) => Object.assign(s, { id: 'C' + String(i + 1).padStart(2, '0') })),
  notCompared: {
    'CUSTLST-R03': 'The values are compared. The columns come from the printer file, and the Java tests check them.', 'CUSTLST-R10': 'The amount is compared. Its place on the page is checked by the Java tests.',
    'CUSTLST-R13': 'The emulator has no printed pages. The Java tests check the headings, the date and the page number.', 'CUSTLST-R14': 'The emulator has no printed pages. The Java tests check the page breaks.', 'CUSTLST-R15': 'The emulator has no printed pages. The Java tests check totals below a full page and at the top of the next one.',
    'CUSTLST-R16': 'The total is compared. That there are no headings is checked by the Java tests.', 'CUSTLST-R18': 'The emulator has no read or print errors. The Java tests check that Java stops with an error and prints no half report.'
  },
  titles: { CUSTOMER: 'Customer lines', REGION: 'Region totals', TOTAL: 'Total', CUSTMAST: 'Table CUSTMAST' }, columns: { CUSTOMER: 'number, name, region, status, open balance', REGION: 'region, amount', TOTAL: 'amount', CUSTMAST: 'number, name, type, status, credit limit, open balance, region, payment days, salesperson, last changed' },
  /* about half of the runs have customers without a region; in some of those their balances add up to zero */
  random({ rnd, int, pick }) {
    const c = n => (n < 0 ? '-' : '') + Math.floor(Math.abs(n) / 100) + '.' + String(Math.abs(n) % 100).padStart(2, '0'), blank = rnd() < 0.5, regions = [...(blank ? ['', ''] : []), ...['EST', 'WST', 'est', '001', '1A', '-A1', ' A', 'N'].filter(() => rnd() < 0.5)]; if (!regions.length) regions.push('EST');
    const n = new Set(), k = int(0, 40); while (n.size < k) n.add(pick([int(1, 999), int(1, 9999999)]));
    const rows = [...n].map(v => C(v, pick(['Sharma Steel', 'Ganga Transport', 'A & B', '']), pick(regions), c(pick([0, 5, -1, int(1, 9999999), -int(1, 999999), 99999999999])), pick(['A', 'A', 'H', 'C', ''])));
    /* each second balance takes away the one before it */
    if (blank && rnd() < 0.3) rows.filter(r => !r[6]).forEach((r, i, all) => { r[5] = i % 2 ? (/[1-9]/.test(all[i - 1][5]) ? '-' + all[i - 1][5] : '0.00').replace('--', '') : i === all.length - 1 ? '0.00' : r[5]; });
    return { rows };
  }
};
