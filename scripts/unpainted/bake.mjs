#!/usr/bin/env node
// Photographs scenes as unpainted clay, for what stands in their place until they are there (stage/unpainted.js). Run it again when a
// scene looks or stands otherwise at its beginning, and then stills.py, which makes the site's pictures out of these.
//
// usage: node scripts/unpainted/bake.mjs <scene>[,<size>…] …      e.g. shelf    or   shelf,412x823!,430x932   or   notes/stamp
//   What it knows about a scene is in scenes/, see table.mjs. Without sizes it takes all that are named there. A size is the browser
//   window's, as WxH. With ! the scene is photographed in clay for a still, without only its outline is, by which misfit.py tells how
//   well a still fits that window. With * it is also taken in its own colours, to compare. LAMPS=n: how many lamps, else as many as its file says, or 420. More of them are smoother.
//
// Needs Node 22+, Google Chrome (set CHROME to use another build), and a production build of the site: it takes the app from there and
// the scenes as they are written. Writes build/unpainted/*.png and *.json (not under version control).

import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import http from 'node:http';
import { tmpdir } from 'node:os';
import { dirname, extname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { scenes } from './table.mjs';

const here = dirname(fileURLToPath(import.meta.url)), repo = resolve(here, '../..'), out = join(repo, 'build/unpainted');
const written = join(repo, 'webApp/src/webMain/resources');
const built = ['composeWebCompatibility', 'wasmJs'].map((kind) => join(repo, 'webApp/build/dist', kind, 'productionExecutable')).find(existsSync);
if (!built) throw new Error('Build the site first: ./gradlew :webApp:wasmJsBrowserDistribution');
const parts = new Map((await scenes()).map((s) => [s.name, s])), studio = await readFile(join(here, 'studio.js'), 'utf8');
const sleep = (ms) => new Promise((done) => setTimeout(done, ms));

/** What the scenes' scripts are changed in on their way to the browser: the scene is built, and then kept from the page for studio.js. */
const changes = {
    '/stage/engine.js': [
        ["const tags = document.createElement('div'), ticker", "window.__built = new Map(); window.__e = { K, get renderer() { return renderer; }, ground: (s) => groundOf(s) }; const tags = document.createElement('div'), ticker"],
        ['s.weight = weigh(s); s.ready = true;', 's.ready = true; if (name === window.__hold) { stages.set(name, false); window.__built.set(name, s); return; }'],
    ],
};
for (const part of parts.values()) for (const [file, list] of Object.entries(part.changes ?? {})) (changes[file] ??= []).push(...list);
/** Writes down what the page tells the stage, in window.__told: { scene: { window, ground, panels, values } }. */
const listen = `(() => { let real; const told = window.__told = {}, of = (n) => told[n] ??= { values: {}, panels: {} }; window.__hold = new URLSearchParams(location.search).get('hold');
  Object.defineProperty(window, 'toyStage', { configurable: true, get: () => real, set(v) { const { window: w, ground: g, panel: p, set: s } = v;
    v.window = (n, x, y, ww, h) => { of(n).window = [x, y, ww, h]; return w(n, x, y, ww, h); };
    v.ground = (n, ...a) => { of(n).ground = a; return g(n, ...a); };
    v.panel = (n, k, ...a) => { if (a[4]) of(n.split('/')[0]).panels[k] = a; return p(n, k, ...a); };
    v.set = (n, k, x) => { of(n).values[k] = x; return s(n, k, x); }; real = v; } }); })();`;

/** px. In a large window a still is large enough at less than its k, and it would weigh too much. */
const WIDEST = 2800;
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.css': 'text/css', '.wasm': 'application/wasm', '.webp': 'image/webp', '.avif': 'image/avif', '.png': 'image/png', '.svg': 'image/svg+xml', '.ttf': 'font/ttf' };
const server = http.createServer(async (request, response) => {
    let { pathname } = new URL(request.url, 'http://x');
    if (pathname === '/') pathname = '/index.html';
    const from = pathname.startsWith('/stage/') || pathname === '/styles.css' ? written : built;
    let body = pathname.includes('..') ? null : await readFile(join(from, pathname)).catch(() => null);
    if (!body) return response.writeHead(404).end();
    for (const [a, b] of changes[pathname] ?? []) {
        body = String(body);
        if (!body.includes(a)) console.error(`${pathname} has changed: nothing in it reads "${a}". Put bake.mjs right.`);
        body = body.replace(a, () => b);
    }
    response.writeHead(200, { 'content-type': types[extname(pathname)] ?? 'application/octet-stream' }).end(body);
});
await mkdir(out, { recursive: true });
await new Promise((done) => server.listen(0, '127.0.0.1', done));
const site = `http://127.0.0.1:${server.address().port}/`, profile = await mkdtemp(join(tmpdir(), 'bake-'));
const browser = spawn(process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', [
    '--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`, '--no-first-run', '--hide-scrollbars', '--mute-audio', 'about:blank',
], { stdio: 'ignore' });
let failed = 0;
try {
    const { send, evaluate, until } = await connect();
    await send('Page.addScriptToEvaluateOnNewDocument', { source: listen });
    for (const job of process.argv.slice(2)) {
        const [id, ...said] = job.split(',');
        const part = parts.get(id);
        if (!part) throw new Error(`there is no "${id}" in scripts/unpainted/scenes`);
        let there = false;
        for (const what of said.length ? said : part.sizes.map((size) => `${size}!`)) {
            try {
                await photograph(part, what, there);
                there = true;
            } catch (e) {
                failed++;
                console.error(id, what, 'failed:', String(e).slice(0, 400));
            }
        }
    }

    /** One page for all sizes of a scene: the window changes its size in between, and the page tells the scene, as it does a visitor's. */
    async function photograph(part, what, there) {
        const { name: id, file } = part, chapter = id.split('/')[0];
        const [w, h] = what.replace(/[!*]/g, '').split('x').map(Number), clay = what.includes('!'), phone = w < 700, from = Date.now();
        await send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: phone });
        await send('Emulation.setTouchEmulationEnabled', { enabled: phone });
        if (!there) {
            // Some scenes only come to rest at once for whoever wants no motion.
            await send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: part.still ? 'reduce' : 'no-preference' }] });
            await send('Page.navigate', { url: 'about:blank' });
            await send('Page.navigate', { url: `${site}?hold=${id}#${chapter}` });
            await until(`window.__told?.['${id}']?.window`, 60000);
            if (id !== chapter) await bring(id);
            await until(`window.__built?.has('${id}')`, 60000);
            await evaluate(studio);
        } else if (id !== chapter) {
            await bring(id);
        }
        let was = '';
        for (let i = 0, calm = 0; i < 60 && calm < 4; i++) {
            await sleep(120);
            const now = await evaluate(`JSON.stringify([innerWidth, innerHeight, __told['${id}'].window, __told['${id}'].values])`);
            calm = now === was && JSON.parse(now)[0] === w ? calm + 1 : 0;
            was = now;
        }
        const { box, k: sharp } = part[phone ? 'tall' : 'wide'];
        // fit: what the scene's rule gives. at: [px for one unit, x and y of the anchor], the same or as measured.
        const place = () => evaluate(`__place('${id}', ${JSON.stringify(String(part.fit))}, ${part.anchor ? `({ ${part.anchor} }).anchor` : null})`);
        // Once to set the scene in its window. Measured only when it has come to rest, or the picture's frame would stand beside it.
        await place();
        if (part.pose) for (let i = 0; i < 2; i++) { await until(`!!${part.pose}`, 25000); await sleep(100); }
        const { at } = await place();
        const places = clay ? box.map((n, i) => Math.round(at[(i % 2) + 1] + n * at[0])) : null;
        const k = clay ? Math.min(sharp, WIDEST / (places[2] - places[0])) : 1;
        const taken = await evaluate(`__bake('${id}', ${JSON.stringify({ box: places, k, only: !clay, live: what.includes('*'), aim: part.aim, reach: part.reach, dim: part.dim, lamps: +(process.env.LAMPS || part.lamps || 420) })})`);
        const base = join(out, `${file}-${w}x${h}${clay ? '-clay' : ''}`);
        for (const picture of ['live', 'shape', 'light', 'light2', 'solid']) {
            if (taken[picture]) await writeFile(`${base}-${picture}.png`, Buffer.from(taken[picture], 'base64'));
            delete taken[picture];
        }
        if (part.pose) taken.pose = await evaluate(part.pose);
        // The colour it will have on the page, for looking at it there.
        taken.ground = await evaluate(`((t) => (${part.on ? `t.panels['${part.on}']` : 't.ground'})?.[4])(__told['${chapter}'])`);
        await writeFile(`${base}.json`, JSON.stringify({ ...taken, ...(await place()), width: w }));
        console.log(`${id} ${what}: ${taken.size.join(' x ')} px, ${((Date.now() - from) / 1000).toFixed(1)} s`);
    }

    /** Scrolls to a window further down in its chapter, with the wheel as a visitor does. Its scene is only built when it comes near. */
    async function bring(id) {
        for (let i = 0, last = null, still = 0; i < 120 && still < 6; i++) {
            const [y, h, H] = await evaluate(`[__told['${id}'].window[1], __told['${id}'].window[3], innerHeight]`), way = y + Math.min(h, H) / 2 - H / 2;
            if (Math.abs(way) < H / 10) break;
            still = y === last ? still + 1 : 0; // the page may end before that
            last = y;
            await send('Input.dispatchMouseEvent', { type: 'mouseWheel', x: 200, y: H / 2, deltaX: 0, deltaY: Math.max(-H, Math.min(H, way)) });
            await sleep(120);
        }
    }
} finally {
    server.close();
    server.closeAllConnections();
    const exited = new Promise((done) => browser.once('exit', done));
    browser.kill();
    await exited;
    await rm(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}
process.exit(failed ? 1 : 0);

/** The browser's one page. */
async function connect() {
    let port;
    for (let i = 0; i < 150 && !port; i++) {
        await sleep(100);
        port = await readFile(join(profile, 'DevToolsActivePort'), 'utf8').then((s) => s.split('\n')[0], () => null);
    }
    const page = (await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()).find((p) => p.type === 'page');
    const socket = new WebSocket(page.webSocketDebuggerUrl), waiting = new Map();
    await new Promise((done) => { socket.onopen = done; });
    let last = 0;
    socket.onmessage = ({ data }) => {
        const { id, result, error, method, params } = JSON.parse(data);
        if (id) waiting.get(id)?.(result ?? { exceptionDetails: { text: error.message } });
        if (method === 'Runtime.exceptionThrown') console.error('In the page:', params.exceptionDetails.exception?.description ?? params.exceptionDetails.text);
        if (method === 'Runtime.consoleAPICalled' && params.type === 'info') console.error('The page says:', params.args.map((a) => a.value ?? a.description).join(' '));
    };
    const send = (method, params = {}) => new Promise((done) => { waiting.set(++last, done); socket.send(JSON.stringify({ id: last, method, params })); });
    const evaluate = async (expression) => {
        const { result, exceptionDetails: wrong } = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
        if (wrong) throw new Error(wrong.exception?.description ?? wrong.text);
        return result.value;
    };
    const until = async (expression, ms) => {
        for (const end = Date.now() + ms; Date.now() < end; await sleep(60)) if (await evaluate(expression).catch(() => false)) return;
        throw new Error(`it never came to this: ${expression}`);
    };
    await send('Runtime.enable');
    await send('Page.enable');
    return { send, evaluate, until };
}
