'use strict';
/* الجزء الخاص بالآيفون: إشعار الأذان المحلي. بيشتغل بس جوه تطبيق الآيفون. */
(function () {
  const Cap = window.Capacitor;
  if (!Cap || !Cap.isNativePlatform || !Cap.isNativePlatform()) return;
  window.nurIos = true;

  function plug() { try { return (Cap.Plugins && Cap.Plugins.LocalNotifications) || null; } catch (e) { return null; } }
  const on = () => { try { return localStorage.getItem('nur_iosAdhan') === '1'; } catch (e) { return false; } };
  const setOn = v => { try { localStorage.setItem('nur_iosAdhan', v ? '1' : '0'); } catch (e) { } };

  function prayerGlobals() {
    try {
      if (typeof prayerTimes === 'function' && typeof place === 'function' && typeof settings === 'function' && typeof NAMES !== 'undefined')
        return { prayerTimes: prayerTimes, place: place, settings: settings, NAMES: NAMES };
    } catch (e) { }
    return null;
  }

  async function scheduleAll() {
    const LN = plug(), G = prayerGlobals();
    if (!LN || !G) return -2;
    try {
      let perm = await LN.checkPermissions();
      if (!perm || perm.display !== 'granted') perm = await LN.requestPermissions();
      if (!perm || perm.display !== 'granted') return -1;
      try {
        const pending = await LN.getPending();
        if (pending && pending.notifications && pending.notifications.length)
          await LN.cancel({ notifications: pending.notifications.map(n => ({ id: n.id })) });
      } catch (e) { }
      const st = G.settings(), p = G.place();
      const notes = [];
      let id = 100;
      for (let d = 0; d < 7; d++) {
        const day = new Date(); day.setDate(day.getDate() + d);
        const tz = -day.getTimezoneOffset() / 60;
        let t;
        try { t = G.prayerTimes(day, p.lat, p.lng, tz, st.method, st.hanafi); } catch (e) { continue; }
        const base = new Date(day.getFullYear(), day.getMonth(), day.getDate()).getTime();
        for (let i = 0; i < 6; i++) {
          if (i === 1 || isNaN(t[i])) continue;
          const at = base + Math.round((t[i] + ((st.adj && st.adj[i]) || 0) / 60) * 60) * 60000;
          if (at < Date.now() + 60000) continue;
          notes.push({
            id: id++, title: 'حان وقت صلاة ' + G.NAMES[i], body: 'نور الجنيدي',
            sound: 'adhan-notify.wav', schedule: { at: new Date(at), allowWhileIdle: true }
          });
        }
      }
      if (!notes.length) return 0;
      await LN.schedule({ notifications: notes });
      return notes.length;
    } catch (e) { return -3; }
  }

  async function cancelAll() {
    const LN = plug();
    if (!LN) return;
    try {
      const pending = await LN.getPending();
      if (pending && pending.notifications && pending.notifications.length)
        await LN.cancel({ notifications: pending.notifications.map(n => ({ id: n.id })) });
    } catch (e) { }
  }

  window.nurIosSheet = async function () {
    const enabled = on();
    sheet(
      '<h3>الأذان على الآيفون</h3>' +
      '<p class="sub">الإشعارات بتتحسب على الجهاز من غير إنترنت، زي باقي التطبيق.</p>' +
      '<div class="tx" style="margin-top:16px">أذان في المواقيت</div>' +
      '<select class="sel" id="iOn"><option value="1"' + (enabled ? ' selected' : '') + '>أيوه</option><option value="0"' + (enabled ? '' : ' selected') + '>لأ</option></select>' +
      '<p class="lic">الصوت ٣٠ ثانية، وده أقصى طول بيسمح بيه الآيفون لصوت إشعار. التطبيق بيظبط الأسبوع الجاي، وكل مرة تفتحه بيظبط تاني، عشان المواقيت بتتغير.</p>' +
      '<p class="lic">لو قفلت الإشعارات من إعدادات الموبايل، الأذان مش هيوصل، والبوصلة والقبلة بيفضلوا شغالين.</p>' +
      '<button class="btn small" id="iTest" style="margin-top:8px">جرّب إشعار بعد دقيقة</button>' +
      '<p class="lic" id="iState" style="margin-top:10px"></p>'
    );
    const state = document.getElementById('iState');
    const show = n => {
      state.textContent = n > 0 ? ('متظبط: ' + n + ' إشعار للأسبوع الجاي.')
        : n === -1 ? 'الإشعارات مقفولة من إعدادات الموبايل. افتح الإعدادات واسمح بها.'
        : n === 0 ? 'مفيش مواقيت متظبطة. اختار مدينتك من تبويب المواقيت الأول.'
        : 'حصلت مشكلة في الظبط. جرّب تقفل التطبيق وتفتحه تاني.';
    };
    if (enabled) scheduleAll().then(show);
    document.getElementById('iOn').onchange = async e => {
      const v = e.target.value === '1';
      setOn(v);
      if (v) show(await scheduleAll()); else { await cancelAll(); state.textContent = 'الأذان مقفول.'; }
    };
    document.getElementById('iTest').onclick = async () => {
      const LN = plug();
      if (!LN) { state.textContent = 'الإشعارات مش متاحة.'; return; }
      try {
        let perm = await LN.checkPermissions();
        if (!perm || perm.display !== 'granted') perm = await LN.requestPermissions();
        if (!perm || perm.display !== 'granted') { state.textContent = 'الإشعارات مقفولة من إعدادات الموبايل.'; return; }
        await LN.schedule({ notifications: [{ id: 1, title: 'حان وقت صلاة الظهر', body: 'ده تجربة، الأذان الحقيقي بيجي في معاده.', sound: 'adhan-notify.wav', schedule: { at: new Date(Date.now() + 60000) } }] });
        state.textContent = 'هيوصل بعد دقيقة. سيب التطبيق في الخلفية.';
      } catch (e) { state.textContent = 'مش قادر أظبط الإشعار.'; }
    };
  };

  /* كل ما يفتح التطبيق: لو الأذان شغّال، نعيد ضبط الأسبوع الجاي */
  setTimeout(() => { if (on()) scheduleAll(); }, 4000);
})();
