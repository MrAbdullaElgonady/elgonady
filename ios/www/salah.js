'use strict';
/*
 * صلواتي — نفس قواعد نسخة الأندرويد بالحرف (SalahStats.java).
 * ملف منطق خالص بدون DOM، عشان يشتغل في التطبيق (آيفون/ويندوز/ويب) وفي الاختبارات بـNode.
 *
 * حالات الصلاة الخمس في اليوم:
 *   0 مش مسجّلة، 1 في وقتها، 2 متأخرة، 3 فايتة ولسه دين، 4 اتقضت بعدين.
 */
(function (root) {
  const NONE = 0, ONTIME = 1, LATE = 2, MISSED = 3, QADA = 4;
  const LABELS = ['في وقتها', 'متأخرة', 'فاتت'];
  const PRAYERS = ['الفجر', 'الظهر', 'العصر', 'المغرب', 'العشاء'];
  const MONTHS = ['يناير', 'فبراير', 'مارس', 'أبريل', 'مايو', 'يونيو', 'يوليو', 'أغسطس', 'سبتمبر', 'أكتوبر', 'نوفمبر', 'ديسمبر'];

  const at = (day, i) => {
    if (!day || i < 0 || i >= day.length) return NONE;
    const v = +day[i];
    return v < NONE || v > QADA ? NONE : v;
  };

  /** اللي اتصلّى في يومه: في وقته أو متأخر. ده اللي بيعدّ تقدّم النهاردة. */
  const prayed = day => {
    let n = 0;
    for (let i = 0; i < 5; i++) { const s = at(day, i); if (s === ONTIME || s === LATE) n++; }
    return n;
  };
  const onTime = day => { let n = 0; for (let i = 0; i < 5; i++) if (at(day, i) === ONTIME) n++; return n; };
  const owed = day => { let n = 0; for (let i = 0; i < 5; i++) if (at(day, i) === MISSED) n++; return n; };
  const settled = day => { let n = 0; for (let i = 0; i < 5; i++) if (at(day, i) === QADA) n++; return n; };

  /**
   * قاعدة السلسلة — المكان الوحيد اللي فيه القاعدة، زي نسخة الأندرويد.
   * اليوم يتحسب لما الخمس يتصلّوا في يومهم (في وقتهم أو متأخرين). القضاء مش بيرجّع السلسلة.
   */
  const countsForStreak = day => prayed(day) === 5;
  const complete = day => countsForStreak(day);
  const recorded = day => {
    for (let i = 0; i < 5; i++) { const s = at(day, i); if (s === NONE || s === MISSED) return false; }
    return true;
  };

  const ymd = d => d.getFullYear() * 10000 + (d.getMonth() + 1) * 100 + d.getDate();
  const today = () => ymd(new Date());
  const year = n => Math.floor(n / 10000);
  const month = n => Math.floor(n / 100) % 100;
  const dayOfMonth = n => n % 100;

  /** التاريخ بعد عدد أيام، بصيغة yyyymmdd (الظهر بيتجنب مشاكل التوقيت الصيفي). */
  function shift(n, days) {
    const d = new Date(year(n), month(n) - 1, dayOfMonth(n), 12, 0, 0);
    d.setDate(d.getDate() + days);
    return ymd(d);
  }

  /** أيام متتابعة كاملة لحد النهاردة. اليوم اللي لسه ما خلصش مش بيكسر السلسلة. */
  function streak(days, t) {
    if (!days) return 0;
    let d = complete(days[t]) ? t : shift(t, -1);
    let n = 0;
    while (n < 3650 && complete(days[d])) { n++; d = shift(d, -1); }
    return n;
  }

  function best(days, t) {
    if (!days) return 0;
    const keys = Object.keys(days).map(Number).filter(k => k > 0);
    if (!keys.length) return 0;
    let oldest = Math.min(t, ...keys);
    let run = 0, b = 0, guard = 0;
    for (let d = oldest; d <= t && guard < 4000; d = shift(d, 1), guard++) {
      if (complete(days[d])) { run++; if (run > b) b = run; } else run = 0;
    }
    return b;
  }

  /** إحصاء شهر: [0] في وقتها، [1] متأخرة، [2] لسه دين، [3] اتقضت. */
  function monthCounts(days, y, m) {
    const r = [[0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0], [0, 0, 0, 0, 0]];
    for (let dd = 1; dd <= 31; dd++) {
      const key = y * 10000 + m * 100 + dd;
      if (dayOfMonth(shift(key, 0)) !== dd) continue;
      const day = days && days[key];
      for (let i = 0; i < 5; i++) {
        const s = at(day, i);
        if (s === ONTIME) r[0][i]++;
        else if (s === LATE) r[1][i]++;
        else if (s === MISSED) r[2][i]++;
        else if (s === QADA) r[3][i]++;
      }
    }
    return r;
  }

  function monthComplete(days, y, m) {
    let n = 0;
    for (let dd = 1; dd <= 31; dd++) {
      const key = y * 10000 + m * 100 + dd;
      if (dayOfMonth(shift(key, 0)) !== dd) continue;
      if (complete(days && days[key])) n++;
    }
    return n;
  }

  /** قايمة القضاء: كل صلاة لسه دين، الأقدم الأول، [{d, i}]. */
  function qada(days) {
    const out = [];
    if (!days) return out;
    Object.keys(days).forEach(k => {
      const d = +k;
      for (let i = 0; i < 5; i++) if (at(days[k], i) === MISSED) out.push({ d, i });
    });
    out.sort((a, b) => (a.d - b.d) || (a.i - b.i));
    return out;
  }
  const qadaCount = days => qada(days).length;

  /** يوم بصيغة خماسية من الحالات. */
  const pack = day => {
    let s = '';
    for (let i = 0; i < 5; i++) s += String(Math.max(0, Math.min(4, +day[i] || 0)));
    return s;
  };
  const unpack = s => {
    const r = [0, 0, 0, 0, 0];
    if (typeof s !== 'string') return r;
    for (let i = 0; i < 5 && i < s.length; i++) { const c = s.charCodeAt(i) - 48; r[i] = c >= 0 && c <= 4 ? c : 0; }
    return r;
  };

  root.Salah = {
    NONE, ONTIME, LATE, MISSED, QADA, LABELS, PRAYERS, MONTHS,
    at, prayed, onTime, owed, settled, countsForStreak, complete, recorded,
    ymd, today, year, month, dayOfMonth, shift, streak, best,
    monthCounts, monthComplete, qada, qadaCount, pack, unpack
  };
})(typeof window !== 'undefined' ? window : globalThis);
