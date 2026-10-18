/* Capture the existing prototype without changing its source or saved user data. */
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const crypto = require('node:crypto');
const root = path.resolve(__dirname, '../..');
const output = path.join(root, 'android/design-reference');
const home = process.argv.includes('--home');
const learn = process.argv.includes('--learn');
const result = process.argv.includes('--result');
const single = home || learn || result;
const screenName = home ? 'home' : learn ? 'learn' : result ? 'result' : 'onboarding';
const profile = path.join(root, '.tmp', 'onboarding-reference-' + Date.now());
fs.mkdirSync(output, { recursive: true });
const chrome = process.env.HANNUN_CHROME || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
let child, socket;
(async () => {
  child = spawn(chrome, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { windowsHide: true });
  const endpoint = await new Promise((resolve, reject) => {
    let log = '';
    const timer = setTimeout(() => reject(new Error('Chrome startup timed out')), 20000);
    child.on('error', reject);
    child.stderr.on('data', data => { log += data; const match = log.match(/DevTools listening on (ws:\/\/[^\s]+)/); if (match) { clearTimeout(timer); resolve(match[1]); } });
  });
  socket = new WebSocket(endpoint);
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
  let sequence = 0;
  const pending = new Map();
  socket.onmessage = event => {
    const message = JSON.parse(event.data);
    if (pending.has(message.id)) {
      const callback = pending.get(message.id); pending.delete(message.id);
      message.error ? callback.reject(new Error(JSON.stringify(message.error))) : callback.resolve(message.result);
    }
  };
  const call = (method, params = {}, sessionId) => new Promise((resolve, reject) => {
    const id = ++sequence; pending.set(id, { resolve, reject });
    socket.send(JSON.stringify({ id, method, params, ...(sessionId ? { sessionId } : {}) }));
  });
  const { targetId } = await call('Target.createTarget', { url: 'about:blank' });
  const { sessionId } = await call('Target.attachToTarget', { targetId, flatten: true });
  const c = (method, params) => call(method, params, sessionId);
  const evaluate = async expression => {
    const result = await c('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (result.exceptionDetails) throw new Error(result.exceptionDetails.exception?.description || 'Page evaluation failed');
    return result.result.value;
  };
  await c('Page.enable'); await c('Runtime.enable');
  await c('Emulation.setDeviceMetricsOverride', { width: 360, height: 800, deviceScaleFactor: 1, mobile: true });
  await c('Page.navigate', { url: pathToFileURL(path.join(root, 'design/index.html')).href });
  for (let attempt = 0; attempt < 100; attempt++) {
    if (await evaluate('!!document.querySelector(".home-greeting")')) break;
    await new Promise(resolve => setTimeout(resolve, 50));
  }
  const latin = fs.readFileSync(path.join(root, 'android/core/designsystem/src/main/res/font/plus_jakarta_sans.ttf')).toString('base64');
  const korean = fs.readFileSync(path.join(root, 'android/core/designsystem/src/main/res/font/hannun_korean.ttf')).toString('base64');
  const css = `@font-face{font-family:"Plus Jakarta Sans";src:url(data:font/ttf;base64,${latin});font-weight:200 800}@font-face{font-family:Pretendard;src:url(data:font/ttf;base64,${korean});font-weight:100 900}`;
  await evaluate('document.querySelectorAll(\'link[href*="fonts.googleapis.com"]\').forEach(link=>link.remove())');
  await evaluate(`(()=>{const style=document.createElement('style');style.textContent=${JSON.stringify(css)};document.head.append(style);})()`);
  await evaluate(`document.fonts.load('800 39px "Plus Jakarta Sans"').then(()=>document.fonts.ready)`);
  if (!home) await evaluate(`(()=>{const select=document.getElementById('preview-screen');select.value=${JSON.stringify(screenName)};select.dispatchEvent(new Event('change'));})()`);
  // Normalize the isolated preview to its real 3-rating result state; repository source stays intact.
  if (result) await evaluate(`(()=>{document.querySelector('.sample-note')?.remove();const home=document.querySelector('[data-action="finish"]');const missed=home.cloneNode(true);missed.dataset.action='retry-missed';missed.innerHTML='Practice missed signs (1) '+home.querySelector('svg').outerHTML;home.before(missed);document.querySelector('[data-action="undo"]').disabled=false;})()`);
  const metrics = [];
  for (let step = 0; step < (single ? 1 : 3); step++) {
    await evaluate('Promise.all([...document.images].map(image=>image.decode().catch(()=>{})))');
    await evaluate('new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))');
    await evaluate('document.body.style.opacity="0.999";new Promise(resolve=>requestAnimationFrame(resolve))');
    await evaluate('document.body.style.opacity="1";new Promise(resolve=>setTimeout(resolve,150))');
    const screenshot = await c('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
    fs.writeFileSync(path.join(output, single ? `${screenName}.png` : `onboarding-${step + 1}.png`), Buffer.from(screenshot.data, 'base64'));
    metrics.push(await evaluate(`(()=>{const rect=selector=>{const el=document.querySelector(selector);if(!el)return null;const r=el.getBoundingClientRect();const s=getComputedStyle(el);return {x:r.x,y:r.y,width:r.width,height:r.height,fontSize:s.fontSize,fontWeight:s.fontWeight,lineHeight:s.lineHeight,color:s.color,background:s.backgroundColor,borderRadius:s.borderRadius}};return {title:rect('.onboarding h2'),button:rect('[data-action="onboard-next"]'),photo:rect('.onboarding-photo'),body:rect('.onboarding'),header:rect('.appbar')}})()`));
    if (home) metrics[step] = await evaluate(`(()=>{const rect=selector=>{const r=document.querySelector(selector).getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height}};return {title:rect('.home-greeting h2'),photo:rect('.cover-photo'),button:rect('[data-start="today"]'),cover:rect('.field-cover'),collections:rect('.browse-heading')}})()`);
    if (learn) metrics[step] = await evaluate(`(()=>{const rect=selector=>{const r=document.querySelector(selector).getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height}};return {card:rect('.recall-card'),photo:rect('.card-photo-wrap'),korean:rect('.question-copy .recall-korean'),koreanText:document.querySelector('.question-copy .recall-korean').textContent,again:rect('.action-again'),known:rect('.action-gotit'),header:rect('.appbar'),workspace:rect('.recall-workspace')}})()`);
    if (result) metrics[step] = await evaluate(`(()=>{const rect=selector=>{const r=document.querySelector(selector).getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height}};return {count:rect('.finish-stamp strong'),title:rect('.result-content h2'),stats:rect('.result-stats'),note:rect('.result-note'),home:rect('[data-action="finish"]')}})()`);
    if (!single && step < 2) await evaluate('document.querySelector("[data-action=onboard-next]").click()');
  }
  const sources = Object.fromEntries(['design/index.html', 'design/styles.css', 'design/app.js', 'design/domain.js'].map(file =>
    [file, crypto.createHash('sha256').update(fs.readFileSync(path.join(root, file))).digest('hex')]));
  const fontHashes = Object.fromEntries(['plus_jakarta_sans.ttf', 'hannun_korean.ttf'].map(file =>
    [file, crypto.createHash('sha256').update(fs.readFileSync(path.join(root, 'android/core/designsystem/src/main/res/font', file))).digest('hex')]));
  fs.writeFileSync(path.join(output, single ? `metrics-${screenName}.json` : 'metrics.json'), JSON.stringify({ viewport: [360, 800], fonts: 'Verified bundled fonts injected only in this isolated capture session; external font CSS removed.', fontHashes, sources, screens: metrics }, null, 2) + '\n');
  console.log(single ? `Captured HTML ${screenName} reference at 360 x 800.` : 'Captured three HTML onboarding references at 360 x 800.');
  await call('Browser.close'); socket.close();
})().catch(error => { console.error(error); process.exitCode = 1; socket?.close(); child?.kill(); });
