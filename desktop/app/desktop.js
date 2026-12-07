'use strict';
/* الجزء الخاص بالكمبيوتر: بيظهر بس لما التطبيق يشتغل كبرنامج ويندوز. */
(function () {
  if (!window.nurDesktop) return;
  const esc = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  let last = null;
  let manualCheck = false;

  function sel(id, list, cur) {
    return '<select class="sel" id="' + id + '">' + list.map(v =>
      '<option value="' + esc(v.id) + '"' + (v.id === cur ? ' selected' : '') + '>' + esc(v.title) + '</option>').join('') + '</select>';
  }

  window.desktopSheet = async function () {
    let s;
    try { s = await window.nurDesktop.get(); } catch (e) { s = { voices: { unlock: [], adhan: [] } }; }
    const V = s.voices || { unlock: [], adhan: [] };
    sheet(
      '<h3>الكمبيوتر</h3>' +
      '<p class="sub">نور الجنيدي على الجهاز: مصحف وأذكار وقبلة وختمة ومواقيت، من غير حساب ومن غير إنترنت.</p>' +

      '<div class="tx" style="margin-top:16px">تشغيل مع الويندوز أول ما أفتح الجهاز</div>' +
      sel('dStart', [{ id: '0', title: 'لأ' }, { id: '1', title: 'أيوه' }], s.startWithWindows ? '1' : '0') +
      '<p class="lic">لو فتحته مع الويندوز بيروح للشريط تحت على طول، من غير ما يفتح قدامك.</p>' +

      '<div class="tx" style="margin-top:16px">صوت أول ما تفتح الجهاز</div>' +
      sel('dUnlock', V.unlock || [], s.unlockSound || '') +
      '<button class="btn small" id="dPlayUnlock" style="margin-top:8px">اسمع الصوت</button>' +

      '<div class="tx" style="margin-top:16px">صوت الأذان</div>' +
      sel('dAdhan', V.adhan || [], s.adhanSound || '') +
      '<button class="btn small" id="dPlayAdhan" style="margin-top:8px">اسمع الأذان</button>' +

      '<div class="tx" style="margin-top:16px">الأذان في المواقيت</div>' +
      sel('dAdhanOn', [{ id: '1', title: 'أيوه' }, { id: '0', title: 'لأ' }], s.adhanEnabled ? '1' : '0') +
      '<p class="lic">المواقيت بتتظبط من تبويب المواقيت: المدينة أو الموقع وطريقة الحساب. صوت الفتح بيسكت لوحده لو الأذان شغّال أو خلص من أقل من دقيقة.</p>' +

      '<button class="btn" id="dLic" style="margin-top:14px">حقوق وتراخيص</button>' +
      '<button class="btn" id="dUpd" style="margin-top:8px">فحص التحديث</button>' +
      '<button class="btn" id="dHide" style="margin-top:8px">صغّر في الشريط</button>' +
      '<button class="btn" id="dQuit" style="margin-top:8px">خروج من نور الجنيدي</button>'
    );

    const save = async (patch) => { try { await window.nurDesktop.set(patch); } catch (e) { } };

    document.getElementById('dStart').onchange = e => save({ startWithWindows: e.target.value === '1' });
    document.getElementById('dUnlock').onchange = e => save({ unlockSound: e.target.value });
    document.getElementById('dAdhan').onchange = e => save({ adhanSound: e.target.value });
    document.getElementById('dAdhanOn').onchange = e => save({ adhanEnabled: e.target.value === '1' });
    document.getElementById('dPlayUnlock').onclick = () => window.nurDesktop.test('unlock', document.getElementById('dUnlock').value);
    document.getElementById('dPlayAdhan').onclick = () => window.nurDesktop.test('adhan', document.getElementById('dAdhan').value);
    const du = document.getElementById('dUpd');
    if (du) du.onclick = () => { manualCheck = true; closeSheet(); window.nurDesktop.updCheck(); };
    document.getElementById('dHide').onclick = () => { closeSheet(); window.nurDesktop.hide(); };
    document.getElementById('dQuit').onclick = () => window.nurDesktop.quit();
    document.getElementById('dLic').onclick = () => {
      const lines = [].concat(V.unlock || [], V.adhan || []).filter(v => v.credit);
      sheet('<h3>حقوق وتراخيص الأصوات</h3><div class="tx" style="font-size:13px">' +
        lines.map(v => '• ' + esc(v.title) + ': ' + esc(v.credit)).join('<br>') +
        '</div><p class="lic">نفس المصادر والتراخيص المكتوبة في تطبيق الموبايل، وكل صوت مرفوع برخصة بتسمح بالاستخدام مع ذكر المصدر.</p>');
    };
  };

  const K = ['city', 'method', 'hanafi', 'adj', 'gps'];
  function readLocal() {
    const out = {};
    K.forEach(k => {
      try { const raw = localStorage.getItem('nur_' + k); out[k] = raw == null ? undefined : JSON.parse(raw); } catch (e) { out[k] = undefined; }
    });
    if (out.city == null) out.city = 0;
    if (out.method == null) out.method = 0;
    if (typeof out.hanafi !== 'boolean') out.hanafi = false;
    if (!Array.isArray(out.adj)) out.adj = [0, 0, 0, 0, 0, 0];
    if (!out.gps) out.gps = null;
    return out;
  }
  function sync() {
    const now = readLocal();
    const key = JSON.stringify(now);
    if (key === last) return;
    last = key;
    try { window.nurDesktop.syncPrayer(now); } catch (e) { }
  }
  setInterval(sync, 5000);
  setTimeout(sync, 1200);

  /* ---------------- التحديث من جوه التطبيق ---------------- */
  function updBar() {
    let el = document.getElementById('updBar');
    if (!el) {
      el = document.createElement('div');
      el.id = 'updBar';
      el.style.cssText = 'position:fixed;left:0;right:0;bottom:0;z-index:9999;display:flex;gap:10px;align-items:center;justify-content:center;flex-wrap:wrap;background:#2F4A24;color:#EAF2E0;padding:10px 14px;font-family:inherit;font-size:13px;line-height:1.6;box-shadow:0 -8px 22px rgba(0,0,0,.28)';
      document.body.appendChild(el);
    }
    return el;
  }
  function closeBar() { const el = document.getElementById('updBar'); if (el) el.remove(); }
  function barButton(bar, text, fn) {
    const b = document.createElement('button');
    b.className = 'btn small';
    b.style.margin = '0';
    b.textContent = text;
    b.onclick = fn;
    bar.appendChild(b);
    return b;
  }
  if (window.nurDesktop && window.nurDesktop.onUpdate) {
    window.nurDesktop.onUpdate(function (evt) {
      if (!evt) return;
      if (evt.type === 'upd' && evt.none) {
        if (manualCheck) {
          manualCheck = false;
          const b = updBar();
          b.innerHTML = '<span>نسختك هي الأحدث ✅</span>';
          setTimeout(closeBar, 4000);
        } else closeBar();
        return;
      }
      if (evt.type === 'upd') {
        manualCheck = false;
        const b = updBar();
        b.innerHTML = '<span>فيه تحديث جديد من نور — الإصدار ' + esc(evt.tag) + '</span>';
        barButton(b, 'تثبيت التحديث', function () {
          const btn = this; btn.disabled = true; btn.textContent = 'بينزّل...';
          window.nurDesktop.updDownload();
        });
        barButton(b, 'تجاهل التحديث دلوقتي', function () { closeBar(); });
        return;
      }
      if (evt.type === 'updProgress') {
        const b = updBar();
        const sp = b.querySelector('span');
        if (sp) sp.textContent = 'بينزّل التحديث... ' + (evt.pct || 0) + '%';
        return;
      }
      if (evt.type === 'updDone') {
        const b = updBar();
        b.innerHTML = '<span>التحديث نزل خلاص — اقفله وثبّته</span>';
        barButton(b, 'تثبيت التحديث', function () { window.nurDesktop.updInstall(); });
        return;
      }
      if (evt.type === 'updError') {
        const b = updBar();
        b.innerHTML = '<span>' + esc(evt.msg || 'التحديث وقف') + '</span>';
        setTimeout(closeBar, 6000);
      }
    });
  }

  if (window.nurDesktop.onOpenPanel) window.nurDesktop.onOpenPanel(() => { try { window.desktopSheet(); } catch (e) { } });
})();
