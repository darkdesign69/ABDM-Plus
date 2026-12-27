// Run: node scripts/PageHookCheck.js  (runs the injected script from PageHook.kt against fakes)
const fs = require('fs'), assert = require('assert');
const kt = fs.readFileSync(__dirname + '/../android/app/src/main/kotlin/com/abdownloadmanager/android/pages/browser/PageHook.kt', 'utf8');
const script = kt.split('SCRIPT = """')[1].split('"""')[0];
const sent = [], listeners = {};
global.location = { href: 'https://a.com/page' };
global.window = {
  abdmSniffer: { postMessage: (m) => sent.push(...JSON.parse(m)) },
  fetch: async (u) => { const r = new Response(u.includes('list') ? '#EXTM3U\n#EXTINF:1,\na.ts\n' : '<html>'); Object.defineProperty(r, 'url', { value: u }); return r; },
};
global.XMLHttpRequest = function () {};
XMLHttpRequest.prototype.open = function () {};
XMLHttpRequest.prototype.addEventListener = function (_, f) { this.load = f; };
global.document = { addEventListener: (n, f) => (listeners[n] = f) };
new Function(script)();
(async () => {
  assert.strictEqual(await (await window.fetch('https://a.com/list?id=1')).text().then((t) => t.slice(0, 7)), '#EXTM3U');
  await window.fetch('https://a.com/other');
  const x = new XMLHttpRequest(); x.open(); x.responseType = 'arraybuffer';
  x.response = new TextEncoder().encode('\uFEFF#EXTM3U\n').buffer; x.responseURL = 'https://b.com/x.txt'; x.load();
  listeners.loadedmetadata({ target: { currentSrc: 'blob:https://a.com/1', tagName: 'VIDEO' } });
  await new Promise((r) => setTimeout(r, 50));
  assert.deepStrictEqual(sent.map((s) => s.u).sort(), ['https://a.com/list?id=1', 'https://b.com/x.txt']);
  console.log('all checks passed');
})();
