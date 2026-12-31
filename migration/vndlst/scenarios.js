/* What the Results tab runs for the vendor listing: VNDLST through the RPG source and through the Java.
   expect: lines that both must give, worked out from the RPG source by hand. */
'use strict';
const fs = require('fs'), path = require('path'), { read } = require('../../tools/analyzer/run.js');
const COLS = ['VMVEND', 'VMNAME', 'VMSTAT', 'VMBAL'], DATE = '20261231', MAX = '999999999.99', A = (n, name, bal, st = 'A') => [n, name, st, bal];
/* edit codes Z and J of VNDRPT.prtf */
const z = t => t.replace('-', '').replace(/^0+/, ''), j = t => { const [w, d] = t.replace('-', '').split('.'); return w.replace(/^0+/, '').replace(/\B(?=(\d{3})+$)/g, ',') + '.' + d + (/^-.*[1-9]/.test(t) ? '-' : ''); };
const table = rows => rows.map(r => 'VENDMAST|' + r.join('|')).sort();
module.exports = {
  title: 'Vendor listing', before: sc => table(sc.rows),
  rpg(engine, sc) {
    const m = engine.machine({ VENDMAST: sc.rows.map(r => Object.fromEntries(COLS.map((c, i) => [c, String(r[i])]))) }, DATE); m.call('VNDLST', [read(sc.choice, { char: 1 })]);
    return { rows: m.spool.filter(l => l.format !== 'VNDHDR').map(({ format: f, fields: x }) => f === 'VNDLIN' ? ['VENDOR', z(x.VMVEND), x.VMNAME, x.VMSTAT, j(x.VMBAL)].join('|') : 'TOTAL|' + j(x.RNTOT)), tables: table(m.rows('VENDMAST').map(r => COLS.map(c => r[c]))) };
  },
  javaInput(sc, d) { fs.writeFileSync(path.join(d, 'VENDMAST.csv'), [COLS.join(','), ...sc.rows.map(r => r.join(','))].join('\n') + '\n'); return ['com.workbench.vndlst.cli.VendorListingCli', d, sc.choice, '--date', DATE]; },
  javaOutput(sc, d, text) {
    const rows = []; for (const p of text.split('\f')) for (const l of p.split('\n').slice(6)) if (l.startsWith(' Total owed')) rows.push('TOTAL|' + l.slice(13).trim()); else if (l) rows.push(['VENDOR', l.slice(1, 6), l.slice(17, 47), l.slice(50, 51), l.slice(59)].map(x => x.trim()).join('|'));
    return { rows, page: text, tables: table(fs.readFileSync(path.join(d, 'VENDMAST.csv'), 'utf8').trimEnd().split('\n').slice(1).map(l => l.split(','))) };
  },
  describe: sc => ['Choice: ' + (sc.choice === 'Y' ? 'Y, all vendors' : sc.choice === 'N' ? 'N, active vendors only' : '"' + sc.choice + '"'), sc.rows.length ? 'Vendors: ' + sc.rows.slice(0, 8).map(r => r[0] + ' ' + r[1] + ' (' + (r[2] || 'blank') + ') ' + r[3]).join(' / ') + (sc.rows.length > 8 ? ' / and ' + (sc.rows.length - 8) + ' more' : '') : 'No vendors'],
  scenarios: [
    { rules: ['VNDLST-R01', 'VNDLST-R02', 'VNDLST-R05', 'VNDLST-R08', 'VNDLST-R13'], page: true, title: 'The menu asks for active vendors: a vendor on hold is left out of the list and the total', choice: 'N', rows: [A(1001, 'Sharma Steel', '125000.50'), A(1002, 'Gupta Traders', '8000.00', 'H'), A(1003, 'Kashi Packaging', '4300.25')], expect: ['VENDOR|1001|Sharma Steel|A|125,000.50', 'TOTAL|129,300.75'] },
    { rules: ['VNDLST-R01', 'VNDLST-R05'], title: 'With choice Y every vendor is listed and counted', choice: 'Y', rows: [A(1001, 'Sharma Steel', '125000.50'), A(1002, 'Gupta Traders', '8000.00', 'H'), A(1003, 'Kashi Packaging', '4300.25', '')], expect: ['VENDOR|1002|Gupta Traders|H|8,000.00', 'VENDOR|1003|Kashi Packaging||4,300.25', 'TOTAL|137,300.75'] },
    { rules: ['VNDLST-R01', 'VNDLST-R02'], title: 'A small y is not Y, and a small a is not active', choice: 'y', rows: [A(1, 'Active', '10.00'), A(2, 'Small a', '20.00', 'a'), A(3, 'On hold', '40.00', 'H')], expect: ['TOTAL|10.00'] },
    { rules: ['VNDLST-R03'], title: 'Vendors come in order of number, not in the order in which they were added', choice: 'N', rows: [A(900, 'Third', '3.00'), A(20, 'Second', '2.00'), A(3, 'First', '1.00')], expect: ['TOTAL|6.00'] },
    { rules: ['VNDLST-R04'], title: 'The widest values, a zero amount and number 0', choice: 'N', rows: [A(0, 'Number zero', '0.00'), A(7, '', '0.05'), A(99999, 'A name with thirty characters..', MAX).map((x, i) => i === 1 ? x.slice(0, 30) : x)], expect: ['VENDOR||Number zero|A|.00', 'VENDOR|7||A|.05', 'VENDOR|99999|A name with thirty characters.|A|999,999,999.99', 'TOTAL|1,000,000,000.04'] },
    { rules: ['VNDLST-R06'], title: 'A negative amount lowers the total, also below zero', choice: 'N', rows: [A(1, 'We owe them', '100.25'), A(2, 'They owe us', '-130.10')], expect: ['VENDOR|2|They owe us|A|130.10-', 'TOTAL|29.85-'] },
    { rules: ['VNDLST-R07'], title: '101 vendors of 999,999,999.99: the total loses its first digits in both', choice: 'N', rows: Array.from({ length: 101 }, (_, i) => A(i + 1, 'Vendor ' + (i + 1), MAX)), expect: ['TOTAL|999,999,998.99'] },
    { rules: ['VNDLST-R12'], page: true, title: 'No vendors at all: a total of zero', choice: 'N', rows: [], expect: ['TOTAL|.00'] },
    { rules: ['VNDLST-R12', 'VNDLST-R02'], title: 'Only vendors on hold: a total of zero, without a message', choice: 'N', rows: [A(1, 'On hold', '500.00', 'H')], expect: ['TOTAL|.00'] }
  ].map((s, i) => Object.assign(s, { id: 'V' + String(i + 1).padStart(2, '0') })),
  notCompared: {
    'VNDLST-R04': 'The values are compared. The columns come from the printer file, and the Java tests check them.', 'VNDLST-R08': 'The amount is compared. Its place on the page is checked by the Java tests.',
    'VNDLST-R09': 'The emulator has no printed pages. The Java tests check the headings, and the reviewer compared 400 random pages with a separate reading of the printer file.', 'VNDLST-R10': 'The emulator has no printed pages. The Java tests check the page breaks, and the reviewer compared 400 random pages with a separate reading of the printer file.', 'VNDLST-R11': 'The emulator has no printed pages. The Java tests check a full last page.',
    'VNDLST-R14': 'The emulator does not start the program without its choice, and the RPG source does not show what happens then for an active vendor. The Java tests check that Java stops with an error.'
  },
  titles: { VENDOR: 'Vendor lines', TOTAL: 'Total owed', VENDMAST: 'Table VENDMAST' }, columns: { VENDOR: 'number, name, status, amount owed', TOTAL: 'amount', VENDMAST: 'number, name, status, amount owed' },
  random({ rnd, int, pick }) {
    const c = n => (n < 0 ? '-' : '') + Math.floor(Math.abs(n) / 100) + '.' + String(Math.abs(n) % 100).padStart(2, '0'), n = new Set(), k = int(0, 40); while (n.size < k) n.add(int(1, 99999));
    return { choice: pick(['N', 'N', 'Y', 'Y', 'y', 'X']), rows: [...n].map(v => [v, pick(['Sharma Steel', 'Ganga Transport', 'A & B', '']), pick(['A', 'A', 'A', 'H', '', 'a']), c(pick([0, 5, -1, int(1, 9999999), -int(1, 999999), 99999999999]))]) };
  }
};
