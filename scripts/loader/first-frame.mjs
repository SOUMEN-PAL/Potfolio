#!/usr/bin/env node
// Writes the first frame of the toys' loading screen into loader.css: where everything is at START (loader/story.js), or at STILL for
// those who asked for less motion, so that the page can show it before any script has worked out the lap. And where the picture of the
// phone's back hangs, from loader/pieces.js. Run it again when the story, the physics or the pictures change.
// Needs Node 22+ and Google Chrome (set CHROME to use another build).
//
// usage: node scripts/loader/first-frame.mjs [--check] url
//   url is the page as the dev server or a local production build serves it. --check only says whether loader.css is still right.

import { spawn } from 'node:child_process';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const loader = join(dirname(fileURLToPath(import.meta.url)), '../../webApp/src/webMain/resources/loader');
const [{ START, STILL, LAYERS }, { UNIT }, { default: views }] = await Promise.all(['story.js', 'scene.js', 'pieces.js'].map((file) => import(join(loader, file))));
const css = join(loader, 'loader.css'), check = process.argv.includes('--check'), url = process.argv.slice(2).find((a) => a !== '--check');
if (!url) { console.error('usage: node scripts/loader/first-frame.mjs [--check] url'); process.exit(1); }
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

const profile = await mkdtemp(join(tmpdir(), 'first-frame-'));
const browser = spawn(process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', [
    '--headless', '--remote-debugging-port=0', `--user-data-dir=${profile}`, '--no-first-run', 'about:blank',
], { stdio: 'ignore' });
try {
    let port;
    for (let i = 0; i < 150 && !port; i++) {
        await sleep(100);
        port = await readFile(join(profile, 'DevToolsActivePort'), 'utf8').then((s) => s.split('\n')[0], () => null);
    }
    const pages = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    const send = await connect(pages.find((p) => p.type === 'page').webSocketDebuggerUrl);
    await send('Network.enable');
    await send('Network.setBlockedURLs', { urls: ['*.wasm', '*.webp'] });   // the app never comes, so the loader stays

    const lines = Object.entries(views).map(([shape, { at }]) => {
        const [left, top, width, height] = at.back.map((v) => String(+(v / UNIT).toFixed(4)).replace(/^(-?)0\./, '$1.') + 'em');
        return `#pl-first[src*=${shape}] { left: ${left}; top: ${top}; width: ${width}; height: ${height}; }`;
    });
    for (const [second, motion] of [[START, 'no-preference'], [STILL, 'reduce']]) {
        const wide = await frame(send, 1440, 900, second), tall = await frame(send, 390, 844, second);
        const same = Object.keys(wide).filter((id) => wide[id] === tall[id]);
        const block = (list, ids, media) => lines.push(
            `@media ${media}(prefers-reduced-motion: ${motion}) {`, ...ids.map((id) => `    #pl-${id} { ${list[id]} }`), '}'
        );
        block(wide, same, '');
        for (const [list, media] of [[wide, '(orientation: landscape) and '], [tall, '(orientation: portrait) and ']]) {
            block(list, Object.keys(list).filter((id) => !same.includes(id)), media);
        }
    }
    const text = lines.join('\n');

    const now = await readFile(css, 'utf8'), then = now.replace(/(\/\* first frame \*\/\n)[^]*?(\/\* end of the first frame \*\/)/, `$1${text}\n$2`);
    if (now === then) console.log('loader.css has the first frame as it is');
    else if (check) { console.error('loader.css has another first frame: run this without --check'); process.exitCode = 1; }
    else { await writeFile(css, then); console.log(text); }
} finally {
    const exited = new Promise((resolve) => browser.once('exit', resolve));
    browser.kill();
    await exited;
    await rm(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}

/** What the page has at a second of the lap in a window of this shape: ids, and declarations for all that is not where it would be anyway. */
async function frame(send, width, height, second) {
    await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
    await send('Page.navigate', { url });
    const { result, exceptionDetails } = await send('Runtime.evaluate', { returnByValue: true, awaitPromise: true, expression: `(${read})(${second}, ${JSON.stringify(LAYERS)})` });
    if (exceptionDetails) throw new Error(exceptionDetails.exception.description);
    return result.value;
}

/** Runs in the page. */
async function read(second, layers) {
    for (let i = 0; i < 100 && !document.getAnimations().length; i++) await new Promise((r) => setTimeout(r, 100));
    await new Promise((r) => setTimeout(r, 300));
    const frame = {}, short = (n) => String(+n.toFixed(3)).replace(/^(-?)0\./, '$1.'), em = (n) => short(n) + (Math.abs(n) < 5e-4 ? '' : 'em');
    for (const a of document.getAnimations()) { a.pause(); a.currentTime = second * 1000; }
    for (const e of new Set(document.getAnimations().map((a) => a.effect.target))) {
        const id = e.id.replace('pl-', ''), style = getComputedStyle(e), size = parseFloat(style.fontSize), out = [];
        if (!['low', 'high', ...layers].includes(id) && !e.closest('#pl-pip')) continue;
        const m = new DOMMatrix(style.transform), turned = [m.a, m.b, m.c, m.d].map(short), moved = [em(m.e / size), em(m.f / size)];
        if (moved.some((n) => n !== '0')) out.push(`translate(${moved.join(', ')})`);
        if (turned.join() !== '1,0,0,1') out.push(`matrix(${turned.join(', ')}, 0, 0)`);
        const lines = out.length ? [`transform: ${out.join(' ')};`] : [];
        if (+style.opacity < 1) lines.push(`opacity: ${short(+style.opacity)};`);
        if (lines.length) frame[id] = lines.join(' ');
    }
    return frame;
}

async function connect(address) {
    const socket = new WebSocket(address), waiting = new Map(); let id = 0;
    await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
    socket.onmessage = ({ data }) => { const m = JSON.parse(data); waiting.get(m.id)?.(m); waiting.delete(m.id); };
    return (method, params = {}) => new Promise((resolve, reject) => {
        waiting.set(++id, (m) => (m.error ? reject(new Error(m.error.message)) : resolve(m.result)));
        socket.send(JSON.stringify({ id, method, params }));
    });
}
