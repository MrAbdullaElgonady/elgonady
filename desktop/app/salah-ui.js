// ---------------------------------------------------------------- صلواتي (اختياري)
// نفس قواعد نسخة الأندرويد (SalahStats.java) والمنطق في salah.js. التخزين محلي بحت (localStorage).
const SALAH_KEY = 'salah';
const PRAY_IDX = [0, 2, 3, 4, 5]; // فجر، ظهر، عصر، مغرب، عشاء داخل مصفوفة المواقيت

function slState() {
  let s = LS.get(SALAH_KEY, {});
  if (typeof s === 'string') { try { s = JSON.parse(s); } catch (e) { s = {}; } }
  if (!s || typeof s !== 'object') s = {};
  if (!s.days || typeof s.days !== 'object') s.days = {};
  return s;
}
function salahSave(s) { LS.set(SALAH_KEY, s); }
function salahOn() { return !!slState().on; }
function salahIsIOS() {
  try { if (window.Capacitor && Capacitor.getPlatform && Capacitor.getPlatform() === 'ios') return true; } catch (e) { }
  return /iPhone|iPad|iPod/.test(navigator.userAgent);
}
function salahOwedText(n) {
  if (n <= 0) return 'مفيش قضاء';
  if (n === 1) return 'صلاة واحدة';
  if (n === 2) return 'صلاتين';
  return ar(n) + ' ' + (n <= 10 ? 'صلوات' : 'صلاة');
}
function salahDaysText(n) {
  if (n === 1) return 'يوم واحد';
  if (n === 2) return 'يومين';
  return ar(n) + ' ' + (n <= 10 ? 'أيام' : 'يوم');
}
function salahDayLabel(d, today) {
  const S = window.Salah;
  if (d === today) return 'النهاردة';
  if (d === S.shift(today, -1)) return 'امبارح';
  return ar(S.dayOfMonth(d)) + ' ' + S.MONTHS[Math.max(0, Math.min(11, S.month(d) - 1))];
}

/** لما يدوس على حالة: نفس الحالة تاني بتشيلها (تصحيح غلطة بضغطة). */
function salahTap(day, prayer, status) {
  const S = window.Salah, st = slState();
  const arr = S.unpack(st.days[day]);
  arr[prayer] = arr[prayer] === status ? 0 : status;
  st.days[day] = S.pack(arr);
  salahSave(st);
  renderSalah();
}
function salahQada(day, prayer) {
  const S = window.Salah, st = slState();
  const arr = S.unpack(st.days[day]);
  arr[prayer] = S.QADA;
  st.days[day] = S.pack(arr);
  salahSave(st);
  renderSalah();
}
function salahToggle(on) {
  const st = slState();
  st.on = !!on;
  salahSave(st);
  if (on) slAskNotifications(); // الصلاحية بتتطلب هنا بس، عند أول تفعيل
  renderSalah();
}
function salahWipe() {
  if (!confirm('هيتشال كل سجل الصلوات والسلسلة والقضاء من الجهاز، ومش هينفع نرجّعه. متابعة الصلوات نفسها هتفضل مفعّلة.')) return;
  const st = slState();
  st.days = {};
  salahSave(st);
  toast('اتمسح سجلك');
  renderSalah();
}

function renderSalah() {
  const S = window.Salah;
  const st = slState();
  const note = salahIsIOS()
    ? `<div class="card flat" style="margin-top:14px"><div class="meta">على الآيفون: إشعارات المواقيت في الخلفية مش مضمونة، ومفيش ودجات. المواقيت نفسها بتتحسب صح، بس التنبيه ممكن يتأخر أو ميجيش لو التطبيق مقفول.</div></div>`
    : '';

  if (!st.on) {
    view.innerHTML = `<h1>صلواتي</h1>
      <p class="sub">متابعة اختيارية: تسجيل الخمس صلوات والسلسلة والقضاء.</p>
      <div class="card">
        <b>إيه اللي هيتفعّل؟</b>
        <div class="meta" style="margin-top:8px;line-height:1.7">تسجيل كل صلاة (في وقتها، متأخرة، فاتت)، سلسلة الأيام، وقايمة قضاء. كل حاجة على جهازك بس، من غير إنترنت ولا حسابات، ومفيش أي إشعارات أو صلاحيات جديدة.</div>
        <button class="btn" style="margin-top:12px" onclick="salahToggle(true)">فعّل متابعة الصلوات</button>
        <div class="meta" style="margin-top:10px">تقدر تقفلها في أي وقت وبياناتك بتفضل محفوظة، أو تمسحها بنفسك من جوه «صلواتي».</div>
      </div>
      ${note}`;
    return;
  }

  const today = S.today();
  const t = dayTimes(0);
  const day = S.unpack(st.days[today]);
  const streak = S.streak(st.days, today), best = S.best(st.days, today);
  const done = S.prayed(day);
  const owed = S.qada(st.days);
  const y = S.year(today), m = S.month(today);
  const mc = S.monthCounts(st.days, y, m);
  const completeDays = S.monthComplete(st.days, y, m);

  const cells = [];
  for (let i = 13; i >= 0; i--) {
    const d = S.shift(today, -i);
    const dd = S.unpack(st.days[d]);
    const cls = S.complete(dd) ? 'on' : (S.prayed(dd) > 0 ? 'part' : '');
    cells.push(`<div class="scell ${cls}" title="${d}">${ar(S.dayOfMonth(d))}</div>`);
  }

  const qadaRows = owed.slice(0, 12).map(q => `<div class="row" style="padding:8px 0">
      <div class="grow">${S.PRAYERS[q.i]} · ${salahDayLabel(q.d, today)}</div>
      <button class="btn small" onclick="salahQada(${q.d},${q.i})">قضيتها</button>
    </div>`).join('');

  view.innerHTML = `<h1>صلواتي</h1>
    <p class="sub">بتسجّل لنفسك بس، وكل حاجة محفوظة على جهازك من غير إنترنت.</p>
    <div class="card" style="background:var(--acc);color:#fff;text-align:center;border:0">
      <div style="font-size:13px;opacity:.85">السلسلة</div>
      <div class="big" style="color:#fff">${ar(streak)}</div>
      <div style="font-size:14px;opacity:.9">يوم على التوالي</div>
      <div class="segbar">${[0, 1, 2, 3, 4].map(i => `<span class="${i < done ? 'fill' : ''}"></span>`).join('')}</div>
      <div style="font-size:13px;margin-top:10px">${done === 5 ? 'النهاردة كامل، ربنا يتقبّل' : 'النهاردة ' + ar(done) + ' من ٥'}</div>
      ${best > streak ? `<div style="font-size:12px;opacity:.7;margin-top:6px">أطول سلسلة: ${salahDaysText(best)}</div>` : ''}
    </div>
    <div class="card" style="text-align:center;margin-top:12px">
      <div class="meta">حديقة الحسنات</div>
      ${slGardenSvg(slGardenStage(streak))}
      <div class="meta">${streak === 0 ? 'أول يوم كامل بيطلّع النبتة' : (streak < 10 ? 'نبتتك بتكبر مع كل يوم كامل' : 'شجرتك كاملة، ربنا يتقبّل')}</div>
    </div>
    <h2>النهاردة</h2>
    <div class="card">
      ${S.PRAYERS.map((p, k) => `<div style="padding:6px 0">
        <div class="row"><div class="grow"><b>${p}</b></div><div class="meta">${t[PRAY_IDX[k]] ? fmtTime(t[PRAY_IDX[k]]) : '-'}</div></div>
        <div class="chips" style="margin-top:8px">
          ${S.LABELS.map((l, j) => `<button class="chip ${day[k] === j + 1 ? 'on' : ''}" onclick="salahTap(${today},${k},${j + 1})">${l}</button>`).join('')}
        </div>
        ${day[k] === S.QADA ? '<div class="meta" style="margin-top:4px">اتقضت بعدين ✓</div>' : ''}
      </div>`).join('')}
    </div>
    ${owed.length ? `<h2>قضاء</h2>
    <div class="card">
      <b>عليك ${salahOwedText(owed.length)} تقضيها</b>
      <div class="meta" style="margin:6px 0 4px;line-height:1.6">اقضيها في أي وقت يناسبك. القضاء بيفكّ الدين ويرجّع اليوم في السجل، ومش بيأثر على السلسلة.</div>
      ${qadaRows}
      ${owed.length > 12 ? `<div class="meta" style="margin-top:8px">و${ar(owed.length - 12)} كمان تحت، هتلاقيها هنا بعد ما تخلّص دول.</div>` : ''}
    </div>` : ''}
    <h2>آخر أسبوعين</h2>
    <div class="card">
      <div class="sgrid">${cells.join('')}</div>
      <div class="meta" style="margin-top:10px;line-height:1.6">كل مربع يوم: الغامق يوم كامل، والفاتح فيه صلوات مسجّلة، والفاضي لسه.</div>
    </div>
    <h2>الشهر ده</h2>
    <div class="card">
      <b>أيام كاملة: ${ar(completeDays)}</b>
      ${S.PRAYERS.map((p, k) => {
        let s = ar(mc[0][k]) + ' في وقتها';
        if (mc[1][k] > 0) s += ' · ' + ar(mc[1][k]) + ' متأخرة';
        if (mc[3][k] > 0) s += ' · ' + ar(mc[3][k]) + ' قضاء';
        if (mc[2][k] > 0) s += ' · ' + ar(mc[2][k]) + ' لسه';
        return `<div class="row" style="padding:8px 0 0"><div class="grow">${p}</div><div class="meta">${s}</div></div>`;
      }).join('')}
      <div class="meta" style="margin-top:14px;line-height:1.6">لو غلطت في تسجيل صلاة، اضغط على نفس الحالة تاني وهتتشال.</div>
    </div>
    <h2>الإعداد</h2>
    <div class="card">
      <div class="row"><div class="grow">متابعة الصلوات شغّالة</div>
        <button class="chip on" onclick="salahToggle(false)">إيقاف</button></div>
      <div class="meta" style="margin-top:8px;line-height:1.6">لو قفلتها، التبويب بيختفي من القايمة، وسجل الصلوات بيفضل محفوظ على جهازك زي ما هو. المسح حاجة تانية خالص، وبتعملها بنفسك من الزرار اللي تحت.</div>
      <button class="btn" style="margin-top:12px" onclick="salahWipe()">امسح سجلي</button>
      <div class="meta" style="margin-top:10px;line-height:1.6">سجلك محفوظ على جهازك بس، ومفيش أي حاجة بتتبعت عنه.</div>
    </div>
    ${note}`;
}

/** كارت صغير في شاشة المواقيت، بيظهر بس لما المستخدم يفعّل المتابعة. */
function salahCardHtml() {
  // الشاشة اللي فيها المواقيت مش هتقع أبدًا بسبب كارت السجل
  try {
  if (!salahOn()) return '';
  const S = window.Salah, st = slState();
  const today = S.today();
  const done = S.prayed(S.unpack(st.days[today]));
  const streak = S.streak(st.days, today);
  const owed = S.qadaCount(st.days);
  return `<div class="card" style="margin-top:12px">
    <div class="row"><div class="grow"><b>صلوات النهاردة</b>
      <div class="meta">${done === 5 ? 'كامل، ربنا يتقبّل' : ar(done) + ' من ٥'}${streak > 0 ? ' · سلسلة ' + salahDaysText(streak) : ''}${owed > 0 ? ' · عليك ' + salahOwedText(owed) : ''}</div></div>
      <button class="btn small" onclick="route('salahi')">سجّل</button></div>
  </div>`;
  } catch (e) { return ''; }
}

/* ---------------------------------------------------------------- وضع الصلاة */
let focusTimer = null, focusStartAt = 0, focusLock = null;

function focusCardHtml() {
  try {
    if (!salahOn()) return '';
    return `<h2>وضع الصلاة</h2>
    <div class="card">
      <div class="meta">بتفتح شاشة هادية والشاشة مش بتنطفي لحد ما تسجّل الصلاة أو توقفها بنفسك.</div>
      <button class="btn primary" style="margin-top:10px" onclick="focusStart()">ابدأ وضع الصلاة</button>
    </div>`;
  } catch (e) { return ''; }
}

function focusStart() {
  focusStop(true);
  const nx = (typeof nextPrayer === 'function') ? nextPrayer() : null;
  const el = document.createElement('div');
  el.className = 'focusOv';
  el.id = 'focusOv';
  el.innerHTML = `<div class="meta">وضع الصلاة</div>
    <div class="fname">${nx ? NAMES[nx.i] : 'صلاة'}</div>
    <div class="ftimer" id="fTimer">0:00</div>
    <div class="fhint">سيب الموبايل. الدنيا هادية لحد ما تخلص.</div>
    <button class="btn primary" onclick="focusLog()">سجّل الصلاة</button>
    <button class="btn" style="margin-top:10px;background:var(--pill);color:var(--txt)" onclick="focusStop()">إيقاف وضع الصلاة</button>`;
  document.body.appendChild(el);
  focusStartAt = Date.now();
  focusTimer = setInterval(() => {
    const s = Math.floor((Date.now() - focusStartAt) / 1000);
    const t = document.getElementById('fTimer');
    if (t) t.textContent = Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');
  }, 1000);
  if (navigator.wakeLock && navigator.wakeLock.request) {
    navigator.wakeLock.request('screen').then(l => { focusLock = l; }).catch(() => { });
  }
}

function focusLog() {
  const nx = (typeof nextPrayer === 'function') ? nextPrayer() : null;
  if (nx) {
    const S = window.Salah, st = slState(), today = S.today();
    const arr = S.unpack(st.days[today]);
    arr[nx.i] = 1;
    st.days[today] = S.pack(arr);
    salahSave(st);
  }
  focusStop();
}

function focusStop(silent) {
  if (focusTimer) { clearInterval(focusTimer); focusTimer = null; }
  if (focusLock) { try { focusLock.release(); } catch (e) { } focusLock = null; }
  const el = document.getElementById('focusOv');
  if (el) el.remove();
  if (!silent && typeof current !== 'undefined' && current === 'prayer' && typeof renderPrayer === 'function') renderPrayer();
}
