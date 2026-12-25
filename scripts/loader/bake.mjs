#!/usr/bin/env node
// Photographs the phone's layers and the toys of the loading screen (shots.js) in the site's own 3D kit, and packs the pictures for the
// loader. Run it again when a model, a colour of the kit, or the camera changes; then look whether the first frame is still right
// (first-frame.mjs). Needs Node 22+, Google Chrome (set CHROME to use another build), and what pack.py needs.
//
// usage: node scripts/loader/bake.mjs [only]
//   only is a regular expression: takes just the pictures whose names match, to look at them, and packs nothing.
// Writes build/loader/*.png and bake.json (not under version control), and through pack.py loader/*.webp and loader/pieces.js.

import { execFileSync, spawn } from 'node:child_process';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import http from 'node:http';
import { tmpdir } from 'node:os';
import { dirname, join, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { crc32, deflateSync } from 'node:zlib';

const here = dirname(fileURLToPath(import.meta.url)), repo = resolve(here, '../..'), out = join(repo, 'build/loader'), only = process.argv[2];
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

await mkdir(out, { recursive: true });
const profile = await mkdtemp(join(tmpdir(), 'bake-'));
// The studio is a page of its own, because its modules and the kit's can only be loaded from a server.
const server = http.createServer((request, response) => answer(request, response).catch((e) => { response.writeHead(500); response.end(e.stack); }));
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
const browser = spawn(process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', [
    '--headless', '--remote-debugging-port=0', `--user-data-dir=${profile}`, '--no-first-run', '--force-color-profile=srgb', 'about:blank',
], { stdio: 'ignore' });
try {
    let port;
    for (let i = 0; i < 150 && !port; i++) {
        await sleep(100);
        port = await readFile(join(profile, 'DevToolsActivePort'), 'utf8').then((s) => s.split('\n')[0], () => null);
    }
    const pages = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    const evaluate = await connect(pages.find((p) => p.type === 'page').webSocketDebuggerUrl);
    await evaluate(`location.href = 'http://127.0.0.1:${server.address().port}/'`);
    for (let i = 0; !(await evaluate('typeof bake').catch(() => '')).includes('function'); i++) {
        if (i > 100) throw new Error('studio.js did not load: open the page in a browser to see why');
        await sleep(100);
    }
    const baked = await evaluate(`bake(${JSON.stringify(only)})`);
    console.log(`${Object.keys(baked.images).length} pictures in ${relative(process.cwd(), out)}`);
    if (!only) {
        await writeFile(join(out, 'bake.json'), JSON.stringify(baked, null, 1));
        execFileSync('python3', [join(here, 'pack.py')], { stdio: 'inherit' });
    }
} finally {
    server.close();
    const exited = new Promise((resolve) => browser.once('exit', resolve));
    browser.kill();
    await exited;
    await rm(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}

/** The studio's page, the scripts it asks for, and a place where it leaves its pictures. */
async function answer(request, response) {
    const { pathname, searchParams } = new URL(request.url, 'http://studio');
    const send = (type, body) => { response.writeHead(200, { 'content-type': type }); response.end(body); };
    if (pathname === '/') return send('text/html', '<!DOCTYPE html><script type="module" src="/scripts/loader/studio.js"></script>');
    if (pathname === '/picture') {
        const chunks = [], [name, w, h] = ['name', 'w', 'h'].map((key) => searchParams.get(key));
        for await (const chunk of request) chunks.push(chunk);
        await writeFile(join(out, `${name}.png`), png(Buffer.concat(chunks), +w, +h));
        return send('text/plain', '');
    }
    const script = /^\/(scripts|webApp)\/[\w/.-]+\.js$/.test(pathname) && !pathname.includes('..');
    const body = script && await readFile(join(repo, pathname)).catch(() => null);
    if (body) return send('text/javascript', body);
    response.writeHead(404); response.end();
}

/** A canvas would multiply the colours by their alpha on the way to a file, so the pixels are sent as they are. */
function png(pixels, w, h) {
    const row = w * 4, lines = Buffer.alloc((row + 1) * h);
    for (let y = 0; y < h; y++) pixels.copy(lines, y * (row + 1) + 1, y * row, (y + 1) * row);
    const chunk = (type, data) => {
        const body = Buffer.concat([Buffer.from(type), data]), length = Buffer.alloc(4), crc = Buffer.alloc(4);
        length.writeUInt32BE(data.length);
        crc.writeUInt32BE(crc32(body));
        return Buffer.concat([length, body, crc]);
    };
    const head = Buffer.from([0, 0, 0, 0, 0, 0, 0, 0, 8, 6, 0, 0, 0]);   // 8 bits, RGBA
    head.writeUInt32BE(w, 0);
    head.writeUInt32BE(h, 4);
    return Buffer.concat([
        Buffer.from('\x89PNG\r\n\x1a\n', 'latin1'), chunk('IHDR', head), chunk('IDAT', deflateSync(lines, { level: 1 })), chunk('IEND', Buffer.alloc(0)),
    ]);
}

/** Opens a page's DevTools socket and returns what evaluates an expression there. */
async function connect(url) {
    const socket = new WebSocket(url), waiting = new Map();
    await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
    socket.onmessage = ({ data }) => {
        const { id, result } = JSON.parse(data);
        waiting.get(id)?.(result);
        waiting.delete(id);
    };
    let last = 0;
    return async (expression) => {
        const params = { expression, returnByValue: true, awaitPromise: true };
        const { result, exceptionDetails } = await new Promise((resolve) => {
            waiting.set(++last, resolve);
            socket.send(JSON.stringify({ id: last, method: 'Runtime.evaluate', params }));
        });
        if (exceptionDetails) throw new Error(exceptionDetails.exception?.description ?? exceptionDetails.text);
        return result.value;
    };
}
