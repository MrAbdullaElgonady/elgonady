/* نور الجنيدي — خدمة العمل من غير إنترنت */
const V = 'nur-v9';
const FILES = [
  './', 'index.html', 'style.css', 'app.js', 'manifest.webmanifest',
  'icons/icon-192.png', 'icons/icon-512.png',
  'fonts/naskh.ttf', 'fonts/amiriquran.ttf', 'fonts/amiri.ttf', 'fonts/ruqaa.ttf', 'fonts/kufi.ttf',
  'data/quran.txt', 'data/pages.txt', 'data/quarters.txt', 'data/sajda.txt',
  'data/adhkar.json', 'data/remember.json', 'data/privacy.md', 'data/tafsir.txt', 'data/ayat.json',
  'data/salawat.json', 'data/salah_adhkar.json',
  'salah.js', 'salah-ui.js', 'salah-extra.js',
  'shell.css', 'shell.js'
];
self.addEventListener('install', e => {
  /* كل ملف لوحده: لو ملف واحد ناقص، باقي الكاش بيكمل عادي */
  e.waitUntil(caches.open(V)
    .then(c => Promise.all(FILES.map(f => c.add(f).catch(() => 0))))
    .then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== V).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
/* الملفات الصغيرة اللي بتتغير مع كل تحديث (الصفحة والسكربتات) بتيجي من النت الأول
   عشان التحديث يوصل على طول، ولو مفيش نت بترجع من الكاش. */
const SHELL = /(^|\/)(index\.html|app\.js|style\.css|shell\.css|shell\.js|sw\.js|manifest\.webmanifest)?(\?.*)?$/;

self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  const url = new URL(e.request.url);
  const sameOrigin = url.origin === location.origin;
  const shell = sameOrigin && (e.request.mode === 'navigate' || SHELL.test(url.pathname));
  if (shell) {
    e.respondWith(
      fetch(e.request).then(res => {
        const copy = res.clone();
        caches.open(V).then(c => c.put(e.request, copy)).catch(() => {});
        return res;
      }).catch(() => caches.match(e.request).then(hit => hit || caches.match('index.html')))
    );
    return;
  }
  e.respondWith(
    caches.match(e.request).then(hit => hit || fetch(e.request).then(res => {
      const copy = res.clone();
      caches.open(V).then(c => c.put(e.request, copy)).catch(() => {});
      return res;
    }).catch(() => caches.match('index.html')))
  );
});
