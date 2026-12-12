'use strict';
/* نفس اختبارات نسخة الأندرويد بالحرف، على منطق الجافاسكريبت. */
require('../ios/www/salah.js');
const S = globalThis.Salah;

let fails = 0;
const eq = (name, got, want) => {
  const ok = String(got) === String(want);
  if (!ok) fails++;
  console.log((ok ? 'PASS ' : 'FAIL ') + name + '  got=' + got + ' want=' + want);
};
const d = (...v) => v;
const log = (pairs) => { const o = {}; for (const [k, v] of pairs) o[k] = v; return o; };

// date math
eq('shift -1 across month', S.shift(20261201, -1), 20261130);
eq('shift -1 across year', S.shift(20260101, -1), 20251231);
eq('shift +1 after Feb', S.shift(20260228, 1), 20260301);
eq('shift +1 in leap year', S.shift(20240228, 1), 20240229);

// day counters
eq('prayed none', S.prayed(d(0, 0, 0, 0, 0)), 0);
eq('prayed ontime+late', S.prayed(d(1, 2, 0, 0, 3)), 2);
eq('owed counts missed only', S.owed(d(1, 2, 0, 3, 3)), 2);
eq('settled counts qada only', S.settled(d(4, 1, 0, 0, 4)), 2);
eq('onTime', S.onTime(d(1, 1, 2, 0, 0)), 2);
eq('complete all five prayed', S.complete(d(1, 2, 1, 2, 1)), true);
eq('missed breaks complete', S.complete(d(1, 1, 1, 1, 3)), false);
eq('qada does not make it complete', S.complete(d(1, 1, 1, 1, 4)), false);
eq('gap breaks complete', S.complete(d(1, 1, 1, 1, 0)), false);
eq('recorded with qada', S.recorded(d(1, 1, 1, 1, 4)), true);
eq('recorded false with a debt', S.recorded(d(1, 1, 1, 1, 3)), false);
eq('recorded false with a gap', S.recorded(d(1, 1, 1, 1, 0)), false);
eq('null day', S.prayed(null), 0);

const today = 20261212;

// streak: three complete days in a row
let days = log([0, 1, 2].map(i => [S.shift(today, -i), '11111']));
eq('streak 3', S.streak(days, today), 3);

// a day in progress must not break the run
days = log([[S.shift(today, -1), '11111'], [S.shift(today, -2), '11111'], [today, '11000']]);
eq('streak grace for a day in progress', S.streak(days, today), 2);

// a debt breaks it, and clearing it later still does not restore it
days = log([[S.shift(today, -1), '11113'], [S.shift(today, -2), '11111']]);
eq('streak broken by a debt', S.streak(days, today), 0);
days[S.shift(today, -1)] = '11114';
eq('qada keeps the streak broken', S.streak(days, today), 0);
eq('qada day is still recorded', S.recorded(S.unpack(days[S.shift(today, -1)])), true);

eq('streak empty', S.streak({}, today), 0);

// best run
days = log([0, 1, 2, 3].map(i => [S.shift(today, -10 - i), '11111']).concat([[S.shift(today, -1), '11111'], [today, '11111']]));
eq('best run 4', S.best(days, today), 4);

// month counts over a short month
days = {};
for (let day = 1; day <= 28; day++) days[20260200 + day] = '12003';
const mc = S.monthCounts(days, 2026, 2);
eq('feb ontime fajr', mc[0][0], 28);
eq('feb late dhuhr', mc[1][1], 28);
eq('feb owed isha', mc[2][4], 28);
eq('feb complete days', S.monthComplete(days, 2026, 2), 0);

// 31-day month, and it does not bleed into the next one
days = {};
for (let day = 1; day <= 31; day++) days[20260100 + day] = '11111';
eq('jan complete days 31', S.monthComplete(days, 2026, 1), 31);
eq('jan does not bleed into feb', S.monthComplete(days, 2026, 2), 0);

// the qada list: oldest first, one entry per owed prayer
days = { 20261205: '11311', 20261201: '31113', 20261210: '11111' };
const q = S.qada(days);
eq('qada count', q.length, 3);
eq('qada oldest first', q[0].d + '/' + q[0].i, '20261201/0');
eq('qada second', q[1].d + '/' + q[1].i, '20261201/4');
eq('qada last', q[2].d + '/' + q[2].i, '20261205/2');
eq('qadaCount helper', S.qadaCount(days), 3);
eq('qada empty', S.qadaCount({}), 0);

// pack/unpack round trip
eq('pack', S.pack(d(1, 2, 3, 4, 0)), '12340');
eq('unpack', S.unpack('12340').join(','), '1,2,3,4,0');

console.log(fails === 0 ? 'ALL PASS' : fails + ' FAILURES');
process.exit(fails === 0 ? 0 : 1);
