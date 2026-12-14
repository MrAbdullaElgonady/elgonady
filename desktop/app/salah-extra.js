/* إضافات «صلواتي»: حديقة الحسنات + تذكير واحد قبل كل صلاة. نفس الملف بيتحمّل في آيفون وويندوز وويب. */

/* ---- حديقة الحسنات: نبات واحد بيكبر مع الأيام الكاملة ---- */
function slGardenStage(streak) {
  if (streak <= 0) return 0;
  if (streak <= 2) return 1;
  if (streak <= 4) return 2;
  if (streak <= 6) return 3;
  if (streak <= 9) return 4;
  return 5;
}

function slGardenSvg(stage) {
  const g = 'var(--acc)', leaf = 'var(--acc)', soil = 'var(--gold)', pot = 'var(--stroke)';
  let plant = '';
  if (stage === 0) {
    plant = `<circle cx="110" cy="150" r="6" fill="${soil}"/>`;
  } else {
    const h = [0, 34, 58, 82, 100, 108][stage];
    plant = `<line x1="110" y1="152" x2="110" y2="${152 - h}" stroke="${g}" stroke-width="5" stroke-linecap="round"/>`;
    const leaves = [[0.55, -1], [0.75, 1], [0.9, -1], [1.0, 1], [1.15, -1]];
    for (let i = 0; i < Math.min(stage + 1, leaves.length); i++) {
      const [f, dir] = leaves[i];
      const y = 152 - h * (f / 1.2);
      plant += `<path d="M110 ${y} q ${28 * dir} -16 ${34 * dir} 2 q ${-20 * dir} 12 ${-34 * dir} -2 z" fill="${leaf}" opacity="${0.55 + i * 0.09}"/>`;
    }
    if (stage >= 5) {
      plant += `<circle cx="110" cy="${152 - h - 8}" r="9" fill="var(--gold)"/>`;
      plant += `<circle cx="110" cy="${152 - h - 8}" r="4" fill="#fff" opacity=".65"/>`;
    }
  }
  return `<svg width="220" height="180" viewBox="0 0 220 180" fill="none">
    <path d="M70 152 h80 l-8 22 h-64 z" fill="${pot}"/>
    <line x1="66" y1="152" x2="154" y2="152" stroke="${pot}" stroke-width="6" stroke-linecap="round"/>
    ${plant}
  </svg>`;
}

/* ---- تذكير واحد قبل كل صلاة بـ١٥ دقيقة (بيتفعل بس لو المتابعة مفعّلة) ---- */
const SL_REMIND_MIN = 15;

function slReminderKey(day, i) { return day + '-' + i; }

function slCheckReminders() {
  try {
    if (!salahOn()) return;
    if (typeof Notification === 'undefined' || Notification.permission !== 'granted') return;
    const S = window.Salah;
    const st = slState();
    if (!st.reminded || typeof st.reminded !== 'object') st.reminded = {};
    const today = S.today();
    const t = dayTimes(0);
    const now = Date.now();
    let changed = false;
    for (let i = 0; i < 5; i++) {
      const at = t[PRAY_IDX[i]];
      if (!at) continue;
      const remindAt = at - SL_REMIND_MIN * 60000;
      const key = slReminderKey(today, i);
      if (st.reminded[key]) continue;
      if (now >= remindAt && now < at) {
        try {
          new Notification('فاضل ١٥ دقيقة على ' + S.PRAYERS[i], {
            body: 'وقتها ' + fmtTime(at) + ' — نور بيذكّرك بهدوء.',
            tag: key
          });
        } catch (e) { }
        st.reminded[key] = 1;
        changed = true;
      }
    }
    // تنظيف مفاتيح الأيام القديمة
    Object.keys(st.reminded).forEach(k => { if (!k.startsWith(String(today))) delete st.reminded[k]; });
    if (changed) salahSave(st);
  } catch (e) { }
}

function slAskNotifications() {
  try {
    if (typeof Notification === 'undefined') return;
    if (Notification.permission === 'default') Notification.requestPermission().catch(() => { });
  } catch (e) { }
}

setInterval(slCheckReminders, 30000);
setTimeout(slCheckReminders, 4000);
