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

const DATA = { quran: null, pages: null, quarters: null, sajda: null, tafsir: null, adhkar: null, remember: null, surahNames: [] };

/* ------------------------------------------------------------------ data */

async function loadCore() {
  if (DATA.quran) return;
  const [q, p, qq, sj, ad, rm] = await Promise.all([
    fetch('data/quran.txt').then(r => r.text()),
    fetch('data/pages.txt').then(r => r.text()),
    fetch('data/quarters.txt').then(r => r.text()),
    fetch('data/sajda.txt').then(r => r.text()),
    fetch('data/adhkar.json').then(r => r.json()),
    fetch('data/remember.json').then(r => r.json()).catch(() => ({ salawat: [], hadith: [] }))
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

let current = 'mushaf';

const TABS = ['mushaf', 'adhkar', 'qibla', 'khatma', 'prayer'];

function route(tab) {
  current = tab;
  LS.set('tab', tab);
  if (('#' + tab) !== location.hash) { try { history.replaceState(null, '', '#' + tab); } catch (e) { } }
  document.querySelectorAll('#tabs button').forEach(b => b.classList.toggle('on', b.dataset.tab === tab));
  view.scrollTop = 0; window.scrollTo(0, 0);
  if (tab === 'mushaf') renderMushaf();
  else if (tab === 'adhkar') renderAdhkar();
  else if (tab === 'qibla') renderQibla();
  else if (tab === 'khatma') renderKhatma();
  else renderPrayer();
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
  sheet(`<h3>سورة ${DATA.surahNames[a.n - 1]} • آية ${ar(a.a)}</h3><div class="tx" style="font-family:quran,serif;font-size:20px;line-height:1.9">${a.t}</div><h3 style="margin-top:16px">التفسير الميسر</h3><div class="tx" id="taf">بيفتح...</div><p class="lic" style="margin-top:14px">التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف.</p>`);
  try {
    await loadTafsir();
    const t = (DATA.tafsir[i] || '').trim();
    $('#taf').textContent = t || 'مفيش تفسير متاح للآية دي.';
  } catch (e) { $('#taf').textContent = 'مش قادر أحمّل التفسير دلوقتي. اتأكد من الاتصال وجرّب تاني.'; }
}

/* --------------------------------------------------------------- adhkar */

let adhkarCounts = LS.get('adhkarCounts', {});

function renderAdhkar() {
  let html = `<h1>الأذكار</h1><p class="sub">من حصن المسلم. اضغط على الذكر كل ما تقوله، والعداد بيقل.</p><div class="adhkar">`;
  DATA.adhkar.forEach((d, i) => {
    const left = adhkarCounts[i] == null ? (d.n || 1) : adhkarCounts[i];
    html += `<div class="item ${left <= 0 ? 'done' : ''}" data-i="${i}">
      <div class="t">${d.t}</div>
      <div class="n">${left <= 0 ? 'خلصت ✓' : (left === 1 ? 'باقي مرة واحدة' : 'باقي ' + ar(left) + ' مرات')}</div>
    </div>`;
  });
  html += `</div><div class="card flat" style="margin-top:16px"><div class="meta">الأذكار من حصن المسلم. المصدر في «عن التطبيق».</div></div>`;
  view.innerHTML = html;
  view.querySelectorAll('.item').forEach(el => el.onclick = () => {
    const i = +el.dataset.i;
    const cur = adhkarCounts[i] == null ? (DATA.adhkar[i].n || 1) : adhkarCounts[i];
    if (cur > 0) adhkarCounts[i] = cur - 1;
    LS.set('adhkarCounts', adhkarCounts);
    renderAdhkar();
  });
}

/* ---------------------------------------------------------------- qibla */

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
  const col = near ? '#4F8F3B' : '#B08A3E';
  return `<svg class="dial" viewBox="0 0 280 280" role="img" aria-label="بوصلة القبلة">
    <circle cx="${cx}" cy="${cy}" r="${R}" fill="none" stroke="var(--stroke)" stroke-width="1.5"/>
    ${ticks}
    <polygon points="${cx - 7},${cy - R + 2} ${cx + 7},${cy - R + 2} ${cx},${cy - R + 16}" fill="var(--sub)"/>
    <g transform="rotate(${rot.toFixed(1)} ${cx} ${cy})" style="transition:transform .18s ease-out">
      <polygon points="${cx},${cy - R + 34} ${cx - 9},${cy + 16} ${cx + 9},${cy + 16}" fill="${col}"/>
      <circle cx="${cx}" cy="${cy}" r="9" fill="${col}"/>
      <rect x="${cx - 11}" y="${cy - R + 18}" width="22" height="18" rx="3" fill="${near ? '#4F8F3B' : '#2F4A24'}"/>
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
    <div class="card" style="background:var(--acc);color:#fff;text-align:center;border:0">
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
    <h2>تعديل بالدقايق</h2>
    <div class="card">
      ${NAMES.map((n, i) => `<div class="row" style="padding:6px 0">
        <div class="grow">${n}</div>
        <button class="btn small" data-adj="${i}" data-v="-1">−</button>
        <div style="min-width:44px;text-align:center">${ar(st.adj[i] || 0)}</div>
        <button class="btn small" data-adj="${i}" data-v="1">+</button>
      </div>`).join('')}
    </div>`;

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
    ${window.nurDesktop ? '<button class="btn" id="mDesk" style="margin-top:8px">إعدادات الكمبيوتر</button>' : ''}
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
  if (window.nurDesktop) $('#mDesk').onclick = () => window.desktopSheet();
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
  const want = (location.hash || '').replace('#', '');
  route(TABS.includes(want) ? want : LS.get('tab', 'mushaf'));
  setInterval(updateBanner, 1000);
  updateBanner();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => { });
}

boot();
