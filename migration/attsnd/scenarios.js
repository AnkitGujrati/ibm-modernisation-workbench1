/* What the RPG and Java tab runs for the messages to HR: ATTSND through the RPG source and through the Java.
   expect: lines that both must give; expectRpg and expectJava: lines of one side where an approved change shows. All are worked out by hand from the RPG source.
   ATOUT exists only in Java. It is not shown here; the Java tests check it. */
'use strict';
const fs = require('fs'), path = require('path'), { parseNum, show } = require('../../tools/analyzer/run.js');
const DAY = ['ADEMPN', 'ADDATE', 'ADTYPE', 'ADREAS'], SENT = ['ASEMPN', 'ASDATE', 'ASTYPE', 'ASREAS', 'ASSTAT', 'ASCNT', 'ASLAST'], DATE = '20261231', TIME = '200005', OLD = '12302026';
const table = (name, rows) => rows.slice().sort((a, b) => a[0] - b[0] || a[1] - b[1]).map(r => name + '|' + r.join('|')), objects = (cols, rows) => rows.map(r => Object.fromEntries(cols.map((c, i) => [c, String(r[i])])));
const COUNT = 'REPORT|Messages sent to HR: ', NOT_SENT = 'REPORT|Not sent, the type is not L or W: employee ', known = t => t === 'L' || t === 'W', five = n => String(n % 100000).padStart(5, '0');

/* ---- a message: the fixed form of ATTSND-R18; the reason is what stands between its tags, whatever signs it has ---- */
const FORM = /^<(Process|Change|Cancel)Attendance><ApplicationArea><Sender>ATTAPP<\/Sender><CreationDateTime>([^<]*)<\/CreationDateTime><BODID>([^<]*)<\/BODID><\/ApplicationArea><DataArea><\1\/><Attendance><EmployeeID>(\d{7})<\/EmployeeID><Date>([^<]*)<\/Date><Type>(\w+)<\/Type><Reason>(.*)<\/Reason><\/Attendance><\/DataArea><\/\1Attendance>$/;
const KIND = { Process: 'New', Change: 'Change', Cancel: 'Cancel' }, SIGNS = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'" };
/* what an XML reader accepts as plain text, and how it reads it */
const readable = t => !/<|\]\]>|&(?!(amp|lt|gt|quot|apos|#\d+|#x[\da-fA-F]+);)/.test(t), asRead = t => t.replace(/&(?:(\w+)|#(\d+)|#x([\da-fA-F]+));/g, (m, w, d, x) => w ? SIGNS[w] : String.fromCodePoint(d ? +d : parseInt(x, 16)));
function messageRow(text) { const m = FORM.exec(text); if (!m) return 'MESSAGE|not in the agreed form|' + text; const ok = readable(m[7]); return ['MESSAGE', ok ? KIND[m[1]] : 'unreadable', m[3], m[2], m[4], m[5], m[6], ok ? asRead(m[7]) : m[7]].join('|'); }
const lines = (queue, report) => [...queue.map(messageRow), ...queue.map(t => 'TEXT|' + t), ...report], tables = (days, sent) => [...table('ATDAY', days), ...table('ATSENT', sent)];

/* ---- short ways to write expected lines ---- */
const RPG = '1231-20-26T20:00:05', JAVA = '2026-12-31T20:00:05', msg = (made, kind, no, type, reason) => ['MESSAGE', kind, no, made, no.slice(0, 7), no.slice(8, 16).replace(/(....)(..)(..)/, '$1-$2-$3'), type, reason].join('|');
const text = (made, verb, no, type, reason) => `TEXT|<${verb}Attendance><ApplicationArea><Sender>ATTAPP</Sender><CreationDateTime>${made}</CreationDateTime><BODID>${no}</BODID></ApplicationArea><DataArea><${verb}/><Attendance><EmployeeID>${no.slice(0, 7)}</EmployeeID><Date>${no.slice(8, 16).replace(/(....)(..)(..)/, '$1-$2-$3')}</Date><Type>${type}</Type><Reason>${reason}</Reason></Attendance></DataArea></${verb}Attendance>`;
/* the same messages from both, with the date of ATTSND-R14 in the order of each */
const both = (...list) => ({ expectRpg: list.map(x => msg(RPG, ...x)), expectJava: list.map(x => msg(JAVA, ...x)) }), more = (a, b) => ({ expectRpg: [...a.expectRpg, ...(b.expectRpg || [])], expectJava: [...a.expectJava, ...(b.expectJava || [])] });
const THIRTY = 'A reason of thirty characters.', AMPS = '&'.repeat(30), R = ids => ids.split(' ').map(n => 'ATTSND-R' + n);

module.exports = {
  title: 'Leave and WFH days to HR', before: sc => tables(sc.days, sc.sent),
  rpg(engine, sc) {
    const m = engine.machine({ ATDAY: objects(DAY, sc.days), ATSENT: objects(SENT, sc.sent) }, sc.date || DATE); m.jobTime = sc.time || TIME; const [count] = m.call('ATTSND', [parseNum('0')]);
    for (const q of m.queued) if (q.queue !== 'ATHRQ' || q.library !== '*LIBL') throw Error('a message went to ' + q.library + '/' + q.queue);
    /* the wording of ATTSNDC lines 8 and 9 */
    const rows = (name, cols) => m.rows(name).map(r => cols.map(c => r[c])); return { rows: lines(m.queued.map(q => q.text), [COUNT + five(+show(count, { dec: 0 }))]), tables: tables(rows('ATDAY', DAY), rows('ATSENT', SENT)) };
  },
  /* the approved changes in the messages, from the RPG lines; which days have another type than L or W stands only in the input */
  approved(rows, sc) {
    const odd = sc.days.filter(r => !known(r[2])).sort((a, b) => a[0] - b[0] || a[1] - b[1]), skip = new Set(odd.map(r => r[0] + ' ' + r[1])), queue = [];
    for (const l of rows.filter(l => l.startsWith('TEXT|'))) {
      /* R11: a new or changed day of another type is not sent; the cancellation of a deleted day is */
      const t = l.slice(5), m = FORM.exec(t); if (!m) return ['a message of the RPG is not in the agreed form: ' + t]; if (m[1] !== 'Cancel' && skip.has(+m[4] + ' ' + +m[5].replace(/-/g, ''))) continue;
      /* R14: month, day, year becomes year, month, day; R17: the three signs, & first */
      const made = m[2].replace(/^(\d\d)(\d\d)-(\d\d)-(\d\d)T/, '$3$4-$1-$2T'), reason = m[7].replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); queue.push(t.replace(m[2], () => made).replace('<Reason>' + m[7] + '</Reason></Attendance></DataArea>', () => '<Reason>' + reason + '</Reason></Attendance></DataArea>'));
    }
    /* R24: only what was really sent counts, and the days of R11 are named */
    return lines(queue, [COUNT + five(queue.length), ...odd.map(r => NOT_SENT + r[0] + ', date ' + String(r[1]).padStart(8, '0'))]);
  },
  /* the approved changes in ATSENT, from the tables of the RPG; ATDAY stays as it is */
  approvedTables(all, sc) {
    const old = new Map(table('ATSENT', sc.sent).map(l => [l.split('|').slice(1, 3).join(' '), l]));
    return all.flatMap(l => {
      const [name, e, d, type, reason, status, count, last] = l.split('|'); if (name !== 'ATSENT') return [l]; const was = old.get(e + ' ' + d);
      /* R11: after an RPG run a row with S is a day that is still there. With another type Java does not send it, so its row is as before, or there is none */
      if (status === 'S' && !known(type)) return was ? [was] : [];
      /* R14 and R15: every message raises the number, so a row with the same number had no message and keeps its date; the others get year, month, day */
      if (was && was.split('|')[6] === count) return [l]; const v = last.padStart(8, '0'); return [[name, e, d, type, reason, status, count, v.slice(4) + v.slice(0, 4)].join('|')];
    });
  },
  javaInput(sc, d) {
    const csv = (name, cols, rows) => fs.writeFileSync(path.join(d, name + '.csv'), [cols, ...rows].map(r => r.join(',')).join('\n') + '\n'); csv('ATDAY', DAY, sc.days); csv('ATSENT', SENT, sc.sent);
    return ['com.workbench.attsnd.cli.AttendanceSenderCli', d, '--date', sc.date || DATE, '--time', sc.time || TIME];
  },
  javaOutput(sc, d, out) {
    const read = f => fs.existsSync(path.join(d, f)) ? fs.readFileSync(path.join(d, f), 'utf8').split('\n').slice(0, -1) : [], csv = f => read(f).slice(1).map(l => l.split(','));
    return { rows: lines(read('QUEUE.txt'), out.split('\n').filter(Boolean).map(l => 'REPORT|' + l)), tables: tables(csv('ATDAY.csv'), csv('ATSENT.csv')) };
  },
  describe(sc) {
    const day = r => r[0] + ' on ' + r[1] + ': type ' + (r[2] || 'blank') + ', reason ' + (r[3] ? '"' + r[3] + '"' : 'empty'), list = (rows, f) => rows.slice(0, 8).map(f).join(' / ') + (rows.length > 8 ? ' / and ' + (rows.length - 8) + ' more' : '');
    return ['Job date ' + (sc.date || DATE) + ', time ' + (sc.time || TIME), sc.days.length ? 'Days in the table: ' + list(sc.days, day) : 'No days in the table', sc.sent.length ? 'What was sent before: ' + list(sc.sent, r => day(r) + ', status ' + (r[4] || 'blank') + ', message ' + r[5]) : 'Nothing was sent before'];
  },
  scenarios: [
    { rules: R('01 02 12 14 15 16 18 24 26'), changed: true, title: 'Two new days: HR gets both, and the date on which each message was made is now a real date', days: [[1001, 20260414, 'W', 'Work from home'], [1002, 20260416, 'L', 'SICK']], sent: [], expect: [COUNT + '00002'],
      ...more(both(['New', '0001001-20260414-00001', 'WFH', 'Work from home'], ['New', '0001002-20260416-00001', 'LEAVE', 'SICK']), { expectRpg: [text(RPG, 'Process', '0001001-20260414-00001', 'WFH', 'Work from home'), 'ATSENT|1001|20260414|W|Work from home|S|1|12312026', 'ATSENT|1002|20260416|L|SICK|S|1|12312026'], expectJava: [text(JAVA, 'Process', '0001001-20260414-00001', 'WFH', 'Work from home'), 'ATSENT|1001|20260414|W|Work from home|S|1|20261231', 'ATSENT|1002|20260416|L|SICK|S|1|20261231'] }) },
    { rules: R('01 16'), changed: true, title: 'Days of last century, on a Sunday and far ahead are all sent, also for the highest employee number', days: [[1, 19990101, 'L', ''], [1, 20260405, 'W', ''], [9999999, 20991231, 'L', '']], sent: [], expect: [COUNT + '00003'], ...both(['New', '0000001-19990101-00001', 'LEAVE', ''], ['New', '0000001-20260405-00001', 'WFH', ''], ['New', '9999999-20991231-00001', 'LEAVE', '']) },
    { rules: R('03 24 25'), title: 'Nothing changed since the last run: no message, and the job reports 00000', days: [[1001, 20260414, 'W', 'Work from home'], [1002, 20260416, 'L', 'SICK']], sent: [[1001, 20260414, 'W', 'Work from home', 'S', 1, OLD], [1002, 20260416, 'L', 'SICK', 'S', 3, 20261230]], expect: [COUNT + '00000', 'ATSENT|1001|20260414|W|Work from home|S|1|12302026', 'ATSENT|1002|20260416|L|SICK|S|3|20261230'] },
    { rules: R('24'), title: 'Empty tables: no message, and the job reports 00000', days: [], sent: [], expect: [COUNT + '00000'] },
    { rules: R('04 12 15'), changed: true, title: 'The type, the reason or only a small letter in the reason changed: each is sent as a change with the new content', days: [[1001, 20260414, 'W', 'FAMILY'], [1002, 20260414, 'L', 'SICK'], [1003, 20260414, 'L', 'FAMILY']], sent: [[1001, 20260414, 'L', 'FAMILY', 'S', 1, OLD], [1002, 20260414, 'L', '', 'S', 4, OLD], [1003, 20260414, 'L', 'Family', 'S', 1, OLD]], expect: [COUNT + '00003'],
      ...more(both(['Change', '0001001-20260414-00002', 'WFH', 'FAMILY'], ['Change', '0001002-20260414-00005', 'LEAVE', 'SICK'], ['Change', '0001003-20260414-00002', 'LEAVE', 'FAMILY']), { expectJava: ['ATSENT|1002|20260414|L|SICK|S|5|20261231'] }) },
    { rules: R('05 07 12'), changed: true, title: 'A cancelled day that is entered again is new for HR, also with the same content, and its number goes on', days: [[1001, 20260414, 'L', 'SICK']], sent: [[1001, 20260414, 'L', 'SICK', 'X', 2, OLD]], ...more(both(['New', '0001001-20260414-00003', 'LEAVE', 'SICK']), { expectJava: ['ATSENT|1001|20260414|L|SICK|S|3|20261231'] }) },
    { rules: R('06 15 18'), changed: true, title: 'A deleted day is cancelled, with the type and reason that HR has', days: [], sent: [[1001, 20260414, 'L', 'SICK', 'S', 1, OLD]], expect: [COUNT + '00001'],
      ...more(both(['Cancel', '0001001-20260414-00002', 'LEAVE', 'SICK']), { expectRpg: [text(RPG, 'Cancel', '0001001-20260414-00002', 'LEAVE', 'SICK'), 'ATSENT|1001|20260414|L|SICK|X|2|12312026'], expectJava: [text(JAVA, 'Cancel', '0001001-20260414-00002', 'LEAVE', 'SICK'), 'ATSENT|1001|20260414|L|SICK|X|2|20261231'] }) },
    { rules: R('07'), title: 'A cancellation is sent once, and a deleted day with an unknown status is never told to HR', days: [], sent: [[1001, 20260414, 'L', 'SICK', 'X', 2, OLD], [1002, 20260414, 'L', '', '', 1, OLD], [1003, 20260414, 'W', '', 'A', 1, OLD]], expect: [COUNT + '00000', 'ATSENT|1001|20260414|L|SICK|X|2|12302026', 'ATSENT|1002|20260414|L|||1|12302026', 'ATSENT|1003|20260414|W||A|1|12302026'] },
    { rules: R('07 05'), changed: true, title: 'A day with an unknown status counts as not sent: HR gets it as new, and its number goes on', days: [[1001, 20260414, 'L', 'SICK'], [1002, 20260414, 'W', '']], sent: [[1001, 20260414, 'L', 'SICK', '', 6, OLD], [1002, 20260414, 'W', '', 's', 1, OLD]], ...both(['New', '0001001-20260414-00007', 'LEAVE', 'SICK'], ['New', '0001002-20260414-00002', 'WFH', '']) },
    { rules: R('08'), changed: true, title: 'A day was deleted and entered again before the run: only a real difference is sent, as one change', days: [[1001, 20260414, 'L', 'SICK'], [1002, 20260414, 'W', 'HOME']], sent: [[1001, 20260414, 'L', 'SICK', 'S', 1, OLD], [1002, 20260414, 'L', 'SICK', 'S', 1, OLD]], expect: [COUNT + '00001', 'ATSENT|1001|20260414|L|SICK|S|1|12302026'], ...both(['Change', '0001002-20260414-00002', 'WFH', 'HOME']) },
    { rules: R('10'), changed: true, title: 'New and changed days come first by employee and date, then the cancellations in the same order', days: [[10, 20260403, 'W', ''], [9, 20260411, 'L', ''], [9, 20260405, 'L', '']], sent: [[10, 20260401, 'L', '', 'S', 1, OLD], [9, 20260410, 'L', '', 'S', 1, OLD], [9, 20260402, 'L', '', 'S', 1, OLD], [9, 20260405, 'W', '', 'S', 1, OLD]], expect: [COUNT + '00006'],
      ...both(['Change', '0000009-20260405-00002', 'LEAVE', ''], ['New', '0000009-20260411-00001', 'LEAVE', ''], ['New', '0000010-20260403-00001', 'WFH', ''], ['Cancel', '0000009-20260402-00002', 'LEAVE', ''], ['Cancel', '0000009-20260410-00002', 'LEAVE', ''], ['Cancel', '0000010-20260401-00002', 'LEAVE', '']) },
    { rules: R('11 24'), changed: true, title: 'A new day with a small l as its type: the RPG tells HR work from home, Java does not send it and names it', days: [[1001, 20260414, 'l', 'SICK'], [1002, 20260414, 'L', 'SICK']], sent: [], expectRpg: [msg(RPG, 'New', '0001001-20260414-00001', 'WFH', 'SICK'), COUNT + '00002', 'ATSENT|1001|20260414|l|SICK|S|1|12312026'], expectJava: [msg(JAVA, 'New', '0001002-20260414-00001', 'LEAVE', 'SICK'), COUNT + '00001', NOT_SENT + '1001, date 20260414'] },
    { rules: R('11 24'), changed: true, title: 'A day that HR has gets an unknown type: HR keeps the old one until the type is corrected', days: [[1001, 20260414, 'V', 'SICK'], [1002, 20260414, '', '']], sent: [[1001, 20260414, 'L', 'SICK', 'S', 1, OLD], [1002, 20260414, 'W', '', 'X', 2, OLD]], expectRpg: [msg(RPG, 'Change', '0001001-20260414-00002', 'WFH', 'SICK'), msg(RPG, 'New', '0001002-20260414-00003', 'WFH', ''), COUNT + '00002'], expectJava: [COUNT + '00000', NOT_SENT + '1001, date 20260414', NOT_SENT + '1002, date 20260414', 'ATSENT|1001|20260414|L|SICK|S|1|12302026', 'ATSENT|1002|20260414|W||X|2|12302026'] },
    { rules: R('11 24'), changed: true, title: 'A day with an unknown type that the RPG sent earlier: nothing goes to HR, but Java names it in every run', days: [[1001, 20260414, 'l', '']], sent: [[1001, 20260414, 'l', '', 'S', 1, OLD]], expect: [COUNT + '00000', 'ATSENT|1001|20260414|l||S|1|12302026'], expectJava: [NOT_SENT + '1001, date 20260414'] },
    { rules: R('11 06'), changed: true, title: 'A day with an unknown type that the RPG sent earlier is deleted: both cancel it as work from home', days: [], sent: [[1001, 20260414, 'l', '', 'S', 1, OLD]], expect: [COUNT + '00001'], ...both(['Cancel', '0001001-20260414-00002', 'WFH', '']) },
    { rules: R('12 13'), changed: true, title: 'After message 99999 about one day comes number 00000 in both', days: [[1001, 20260414, 'W', ''], [1002, 20260414, 'W', '']], sent: [[1001, 20260414, 'L', '', 'S', 99999, OLD], [1002, 20260414, 'L', '', 'S', 99998, OLD]], ...both(['Change', '0001001-20260414-00000', 'WFH', ''], ['Change', '0001002-20260414-99999', 'WFH', '']) },
    { rules: R('14 15'), changed: true, title: 'On 2 January 2027 just after midnight: the RPG writes 0102-20-27, Java 2027-01-02; rows without a message keep their old date', date: '20270102', time: '000007', days: [[1001, 20260414, 'L', ''], [1002, 20260414, 'L', '']], sent: [[1002, 20260414, 'L', '', 'S', 1, OLD]], expect: ['ATSENT|1002|20260414|L||S|1|12302026'], expectRpg: [msg('0102-20-27T00:00:07', 'New', '0001001-20260414-00001', 'LEAVE', ''), 'ATSENT|1001|20260414|L||S|1|1022027'], expectJava: [msg('2027-01-02T00:00:07', 'New', '0001001-20260414-00001', 'LEAVE', ''), 'ATSENT|1001|20260414|L||S|1|20270102'] },
    { rules: R('17 26'), changed: true, title: 'Leave with reason R&D DAY: HR cannot read the message of the RPG, and reads R&D DAY in that of Java', days: [[1001, 20260414, 'L', 'R&D DAY']], sent: [], expectRpg: [msg(RPG, 'unreadable', '0001001-20260414-00001', 'LEAVE', 'R&D DAY'), text(RPG, 'Process', '0001001-20260414-00001', 'LEAVE', 'R&D DAY')], expectJava: [msg(JAVA, 'New', '0001001-20260414-00001', 'LEAVE', 'R&D DAY'), text(JAVA, 'Process', '0001001-20260414-00001', 'LEAVE', 'R&amp;D DAY'), 'ATSENT|1001|20260414|L|R&D DAY|S|1|20261231'] },
    { rules: R('17 06'), changed: true, title: 'A sign < in the reason of a day that is deleted: the cancellation was unreadable too', days: [], sent: [[1001, 20260414, 'L', 'back < 3 days', 'S', 1, OLD]], expectRpg: [msg(RPG, 'unreadable', '0001001-20260414-00002', 'LEAVE', 'back < 3 days')], expectJava: [msg(JAVA, 'Cancel', '0001001-20260414-00002', 'LEAVE', 'back < 3 days'), text(JAVA, 'Cancel', '0001001-20260414-00002', 'LEAVE', 'back &lt; 3 days')] },
    { rules: R('17'), changed: true, title: 'A reason that looks like XML already: from the RPG HR reads another text, from Java exactly what was entered', days: [[1001, 20260414, 'L', 'A &lt; B'], [1002, 20260414, 'L', 'more > less']], sent: [], expectRpg: [msg(RPG, 'New', '0001001-20260414-00001', 'LEAVE', 'A < B'), msg(RPG, 'New', '0001002-20260414-00001', 'LEAVE', 'more > less')], expectJava: [msg(JAVA, 'New', '0001001-20260414-00001', 'LEAVE', 'A &lt; B'), msg(JAVA, 'New', '0001002-20260414-00001', 'LEAVE', 'more > less'), text(JAVA, 'Process', '0001002-20260414-00001', 'LEAVE', 'more &gt; less')] },
    { rules: R('17'), title: 'A day with & in its reason that was sent before is not sent again by itself', days: [[1001, 20260414, 'L', 'R&D DAY']], sent: [[1001, 20260414, 'L', 'R&D DAY', 'S', 1, OLD]], expect: [COUNT + '00000', 'ATSENT|1001|20260414|L|R&D DAY|S|1|12302026'] },
    { rules: R('19 17'), changed: true, title: 'The longest messages are complete: a reason of 30 characters, and one of 30 signs', days: [[1001, 20260414, 'L', THIRTY], [1002, 20260414, 'L', AMPS]], sent: [], ...more(both(['New', '0001001-20260414-00001', 'LEAVE', THIRTY]), { expectRpg: [text(RPG, 'Process', '0001002-20260414-00001', 'LEAVE', AMPS)], expectJava: [text(JAVA, 'Process', '0001002-20260414-00001', 'LEAVE', '&amp;'.repeat(30))] }) },
    { rules: R('04 17 18'), changed: true, title: 'Blanks around a reason are not sent, but a blank in front counts as a change; blanks inside stay', days: [[1001, 20260414, 'L', '  SICK'], [1002, 20260414, 'W', 'two  blanks'], [1003, 20260414, 'W', '']], sent: [[1001, 20260414, 'L', 'SICK', 'S', 1, OLD]], ...more(both(['Change', '0001001-20260414-00002', 'LEAVE', 'SICK'], ['New', '0001002-20260414-00001', 'WFH', 'two  blanks'], ['New', '0001003-20260414-00001', 'WFH', '']), { expectJava: ['ATSENT|1001|20260414|L|  SICK|S|2|20261231'] }) },
    { rules: R('16'), changed: true, title: 'A day with date 0 and one that does not exist are sent as they stand in the table', days: [[0, 0, 'L', ''], [1001, 20260231, 'W', '']], sent: [], ...both(['New', '0000000-00000000-00001', 'LEAVE', ''], ['New', '0001001-20260231-00001', 'WFH', '']) }
  ].map((s, i) => Object.assign(s, { id: 'S' + String(i + 1).padStart(2, '0') })),
  notCompared: {
    'ATTSND-R08': 'The table before the run is compared. What users do in between is played through in the Java tests.', 'ATTSND-R09': 'Nobody enters days while the emulator runs. The Java tests do this during a run.',
    'ATTSND-R13': 'The number of a day is compared. The count of a run with more than 99,999 messages is checked by the Java tests.', 'ATTSND-R14': 'The date is compared. All messages of a test have the same time; the Java tests check a run that goes past midnight. The order 1231-20-26 comes from the language rules and was not seen on an IBM i.',
    'ATTSND-R20': 'The queue name and library are checked on the RPG side. Java writes to a file here; the call of the real queue is checked only as text by the Java tests and has never run on an IBM i.',
    'ATTSND-R21': 'The emulator cannot stop halfway, and ATOUT exists only in Java. The Java tests stop a run at every point and check what HR has after the next one.', 'ATTSND-R22': 'The emulator has no table or queue errors. The Java tests check that an error ends the run and that the next run sends the rest.',
    'ATTSND-R23': 'The emulator runs one program at a time. The Java tests start a second run while one is active.', 'ATTSND-R25': 'The emulator starts with the tables as they are after a run. Two runs in a row are checked by the Java tests.'
  },
  titles: { MESSAGE: 'Messages to HR', TEXT: 'The complete text of each message', ATSENT: 'Table ATSENT', REPORT: 'Message of the job', ATDAY: 'Table ATDAY' },
  columns: { MESSAGE: 'kind, number, made, employee, day, type, reason', TEXT: 'text', ATSENT: 'employee, date, type, reason, status, messages, last sent', REPORT: 'text', ATDAY: 'employee, date, type, reason' },
  /* Each run decides whether it has unknown types and whether it has signs, so there are runs with both, one and none. One run in eight has no difference at all */
  random({ rnd, int, pick }) {
    const odd = rnd() < 0.4, signs = rnd() < 0.4, quiet = rnd() < 0.125, date = pick([DATE, DATE, '20270102', '20261009', '20280229', '20261110']), time = [int(0, 23), int(0, 59), int(0, 59)].map(n => String(n).padStart(2, '0')).join('');
    const type = () => odd && rnd() < 0.3 ? pick(['l', 'w', '', 'X', '1']) : pick(['L', 'W']), reason = () => signs && rnd() < 0.5 ? pick(['R&D DAY', 'back < 3 days', 'more > less', 'A &lt; B', '&amp;', 'a <b> & "c"', AMPS, ']]>']) : pick(['', 'SICK', 'Sick', 'Work from home', ' SICK', 'two  blanks', THIRTY]);
    const count = () => pick([1, 1, 2, 3, int(4, 99999), 99998, 99999, 0]), last = () => pick([OLD, '1022027', '20261230', 0]), keys = new Map(); for (let k = int(0, 25); k > 0; k--) { const e = pick([1001, 1002, 1003, int(1, 9999999)]), d = pick([20260414, 20260415, 20261009, int(20260401, 20261231)]); keys.set(e + ' ' + d, [e, d]); }
    const days = [], sent = [];
    for (const [e, d] of keys.values()) {
      const now = [type(), reason()]; if (quiet) { days.push([e, d, ...now]); sent.push([e, d, ...now, 'S', count(), last()]); continue; }
      const what = pick(['new', 'same', 'other', 'type', 'reason', 'deleted', 'again', 'again same', 'cancelled', 'odd status', 'odd status, deleted']);
      if (!/^deleted|cancelled|, deleted/.test(what)) days.push([e, d, ...now]); if (what === 'new') continue;
      const before = /same|odd status$/.test(what) ? now : what === 'type' ? [type(), now[1]] : what === 'reason' ? [now[0], reason()] : [type(), reason()]; sent.push([e, d, ...before, /^again|cancelled/.test(what) ? 'X' : /^odd/.test(what) ? pick(['', 'A', 's']) : 'S', count(), last()]);
    }
    const mix = a => a.map(x => [rnd(), x]).sort((a, b) => a[0] - b[0]).map(x => x[1]); return { date, time, days: mix(days), sent: mix(sent) };
  }
};
