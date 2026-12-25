using System.Collections.Generic;

namespace AlgonadyBrowser
{
    /// <summary>
    /// الصفحات الداخلية بتتقدم من https://jb.local/... وبتتكلم مع التطبيق عبر postMessage.
    /// </summary>
    public static class InternalPages
    {
        public const string Host = "https://jb.local/";

        public static string Get(string path)
        {
            switch ((path ?? "").Trim('/').ToLowerInvariant())
            {
                case "":
                case "newtab": return NewTab;
                case "bookmarks": return Bookmarks;
                case "history": return History;
                case "downloads": return Downloads;
                case "settings": return Settings;
                case "diag": return Diag;
                default: return NotFound;
            }
        }

        const string CommonCss = """
<style>
:root{
  --bg:#f2f4f7;--card:#ffffff;--text:#16202b;--muted:#64748b;--line:#d7dee8;
  --accent:#1a73e8;--accent-soft:#e8f0fe;--danger:#d93025;
}
@media (prefers-color-scheme: dark){
  :root{--bg:#0f1319;--card:#161c24;--text:#e8eef6;--muted:#93a1b3;--line:#2a3442;
        --accent:#7aa7ff;--accent-soft:#1e2a3d;--danger:#ff6b5e;}
}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:var(--bg);color:var(--text);
  font-family:"Segoe UI","Tahoma","Arial",sans-serif;font-size:14px}
.wrap{max-width:860px;margin:0 auto;padding:26px 22px 60px}
h1{font-size:20px;margin:0 0 16px;font-weight:600}
h2{font-size:13px;color:var(--muted);font-weight:600;margin:22px 0 10px}
input[type=text],input[type=number],select{
  width:100%;height:38px;padding:0 12px;border-radius:10px;border:1px solid var(--line);
  background:var(--card);color:var(--text);font:inherit;outline:none}
input:focus,select:focus{border-color:var(--accent)}
button{border:1px solid var(--line);background:var(--card);color:var(--text);
  border-radius:9px;padding:7px 13px;font:inherit;font-size:12.5px;cursor:pointer}
button:hover{border-color:var(--accent);color:var(--accent)}
button.primary{background:var(--accent);border-color:var(--accent);color:#fff}
button.danger:hover{border-color:var(--danger);color:var(--danger)}
.row{display:flex;align-items:center;gap:12px;padding:11px 13px;border:1px solid var(--line);
  border-radius:11px;background:var(--card);margin-bottom:8px}
.grow{flex:1;min-width:0}
.title{font-size:13.5px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.sub{font-size:11.5px;color:var(--muted);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;
  direction:ltr;text-align:left}
.sub.rtl{direction:rtl;text-align:right}
.empty{color:var(--muted);text-align:center;padding:44px 10px;font-size:13px}
.search{margin-bottom:14px}
.progress{height:5px;border-radius:3px;background:var(--line);overflow:hidden;margin-top:7px}
.progress>div{height:100%;background:var(--accent)}
.switch-row{display:flex;align-items:center;justify-content:space-between;gap:16px;
  padding:12px 14px;border:1px solid var(--line);border-radius:11px;background:var(--card);margin-bottom:10px}
.switch-row .desc{font-size:12px;color:var(--muted);margin-top:3px;max-width:560px;line-height:1.7}
.field{margin-bottom:16px}
.field label{display:block;margin-bottom:6px;font-size:13px;color:var(--muted)}
.switch{position:relative;width:46px;height:25px;border-radius:999px;background:var(--line);
  border:0;cursor:pointer;flex:0 0 auto;padding:0}
.switch::after{content:"";position:absolute;top:3px;right:3px;width:19px;height:19px;
  border-radius:50%;background:#fff;transition:right .15s}
.switch.on{background:var(--accent)}
.switch.on::after{right:24px}
.foot{margin-top:26px;color:var(--muted);font-size:12px;line-height:1.9}
code{background:var(--accent-soft);padding:2px 6px;border-radius:6px;font-size:12px}
</style>
""";

        const string Bridge = """
<script>
const JB = {
  post(o){ try { window.chrome.webview.postMessage(o); } catch(e){} },
  on(fn){ try { window.chrome.webview.addEventListener('message', e => fn(e.data)); } catch(e){} }
};
function esc(s){ return String(s==null?'':s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); }
function fmtBytes(n){
  n = Number(n)||0;
  if (n < 1024) return n + ' بايت';
  if (n < 1048576) return Math.round(n/1024) + ' كيلوبايت';
  if (n < 1073741824) return (n/1048576).toFixed(1) + ' ميجا';
  return (n/1073741824).toFixed(2) + ' جيجا';
}
</script>
""";

        static string Page(string title, string body)
        {
            return "<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">" +
                   "<title>" + title + "</title>" + CommonCss + "</head><body>" +
                   "<div class=\"wrap\">" + body + "</div>" + Bridge + "</body></html>";
        }

        /* ------------------------------ تبويب جديد ------------------------------ */

        static readonly string NewTab = Page("تبويب جديد", """
<div style="text-align:center;padding-top:40px">
  <div style="font-size:30px;font-weight:700">متصفح الجنيدي</div>
  <div style="color:var(--muted);margin-top:8px;font-size:14px">ابحث أو اكتب عنوان موقع</div>
  <div style="max-width:560px;margin:24px auto 34px">
    <input id="q" type="text" placeholder="ابحث في الويب أو اكتب عنوان" autofocus
           style="height:48px;border-radius:24px;text-align:center;font-size:15px">
  </div>
</div>
<div style="display:flex;align-items:center;justify-content:space-between;margin:0 4px 12px">
  <span style="font-size:12.5px;color:var(--muted)">اختصاراتي</span>
  <button id="add">أضف اختصار</button>
</div>
<div id="grid" style="display:grid;grid-template-columns:repeat(auto-fill,minmax(100px,1fr));gap:12px"></div>
<div class="foot" id="hint"></div>
<script>
JB.on(d => {
  if (d.type === 'shortcuts') render(d.items || []);
  if (d.type === 'settings') { document.getElementById('hint').textContent = d.engineName ? ('محرك البحث: ' + d.engineName) : ''; }
});
function render(items){
  const grid = document.getElementById('grid');
  if (!items.length){
    grid.innerHTML = '<div class="empty" style="grid-column:1/-1">مفيش اختصارات لسه. دوس «أضف اختصار».</div>';
    return;
  }
  grid.innerHTML = items.map((s,i) =>
    '<div class="row" style="flex-direction:column;align-items:center;padding:14px 8px;position:relative;margin:0">' +
      '<div data-open="' + i + '" style="cursor:pointer;text-align:center;width:100%">' +
        '<div style="width:40px;height:40px;border-radius:50%;background:var(--accent-soft);color:var(--accent);' +
          'display:flex;align-items:center;justify-content:center;margin:0 auto 8px;font-size:17px;font-weight:700">' +
          esc((s.title||'؟').trim().charAt(0)) + '</div>' +
        '<div style="font-size:12px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">' + esc(s.title||s.url) + '</div>' +
      '</div>' +
      '<button data-del="' + i + '" style="position:absolute;top:4px;left:4px;padding:1px 6px;font-size:11px">×</button>' +
    '</div>').join('');
  grid.querySelectorAll('[data-open]').forEach(el => el.addEventListener('click', () => {
    const s = items[Number(el.dataset.open)]; JB.post({cmd:'navigate', url:s.url, newTab:false});
  }));
  grid.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', () => {
    const s = items[Number(el.dataset.del)]; JB.post({cmd:'deleteShortcut', id:s.id});
  }));
}
document.getElementById('q').addEventListener('keydown', e => {
  if (e.key === 'Enter'){ const v = e.target.value.trim(); if (v) JB.post({cmd:'navigate', url:v, newTab:false}); }
});
document.getElementById('add').addEventListener('click', () => JB.post({cmd:'addShortcutPrompt'}));
JB.post({cmd:'init', page:'newtab'});
</script>
""");

        /* --------------------------- الإشارات المرجعية -------------------------- */

        static readonly string Bookmarks = Page("الإشارات المرجعية", """
<h1>الإشارات المرجعية</h1>
<div class="search"><input id="q" type="text" placeholder="ابحث في الإشارات"></div>
<div id="list"></div>
<script>
let items = [];
JB.on(d => { if (d.type === 'bookmarks'){ items = d.items || []; render(); } });
function render(){
  const q = document.getElementById('q').value.trim().toLowerCase();
  const list = items.filter(b => !q || (b.title+' '+b.url+' '+(b.folder||'')).toLowerCase().includes(q));
  const host = document.getElementById('list');
  if (!list.length){ host.innerHTML = '<div class="empty">مفيش إشارات هنا. افتح أي صفحة ودوس النجمة.</div>'; return; }
  const groups = {};
  list.forEach(b => { const k = b.folder || 'بدون مجلد'; (groups[k] = groups[k] || []).push(b); });
  host.innerHTML = Object.keys(groups).sort().map(folder =>
    '<h2>' + esc(folder) + ' (' + groups[folder].length + ')</h2>' +
    groups[folder].map(b =>
      '<div class="row"><div class="grow"><div class="title">' + esc(b.title) + '</div>' +
      '<div class="sub">' + esc(b.url) + '</div></div>' +
      '<button data-open="' + esc(b.id) + '">فتح</button>' +
      '<button data-folder="' + esc(b.id) + '">نقل</button>' +
      '<button class="danger" data-del="' + esc(b.id) + '">حذف</button></div>').join('')
  ).join('');
  host.querySelectorAll('[data-open]').forEach(el => el.addEventListener('click', () => {
    const b = items.find(x => x.id === el.dataset.open);
    if (b) JB.post({cmd:'navigate', url:b.url, newTab:false});
  }));
  host.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', () => {
    JB.post({cmd:'deleteBookmark', id: el.dataset.del});
  }));
  host.querySelectorAll('[data-folder]').forEach(el => el.addEventListener('click', () => {
    const b = items.find(x => x.id === el.dataset.folder);
    const folder = prompt('اسم المجلد (سيبه فاضي لو من غير مجلد)', b ? (b.folder||'') : '');
    if (folder === null) return;
    JB.post({cmd:'setBookmarkFolder', id: el.dataset.folder, folder: folder});
  }));
}
document.getElementById('q').addEventListener('input', render);
JB.post({cmd:'init', page:'bookmarks'});
</script>
""");

        /* -------------------------------- التاريخ ------------------------------- */

        static readonly string History = Page("التاريخ", """
<h1>التاريخ</h1>
<div class="search"><input id="q" type="text" placeholder="ابحث في التاريخ"></div>
<div id="list"></div>
<div style="text-align:center;margin-top:22px"><button class="danger" id="clear">امسح كل التاريخ</button></div>
<script>
let items = [];
JB.on(d => { if (d.type === 'history'){ items = d.items || []; render(); } });
function dayLabel(ts){
  const d = new Date(ts);
  try { return d.toLocaleDateString('ar-EG', {weekday:'long', day:'numeric', month:'long'}); }
  catch(e){ return d.toLocaleDateString(); }
}
function render(){
  const q = document.getElementById('q').value.trim().toLowerCase();
  const list = items.filter(h => !q || (h.title+' '+h.url).toLowerCase().includes(q)).slice(0, 500);
  const host = document.getElementById('list');
  if (!list.length){ host.innerHTML = '<div class="empty">مفيش زيارات مسجلة' + (q?' تطابق بحثك':' لسه') + '.</div>'; return; }
  let last = '';
  host.innerHTML = list.map(h => {
    const day = dayLabel(h.ts);
    let out = '';
    if (day !== last){ out += '<h2>' + esc(day) + '</h2>'; last = day; }
    out += '<div class="row"><div class="grow"><div class="title">' + esc(h.title) + '</div>' +
      '<div class="sub">' + esc(h.url) + '</div></div>' +
      '<button data-open="' + esc(h.id) + '">فتح</button>' +
      '<button class="danger" data-del="' + esc(h.id) + '">حذف</button></div>';
    return out;
  }).join('');
  host.querySelectorAll('[data-open]').forEach(el => el.addEventListener('click', () => {
    const h = items.find(x => x.id === el.dataset.open);
    if (h) JB.post({cmd:'navigate', url:h.url, newTab:false});
  }));
  host.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', () => {
    JB.post({cmd:'deleteHistory', id: el.dataset.del});
  }));
}
document.getElementById('q').addEventListener('input', render);
document.getElementById('clear').addEventListener('click', () => {
  if (confirm('تمسح كل التاريخ؟')) JB.post({cmd:'clearHistory'});
});
JB.post({cmd:'init', page:'history'});
</script>
""");

        /* ------------------------------- التحميلات ------------------------------- */

        static readonly string Downloads = Page("التحميلات", """
<h1>التحميلات</h1>
<div id="list"></div>
<script>
function stateLabel(s){
  if (s === 'progressing') return 'جاري التحميل';
  if (s === 'paused') return 'متوقف مؤقتًا';
  if (s === 'completed') return 'خلص';
  if (s === 'cancelled') return 'اتلغى';
  if (s === 'interrupted') return 'اتقطع';
  return s || '';
}
function render(items){
  const host = document.getElementById('list');
  if (!items || !items.length){ host.innerHTML = '<div class="empty">مفيش تحميلات لسه. أي ملف تنزّله هيظهر هنا.</div>'; return; }
  host.innerHTML = items.map(d => {
    const total = Number(d.total)||0, got = Number(d.received)||0;
    const pct = total > 0 ? Math.min(100, Math.round(got/total*100)) : 0;
    const running = d.state === 'progressing' || d.state === 'paused';
    let buttons = '';
    if (d.state === 'progressing') buttons += '<button data-do="pause" data-id="' + esc(d.id) + '">إيقاف مؤقت</button>';
    if (d.state === 'paused') buttons += '<button data-do="resume" data-id="' + esc(d.id) + '">استكمال</button>';
    if (running) buttons += '<button class="danger" data-do="cancel" data-id="' + esc(d.id) + '">إلغاء</button>';
    if (d.state === 'completed') buttons += '<button data-do="open" data-id="' + esc(d.id) + '">فتح</button>' +
      '<button data-do="show" data-id="' + esc(d.id) + '">المجلد</button>';
    buttons += '<button data-do="remove" data-id="' + esc(d.id) + '">إزالة</button>';
    return '<div class="row"><div class="grow">' +
      '<div class="title">' + esc(d.fileName || 'ملف') + '</div>' +
      '<div class="sub rtl">' + stateLabel(d.state) + ' — ' +
        (d.state === 'completed' ? fmtBytes(total||got) : (fmtBytes(got) + ' من ' + fmtBytes(total))) + '</div>' +
      (running ? '<div class="progress"><div style="width:' + pct + '%"></div></div>' : '') +
      '</div>' + buttons + '</div>';
  }).join('');
  host.querySelectorAll('[data-do]').forEach(el => el.addEventListener('click', () => {
    JB.post({cmd:'downloadAction', id: el.dataset.id, action: el.dataset.do});
  }));
}
JB.on(d => { if (d.type === 'downloads') render(d.items); });
JB.post({cmd:'init', page:'downloads'});
</script>
""");

        /* -------------------------------- الإعدادات ------------------------------ */

        static readonly string Settings = Page("الإعدادات", """
<h1>الإعدادات</h1>

<div class="field"><label>محرك البحث</label>
  <select id="engine">
    <option value="google">جوجل</option>
    <option value="bing">بينج</option>
    <option value="duckduckgo">دك دك جو</option>
  </select>
</div>

<div class="switch-row"><div>
  <div>مانع الإعلانات والمتتبعات</div>
  <div class="desc">بيمنع طلبات الشبكة لسيرفرات الإعلانات المعروفة قبل ما تتحمّل. مش بيحقن سكربتات في الصفحات.</div>
</div><button class="switch" id="adblock"></button></div>

<div class="switch-row"><div>
  <div>الوضع الليلي</div>
  <div class="desc">بيغيّر شكل المتصفح والصفحات الداخلية للغامق.</div>
</div><button class="switch" id="dark"></button></div>

<div class="switch-row"><div>
  <div>تسريع الرسومات (GPU)</div>
  <div class="desc">لو الشاشة بتبقى بيضا أو الصفحات بتهنج، اقفله. هيشتغل بالمعالج بدل الكارت، أبطأ شوية في الفيديو بس أثبت على الكروت القديمة.</div>
</div><button class="switch" id="gpu"></button></div>

<div class="field"><label>حجم الخط في الصفحات (%)</label>
  <input type="number" id="zoom" min="50" max="200" step="10">
</div>

<div class="field"><label>الصفحة الرئيسية (اختياري)</label>
  <input type="text" id="home" dir="auto" placeholder="اتركه فاضي عشان تفتح صفحة الاختصارات">
</div>

<div class="foot">
  <div>النسخة: <code id="ver">0.1.0 — نسخة تجريبية</code></div>
  <div>محرك العرض: <code id="core">—</code></div>
  <div style="margin-top:10px"><button id="diagBtn">افتح صفحة التشخيص</button></div>
</div>

<script>
let s = {};
JB.on(d => {
  if (d.type === 'settings'){
    s = d.settings || {};
    document.getElementById('engine').value = s.searchEngine || 'google';
    document.getElementById('adblock').classList.toggle('on', !!s.adblock);
    document.getElementById('dark').classList.toggle('on', !!s.darkMode);
    document.getElementById('gpu').classList.toggle('on', !!s.gpu);
    document.getElementById('zoom').value = s.fontSize || 100;
    document.getElementById('home').value = s.homePage || '';
    if (d.version) document.getElementById('ver').textContent = d.version;
    if (d.coreVersion) document.getElementById('core').textContent = d.coreVersion;
  }
});
function set(k, v){ JB.post({cmd:'setSetting', key:k, value:v}); }
document.getElementById('engine').addEventListener('change', e => set('searchEngine', e.target.value));
document.getElementById('adblock').addEventListener('click', e => {
  const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('adblock', on);
});
document.getElementById('dark').addEventListener('click', e => {
  const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('darkMode', on);
});
document.getElementById('gpu').addEventListener('click', e => {
  const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('gpu', on);
});
document.getElementById('zoom').addEventListener('change', e => {
  const v = Math.max(50, Math.min(200, Number(e.target.value)||100)); set('fontSize', v);
});
document.getElementById('home').addEventListener('change', e => set('homePage', e.target.value.trim()));
document.getElementById('diagBtn').addEventListener('click', () => JB.post({cmd:'navigate', url:'https://jb.local/diag', newTab:false}));
JB.post({cmd:'init', page:'settings'});
</script>
""");

        /* ------------------------------- التشخيص -------------------------------- */

        static readonly string Diag = Page("التشخيص", """
<h1>التشخيص</h1>
<div style="color:var(--muted);font-size:12.5px;line-height:1.9;margin-bottom:16px">
الأرقام دي بتتقاس على الجهاز نفسه وقت الفتح. صوّر الشاشة دي وابعتها زي ما هي.
</div>
<div id="box"></div>
<div style="margin-top:18px;display:flex;gap:8px">
  <button class="primary" id="again">قياس الآن</button>
  <button id="save">احفظ في ملف</button>
</div>
<div class="foot" id="file"></div>
<script>
JB.on(d => {
  if (d.type === 'diag'){
    const rows = (d.rows || []).map(r =>
      '<div class="row"><div class="grow"><div class="title">' + esc(r[0]) + '</div></div>' +
      '<div style="font-size:13.5px;font-weight:600;direction:ltr">' + esc(r[1]) + '</div></div>').join('');
    document.getElementById('box').innerHTML = rows;
    if (d.file) document.getElementById('file').textContent = 'ملف التشخيص: ' + d.file;
  }
});
document.getElementById('again').addEventListener('click', () => JB.post({cmd:'measure'}));
document.getElementById('save').addEventListener('click', () => JB.post({cmd:'measure', save:true}));
JB.post({cmd:'init', page:'diag'});
</script>
""");

        static readonly string NotFound = Page("صفحة غير موجودة", """
<h1>الصفحة مش موجودة</h1>
<div class="empty">مفيش صفحة داخلية بالاسم ده.</div>
""");
    }
}
