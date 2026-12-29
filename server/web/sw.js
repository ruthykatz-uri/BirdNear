// Keeps the page on the iPhone, so that identifying works without internet, as in the Android app.
// The page itself is taken from the internet when there is one, so a new version shows at once. The
// models and libraries are large and are kept: a new model has a new address (see ml.js).
const CACHE = 'birdnear-1';

self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()));

self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);
  const library = url.origin === 'https://www.gstatic.com'
    && url.pathname.startsWith('/firebasejs/');
  const own = url.origin === self.location.origin;
  if (request.method !== 'GET' || (!own && !library)
      || (own && url.pathname.startsWith('/__/') && !url.pathname.endsWith('init.json'))) {
    return;
  }
  const keptFirst = library || url.pathname.includes('/models/') || url.pathname.includes('/wasm/');
  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    const kept = await cache.match(request);
    if (keptFirst && kept) {
      return kept;
    }
    try {
      const answer = await fetch(request);
      if (answer.ok) {
        cache.put(request, answer.clone());
      }
      return answer;
    } catch (error) {
      if (kept) {
        return kept;
      }
      throw error;
    }
  })());
});
