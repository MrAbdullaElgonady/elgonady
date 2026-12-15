'use strict';
/* نور الجنيدي — نسخة الويب. كل حاجة بتشتغل من غير إنترنت بعد أول فتحة. */

const $ = (s, r = document) => r.querySelector(s);
const view = $('#view');
const LS = {
  get(k, d) { try { const v = localStorage.getItem('nur_' + k); return v == null ? d : JSON.parse(v); } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem('nur_' + k, JSON.stringify(v)); } catch (e) { } }
};
const AR = '٠١٢٣٤٥٦٧٨٩';
const ar = n => String(n).replace(/[0-9]/g, d => AR[+d]);
const pad = n => (n < 10 ? '0' : '') + n;

const DATA = { quran: null, pages: null, quarters: null, sajda: null, tafsir: null, adhkar: null, remember: null, ayat: null, salawat: null, salah: null, surahNames: [] };
const APP_VER = '1.36';
const esc = s => String(s == null ? '' : s).replace(/[&<>]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' }[c]));

/* ------------------------------------------------------------------ data */

async function loadCore() {
  if (DATA.quran) return;
  const [q, p, qq, sj, ad, rm, ay, sl, sa] = await Promise.all([
    fetch('data/quran.txt').then(r => r.text()),
    fetch('data/pages.txt').then(r => r.text()),
    fetch('data/quarters.txt').then(r => r.text()),
    fetch('data/sajda.txt').then(r => r.text()),
    fetch('data/adhkar.json').then(r => r.json()),
    fetch('data/remember.json').then(r => r.json()).catch(() => ({ salawat: [], hadith: [] })),
    fetch('data/ayat.json').then(r => r.json()).catch(() => []),
    fetch('data/salawat.json').then(r => r.json()).catch(() => ({ forms: [], fadl: [] })),
    fetch('data/salah_adhkar.json').then(r => r.json()).catch(() => ({ after: [], tasbeeh: [], between: [] }))
  ]);
  const lines = q.split('\n');
  DATA.surahNames = lines.slice(0, 114).map(s => s.trim());
  const list = [];
  for (let i = 114; i < lines.length; i++) {
    const line = lines[i];
    if (!line) continue;
    const parts = line.split('|');
    if (parts.length < 4) continue;
    list.push({ n: +parts[0], a: +parts[1], juz: +parts[2], t: parts.slice(3).join('|').trim() });
  }
  DATA.quran = list;
  DATA.pages = p.trim().split('\n').map(x => +x.trim());
  DATA.quarters = qq.trim().split('\n').map(x => +x.trim());
  DATA.sajda = new Set(sj.trim().split(',').filter(Boolean).map(x => +x.trim()));
  DATA.adhkar = ad;
  DATA.remember = rm;
  DATA.ayat = ay;
  DATA.salawat = sl;
  DATA.salah = sa;
}

async function loadTafsir() {
  if (DATA.tafsir) return;
  const t = await fetch('data/tafsir.txt').then(r => r.text());
  DATA.tafsir = t.split('\n');
}

/* --------------------------------------------------------------- prayer */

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

function settings() {
  return {
    city: LS.get('city', 0),
    gps: LS.get('gps', null),
    method: LS.get('method', 0),
    hanafi: LS.get('hanafi', false),
    adj: LS.get('adj', [0, 0, 0, 0, 0, 0])
  };
}
function place() {
  const st = settings();
  if (st.city === 'gps' && st.gps) return { lat: st.gps[0], lng: st.gps[1], name: 'موقعي' };
  const c = CITIES[typeof st.city === 'number' ? st.city : 0] || CITIES[0];
  return { lat: c[1], lng: c[2], name: c[0] };
}

/** Milliseconds for each of the six times, today + offset days. */
function dayTimes(offset) {
  const st = settings(), p = place();
  const d = new Date(); d.setDate(d.getDate() + offset);
  const tz = -d.getTimezoneOffset() / 60;
  const t = prayerTimes(d, p.lat, p.lng, tz, st.method, st.hanafi);
  const base = new Date(d.getFullYear(), d.getMonth(), d.getDate(), 0, 0, 0, 0).getTime();
  return t.map((h, i) => isNaN(h) ? 0 : base + Math.round((h + (st.adj[i] || 0) / 60) * 60) * 60000);
}
function nextPrayer() {
  const now = Date.now();
  for (let d = 0; d < 3; d++) {
    const t = dayTimes(d);
    for (let i = 0; i < 6; i++) if (i !== 1 && t[i] > now + 1000) return { i, at: t[i] };
  }
  return null;
}
function fmtTime(ms) {
  const d = new Date(ms);
  let h = d.getHours(); const m = d.getMinutes();
  const ap = h >= 12 ? 'م' : 'ص';
  h = h % 12; if (h === 0) h = 12;
  return ar(h) + ':' + ar(pad(m)) + ' ' + ap;
}

/* ---------------------------------------------------------------- qibla */

function qiblaBearing(lat, lng) {
  const kl = rad(21.4225), kg = rad(39.8262), la = rad(lat), dg = kg - rad(lng);
  const y = Math.sin(dg) * Math.cos(kl);
  const x = Math.cos(la) * Math.sin(kl) - Math.sin(la) * Math.cos(kl) * Math.cos(dg);
  return fix(deg(Math.atan2(y, x)), 360);
}

/* ----------------------------------------------------------------- view */

function toast(msg) {
  let t = $('#toast');
  if (!t) { t = document.createElement('div'); t.id = 'toast'; t.className = 'toast'; document.body.appendChild(t); }
  t.textContent = msg; t.classList.add('on');
  clearTimeout(t._h); t._h = setTimeout(() => t.classList.remove('on'), 2200);
}

function sheet(html) {
  $('#sheetCard').innerHTML = html;
  $('#sheet').hidden = false;
  $('#sheet').onclick = e => { if (e.target.id === 'sheet') closeSheet(); };
}
function closeSheet() { $('#sheet').hidden = true; }

let current = 'home';

const TABS = ['home', 'mushaf', 'ayat', 'adhkar', 'tasbeeh', 'prayer', 'salahi', 'salawat', 'khatma', 'wall', 'about', 'support'];

function route(tab) {
  if (tab === 'support') { openSupport(); return; }
  current = tab;
  LS.set('tab', tab);
  if (('#' + tab) !== location.hash) { try { history.replaceState(null, '', '#' + tab); } catch (e) { } }
  document.querySelectorAll('#tabs button').forEach(b => b.classList.toggle('on', b.dataset.tab === tab));
  { const onTab = document.querySelector('#tabs button.on'); if (onTab && onTab.scrollIntoView) onTab.scrollIntoView({ block: 'nearest', inline: 'center' }); }
  view.scrollTop = 0; window.scrollTo(0, 0);
  clearInterval(prayerTimer);
  try { if (typeof stopQibla === 'function') stopQibla(); } catch (e) { }
  if (tab === 'home') renderHome();
  else if (tab === 'mushaf') renderMushaf();
  else if (tab === 'ayat') renderAyat();
  else if (tab === 'adhkar') renderAdhkar();
  else if (tab === 'tasbeeh') renderTasbeeh();
  else if (tab === 'prayer') renderPrayer();
  else if (tab === 'salahi') renderSalah();
  else if (tab === 'salawat') renderSalawat();
  else if (tab === 'salah') { renderPrayer(); setTimeout(() => { const el = document.getElementById('salahBlock'); if (el) el.scrollIntoView({ block: 'start' }); }, 80); }
  else if (tab === 'khatma') renderKhatma();
  else if (tab === 'wall') renderWall();
  else renderAbout();
  updateBanner();
}

/* --------------------------------------------------------------- mushaf */

function pageBounds(p) {
  const s = DATA.pages[p - 1];
  const e = p >= DATA.pages.length ? DATA.quran.length : DATA.pages[p];
  return [s, e];
}
function pageOf(idx) {
  let lo = 0, hi = DATA.pages.length - 1;
  while (lo < hi) { const mid = (lo + hi + 1) >> 1; if (DATA.pages[mid] <= idx) lo = mid; else hi = mid - 1; }
  return lo + 1;
}

function renderMushaf() {
  const p = Math.min(Math.max(1, LS.get('page', 1)), DATA.pages.length);
  const [s, e] = pageBounds(p);
  let html = `<h1>المصحف</h1><p class="sub">٦٠٤ صفحات، برسم المصحف العثماني. اضغط على أي آية يفتح لك التفسير الميسر.</p>`;
  html += `<div class="card"><div class="pageBody">`;
  let lastSurah = -1;
  for (let i = s; i < e; i++) {
    const a = DATA.quran[i];
    if (a.n !== lastSurah) {
      lastSurah = a.n;
      html += `<div class="surah">سورة ${DATA.surahNames[a.n - 1]}</div>`;
      if (a.n !== 1 && a.n !== 9) html += `<div class="basmala">بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ</div>`;
    }
    html += `<span class="ayah" data-i="${i}">${a.t} <b>${ar(a.a)}</b></span> `;
  }
  html += `</div></div>`;
  html += `<div class="pager">
      <button class="btn small" id="prev" ${p <= 1 ? 'disabled' : ''}>السابق</button>
      <div class="pnum">صفحة ${ar(p)} من ${ar(DATA.pages.length)}</div>
      <button class="btn small" id="next" ${p >= DATA.pages.length ? 'disabled' : ''}>التالي</button>
    </div>
    <div class="card flat"><div class="row"><div class="grow meta">انتقل لصفحة</div>
      <input id="goto" class="sel" type="number" min="1" max="604" value="${p}" style="width:90px;text-align:center">
    </div></div>`;
  view.innerHTML = html;

  $('#prev').onclick = () => { LS.set('page', p - 1); renderMushaf(); };
  $('#next').onclick = () => { LS.set('page', p + 1); renderMushaf(); };
  $('#goto').onchange = ev => { const v = Math.min(604, Math.max(1, +ev.target.value || 1)); LS.set('page', v); renderMushaf(); };
  view.querySelectorAll('.ayah').forEach(el => el.onclick = () => openTafsir(+el.dataset.i));
}

async function openTafsir(i) {
  const a = DATA.quran[i];
  sheet(`<h3>سورة ${DATA.surahNames[a.n - 1]} • آية ${ar(a.a)}</h3><div class="tx" style="font-family:quran,serif;font-size:20px;line-height:1.9">${a.t}</div><h3 style="margin-top:16px">التفسير الميسر</h3><div class="tx" id="taf">بيفتح...</div><div class="row" style="margin-top:14px;gap:8px">
      <button class="btn small" id="tShare" style="flex:1">شارك الآية</button>
      <button class="btn small" id="tListen" style="flex:1">استمع</button>
    </div>
    <p class="lic" style="margin-top:14px">التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف.</p>`);
  $('#tShare').onclick = () => shareAyah(a.n, a.a, a.t);
  $('#tListen').onclick = () => speakText(a.t);
  try {
    await loadTafsir();
    const t = (DATA.tafsir[i] || '').trim();
    $('#taf').textContent = t || 'مفيش تفسير متاح للآية دي.';
  } catch (e) { $('#taf').textContent = 'مش قادر أحمّل التفسير دلوقتي. اتأكد من الاتصال وجرّب تاني.'; }
}

/* --------------------------------------------------------------- adhkar */

const ADH_SECTIONS = [
  ['الصباح والمساء', [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 20, 22]],
  ['تسبيح وصلوات', [16, 17, 18, 19, 21, 23]],
  ['النوم والاستيقاظ', [24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40]],
  ['المسجد', [41, 42, 43]],
  ['الخلاء', [44, 45]],
  ['الوضوء', [46, 47, 48, 49]],
  ['الطعام والشراب', [50, 51, 52, 53]],
  ['المنزل', [54, 55, 56]],
  ['السفر', [57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68]],
  ['الهم والكرب', [69, 70, 71, 72, 73, 74]],
  ['الاستغفار', [75, 76, 77, 78, 79, 80]],
  ['الرقية الشرعية', [0, 1, 81, 82]]
];

function adhState() {
  const s = LS.get('adh', null);
  if (!s || s.day !== todayKey()) return { day: todayKey(), c: {} };
  return s;
}

function renderAdhkar() {
  const sec = Math.min(Math.max(0, LS.get('adhSec', 0)), ADH_SECTIONS.length - 1);
  const [secName, idx] = ADH_SECTIONS[sec];
  const st = adhState();
  let left = 0, total = 0;
  idx.forEach(i => { const d = DATA.adhkar[i]; if (!d) return; total++; if ((st.c[i] == null ? (d.n || 1) : st.c[i]) > 0) left++; });
  let html = `<h1>الأذكار</h1><p class="sub">من حصن المسلم. اضغط على الذكر كل ما تقوله، والعدّاد بيتصفّر لوحده كل يوم.</p>`;
  html += `<div class="chips">${ADH_SECTIONS.map(([n], i) => `<button class="chip ${i === sec ? 'on' : ''}" data-sec="${i}">${n}</button>`).join('')}</div>`;
  html += `<div class="card flat" style="margin-top:10px"><div class="row"><div class="grow" style="font-weight:700">${secName}</div><div class="meta">باقي ${ar(left)} من ${ar(total)}</div></div></div>`;
  html += `<div class="adhkar">`;
  idx.forEach(i => {
    const d = DATA.adhkar[i];
    if (!d) return;
    const rem = st.c[i] == null ? (d.n || 1) : st.c[i];
    html += `<div class="item ${rem <= 0 ? 'done' : ''}" data-i="${i}">
      <div class="t">${d.t}</div>
      ${d.s ? `<div class="src">${d.s}</div>` : ''}
      <div class="n">${rem <= 0 ? 'تمّ ✓' : (rem === 1 ? 'باقي مرة واحدة' : 'باقي ' + ar(rem) + ' مرات')}</div>
    </div>`;
  });
  html += `</div><div class="card flat" style="margin-top:16px"><div class="meta">الأذكار من حصن المسلم. المصدر في «عن التطبيق».</div></div>`;
  view.innerHTML = html;
  view.querySelectorAll('[data-sec]').forEach(b => b.onclick = () => { LS.set('adhSec', +b.dataset.sec); renderAdhkar(); });
  view.querySelectorAll('.item').forEach(el => el.onclick = () => {
    const i = +el.dataset.i;
    const s2 = adhState();
    const cur = s2.c[i] == null ? (DATA.adhkar[i].n || 1) : s2.c[i];
    if (cur > 0) s2.c[i] = cur - 1;
    LS.set('adh', s2);
    renderAdhkar();
  });
}

let heading = null, qiblaListener = null;

function renderQibla() {
  const p = place();
  const q = qiblaBearing(p.lat, p.lng);
  const diff = heading == null ? null : ((q - heading + 540) % 360) - 180;
  const near = diff != null && Math.abs(diff) <= 3;
  view.innerHTML = `<h1>القبلة</h1>
    <p class="sub">${p.name} • اتجاه القبلة ${ar(Math.round(q))}° من الشمال.</p>
    <div class="card" style="text-align:center">
      ${dialSvg(diff == null ? q : diff, near, diff == null)}
      <div class="big" id="qstat" style="color:${near ? 'var(--acc)' : 'var(--txt)'};margin-top:10px">
        ${heading == null ? 'اتجاه القبلة من الشمال ' + ar(Math.round(q)) + '°' : (near ? 'أنت على القبلة' : 'لف الموبايل ' + (diff > 0 ? 'يمين' : 'شمال') + ' حوالي ' + ar(Math.abs(Math.round(diff))) + '°')}
      </div>
      <p class="meta" style="margin-top:8px">الإبرة بتتحرك لوحدها. لو مش بتتحرك، حرّك الموبايل على شكل ٨ مرة واحدة.</p>
      <button class="btn" id="qstart" style="margin-top:12px">${heading == null ? 'شغّل البوصلة' : 'إيقاف البوصلة'}</button>
    </div>
    <div class="card flat"><div class="meta">الحساب على الموبايل من غير إنترنت. لو البوصلة مش دقيقة، اتأكد من اتجاه القبلة من مسجد منطقتك أو من تطبيق الأندرويد.</div></div>`;

  $('#qstart').onclick = () => {
    if (qiblaListener) { stopQibla(); renderQibla(); return; }
    startQibla();
  };
}

function dialSvg(rot0, near, northUp) {
  const R = 120, cx = 140, cy = 140;
  let ticks = '';
  for (let a = 0; a < 360; a += 15) {
    const major = a % 90 === 0;
    const r1 = R - (major ? 12 : 6), r2 = R - 2;
    const x1 = cx + r1 * Math.sin(rad(a)), y1 = cy - r1 * Math.cos(rad(a));
    const x2 = cx + r2 * Math.sin(rad(a)), y2 = cy - r2 * Math.cos(rad(a));
    ticks += `<line x1="${x1.toFixed(1)}" y1="${y1.toFixed(1)}" x2="${x2.toFixed(1)}" y2="${y2.toFixed(1)}" stroke="var(--sub)" stroke-width="${major ? 2 : 1}" opacity="${major ? .8 : .45}"/>`;
  }
  const rot = rot0 || 0;
  const col = near ? 'var(--acc)' : 'var(--gold)';
  return `<svg class="dial" viewBox="0 0 280 280" role="img" aria-label="بوصلة القبلة">
    <circle cx="${cx}" cy="${cy}" r="${R}" fill="none" stroke="var(--stroke)" stroke-width="1.5"/>
    ${ticks}
    <polygon points="${cx - 7},${cy - R + 2} ${cx + 7},${cy - R + 2} ${cx},${cy - R + 16}" fill="var(--sub)"/>
    <g transform="rotate(${rot.toFixed(1)} ${cx} ${cy})" style="transition:transform .18s ease-out">
      <polygon points="${cx},${cy - R + 34} ${cx - 9},${cy + 16} ${cx + 9},${cy + 16}" fill="${col}"/>
      <circle cx="${cx}" cy="${cy}" r="9" fill="${col}"/>
      <rect x="${cx - 11}" y="${cy - R + 18}" width="22" height="18" rx="3" fill="${near ? 'var(--acc)' : 'var(--accd)'}"/>
      <rect x="${cx - 11}" y="${cy - R + 24}" width="22" height="4" fill="var(--gold)"/>
    </g>
  </svg>`;
}

function startQibla() {
  const onOrient = e => {
    let h = null;
    if (e.webkitCompassHeading != null) h = e.webkitCompassHeading;
    else if (e.alpha != null) h = 360 - e.alpha;
    if (h == null) return;
    heading = h;
    const p = place(), q = qiblaBearing(p.lat, p.lng);
    const diff = ((q - heading + 540) % 360) - 180;
    const near = Math.abs(diff) <= 3;
    const g = view.querySelector('.dial g');
    const stat = $('#qstat');
    if (g) g.setAttribute('transform', `rotate(${diff.toFixed(1)} 140 140)`);
    if (stat) {
      stat.textContent = near ? 'أنت على القبلة' : 'لف الموبايل ' + (diff > 0 ? 'يمين' : 'شمال') + ' حوالي ' + ar(Math.abs(Math.round(diff))) + '°';
      stat.style.color = near ? 'var(--acc)' : 'var(--txt)';
    }
  };
  const go = () => {
    window.addEventListener('deviceorientationabsolute', onOrient, true);
    window.addEventListener('deviceorientation', onOrient, true);
    qiblaListener = onOrient;
    toast('البوصلة شغّالة');
  };
  if (typeof DeviceOrientationEvent !== 'undefined' && typeof DeviceOrientationEvent.requestPermission === 'function') {
    DeviceOrientationEvent.requestPermission().then(r => { if (r === 'granted') go(); else toast('لازم تسمح بالوصول للحساسات'); }).catch(() => toast('مش قادر أشغّل البوصلة'));
  } else go();
}
function stopQibla() {
  if (!qiblaListener) return;
  window.removeEventListener('deviceorientationabsolute', qiblaListener, true);
  window.removeEventListener('deviceorientation', qiblaListener, true);
  qiblaListener = null; heading = null;
}

/* --------------------------------------------------------------- khatma */

function khatmaState() {
  return LS.get('khatma', null);
}
function todayKey() { const d = new Date(); return d.getFullYear() * 1000 + (Math.floor((d - new Date(d.getFullYear(), 0, 0)) / 86400000)); }
function daysLeft(k) { return Math.max(1, Math.ceil((k.end - Date.now()) / 86400000)); }
function portion(k) {
  const left = 604 - k.done;
  if (left <= 0) return 0;
  return Math.ceil(left / daysLeft(k));
}

function renderKhatma() {
  const k = khatmaState();
  if (!k) {
    view.innerHTML = `<h1>الختمة</h1>
      <p class="sub">اختار مدة، والتطبيق هيقسّم لك الورد على الأيام. مفيش سلاسل ولا لوم لو فاتك يوم.</p>
      <h2>اختار المدة</h2>
      <div class="chips">
        ${[30, 60, 90].map(d => `<button class="chip" data-d="${d}">${ar(d)} يوم</button>`).join('')}
      </div>
      <div class="card flat" style="margin-top:16px"><div class="meta">التقدم محفوظ على جهازك بس، من غير حساب ولا إنترنت.</div></div>`;
    view.querySelectorAll('.chip').forEach(b => b.onclick = () => {
      const days = +b.dataset.d;
      LS.set('khatma', { end: Date.now() + (days - 1) * 86400000, done: 0, day: 0 });
      renderKhatma();
    });
    return;
  }
  const done = Math.min(604, k.done), left = 604 - done, portionToday = portion(k), fin = left <= 0;
  const marked = k.day === todayKey();
  view.innerHTML = `<h1>الختمة</h1>
    <p class="sub">${fin ? 'ربنا يتقبّل.' : 'خطة هادية، من غير ضغط.'}</p>
    <div class="card">
      <div class="big" style="font-size:20px">${fin ? 'خلّصت الختمة' : 'باقي ' + ar(left) + ' صفحة في ' + ar(daysLeft(k)) + ' يوم'}</div>
      <div class="bar"><i style="width:${(done / 604 * 100).toFixed(1)}%"></i></div>
      <div class="meta">خلصت ${ar(done)} من ${ar(604)} صفحة</div>
    </div>
    ${fin ? '' : `<div class="card">
      <div style="font-size:16px;font-weight:700">ورد النهاردة</div>
      <div class="meta" style="margin:6px 0 12px">${ar(portionToday)} صفحة، من صفحة ${ar(done + 1)} لصفحة ${ar(Math.min(604, done + portionToday))}</div>
      <button class="btn primary" id="mark" ${marked ? 'disabled' : ''}>${marked ? 'خلصت ورد النهاردة ✓' : 'خلصت ورد النهاردة'}</button>
      <button class="btn" id="read" style="margin-top:8px">افتح المصحف واقرأ</button>
    </div>`}
    <div class="card flat"><div class="meta">تذكير الختمة اليومي موجود في تطبيق الأندرويد؛ نسخة الويب بتحفظ تقدمك على جهازك بس.</div></div>
    <div style="text-align:center;margin-top:18px"><button class="btn small" id="reset" style="color:var(--sub)">ابدأ ختمة جديدة</button></div>`;

  const mark = $('#mark');
  if (mark) mark.onclick = () => {
    const k2 = khatmaState();
    k2.done = Math.min(604, k2.done + portionToday);
    k2.day = todayKey();
    LS.set('khatma', k2);
    renderKhatma();
  };
  const rd = $('#read');
  if (rd) rd.onclick = () => { LS.set('page', Math.min(604, done + 1)); route('mushaf'); };
  $('#reset').onclick = () => {
    if (confirm('نبدأ ختمة جديدة من الأول؟')) { LS.set('khatma', null); renderKhatma(); }
  };
}

/* --------------------------------------------------------------- prayer */

let prayerTimer = null;

function renderPrayer() {
  const st = settings(), p = place();
  const t = dayTimes(0);
  const nx = nextPrayer();
  view.innerHTML = `<h1>مواقيت الصلاة</h1>
    <p class="sub">بتتحسب على جهازك من غير إنترنت.</p>
    <div class="card" style="background:var(--acc);color:var(--onacc);text-align:center;border:0">
      <div style="font-size:13px;opacity:.85">الصلاة الجاية</div>
      <div class="big" style="color:#fff">${nx ? NAMES[nx.i] : '-'}</div>
      <div class="big" id="cd" style="color:var(--gold);font-size:26px">--:--:--</div>
      <div style="font-size:14px;opacity:.9">${nx ? fmtTime(nx.at) : ''}</div>
    </div>
    <div class="card">
      ${NAMES.map((n, i) => `<div class="row" style="padding:9px 0;${i === 1 ? 'opacity:.6' : ''}">
        <div class="grow">${n}</div>
        <div style="min-width:74px;text-align:left;font-weight:${nx && nx.i === i ? 700 : 400}">${t[i] ? fmtTime(t[i]) : '-'}</div>
      </div>`).join('')}
    </div>
    ${salahCardHtml()}
    <h2>المكان</h2>
    <div class="card">
      <select class="sel" id="city">
        <option value="gps" ${st.city === 'gps' ? 'selected' : ''}>موقعي (GPS)</option>
        ${CITIES.map((c, i) => `<option value="${i}" ${st.city === i ? 'selected' : ''}>${c[0]}</option>`).join('')}
      </select>
      <div class="meta" style="margin-top:8px">${p.name}</div>
    </div>
    <h2>طريقة الحساب</h2>
    <div class="card">
      <select class="sel" id="method">${METHODS.map((m, i) => `<option value="${i}" ${st.method === i ? 'selected' : ''}>${m.n}</option>`).join('')}</select>
      <div class="row" style="margin-top:12px"><div class="grow" style="font-size:14px">العصر على مذهب الحنفي (ظل مثلين)</div>
        <input type="checkbox" id="hanafi" ${st.hanafi ? 'checked' : ''} style="width:22px;height:22px"></div>
    </div>
    <h2>القبلة</h2>
    <div class="card">
      <div class="meta">اتجاه القبلة من مكانك، بالبوصلة.</div>
      <button class="btn primary" id="qGo" style="margin-top:10px">افتح بوصلة القبلة</button>
    </div>
    <h2>تعديل بالدقايق</h2>
    <div class="card">
      ${NAMES.map((n, i) => `<div class="row" style="padding:6px 0">
        <div class="grow">${n}</div>
        <button class="btn small" data-adj="${i}" data-v="-1">−</button>
        <div style="min-width:44px;text-align:center">${ar(st.adj[i] || 0)}</div>
        <button class="btn small" data-adj="${i}" data-v="1">+</button>
      </div>`).join('')}
    </div>
    ${salahBlockHtml()}
    ${(typeof salahOn === 'function' && salahOn()) ? focusCardHtml() : ''}`;

  bindSalahBlock();
  $('#city').onchange = e => {
    const v = e.target.value;
    if (v === 'gps') {
      if (!navigator.geolocation) { toast('جهازك مش بيدعم تحديد الموقع'); return; }
      navigator.geolocation.getCurrentPosition(pos => {
        LS.set('gps', [pos.coords.latitude, pos.coords.longitude]);
        LS.set('city', 'gps'); renderPrayer();
      }, () => toast('مش قادر أجيب موقعك'), { timeout: 12000 });
    } else { LS.set('city', +v); renderPrayer(); }
  };
  $('#qGo').onclick = () => { renderQibla(); window.scrollTo(0, 0); };
  $('#method').onchange = e => { LS.set('method', +e.target.value); renderPrayer(); };
  $('#hanafi').onchange = e => { LS.set('hanafi', e.target.checked); renderPrayer(); };
  view.querySelectorAll('[data-adj]').forEach(b => b.onclick = () => {
    const st2 = settings(); const i = +b.dataset.adj;
    st2.adj[i] = (st2.adj[i] || 0) + (+b.dataset.v);
    LS.set('adj', st2.adj); renderPrayer();
  });
  tickCountdown();
  clearInterval(prayerTimer);
  prayerTimer = setInterval(tickCountdown, 1000);
}

function tickCountdown() {
  const el = $('#cd');
  if (!el) { clearInterval(prayerTimer); return; }
  const nx = nextPrayer();
  if (!nx) { el.textContent = '--:--:--'; return; }
  let s = Math.max(0, Math.floor((nx.at - Date.now()) / 1000));
  el.textContent = ar(pad(Math.floor(s / 3600)) + ':' + pad(Math.floor((s % 3600) / 60)) + ':' + pad(s % 60));
}

/* --------------------------------------------------------------- banner */

function updateBanner() {
  const b = $('#banner');
  if (!b) return;
  const nx = nextPrayer();
  if (!nx) { b.hidden = true; return; }
  let s = Math.max(0, Math.floor((nx.at - Date.now()) / 1000));
  const left = ar(pad(Math.floor(s / 3600)) + ':' + pad(Math.floor((s % 3600) / 60)) + ':' + pad(s % 60));
  b.hidden = false;
  b.textContent = 'الصلاة الجاية: ' + NAMES[nx.i] + '  ' + fmtTime(nx.at) + '  •  باقي ' + left;
}

/* ----------------------------------------------------------------- menu */

function openMenu() {
  sheet(`<h3>نور الجنيدي</h3>
    <p class="sub">نسخة الويب من تطبيق نور الجنيدي: مصحف، أذكار، قبلة، ختمة، ومواقيت. كل حاجة بتشتغل من غير حساب ومن غير إنترنت بعد أول فتحة.</p>
    <button class="btn" id="mAbout">عن التطبيق والمصادر</button>
    <button class="btn" id="mPriv" style="margin-top:8px">الخصوصية والشروط</button>
    <button class="btn" id="mWa" style="margin-top:8px">تواصل معنا على واتساب</button>
    <p class="lic" style="margin-top:14px">نص القرآن برسم المصحف العثماني، والتفسير الميسر من مجمع الملك فهد، والأذكار من حصن المسلم.</p>`);
  $('#mAbout').onclick = () => {
    sheet(`<h3>عن عبدالله الجنيدي</h3>
    <div class="tx">مالك ومشرف تطبيق «نور الجنيدي» ومنصة الجنيدي التعليمية، المتخصصة في تدريس اللغة العربية: النحو والصرف والبلاغة والأدب والنصوص والتعبير والقراءة، وبرامج التأسيس لطلاب مصر في المراحل الابتدائية والإعدادية والثانوية.</div>
    <h3 style="margin-top:16px">المصادر</h3>
    <div class="tx" style="font-size:13px">• نص القرآن: مشروع Tanzil، رسم عثماني.
• التفسير الميسر: مجمع الملك فهد لطباعة المصحف الشريف.
• الأذكار: مشروع rn0x/Adhkar-json، من حصن المسلم.
• الأحاديث: fawazahmed0/hadith-api.
• الخطوط: Noto Naskh Arabic وAmiri Quran، برخصة SIL Open Font License 1.1.
• تقسيم الصفحات والأحزاب: مطابق لتقسيم مصحف المدينة.</div>
    <button class="btn" id="mSite" style="margin-top:16px">زيارة منصة الجنيدي التعليمية</button>`);
    $('#mSite').onclick = () => { location.href = 'https://elgonady.com'; };
  };
  $('#mPriv').onclick = async () => {
    let md = '';
    try { md = await fetch('data/privacy.md').then(r => r.text()); } catch (e) { }
    sheet(`<h3>الخصوصية والشروط</h3><div class="tx" style="font-size:14px">${md.replace(/^# .*$/m, '').replace(/^## (.*)$/gm, '\n$1\n').replace(/^- (.*)$/gm, '• $1').trim()}</div>`);
  };
  $('#mWa').onclick = () => location.href = 'https://wa.me/201507952002';
}

/* ----------------------------------------------------------------- boot */

async function boot() {
  document.querySelectorAll('#tabs button').forEach(b => b.onclick = () => route(b.dataset.tab));
  $('#menuBtn').onclick = openMenu;
  view.innerHTML = `<div class="card" style="text-align:center"><div class="big">نور الجنيدي</div><p class="sub" style="margin-top:8px">بيفتح...</p></div>`;
  try {
    await loadCore();
  } catch (e) {
    view.innerHTML = `<div class="card"><div class="big" style="font-size:20px">مش قادر أحمّل البيانات</div><p class="sub" style="margin-top:8px">افتح الصفحة مرة واحدة والنت شغّال، وبعد كده هتشتغل من غير إنترنت.</p></div>`;
    return;
  }
  try { document.documentElement.dataset.theme = LS.get('theme', 'auto'); } catch (e) { }
  applyFontSize();
  applyFont();
  const want = (location.hash || '').replace('#', '');
  route(TABS.includes(want) ? want : 'home');
  setInterval(updateBanner, 1000);
  updateBanner();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => { });
}

boot();

/* ------------------------------------------------------------------ home */

const TILES = [
  ['mushaf', 'المصحف', '٦٠٤ صفحات وتفسير'],
  ['adhkar', 'الأذكار', 'صباح ومساء بعدّاد'],
  ['tasbeeh', 'السبحة', 'عدّاد التسبيح'],
  ['prayer', 'الصلاة والقبلة', 'المواقيت والأذان'],
  ['salawat', 'الصلاة على النبي', 'صيغ وعدّاد لكل صيغة'],
  ['salah', 'بعد الصلاة', 'أذكار بعد كل صلاة'],
  ['khatma', 'الختمة', 'وردك اليومي'],
  ['wall', 'الخلفيات', 'آية على شاشتك']
];

function ayahOfDay() {
  if (!DATA.ayat || !DATA.ayat.length) return null;
  const off = -new Date().getTimezoneOffset() * 60000;
  const day = Math.floor((Date.now() + off) / 86400000);
  return DATA.ayat[day % DATA.ayat.length];
}
function findIndex(n, a) {
  for (let i = 0; i < DATA.quran.length; i++) if (DATA.quran[i].n === n && DATA.quran[i].a === a) return i;
  return -1;
}
function openAyah(n, a) {
  const i = findIndex(n, a);
  if (i < 0) return;
  LS.set('page', pageOf(i));
  route('mushaf');
  openTafsir(i);
}

function renderHome() {
  const day = ayahOfDay();
  const lp = LS.get('page', 0);
  let h = `<h1>نور الجنيدي</h1><p class="sub">القرآن والأذكار والصلاة، في مكان واحد</p>`;
  h += `<div class="card flat row tap" id="hSearch"><div class="grow" style="color:var(--sub);font-size:14px">دوّر على آية أو كلمة</div><span class="btn small primary">بحث</span></div>`;
  if (day) {
    h += `<h2>آية اليوم</h2><div class="card tap" id="hDay"><div class="ayahDay">${esc(day.t)}</div>
      <div class="meta" style="color:var(--acc);font-weight:700;margin-top:10px">سورة ${esc(day.s)}، آية ${ar(day.a)}</div></div>`;
  }
  if (lp > 0) {
    h += `<div class="card flat row tap" id="hResume"><div class="grow"><div style="font-weight:700;font-size:14px">كمّل من حيث وقفت</div>
      <div class="meta">صفحة ${ar(lp)}</div></div><span class="btn small primary">افتح</span></div>`;
  }
  h += `<h2>الأقسام</h2><div class="grid">` + TILES.map(t =>
    `<div class="tile" data-go="${t[0]}"><div class="l">${t[1]}</div><div class="h">${t[2]}</div></div>`).join('') + `</div>`;
  h += `<p class="lic" style="margin-top:18px">عايز آية على شاشتك؟ من قائمة المتصفح اختار «إضافة إلى الشاشة الرئيسية»، والتطبيق بيشتغل من غير إنترنت.</p>`;
  view.innerHTML = h;
  $('#hSearch').onclick = openSearch;
  if (day) $('#hDay').onclick = () => openAyah(day.n, day.a);
  if (lp > 0) $('#hResume').onclick = () => route('mushaf');
  view.querySelectorAll('[data-go]').forEach(el => el.onclick = () => route(el.dataset.go));
}

/* ---------------------------------------------------------------- search */

function norm(s) {
  return String(s).replace(/[\u064B-\u0652\u0670\u0640\u06D6-\u06ED]/g, '')
    .replace(/[أإآٱ]/g, 'ا').replace(/ى/g, 'ي').replace(/ة/g, 'ه').replace(/\s+/g, ' ').trim();
}
function openSearch() {
  sheet(`<h3>بحث في القرآن</h3>
    <input id="sq" class="sel" placeholder="اكتب كلمة أو جزء من آية" autocomplete="off">
    <div id="sr" style="margin-top:12px"><div class="meta">اكتب حرفين على الأقل.</div></div>`);
  const inp = $('#sq');
  if (inp) { try { inp.focus(); } catch (e) { } }
  let t = null;
  inp.oninput = () => { clearTimeout(t); t = setTimeout(() => runSearch(inp.value), 180); };
}
function runSearch(q) {
  const box = $('#sr');
  if (!box) return;
  const nq = norm(q);
  if (nq.length < 2) { box.innerHTML = `<div class="meta">اكتب حرفين على الأقل.</div>`; return; }
  const hits = [];
  for (let i = 0; i < DATA.quran.length && hits.length < 80; i++) if (norm(DATA.quran[i].t).includes(nq)) hits.push(i);
  if (!hits.length) { box.innerHTML = `<div class="meta">مفيش نتايج للكلمة دي. جرّب كلمة تانية.</div>`; return; }
  box.innerHTML = hits.map(i => {
    const a = DATA.quran[i];
    return `<div class="tap" data-i="${i}" style="background:var(--card);border:1px solid var(--stroke);border-radius:18px;padding:12px;margin:8px 0">
      <div style="font-family:quran,serif;font-size:19px;line-height:1.8">${esc(a.t)}</div>
      <div class="meta" style="margin-top:6px;color:var(--acc);font-weight:700">سورة ${esc(DATA.surahNames[a.n - 1])}، آية ${ar(a.a)}</div></div>`;
  }).join('') + (hits.length >= 80 ? `<div class="meta">ظهر أول ٨٠ نتيجة، قرّب البحث أكتر.</div>` : '');
  box.querySelectorAll('[data-i]').forEach(el => el.onclick = () => {
    const a = DATA.quran[+el.dataset.i];
    closeSheet();
    openAyah(a.n, a.a);
  });
}

/* ----------------------------------------------------------------- ayat */

const CATS = ['سكينة', 'رزق', 'صبر', 'توكل', 'استغفار', 'شكر', 'دعاء', 'فرج', 'نور وهداية', 'رحمة'];
const catsOf = a => a.cats || a.c || [];

function renderAyat() {
  const favs = LS.get('favs', []);
  const cat = LS.get('ayCat', '');
  let list = (DATA.ayat || []).filter(a => !cat || catsOf(a).includes(cat));
  const favList = (DATA.ayat || []).filter(a => favs.includes(a.n + ':' + a.a));
  let h = `<h1>الآيات</h1><p class="sub">دوّر على آية بكلمة، أو اختار موضوع، أو ارجع لمفضلتك.</p>`;
  h += `<div class="card flat row"><input id="aq" class="sel grow" placeholder="دوّر على آية أو كلمة"><button class="btn small primary" id="aqb">بحث</button></div>`;
  h += `<h2>مفضلتي</h2>`;
  if (!favList.length) h += `<div class="card flat"><div style="font-weight:700;font-size:14px">لسه مفيش آيات محفوظة</div>
    <div class="meta" style="margin-top:6px">اضغط على النجمة في أي آية تحت، وهتلاقيها هنا في أي وقت.</div></div>`;
  else h += favList.map(a => ayahCard(a, true)).join('');
  h += `<h2>تصفّح حسب الموضوع</h2><div class="chips"><button class="chip ${cat === '' ? 'on' : ''}" data-cat="">الكل</button>` +
    CATS.map(c => `<button class="chip ${cat === c ? 'on' : ''}" data-cat="${c}">${c}</button>`).join('') + `</div>`;
  h += `<div id="alist">` + list.slice(0, 40).map(a => ayahCard(a, favs.includes(a.n + ':' + a.a))).join('') + `</div>`;
  if (list.length > 40) h += `<div class="meta" style="margin-top:10px">ظهر أول ٤٠ آية من ${ar(list.length)}. اختار موضوع تاني أو استخدم البحث.</div>`;
  view.innerHTML = h;
  $('#aqb').onclick = () => openSearch();
  $('#aq').onkeydown = e => { if (e.key === 'Enter') openSearch(); };
  view.querySelectorAll('[data-cat]').forEach(b => b.onclick = () => { LS.set('ayCat', b.dataset.cat); renderAyat(); });
  view.querySelectorAll('[data-fav]').forEach(b => b.onclick = ev => {
    ev.stopPropagation();
    const k = b.dataset.fav;
    let f = LS.get('favs', []);
    f = f.includes(k) ? f.filter(x => x !== k) : f.concat([k]);
    LS.set('favs', f);
    renderAyat();
    toast(f.includes(k) ? 'اتحفظت في مفضلتك' : 'اتشالت من مفضلتك');
  });
  view.querySelectorAll('[data-ayah]').forEach(el => el.onclick = () => {
    const [n, a] = el.dataset.ayah.split(':').map(Number);
    openAyah(n, a);
  });
}

function ayahCard(a, on) {
  const key = a.n + ':' + a.a;
  return `<div class="card" data-ayah="${key}" style="cursor:pointer">
    <div style="font-family:quran,serif;font-size:19px;line-height:1.85">${esc(a.t)}</div>
    <div class="row" style="margin-top:10px">
      <div class="grow meta" style="color:var(--acc);font-weight:700">سورة ${esc(a.s)}، آية ${ar(a.a)}</div>
      <button class="fav" data-fav="${key}" aria-label="مفضلة">${on ? '★' : '☆'}</button>
    </div></div>`;
}

/* --------------------------------------------------------------- tasbeeh */

const TASBEEH_WORDS = [
  ['سبحان الله', 'سُبْحَانَ اللَّهِ'],
  ['الحمد لله', 'الْحَمْدُ لِلَّهِ'],
  ['الله أكبر', 'اللَّهُ أَكْبَرُ'],
  ['لا إله إلا الله', 'لَا إِلَهَ إِلَّا اللَّهُ'],
  ['أستغفر الله', 'أَسْتَغْفِرُ اللَّهَ'],
  ['الصلاة على النبي', 'اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ'],
  ['لا حول ولا قوة', 'لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ']
];
const TB_TARGETS = [[33, '٣٣'], [99, '٩٩'], [100, '١٠٠'], [1000, '١٠٠٠'], [0, 'بدون حد']];

function renderTasbeeh() {
  const st = LS.get('tasbeeh', {});
  const w = Math.min(Math.max(0, st.w || 0), TASBEEH_WORDS.length - 1);
  const n = st.n || 0, target = st.target == null ? 33 : st.target, total = st.total || 0;
  const done = target > 0 && n >= target;
  view.innerHTML = `<h1>السبحة</h1><p class="sub">اضغط في أي مكان في الدايرة، والعدد بيتحفظ لوحده.</p>
    <div class="chips">${TASBEEH_WORDS.map(([l], i) => `<button class="chip ${w === i ? 'on' : ''}" data-w="${i}">${l}</button>`).join('')}</div>
    <div class="card tap" id="tapArea" style="text-align:center;margin-top:12px">
      <div class="meta">${done ? 'خلصت الورد، تقبّل الله' : (target > 0 ? 'باقي ' + ar(Math.max(0, target - n)) + ' من ' + ar(target) : 'من غير حد')}</div>
      <div class="counter">${n ? ar(n) : '<span class="counterHint">اضغط للعدّ</span>'}</div>
      <div class="meta">${TASBEEH_WORDS[w][1]}</div>
    </div>
    <div class="chips" style="margin-top:14px">
      ${TB_TARGETS.map(([t, l]) => `<button class="chip ${target === t ? 'on' : ''}" data-t="${t}">${l}</button>`).join('')}
    </div>
    <button class="btn" id="reset" style="margin-top:14px">ابدأ من جديد</button>
    <div class="card flat" style="margin-top:16px"><div class="row"><div class="grow meta">المجموع الكلي</div><div style="font-weight:700">${ar(total)}</div></div></div>`;
  $('#tapArea').onclick = () => {
    const s2 = LS.get('tasbeeh', {});
    s2.n = (s2.n || 0) + 1;
    s2.total = (s2.total || 0) + 1;
    if (s2.w == null) s2.w = 0;
    if (s2.target == null) s2.target = 33;
    LS.set('tasbeeh', s2);
    if (navigator.vibrate) { try { navigator.vibrate(12); } catch (e) { } }
    renderTasbeeh();
  };
  view.querySelectorAll('[data-w]').forEach(b => b.onclick = () => {
    const s2 = LS.get('tasbeeh', {});
    s2.w = +b.dataset.w;
    if (s2.target == null) s2.target = 33;
    LS.set('tasbeeh', s2);
    renderTasbeeh();
  });
  view.querySelectorAll('[data-t]').forEach(b => b.onclick = () => {
    const s2 = LS.get('tasbeeh', {});
    s2.n = 0; s2.target = +b.dataset.t;
    if (s2.w == null) s2.w = 0;
    LS.set('tasbeeh', s2);
    renderTasbeeh();
  });
  $('#reset').onclick = () => {
    const s2 = LS.get('tasbeeh', {});
    s2.n = 0;
    if (s2.target == null) s2.target = 33;
    if (s2.w == null) s2.w = 0;
    LS.set('tasbeeh', s2);
    renderTasbeeh(); toast('بدأنا من جديد');
  };
}

let wallAyah = null;
function renderWall() {
  const th = LS.get('theme', 'auto');
  const fs = LS.get('fontSize', 'mid');
  const mfont = LS.get('mfont', 'quran');
  if (!wallAyah) wallAyah = ayahOfDay();
  view.innerHTML = `<h1>الخلفيات والإعدادات</h1><p class="sub">اعمل خلفية بآية تنزّلها على موبايلك، وظبط شكل التطبيق.</p>
    <h2>تعلّم الصلاة</h2>
    <div class="card">
      <div class="row"><div class="grow"><b>نصوص الصلاة والوضوء</b>
        <div class="meta">٢٢ نص بمصادرهم، بانتظار مراجعة شرعية قبل النشر للمستخدمين.</div></div></div>
      <div class="meta" style="margin-top:8px;line-height:1.6">الشاشة مش منشورة للمستخدمين. دي معاينة للمراجعة فقط، وكل نص معاه مصدره ورابطه.</div>
      <a class="btn" style="margin-top:10px;display:block;text-align:center;text-decoration:none" href="learn-preview.html" target="_blank" rel="noopener">افتح معاينة النصوص للمراجعة</a>
    </div>
    <h2>خلفية بآية</h2>
    <div class="card">
      <canvas id="wc" class="wallPrev" width="1080" height="1920" style="height:auto"></canvas>
      <div class="row" style="margin-top:12px">
        <button class="btn small" id="wNew">آية تانية</button>
        <button class="btn small primary grow" id="wDl">نزّل الصورة</button>
      </div>
      <div class="meta" style="margin-top:8px">الصورة بتنزل على جهازك بحجم شاشة الموبايل.</div>
    </div>
    <h2>الشكل</h2>
    <div class="card">
      <div class="chips">${[['auto', 'زي الموبايل'], ['light', 'فاتح'], ['dark', 'غامق']].map(([k, l]) =>
        `<button class="chip ${th === k ? 'on' : ''}" data-th="${k}">${l}</button>`).join('')}</div>
      <div class="meta" style="margin-top:10px">حجم خط المصحف</div>
      <div class="chips">${[['small', 'صغير'], ['mid', 'وسط'], ['big', 'كبير']].map(([k, l]) =>
        `<button class="chip ${fs === k ? 'on' : ''}" data-fs="${k}">${l}</button>`).join('')}</div>
      <div class="meta" style="margin-top:14px">خط المصحف</div>
      <div class="chips">${MFONTS.map(([k, l]) =>
        `<button class="chip ${mfont === k ? 'on' : ''}" data-mf="${k}">${l}</button>`).join('')}</div>
    </div>
    <h2>بياناتي</h2>
    <div class="card">
      <div class="meta">كل حاجة محفوظة على جهازك بس: آخر صفحة، المفضلة، عدّاد الأذكار والسبحة.</div>
      <button class="btn" id="wipe" style="margin-top:12px">امسح كل البيانات</button>
    </div>`;
  $('#wNew').onclick = () => { const l = DATA.ayat || []; wallAyah = l[Math.floor(Math.random() * l.length)] || wallAyah; drawWall(); };
  $('#wDl').onclick = () => {
    try {
      const a = document.createElement('a');
      a.download = 'nur-ayah.png';
      a.href = $('#wc').toDataURL('image/png');
      a.click();
      toast('الصورة نزلت');
    } catch (e) { toast('مش قادر أنزّل الصورة، جرّب من متصفح تاني'); }
  };
  view.querySelectorAll('[data-th]').forEach(b => b.onclick = () => {
    LS.set('theme', b.dataset.th);
    document.documentElement.dataset.theme = b.dataset.th;
    renderWall();
  });
  view.querySelectorAll('[data-fs]').forEach(b => b.onclick = () => { LS.set('fontSize', b.dataset.fs); applyFontSize(); renderWall(); });
  view.querySelectorAll('[data-mf]').forEach(b => b.onclick = () => { LS.set('mfont', b.dataset.mf); applyFont(); renderWall(); });
  $('#wipe').onclick = () => {
    try {
      Object.keys(localStorage).filter(k => k.indexOf('nur_') === 0).forEach(k => localStorage.removeItem(k));
    } catch (e) { }
    document.documentElement.dataset.theme = 'auto';
    applyFontSize(); applyFont();
    toast('اتمسحت'); route('home');
  };
  drawWall();
}

async function drawWall() {
  const c = $('#wc');
  if (!c || !wallAyah) return;
  const g = c.getContext('2d');
  const W = c.width, H = c.height;
  const dark = document.documentElement.dataset.theme === 'dark' ||
    (document.documentElement.dataset.theme !== 'light' && matchMedia('(prefers-color-scheme: dark)').matches);
  const bg1 = dark ? '#07201A' : '#F4FBF7', bg2 = dark ? '#061410' : '#E4F4EC';
  const grd = g.createLinearGradient(0, 0, 0, H);
  grd.addColorStop(0, bg1); grd.addColorStop(1, bg2);
  g.fillStyle = grd; g.fillRect(0, 0, W, H);
  try { await document.fonts.load('40px naskh'); await document.fonts.load('40px quran'); } catch (e) { }
  const ink = dark ? '#E9F5EF' : '#0F2A20', acc = dark ? '#34D399' : '#0B7A48';
  // wrap the ayah
  g.textAlign = 'center'; g.direction = 'rtl';
  let size = 46;
  const maxW = W - 160;
  const words = String(wallAyah.t).split(' ');
  let lines = [];
  for (let guard = 0; guard < 40; guard++) {
    g.font = `${size}px quran, naskh, serif`;
    lines = []; let cur = '';
    for (const w of words) {
      const t = (cur ? cur + ' ' : '') + w;
      if (g.measureText(t).width <= maxW || !cur) cur = t;
      else { lines.push(cur); cur = w; }
    }
    if (cur) lines.push(cur);
    if (lines.length * size * 1.9 <= H * 0.62 || size <= 26) break;
    size -= 2;
  }
  const lh = size * 1.9;
  let y = H / 2 - (lines.length * lh) / 2 + lh * 0.7;
  g.fillStyle = ink;
  g.font = `${size}px quran, naskh, serif`;
  for (const ln of lines) { g.fillText(ln, W / 2, y); y += lh; }
  g.fillStyle = acc;
  g.font = '34px naskh, serif';
  g.fillText(`سورة ${wallAyah.s}، آية ${ar(wallAyah.a)}`, W / 2, y + 40);
  // quiet signature, bottom corner, away from the text
  g.fillStyle = dark ? 'rgba(233,239,228,.55)' : 'rgba(31,43,27,.45)';
  g.font = '26px naskh, serif';
  g.textAlign = 'left';
  g.fillText('نور الجنيدي', 40, H - 46);
}

function applyFontSize() {
  const fs = LS.get('fontSize', 'mid');
  const size = fs === 'small' ? 20 : fs === 'big' ? 27 : 23;
  document.documentElement.style.setProperty('--qfs', size + 'px');
  document.querySelectorAll('.ayah').forEach(el => el.style.fontSize = size + 'px');
}

/* ----------------------------------------------------------- about/support */

function renderAbout() {
  view.innerHTML = `<h1>عن التطبيق</h1>
    <p class="sub">نور الجنيدي ${APP_VER} — نسخة الويب.</p>
    <div class="card">
      <div style="font-weight:700">إيه اللي في التطبيق</div>
      <div class="meta" style="margin-top:8px;line-height:1.9">
        مصحف كامل ٦٠٤ صفحات بتفسير ميسر، أذكار بعدّاد وأقسام، سبحة بعدّة أذكار، الصلاة على النبي ﷺ بعدّاد لكل صيغة، أذكار بعد كل صلاة، مواقيت صلاة وقبلة، ختمة، وخلفيات بآيات.
        كل ده من غير حساب، ومن غير اشتراك، ومن غير إنترنت بعد أول فتحة.
      </div>
    </div>
    <h2>عن عبدالله الجنيدي</h2>
    <div class="card"><div style="line-height:1.9">مالك ومشرف تطبيق «نور الجنيدي» ومنصة الجنيدي التعليمية، المتخصصة في تدريس اللغة العربية: النحو والصرف والبلاغة والأدب والنصوص والتعبير والقراءة، وبرامج التأسيس لطلاب مصر في المراحل الابتدائية والإعدادية والثانوية.</div></div>
    <h2>المصادر</h2>
    <div class="card"><div class="lic" style="line-height:2">
      • نص القرآن: مشروع Tanzil، رسم عثماني.<br>
      • التفسير الميسر: مجمع الملك فهد لطباعة المصحف الشريف.<br>
      • الأذكار: مشروع rn0x/Adhkar-json، من حصن المسلم.<br>
      • الأحاديث: fawazahmed0/hadith-api.<br>
      • الخطوط: Noto Naskh Arabic، Amiri، Amiri Quran، Aref Ruqaa، Reem Kufi — برخصة SIL Open Font License 1.1.<br>
      • الصلاة على النبي ﷺ وأذكار الصلاة: حصن المسلم (سعيد بن علي بن وهف القحطاني).<br>
      • تقسيم الصفحات والأحزاب: مطابق لتقسيم مصحف المدينة.
    </div></div>
    <button class="btn" id="aSit" style="margin-top:16px">زيارة منصة الجنيدي التعليمية</button>`;
  $('#aSit').onclick = () => { location.href = 'https://elgonady.com'; };
}

function openSupport() {
  sheet(`<h3>ادعم التطبيق</h3>
    <p class="sub">التطبيق مجاني بالكامل وكل حاجة فيه مفتوحة. لو حابب تدعمه، ده اختياري تماماً ومش بيأثر على أي حاجة فيه.</p>
    <button class="btn primary" id="sWa">تواصل على واتساب</button>
    <button class="btn" id="sTel" style="margin-top:8px">اتصل: ٠١٥٠٧٩٥٢٠٠٢</button>
    <p class="lic" style="margin-top:14px">شكراً إنك بتستخدم التطبيق. أي ملاحظة بتفرق.</p>`);
  $('#sWa').onclick = () => { location.href = 'https://wa.me/201507952002'; };
  $('#sTel').onclick = () => { location.href = 'tel:+201507952002'; };
}

/* --------------------------------------------------------------- salawat */

const SLW_TARGETS = [[10, '١٠'], [100, '١٠٠'], [1000, '١٠٠٠'], [0, 'بدون حد']];

function slwState() {
  const s = LS.get('slw', null) || {};
  return { c: s.c || {}, g: s.g == null ? 10 : s.g };
}

function renderSalawat() {
  const d = DATA.salawat || { forms: [], fadl: [] };
  const forms = d.forms || [];
  const st = slwState();
  const total = forms.reduce((n, _, i) => n + (st.c[i] || 0), 0);
  let h = `<h1>الصلاة على النبي ﷺ</h1>
    <p class="sub">اختار الصيغة، وكل ما تصلي على النبي اضغط عليها. العدّاد بيتحفظ لوحده.</p>
    <div class="card flat"><div class="meta">هدف العدّاد</div>
      <div class="chips">${SLW_TARGETS.map(([v, l]) => `<button class="chip ${st.g === v ? 'on' : ''}" data-g="${v}">${l}</button>`).join('')}</div>
    </div>
    <h2>الصيغ</h2>`;
  forms.forEach((f, i) => {
    const c = st.c[i] || 0;
    h += `<div class="card" data-form="${i}" style="cursor:pointer">
      <div style="font-weight:700;font-size:15px;color:var(--acc)">${esc(f.title || '')}</div>
      <div class="slwT">${esc(f.text || '')}</div>
      <div class="row" style="margin-top:12px">
        <div class="grow"><span class="pillCount">${ar(c)}</span>${st.g > 0 ? ` <span class="meta">من ${ar(st.g)}</span>` : ''}${st.g > 0 && c >= st.g ? ' <span class="meta" style="color:var(--acc);font-weight:700">تمّ ✓</span>' : ''}</div>
        <button class="btn small" data-reset="${i}">تصفير</button>
      </div>
    </div>`;
  });
  h += `<div class="card"><div class="row"><div class="grow" style="font-weight:700">المجموع الكلي</div><div class="big" style="font-size:22px">${ar(total)}</div></div></div>`;
  if ((d.fadl || []).length) {
    h += `<h2>فضلها</h2><div class="card"><div class="lic" style="line-height:2">${d.fadl.map(x => '• ' + esc(x)).join('<br>')}</div></div>`;
  }
  h += `<p class="lic" style="margin-top:12px">${esc(d.source || 'حصن المسلم.')}</p>`;
  view.innerHTML = h;
  view.querySelectorAll('[data-g]').forEach(b => b.onclick = () => { const s2 = slwState(); s2.g = +b.dataset.g; LS.set('slw', s2); renderSalawat(); });
  view.querySelectorAll('[data-reset]').forEach(b => b.onclick = e => {
    e.stopPropagation();
    const s2 = slwState(); s2.c[+b.dataset.reset] = 0; LS.set('slw', s2); renderSalawat();
  });
  view.querySelectorAll('[data-form]').forEach(el => el.onclick = e => {
    if (e.target.closest && e.target.closest('[data-reset]')) return;
    const s2 = slwState();
    const i = +el.dataset.form;
    s2.c[i] = (s2.c[i] || 0) + 1;
    LS.set('slw', s2);
    if (navigator.vibrate) { try { navigator.vibrate(12); } catch (err) { } }
    renderSalawat();
  });
}

/* ---------------------------------------------------- after-prayer adhkar */

function salahState() {
  const s = LS.get('salahC', null);
  if (!s || s.day !== todayKey()) return { day: todayKey(), c: {} };
  return s;
}

function salahItem(key, label, text, n, st) {
  const rem = st.c[key] == null ? n : st.c[key];
  return `<div class="item ${rem <= 0 ? 'done' : ''}" data-s="${key}" data-n="${n}">
    <div class="t">${label ? `<span style="font-family:naskh;font-size:13px;color:var(--acc);display:block;margin-bottom:6px">${esc(label)}</span>` : ''}${esc(text)}</div>
    <div class="n">${rem <= 0 ? 'تمّ ✓' : 'باقي ' + ar(rem) + ' من ' + ar(n)}</div>
  </div>`;
}

function salahBlockHtml() {
  const d = DATA.salah || {};
  const after = d.after || [], tas = d.tasbeeh || [], bet = d.between || [];
  const st = salahState();
  let h = `<div id="salahBlock"><h2>أذكار بعد كل صلاة</h2>
    <p class="sub">اضغط على الذكر كل ما تقوله، والعدّاد بيتصفّر لوحده كل يوم.</p><div class="adhkar">`;
  after.forEach((x, i) => { h += salahItem('a' + i, '', x.text, x.n || 1, st); });
  h += `</div>`;
  if (tas.length) {
    h += `<h2>تسبيح بعد الصلاة</h2><div class="adhkar">`;
    tas.forEach((x, i) => { h += salahItem('t' + i, x.label, x.text, x.n || 33, st); });
    h += `</div>`;
  }
  if (bet.length) {
    h += `<h2>بين الأذان والإقامة</h2><div class="adhkar">`;
    bet.forEach((x, i) => { h += salahItem('b' + i, x.label, x.text, x.n || 1, st); });
    h += `</div>`;
  }
  h += `<p class="lic" style="margin-top:12px">${esc(d.source || 'حصن المسلم.')}</p></div>`;
  return h;
}

function bindSalahBlock() {
  document.querySelectorAll('[data-s]').forEach(el => el.onclick = () => {
    const key = el.dataset.s, n = +el.dataset.n;
    const st = salahState();
    const cur = st.c[key] == null ? n : st.c[key];
    if (cur > 0) { st.c[key] = cur - 1; LS.set('salahC', st); }
    renderPrayer();
    const b = document.getElementById('salahBlock');
    if (b) b.scrollIntoView({ block: 'start' });
  });
}

/* ----------------------------------------------------------- fonts/share */

const MFONTS = [['quran', 'أميري قرآن'], ['naskh', 'نسخ'], ['amiri', 'أميري'], ['ruqaa', 'رقعة'], ['kufi', 'كوفي']];

function applyFont() {
  const f = LS.get('mfont', 'quran');
  document.documentElement.style.setProperty('--mfont', f === 'naskh' ? 'naskh' : f + ',serif');
}

function shareAyah(n, a, text) {
  const msg = text + '\n\nسورة ' + (DATA.surahNames[n - 1] || '') + '، آية ' + ar(a) + '\n— نور الجنيدي';
  if (navigator.share) { navigator.share({ text: msg }).catch(() => { }); return; }
  try { navigator.clipboard.writeText(msg); toast('اتنسخت الآية'); }
  catch (e) { toast('مش قادر أنسخ، اختار النص وانسخه بنفسك'); }
}

function speakText(t) {
  try {
    if (!('speechSynthesis' in window)) { toast('الجهاز مش بيدعم الاستماع'); return; }
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(t);
    u.lang = 'ar-SA'; u.rate = 0.9;
    window.speechSynthesis.speak(u);
  } catch (e) { toast('مش قادر أشغّل الصوت'); }
}
