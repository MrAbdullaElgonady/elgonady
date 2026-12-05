'use strict';
/* Same prayer-time code as the app and the web version (see NOTICE.md). */

const METHODS = [
  { n: 'الهيئة المصرية العامة للمساحة', f: 19.5, i: 17.5, min: false },
  { n: 'رابطة العالم الإسلامي', f: 18, i: 17, min: false },
  { n: 'أم القرى (مكة)', f: 18.5, i: 90, min: true },
  { n: 'جامعة العلوم الإسلامية بكراتشي', f: 18, i: 18, min: false },
  { n: 'أمريكا الشمالية', f: 15, i: 15, min: false },
  { n: 'الكويت', f: 18, i: 17.5, min: false },
  { n: 'قطر', f: 18, i: 90, min: true }
];
const NAMES = ['الفجر', 'الشروق', 'الظهر', 'العصر', 'المغرب', 'العشاء'];
const CITIES = [
  ['القاهرة', 30.0444, 31.2357], ['الجيزة', 30.0131, 31.2089], ['الإسكندرية', 31.2001, 29.9187], ['بورسعيد', 31.2653, 32.3019],
  ['السويس', 29.9668, 32.5498], ['الإسماعيلية', 30.5965, 32.2715], ['المنصورة', 31.0409, 31.3785], ['طنطا', 30.7865, 31.0004],
  ['الزقازيق', 30.5877, 31.5020], ['دمياط', 31.4165, 31.8133], ['كفر الشيخ', 31.1107, 30.9388], ['الفيوم', 29.3084, 30.8428],
  ['بني سويف', 29.0661, 31.0994], ['المنيا', 28.1099, 30.7503], ['أسيوط', 27.1809, 31.1837], ['سوهاج', 26.5591, 31.6948],
  ['قنا', 26.1551, 32.7160], ['الأقصر', 25.6872, 32.6396], ['أسوان', 24.0889, 32.8998], ['الغردقة', 27.2579, 33.8116],
  ['شرم الشيخ', 27.9158, 34.3300], ['مرسى مطروح', 31.3543, 27.2373], ['العريش', 31.1316, 33.7984],
  ['مكة المكرمة', 21.3891, 39.8579], ['المدينة المنورة', 24.5247, 39.5692], ['الرياض', 24.7136, 46.6753], ['جدة', 21.4858, 39.1925],
  ['دبي', 25.2048, 55.2708], ['الكويت', 29.3759, 47.9774], ['الدوحة', 25.2854, 51.5310], ['عمّان', 31.9454, 35.9284],
  ['القدس', 31.7683, 35.2137], ['بيروت', 33.8938, 35.5018], ['بغداد', 33.3152, 44.3661], ['الخرطوم', 15.5007, 32.5599],
  ['طرابلس', 32.8872, 13.1913], ['تونس', 36.8065, 10.1815], ['الجزائر', 36.7538, 3.0588], ['الدار البيضاء', 33.5731, -7.5898],
  ['إسطنبول', 41.0082, 28.9784], ['لندن', 51.5074, -0.1278]
];

const rad = d => d * Math.PI / 180, deg = r => r * 180 / Math.PI;
const fix = (a, b) => { a = a - b * Math.floor(a / b); return a < 0 ? a + b : a; };

function sun(jd) {
  const D = jd - 2451545.0;
  const g = fix(357.529 + 0.98560028 * D, 360);
  const q = fix(280.459 + 0.98564736 * D, 360);
  const L = fix(q + 1.915 * Math.sin(rad(g)) + 0.020 * Math.sin(rad(2 * g)), 360);
  const e = 23.439 - 0.00000036 * D;
  const ra = deg(Math.atan2(Math.cos(rad(e)) * Math.sin(rad(L)), Math.cos(rad(L)))) / 15;
  let eqt = q / 15 - fix(ra, 24);
  if (eqt > 12) eqt -= 24; if (eqt < -12) eqt += 24;
  const decl = deg(Math.asin(Math.sin(rad(e)) * Math.sin(rad(L))));
  return [decl, eqt];
}

function angleTime(angle, t, jdBase, lat, ccw) {
  const s = sun(jdBase + t / 24);
  const dec = s[0];
  const v = (-Math.sin(rad(angle)) - Math.sin(rad(dec)) * Math.sin(rad(lat))) / (Math.cos(rad(dec)) * Math.cos(rad(lat)));
  if (v > 1 || v < -1) return NaN;
  const T = deg(Math.acos(v)) / 15;
  return ccw ? -T : T;
}

/** Times in hours (local) for a date, or NaN. */
function prayerTimes(date, lat, lng, tz, method, hanafi) {
  const y = date.getFullYear(), m = date.getMonth(), d = date.getDate();
  const utcMid = Date.UTC(y, m, d, 0, 0, 0);
  const jd = utcMid / 86400000 + 2440587.5 - lng / (15 * 24);
  const M = METHODS[method];
  let s0 = sun(jd + 0.5);
  let dhuhr = 12 + tz - lng / 15 - s0[1];
  const s = sun(jd + dhuhr / 24);
  dhuhr = 12 + tz - lng / 15 - s[1];
  const sr = dhuhr + angleTime(0.833, 6, jd, lat, true);
  const ss = dhuhr + angleTime(0.833, 18, jd, lat, false);
  let fj = dhuhr + angleTime(M.f, 5, jd, lat, true);
  const is = M.min ? ss + M.i / 60 : dhuhr + angleTime(M.i, 18, jd, lat, false);
  const sa = sun(jd + 15 / 24);
  const factor = hanafi ? 2 : 1;
  const asrAngle = -deg(Math.atan(1 / (factor + Math.tan(rad(Math.abs(lat - sa[0]))))));
  const as = dhuhr + angleTime(asrAngle, 15, jd, lat, false);
  if (!isNaN(sr) && !isNaN(ss)) {
    const night = fix(sr - ss, 24);
    if (isNaN(fj)) fj = sr - night / 7;
  }
  return [fj, sr, dhuhr, as, ss, is].map(v => isNaN(v) ? NaN : fix(v, 24));
}

module.exports = { METHODS, NAMES, CITIES, prayerTimes };
