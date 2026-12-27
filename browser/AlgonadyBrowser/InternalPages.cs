using System;

namespace AlgonadyBrowser
{
    /// <summary>الصفحات الداخلية بتتقدم من https://jb.local/... وبتتكلم مع التطبيق عبر postMessage.</summary>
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
@font-face{font-family:Tajawal;src:url('https://jb.local/fonts/tajawal-400.woff2') format('woff2');font-weight:400;font-display:swap}
@font-face{font-family:Tajawal;src:url('https://jb.local/fonts/tajawal-700.woff2') format('woff2');font-weight:700;font-display:swap}
@font-face{font-family:Tajawal;src:url('https://jb.local/fonts/tajawal-800.woff2') format('woff2');font-weight:800;font-display:swap}
:root{
  --green:#0B7A48;--green-deep:#0B3D2E;--green-soft:#DCF0E4;
  --bg:#FAF7F0;--card:#FFFFFF;--line:#E6DFCE;--text:#12261F;--muted:#6C7A73;
  --danger:#B03A2E;
  --s1:4px;--s2:8px;--s3:12px;--s4:16px;--s5:24px;--s6:32px;--s7:48px;
  --r1:10px;--r2:14px;--r3:18px;--r4:22px;
  --sh1:0 1px 2px rgba(18,38,31,.05);
  --sh2:0 6px 18px rgba(18,38,31,.08);
  --sh3:0 18px 40px rgba(11,61,46,.16);
  --t:.16s cubic-bezier(.4,0,.2,1);
}
@media (prefers-color-scheme: dark){
  :root{--green:#34D399;--green-deep:#A7F3D0;--green-soft:#123227;
        --bg:#0E1B16;--card:#14251E;--line:#24382E;--text:#E8F1EC;--muted:#8FA79C;--danger:#FF7B6B;}
}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:var(--bg);color:var(--text);
  font-family:Tajawal,"Segoe UI",Tahoma,Arial,sans-serif;font-size:14.5px;
  -webkit-font-smoothing:antialiased;text-rendering:optimizeLegibility}
input,button,select,textarea{font-family:inherit}
body{animation:fade .22s ease}
@keyframes fade{from{opacity:0;transform:translateY(6px)}to{opacity:1;transform:none}}
button,input,select,.row{transition:background-color var(--t),border-color var(--t),color var(--t),box-shadow var(--t),transform var(--t)}
.row:hover{border-color:#CFE3D6;box-shadow:var(--sh2)}
body.newtab-body{background:radial-gradient(900px 420px at 50% -120px, #E3F3E8 0%, rgba(227,243,232,0) 70%), var(--bg)}
@media (prefers-color-scheme: dark){ body.newtab-body{background:radial-gradient(900px 420px at 50% -120px, #16352A 0%, rgba(22,53,42,0) 70%), var(--bg)} }
.wrap{max-width:820px;margin:0 auto;padding:26px 24px 60px}
h1{font-size:21px;margin:0 0 18px;font-weight:800;color:var(--green-deep)}
h2{font-size:13px;color:var(--muted);font-weight:700;margin:22px 0 10px}
input[type=text],input[type=number],select{
  width:100%;height:42px;padding:0 14px;border-radius:12px;border:1px solid var(--line);
  background:var(--card);color:var(--text);font-family:Tajawal;font-size:14px;outline:none}
input:focus,select:focus{border-color:var(--green);box-shadow:0 0 0 3px var(--green-soft)}
button{border:1px solid var(--line);background:var(--card);color:var(--text);border-radius:11px;
  padding:8px 14px;font-family:Tajawal;font-size:13px;font-weight:700;cursor:pointer}
button:hover{border-color:var(--green);color:var(--green)}
button.primary{background:var(--green);border-color:var(--green);color:#fff}
button.danger:hover{border-color:var(--danger);color:var(--danger)}
.row{display:flex;align-items:center;gap:12px;padding:12px 14px;border:1px solid var(--line);
  border-radius:14px;background:var(--card);margin-bottom:9px}
.grow{flex:1;min-width:0}
.title{font-size:14px;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.sub{font-size:12px;color:var(--muted);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;
  direction:ltr;text-align:left;margin-top:2px}
.sub.rtl{direction:rtl;text-align:right}
.empty{display:flex;flex-direction:column;align-items:center;gap:var(--s3);padding:64px 20px;
  color:var(--muted);text-align:center;animation:fade .3s ease}
.empty .ic{width:76px;height:76px;border-radius:24px;background:var(--green-soft);color:var(--green);
  display:flex;align-items:center;justify-content:center}
.empty .ic svg{width:34px;height:34px}
.empty h3{font-size:16px;color:var(--text);font-weight:700;margin:0}
.empty p{font-size:13px;line-height:1.85;margin:0;max-width:380px}
.section{display:flex;align-items:center;justify-content:space-between;margin:var(--s6) var(--s1) var(--s3)}
.section .h{font-size:14px;color:var(--text);font-weight:700}
.section .c{font-size:12px;color:var(--muted)}
.cards{display:grid;grid-template-columns:repeat(auto-fill,minmax(190px,1fr));gap:10px}
.chip{display:flex;align-items:center;gap:10px;padding:10px 12px;border:1px solid var(--line);
  border-radius:var(--r2);background:var(--card);cursor:pointer;transition:all var(--t)}
.chip:hover{border-color:#CFE3D6;box-shadow:var(--sh2);transform:translateY(-1px)}
.chip .b{width:26px;height:26px;border-radius:9px;background:var(--green-soft);color:var(--green);
  display:flex;align-items:center;justify-content:center;font-size:12px;font-weight:800;flex:0 0 auto}
.chip .t{font-size:12.5px;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.chip .u{font-size:11px;color:var(--muted);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;direction:ltr;text-align:left}
.search{margin-bottom:14px}
.progress{height:6px;border-radius:4px;background:var(--green-soft);overflow:hidden;margin-top:8px}
.progress>div{height:100%;background:var(--green)}
.switch-row{display:flex;align-items:center;justify-content:space-between;gap:16px;
  padding:14px 16px;border:1px solid var(--line);border-radius:14px;background:var(--card);margin-bottom:10px}
.switch-row .desc{font-size:12.5px;color:var(--muted);margin-top:4px;max-width:560px;line-height:1.8}
.field{margin-bottom:18px}
.field label{display:block;margin-bottom:7px;font-size:13px;color:var(--muted);font-weight:700}
.switch{position:relative;width:48px;height:26px;border-radius:999px;background:var(--line);
  border:0;cursor:pointer;flex:0 0 auto;padding:0}
.switch::after{content:"";position:absolute;top:3px;right:3px;width:20px;height:20px;
  border-radius:50%;background:#fff;transition:right .15s}
.switch.on{background:var(--green)}
.switch.on::after{right:25px}
.foot{margin-top:26px;color:var(--muted);font-size:12.5px;line-height:1.9}
code{background:var(--green-soft);padding:2px 7px;border-radius:7px;font-size:12px;direction:ltr;display:inline-block}
[data-del]{opacity:0;transition:opacity .12s}
div:hover>[data-del]{opacity:1}
</style>
""";

        const string Bridge = """
<script>
const JB = {
  post(o){ try { window.chrome.webview.postMessage(o); } catch(e){} },
  on(fn){ try { window.chrome.webview.addEventListener('message', e => fn(e.data)); } catch(e){} }
};
function esc(s){ return String(s==null?'':s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); }
const EMPTY_ICONS = {
  download:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v10"/><path d="M8 11l4 4 4-4"/><path d="M5 19h14"/></svg>',
  bookmark:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M6 4h12v16l-6-4-6 4z"/></svg>',
  clock:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>',
  search:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>'
};
function emptyState(icon, title, text, actionLabel, action){
  const el = document.createElement('div');
  el.className = 'empty';
  el.innerHTML = '<div class="ic">' + (EMPTY_ICONS[icon] || '') + '</div>' +
    '<h3>' + esc(title) + '</h3><p>' + esc(text) + '</p>' +
    (actionLabel ? '<button class="primary" data-empty-btn="1">' + esc(actionLabel) + '</button>' : '');
  if (actionLabel && action) {
    const b = el.querySelector('[data-empty-btn]');
    if (b) b.addEventListener('click', action);
  }
  return el;
}
function fmtBytes(n){
  n = Number(n)||0;
  if (n < 1024) return n + ' بايت';
  if (n < 1048576) return Math.round(n/1024) + ' كيلوبايت';
  if (n < 1073741824) return (n/1048576).toFixed(1) + ' ميجا';
  return (n/1073741824).toFixed(2) + ' جيجا';
}
</script>
""";

        static string Page(string title, string body, string bodyClass)
        {
            return "<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\">" +
                   "<title>" + title + "</title>" + CommonCss + Bridge + "</head><body class=\"" + bodyClass + "\">" +
                   body + "</body></html>";
        }

        /* ------------------------------ تبويب جديد ------------------------------ */

        static readonly string NewTab = Page("تبويب جديد", """
<div style="max-width:860px;margin:0 auto;padding:54px 26px 40px;text-align:center">

  <div style="display:flex;flex-direction:column;align-items:center;gap:12px">
    <div style="width:78px;height:78px;border-radius:22px;background:#FAF7F0;border:3px solid var(--green-deep);
                overflow:hidden;position:relative;display:flex;align-items:center;justify-content:center;
                box-shadow:0 10px 28px rgba(11,61,46,.16)">
      <div style="position:absolute;top:0;left:0;right:0;height:16px;background:var(--green);display:flex;align-items:center;gap:3px;padding:0 7px">
        <span style="width:3px;height:3px;border-radius:50%;background:rgba(250,247,240,.92)"></span>
        <span style="width:3px;height:3px;border-radius:50%;background:rgba(250,247,240,.92)"></span>
        <span style="width:3px;height:3px;border-radius:50%;background:rgba(250,247,240,.92)"></span>
      </div>
      <div style="font-size:34px;font-weight:800;color:var(--green-deep);margin-top:12px;line-height:1">ج</div>
    </div>
    <div style="font-size:34px;font-weight:800;color:var(--green-deep)">متصفح الجنيدي</div>
    <div style="color:var(--muted);font-size:14.5px">كل حاجة كروم بتعملها — في متصفحك</div>
  </div>

  <div style="position:relative;max-width:620px;margin:30px auto 40px">
    <input id="q" type="text" placeholder="ابحث في الويب أو اكتب عنوان" autofocus
           style="height:56px;border-radius:28px;padding:0 54px 0 54px;font-size:15.5px;
                  box-shadow:0 8px 24px rgba(18,38,31,.07)">
    <span style="position:absolute;top:18px;right:20px;color:var(--green)">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
        <circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>
    </span>
    <span id="mic" title="بحث صوتي" style="position:absolute;top:15px;left:18px;width:28px;height:28px;border-radius:50%;
          background:var(--green-soft);color:var(--green);display:flex;align-items:center;justify-content:center;cursor:pointer">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
        <rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0"/><path d="M12 18v3"/></svg>
    </span>
  </div>

  <div style="display:flex;align-items:center;justify-content:space-between;margin:0 4px 14px">
    <span style="font-size:13.5px;color:var(--muted);font-weight:700">اختصاراتي</span>
    <button id="add" style="background:transparent;border:0;color:var(--green)">+ أضف اختصار</button>
  </div>

  <div id="grid" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(118px,1fr));gap:14px"></div>

  <div class="section" id="top-sec" style="display:none"><span class="h">الأكثر زيارة</span><span class="c">من تاريخك</span></div>
  <div id="topsites" class="cards"></div>

  <div class="section" id="recent-sec" style="display:none"><span class="h">آخر ما قفلته</span><span class="c">تابات مقفولة</span></div>
  <div id="recent" class="cards"></div>

  <div class="foot" id="hint" style="margin-top:34px"></div>
</div>
<script>
const COLORS = ['#0B7A48','#1F6F5C','#8A6B2F','#3F6FA8','#B03A2E','#4B4F9E'];
JB.on(d => {
  if (d.type === 'shortcuts') render(d.items || []);
  if (d.type === 'topsites') renderChips('topsites', d.items || [], 'top-sec');
  if (d.type === 'recent') renderChips('recent', d.items || [], 'recent-sec');
  if (d.type === 'settings' && d.engineName){
    document.getElementById('hint').innerHTML = 'محرك البحث: <b style="color:var(--green)">' + esc(d.engineName) + '</b>' +
      (d.version ? ' — النسخة ' + esc(d.version) + ' تجريبية' : '');
  }
});
function render(items){
  const grid = document.getElementById('grid');
  if (!items.length){
    grid.innerHTML = '';
    const e = emptyState('bookmark', 'مفيش اختصارات لسه', 'ضيف صفحاتك اللي بتفتحها كل يوم عشان تبقى على بعد ضغطة واحدة.', 'أضف أول اختصار', () => JB.post({cmd:'addShortcutPrompt'}));
    e.style.gridColumn = '1/-1';
    grid.appendChild(e);
    return;
  }
  grid.innerHTML = items.map((s,i) => {
    const c = COLORS[i % COLORS.length];
    return '<div style="position:relative;background:var(--card);border:1px solid var(--line);border-radius:18px;' +
      'padding:18px 10px 14px;display:flex;flex-direction:column;align-items:center;gap:10px;cursor:pointer">' +
      '<div data-open="' + i + '" style="display:flex;flex-direction:column;align-items:center;gap:10px;width:100%">' +
        '<div style="width:44px;height:44px;border-radius:14px;background:' + c + ';color:#fff;display:flex;' +
          'align-items:center;justify-content:center;font-size:19px;font-weight:800">' +
          esc((s.title||'؟').trim().charAt(0)) + '</div>' +
        '<div style="font-size:12.5px;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:100%">' +
          esc(s.title||s.url) + '</div>' +
      '</div>' +
      '<button data-del="' + i + '" title="حذف" style="position:absolute;top:6px;left:6px;border:0;background:transparent;' +
        'color:var(--muted);padding:0 4px;font-size:14px">×</button>' +
    '</div>';
  }).join('');
  grid.querySelectorAll('[data-open]').forEach(el => el.addEventListener('click', () => {
    const s = items[Number(el.dataset.open)]; JB.post({cmd:'navigate', url:s.url, newTab:false});
  }));
  grid.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', (ev) => {
    ev.stopPropagation();
    const s = items[Number(el.dataset.del)]; JB.post({cmd:'deleteShortcut', id:s.id});
  }));
}
function renderChips(hostId, items, secId){
  const host = document.getElementById(hostId);
  const sec = document.getElementById(secId);
  if (!items.length){ host.innerHTML=''; sec.style.display='none'; return; }
  sec.style.display='flex';
  host.innerHTML = items.map((it,i) =>
    '<div class="chip" data-i="'+i+'"><div class="b">'+esc((it.title||it.host||'?').trim().charAt(0))+'</div>'+
    '<div style="min-width:0"><div class="t">'+esc(it.title||it.url)+'</div>'+
    '<div class="u">'+esc(it.host||it.url)+'</div></div></div>').join('');
  host.querySelectorAll('.chip').forEach(el => el.addEventListener('click', () => {
    const it = items[Number(el.dataset.i)];
    JB.post({cmd:'navigate', url:it.url, newTab:false});
  }));
}
document.getElementById('q').addEventListener('keydown', e => {
  if (e.key === 'Enter'){ const v = e.target.value.trim(); if (v) JB.post({cmd:'navigate', url:v, newTab:false}); }
});
document.getElementById('mic').addEventListener('click', () => JB.post({cmd:'voiceSearch'}));
document.getElementById('add').addEventListener('click', () => JB.post({cmd:'addShortcutPrompt'}));
JB.post({cmd:'init', page:'newtab'});
</script>
""", "newtab-body");

        /* --------------------------- الإشارات المرجعية -------------------------- */

        static readonly string Bookmarks = Page("الإشارات المرجعية", """
<div class="wrap">
<h1>الإشارات المرجعية</h1>
<div class="search"><input id="q" type="text" placeholder="ابحث في الإشارات"></div>
<div id="list"></div>
</div>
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
  host.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', () => JB.post({cmd:'deleteBookmark', id: el.dataset.del})));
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
""", "");

        /* -------------------------------- التاريخ ------------------------------- */

        static readonly string History = Page("التاريخ", """
<div class="wrap">
<h1>التاريخ</h1>
<div class="search"><input id="q" type="text" placeholder="ابحث في التاريخ"></div>
<div id="list"></div>
<div style="text-align:center;margin-top:22px"><button class="danger" id="clear">امسح كل التاريخ</button></div>
</div>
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
  if (!list.length){
    host.innerHTML = '';
    host.appendChild(q
      ? emptyState('search', 'مفيش نتائج', 'مفيش زيارة تطابق «' + q + '». جرّب كلمة تانية أو امسح البحث.', 'امسح البحث', () => { document.getElementById('q').value=''; render(); })
      : emptyState('clock', 'مفيش زيارات مسجلة', 'أي صفحة تفتحها هتتسجل هنا، وتقدر تدور فيها أو تمسحها في أي وقت.',
          'ابدأ التصفح', () => JB.post({cmd:'navigate', url:'https://jb.local/newtab', newTab:false})));
    return;
  }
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
  host.querySelectorAll('[data-del]').forEach(el => el.addEventListener('click', () => JB.post({cmd:'deleteHistory', id: el.dataset.del})));
}
document.getElementById('q').addEventListener('input', render);
document.getElementById('clear').addEventListener('click', () => {
  if (confirm('تمسح كل التاريخ؟')) JB.post({cmd:'clearHistory'});
});
JB.post({cmd:'init', page:'history'});
</script>
""", "");

        /* ------------------------------- التحميلات ------------------------------- */

        static readonly string Downloads = Page("التحميلات", """
<div class="wrap">
<h1>التحميلات</h1>
<div id="list"></div>
</div>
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
  if (!items || !items.length){
    host.innerHTML = '';
    host.appendChild(emptyState('download', 'مفيش تحميلات لسه', 'أي ملف تنزّله من أي صفحة هيظهر هنا، وتقدر توقف التحميل وتكمّله أو تفتحه من نفس المكان.',
      'اتصفح دلوقتي', () => JB.post({cmd:'navigate', url:'https://jb.local/newtab', newTab:false})));
    return;
  }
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
""", "");

        /* -------------------------------- الإعدادات ------------------------------ */

        static readonly string Settings = Page("الإعدادات", """
<div class="wrap">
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
  <div class="desc">لو الشاشة بتبقى بيضا أو الصفحات بتهنج، اقفله. هيشتغل بالمعالج بدل الكارت — أبطأ شوية في الفيديو بس أثبت على الكروت القديمة زي Intel HD 3000.</div>
</div><button class="switch" id="gpu"></button></div>

<div class="field"><label>حجم الخط في الصفحات (%)</label>
  <input type="number" id="zoom" min="50" max="200" step="10">
</div>

<div class="field"><label>الصفحة الرئيسية (اختياري)</label>
  <input type="text" id="home" dir="auto" placeholder="اتركه فاضي عشان تفتح صفحة الاختصارات">
</div>

<div class="switch-row"><div>
  <div>المتصفح الافتراضي</div>
  <div class="desc" id="defDesc">جاري التحقق...</div>
</div><button id="defBtn">افتح إعدادات ويندوز</button></div>

<div class="foot">
  <div>النسخة: <code id="ver">—</code></div>
  <div>محرك العرض: <code id="core">—</code></div>
  <div style="margin-top:12px"><button id="diagBtn">افتح صفحة التشخيص</button></div>
</div>
</div>
<script>
JB.on(d => {
  if (d.type === 'settings'){
    const s = d.settings || {};
    document.getElementById('engine').value = s.searchEngine || 'google';
    document.getElementById('adblock').classList.toggle('on', !!s.adblock);
    document.getElementById('dark').classList.toggle('on', !!s.darkMode);
    document.getElementById('gpu').classList.toggle('on', !!s.gpuEnabled);
    document.getElementById('zoom').value = s.fontSize || 100;
    document.getElementById('home').value = s.homePage || '';
    if (d.version) document.getElementById('ver').textContent = d.version;
    const defDesc = document.getElementById('defDesc');
    if (d.defaultBrowser) {
      defDesc.textContent = 'متصفح الجنيدي هو المتصفح الافتراضي دلوقتي — أي لينك هيفتح فيه.';
    } else if (d.installed) {
      defDesc.textContent = 'مش المتصفح الافتراضي. ويندوز ١٠ بيسيب الاختيار للمستخدم، فافتح الإعدادات واختاره من «تطبيقات الويب».';
    } else {
      defDesc.textContent = 'التطبيق مش متثبت، فمش مسجّل عند ويندوز. ثبّته الأول عشان تقدر تخليه الافتراضي.';
    }
    if (d.coreVersion) document.getElementById('core').textContent = d.coreVersion;
  }
});
function set(k, v){ JB.post({cmd:'setSetting', key:k, value:v}); }
document.getElementById('engine').addEventListener('change', e => set('searchEngine', e.target.value));
document.getElementById('adblock').addEventListener('click', e => { const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('adblock', on); });
document.getElementById('dark').addEventListener('click', e => { const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('darkMode', on); });
document.getElementById('gpu').addEventListener('click', e => { const on = !e.target.classList.contains('on'); e.target.classList.toggle('on', on); set('gpu', on); });
document.getElementById('zoom').addEventListener('change', e => { const v = Math.max(50, Math.min(200, Number(e.target.value)||100)); set('fontSize', v); });
document.getElementById('home').addEventListener('change', e => set('homePage', e.target.value.trim()));
document.getElementById('defBtn').addEventListener('click', () => JB.post({cmd:'openDefaultApps'}));
document.getElementById('diagBtn').addEventListener('click', () => JB.post({cmd:'navigate', url:'https://jb.local/diag', newTab:false}));
JB.post({cmd:'init', page:'settings'});
</script>
""", "");

        /* ------------------------------- التشخيص -------------------------------- */

        static readonly string Diag = Page("التشخيص", """
<div class="wrap">
<h1>التشخيص</h1>
<div style="color:var(--muted);font-size:13px;line-height:1.9;margin-bottom:16px">
الأرقام دي بتتقاس على الجهاز نفسه وقت الفتح. صوّر الشاشة دي وابعتها زي ما هي.
</div>
<div id="box"></div>
<div style="margin-top:18px;display:flex;gap:8px;flex-wrap:wrap">
  <button class="primary" id="again">قياس الآن</button>
  <button id="save">احفظ في ملف</button>
  <button id="crashOpen">افتح ملف الكراشات</button>
  <button id="crashCopy">انسخ آخر ٥٠ سطر</button>
</div>
<div class="foot" id="file"></div>
</div>
<script>
JB.on(d => {
  if (d.type === 'diag'){
    const rows = (d.rows || []).map(r =>
      '<div class="row"><div class="grow"><div class="title">' + esc(r[0]) + '</div></div>' +
      '<div style="font-size:14px;font-weight:700;direction:ltr">' + esc(r[1]) + '</div></div>').join('');
    document.getElementById('box').innerHTML = rows;
    if (d.file) document.getElementById('file').textContent = 'ملف التشخيص: ' + d.file;
  }
});
document.getElementById('again').addEventListener('click', () => JB.post({cmd:'measure'}));
document.getElementById('save').addEventListener('click', () => JB.post({cmd:'measure', save:true}));
document.getElementById('crashOpen').addEventListener('click', () => JB.post({cmd:'openCrashLog'}));
document.getElementById('crashCopy').addEventListener('click', () => JB.post({cmd:'copyCrashTail'}));
JB.post({cmd:'init', page:'diag'});
</script>
""", "");

        static readonly string NotFound = Page("صفحة غير موجودة", """
<div class="wrap"><h1>الصفحة مش موجودة</h1><div class="empty">مفيش صفحة داخلية بالاسم ده.</div></div>
""", "");
    }
}
