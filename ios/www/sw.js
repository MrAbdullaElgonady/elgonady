/* نور الجنيدي — خدمة العمل من غير إنترنت */
const V = 'nur-v5';
const FILES = [
  './', 'index.html', 'style.css', 'shell.css', 'shell.js', 'app.js', 'manifest.webmanifest',
  'icons/icon-192.png', 'icons/icon-512.png',
  'fonts/naskh.ttf', 'fonts/amiriquran.ttf', 'fonts/amiri.ttf', 'fonts/ruqaa.ttf', 'fonts/kufi.ttf',
  'data/quran.txt', 'data/pages.txt', 'data/quarters.txt', 'data/sajda.txt',
  'data/adhkar.json', 'data/remember.json', 'data/privacy.md', 'data/tafsir.txt', 'data/ayat.json',
  'data/salawat.json', 'data/salah_adhkar.json'
];
self.addEventListener('install', e => {
  e.waitUntil(caches.open(V).then(c => c.addAll(FILES)).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== V).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  e.respondWith(
    caches.match(e.request).then(hit => hit || fetch(e.request).then(res => {
      const copy = res.clone();
      caches.open(V).then(c => c.put(e.request, copy)).catch(() => {});
      return res;
    }).catch(() => caches.match('index.html')))
  );
});
