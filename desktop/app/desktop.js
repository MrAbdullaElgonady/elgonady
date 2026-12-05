'use strict';
/* الجزء الخاص بالكمبيوتر: بيظهر بس لما التطبيق يشتغل كبرنامج ويندوز. */
(function () {
  if (!window.nurDesktop) return;
  const esc = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  let last = null;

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
  if (window.nurDesktop.onOpenPanel) window.nurDesktop.onOpenPanel(() => { try { window.desktopSheet(); } catch (e) { } });
})();
