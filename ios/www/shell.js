'use strict';
/* ============================================================
   نور الجنيدي — قشرة التنقل: الدراور، الشريط السفلي، فهرس المصحف
   كل الأيقونات SVG inline، مفيش صور ولا مكتبات خارجية.
   ============================================================ */
(function () {
  const html = document.documentElement;

  const IC = {
    home: '<path d="M4 11l8-7 8 7v8.5a1.5 1.5 0 0 1-1.5 1.5H5.5A1.5 1.5 0 0 1 4 19.5z"/>',
    quran: '<path d="M12 6.6C10.2 5.3 8 4.7 5.5 4.7v12.4c2.5 0 4.7.6 6.5 1.9 1.8-1.3 4-1.9 6.5-1.9V4.7c-2.5 0-4.7.6-6.5 1.9z"/><path d="M12 6.6v12.4"/>',
    ayat: '<path d="M5 4.5h9.5L19 9v10.5H5z"/><path d="M8.5 12h7M8.5 15.5h4.5"/>',
    khatma: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 2"/>',
    adhkar: '<path d="M12 3.5c2 3 5 5 5 9a5 5 0 0 1-10 0c0-4 3-6 5-9z"/>',
    tasbeeh: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="3"/>',
    salawat: '<path d="M12 3.2l2.4 4.9 5.4.8-3.9 3.8.9 5.4-4.8-2.5-4.8 2.5.9-5.4L4.2 8.9l5.4-.8z"/>',
    prayer: '<path d="M4 17h16M7 17a5 5 0 0 1 10 0"/><path d="M12 4v3M5.5 7.5l1.8 1.8M18.5 7.5l-1.8 1.8"/>',
    salahi: '<path d="M4 6h16M4 12h16M4 18h10"/>',
    wall: '<path d="M4 5.5h16v13H4z"/><path d="M4 15l4.5-4 4 3.5 3-2.5 4 3"/>',
    about: '<circle cx="12" cy="12" r="8.5"/><path d="M12 10.5v6M12 7.6v.6"/>',
    support: '<path d="M12 20s-7-4.3-7-9a3.8 3.8 0 0 1 7-2 3.8 3.8 0 0 1 7 2c0 4.7-7 9-7 9z"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-4.2-4.2"/>',
    menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
    names: '<path d="M12 3.2l2.4 4.9 5.4.8-3.9 3.8.9 5.4-4.8-2.5-4.8 2.5.9-5.4L4.2 8.9l5.4-.8z"/>',
    hadith: '<path d="M6.2 4.5h11.3a1.5 1.5 0 0 1 1.5 1.5v13.5H7.7A1.5 1.5 0 0 1 6.2 18z"/><path d="M6.2 18a1.5 1.5 0 0 1 1.5-1.5h11.3"/><path d="M10 8.4h6M10 11.4h4.2"/>',
    tasks: '<path d="M4 7h16M4 12h16M4 17h10"/>'
  };
  const svg = (k, cls) => '<svg viewBox="0 0 24 24"' + (cls ? ' class="' + cls + '"' : '') + '>' + (IC[k] || IC.home) + '</svg>';

  const SECTIONS = [
    ['القرآن', [
      ['home', 'الرئيسية', 'home'],
      ['mushaf', 'المصحف وفهارسه', 'quran', 'idx'],
      ['ayat', 'الآيات والمفضلة', 'ayat'],
      ['khatma', 'الختمة', 'khatma']
    ]],
    ['الذكر', [
      ['adhkar', 'الأذكار', 'adhkar'],
      ['tasbeeh', 'المسبحة', 'tasbeeh'],
      ['salawat', 'الصلاة على النبي', 'salawat']
    ]],
    ['الصلاة', [
      ['prayer', 'الصلاة والأذان والقبلة', 'prayer'],
      ['salahi', 'صلواتي', 'salahi']
    ]],
    ['التطبيق', [
      ['wall', 'الخلفيات والإعدادات', 'wall'],
      ['about', 'عن التطبيق', 'about'],
      ['support', 'ادعم التطبيق', 'support']
    ]]
  ];

  const SOON = [
    ['hadith', 'كلام رسولك', 'hadith'],
    ['names', 'أسماء الله الحسنى', 'names'],
    ['tasks', 'المهام', 'tasks']
  ];

  let drw, ov, bnav, cur = 'home';

  function buildDrawer() {
    ov = document.createElement('div');
    ov.className = 'drwOv';
    ov.id = 'drwOv';

    drw = document.createElement('aside');
    drw.className = 'drw';
    drw.id = 'drw';
    drw.setAttribute('aria-hidden', 'true');

    let list = '';
    SECTIONS.forEach(([sec, items]) => {
      list += '<div class="drwSec">' + sec + '</div>';
      items.forEach(([tab, label, icon, sub]) => {
        list += '<button class="drwIt" data-tab="' + tab + '"' + (sub ? ' data-idx="' + sub + '"' : '') + '>' + svg(icon) +
          '<span>' + label + '</span>' + (sub ? '<span class="cv">‹</span>' : '') + '</button>';
      });
    });
    list += '<div class="drwSec">قريبًا</div>';
    SOON.forEach(([key, label, icon]) => {
      list += '<button class="drwIt" disabled>' + svg(icon) + '<span>' + label + '</span><span class="tag">قريبًا</span></button>';
    });

    drw.innerHTML =
      '<div class="drwHd"><div class="lg">' + svg('names') + '</div>' +
      '<div class="t">نور الجنيدي<span>آيات وأذكار ومواقيت</span></div>' +
      '<button class="x" id="drwX" aria-label="إغلاق">✕</button></div>' +
      '<div class="drwSep"></div>' +
      '<div class="drwBody drwMain">' + list + '</div>' +
      '<div class="drwIdx" id="drwIdx"></div>' +
      '<div class="drwFoot"><div class="thm" id="thm">' +
      [['auto', 'حسب الجهاز'], ['light', 'فاتح'], ['dark', 'غامق']].map(([k, l]) =>
        '<button data-th="' + k + '">' + l + '</button>').join('') +
      '</div><div class="v">نور الجنيدي · بياناتك على جهازك</div></div>';

    document.body.appendChild(ov);
    document.body.appendChild(drw);

    ov.onclick = close;
    drw.querySelector('#drwX').onclick = close;
    drw.querySelectorAll('.drwIt[data-tab]').forEach(b => {
      b.onclick = () => {
        if (b.dataset.idx === 'idx') { openIndex(); return; }
        close();
        if (window.route) window.route(b.dataset.tab);
      };
    });
    drw.querySelectorAll('#thm button').forEach(b => {
      b.onclick = () => setTheme(b.dataset.th);
    });
  }

  function buildBottomNav() {
    bnav = document.createElement('nav');
    bnav.className = 'bnav';
    bnav.innerHTML = [
      ['home', 'الرئيسية', 'home'],
      ['mushaf', 'المصحف', 'quran'],
      ['adhkar', 'الأذكار', 'adhkar'],
      ['tasbeeh', 'المسبحة', 'tasbeeh']
    ].map(([tab, label, icon]) =>
      '<button data-tab="' + tab + '">' + svg(icon) + '<span>' + label + '</span><span class="dot"></span></button>').join('') +
      '<button data-more="1">' + svg('menu') + '<span>المزيد</span><span class="dot"></span></button>';
    document.body.appendChild(bnav);
    bnav.querySelectorAll('button[data-tab]').forEach(b => {
      b.onclick = () => { if (window.route) window.route(b.dataset.tab); };
    });
    bnav.querySelector('[data-more]').onclick = open;
  }

  function open() {
    try { paintTheme(); } catch (e) { }
    drw.classList.add('on'); ov.classList.add('on');
    drw.setAttribute('aria-hidden', 'false');
    document.body.style.overflow = 'hidden';
  }
  function close() {
    drw.classList.remove('on'); ov.classList.remove('on');
    drw.classList.remove('idx');
    drw.setAttribute('aria-hidden', 'true');
    document.body.style.overflow = '';
  }

  function sync(tab) {
    cur = tab || cur;
    try {
      const h = view.querySelector('h1');
      if (h && h.textContent.trim() === 'نور الجنيدي') h.style.display = 'none';
    } catch (e) { }
    drw.querySelectorAll('.drwIt[data-tab]').forEach(b => b.classList.toggle('on', b.dataset.tab === cur));
    const main4 = ['home', 'mushaf', 'adhkar', 'tasbeeh'];
    bnav.querySelectorAll('button[data-tab]').forEach(b => b.classList.toggle('on', b.dataset.tab === cur));
    const more = bnav.querySelector('[data-more]');
    if (more) more.classList.toggle('on', main4.indexOf(cur) < 0);
  }

  /* ---------------- الثيم ---------------- */
  function setTheme(t) {
    try { LS.set('theme', t); } catch (e) { }
    html.dataset.theme = t;
    paintTheme();
  }
  function paintTheme() {
    let t = 'auto';
    try { t = LS.get('theme', 'auto'); } catch (e) { }
    const box = drw.querySelector('#thm');
    if (box) box.querySelectorAll('button').forEach(b => b.classList.toggle('on', b.dataset.th === t));
  }

  /* ---------------- فهرس المصحف ---------------- */
  const JUZ = [1, 22, 42, 62, 82, 102, 122, 142, 162, 182, 202, 222, 242, 262, 282, 302, 322, 342, 362, 382,
    402, 422, 442, 462, 482, 502, 522, 542, 562, 582];
  let idxBuilt = false, idxTab = 'surah';

  function goPage(p) {
    p = Math.min(604, Math.max(1, p | 0));
    try { LS.set('page', p); } catch (e) { }
    close();
    if (window.route) window.route('mushaf');
  }

  function surahIndex() {
    const out = [];
    const q = (DATA && DATA.quran) || [];
    let last = -1;
    for (let i = 0; i < q.length; i++) {
      if (q[i].n !== last) { last = q[i].n; out.push({ n: q[i].n, i: i }); }
    }
    return out;
  }

  function openIndex() {
    drw.classList.add('idx');
    const box = drw.querySelector('#drwIdx');
    if (!idxBuilt) {
      box.innerHTML =
        '<div class="hd2"><button class="bk" id="idxBk" aria-label="رجوع">›</button><h3>المصحف وفهارسه</h3></div>' +
        '<div class="qTabs" id="qTabs">' +
        [['surah', 'سور'], ['juz', 'أجزاء'], ['page', 'صفحات'], ['marks', 'علامات']].map(([k, l]) =>
          '<button data-qt="' + k + '">' + l + '</button>').join('') + '</div>' +
        '<div class="qSearch" id="qSearch"><svg viewBox="0 0 24 24">' + IC.search + '</svg>' +
        '<input id="qQ" placeholder="دوّر على سورة أو رقم صفحة" inputmode="search"></div>' +
        '<div class="qList" id="qList"></div>';
      box.querySelector('#idxBk').onclick = () => drw.classList.remove('idx');
      box.querySelectorAll('#qTabs button').forEach(b => {
        b.onclick = () => { idxTab = b.dataset.qt; renderIdx(); };
      });
      box.querySelector('#qQ').oninput = () => renderIdx(box.querySelector('#qQ').value.trim());
      idxBuilt = true;
    }
    renderIdx();
  }

  function renderIdx(query) {
    const box = drw.querySelector('#drwIdx');
    const list = box.querySelector('#qList');
    const q = (query || '').trim();
    const search = box.querySelector('#qSearch');
    box.querySelectorAll('#qTabs button').forEach(b => b.classList.toggle('on', b.dataset.qt === idxTab));
    search.style.display = (idxTab === 'marks') ? 'none' : 'flex';

    if (!DATA || !DATA.quran) { list.innerHTML = '<div class="qEmpty">المصحف بيفتح… جرّب تاني بعد لحظة</div>'; return; }
    const names = DATA.surahNames || [];
    const curPage = (function () { try { return LS.get('page', 1); } catch (e) { return 1; } })();
    let h = '';

    if (idxTab === 'surah') {
      const idx = surahIndex();
      idx.forEach(s => {
        const name = names[s.n - 1] || '';
        if (q && !(String(s.n) === q || name.indexOf(q) >= 0)) return;
        const page = pageOf(s.i);
        h += '<button class="qRow' + (page === curPage ? ' on' : '') + '" data-p="' + page + '">' +
          '<span class="num">' + ar(s.n) + '</span><span class="nm">سورة ' + esc(name) + '</span>' +
          '<span class="mt">صفحة ' + ar(page) + '</span></button>';
      });
      if (!h) h = '<div class="qEmpty">مفيش سورة بالاسم ده</div>';
    } else if (idxTab === 'juz') {
      JUZ.forEach((p, i) => {
        if (q && !(String(i + 1) === q)) return;
        h += '<button class="qRow" data-p="' + p + '"><span class="num">' + ar(i + 1) + '</span>' +
          '<span class="nm">الجزء ' + ar(i + 1) + '</span><span class="mt">صفحة ' + ar(p) + '</span></button>';
      });
      if (!h) h = '<div class="qEmpty">اكتب رقم الجزء</div>';
    } else if (idxTab === 'page') {
      const from = Math.max(1, (parseInt(q, 10) || curPage) - 2);
      for (let p = from; p < Math.min(605, from + 40); p++) {
        h += '<button class="qRow' + (p === curPage ? ' on' : '') + '" data-p="' + p + '">' +
          '<span class="num">' + ar(p) + '</span><span class="nm">صفحة ' + ar(p) + '</span>' +
          '<span class="mt">' + (p === curPage ? 'إنت هنا' : '') + '</span></button>';
      }
      h += '<div class="qJump"><input id="qGo" type="number" min="1" max="604" placeholder="' + ar(curPage) + '">' +
        '<button class="btn small primary" id="qGoB">انتقل</button></div>';
    } else {
      let favs = [];
      try { favs = LS.get('favs', []); } catch (e) { }
      h += '<button class="qRow" data-p="' + curPage + '"><span class="num">◷</span><span class="nm">آخر موضع قرأت</span>' +
        '<span class="mt">صفحة ' + ar(curPage) + '</span></button>';
      if (!favs.length) h += '<div class="qEmpty">لسه مفيش آيات في المفضلة.<br>اضغط النجمة على أي آية تحبها.</div>';
      favs.slice(0, 40).forEach(k => {
        const [n, a] = String(k).split(':');
        h += '<button class="qRow" data-ayah="' + n + ':' + a + '"><span class="num">★</span>' +
          '<span class="nm">' + esc(names[(+n) - 1] || '') + ' · آية ' + ar(a) + '</span>' +
          '<span class="mt">مفضلة</span></button>';
      });
    }

    list.innerHTML = h;
    list.querySelectorAll('[data-p]').forEach(b => b.onclick = () => goPage(+b.dataset.p));
    list.querySelectorAll('[data-ayah]').forEach(b => b.onclick = () => {
      const [n, a] = b.dataset.ayah.split(':').map(Number);
      close();
      if (typeof openAyah === 'function') openAyah(n, a);
    });
    const goB = list.querySelector('#qGoB');
    if (goB) goB.onclick = () => goPage(+list.querySelector('#qGo').value || curPage);
  }

  /* ---------------- تشغيل ---------------- */
  function init() {
    try {
      buildDrawer();
      buildBottomNav();
      paintTheme();

      const mb = document.getElementById('menuBtn');
      if (mb) mb.onclick = open;

      document.addEventListener('keydown', e => { if (e.key === 'Escape') close(); });

      if (window.route) {
        const base = window.route;
        window.route = function (t) { base(t); try { sync(t); } catch (e) { } };
      }
      html.classList.add('shellOn');
      const want = (location.hash || '').replace('#', '');
      sync(want || 'home');
    } catch (e) {
      /* لو أي حاجة وقعت، نسيب التابات القديمة شغالة */
      html.classList.remove('shellOn');
      console.warn('shell', e);
    }
  }

  if (document.readyState === 'complete') init();
  else window.addEventListener('load', init);
})();
