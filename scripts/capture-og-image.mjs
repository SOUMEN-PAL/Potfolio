#!/usr/bin/env node
// Takes the link-preview image (og:image in index.html): the top of the page at 1200 × 630, as a
// first-time visitor sees it. Run it again when the opening changes. Needs Node 22+ and Google
// Chrome (set CHROME to use another build).
// The phone in the picture shows the time: TZ sets another, e.g. TZ=Asia/Tokyo.
//
// usage: node scripts/capture-og-image.mjs [url]
//   url defaults to the live site; a local production build works too, e.g. the portfolio-dist
//   server in .claude/launch.json.
// Writes webApp/src/webMain/resources/og-image.png.

import { spawn } from 'node:child_process';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const url = process.argv[2] ?? 'https://sudo-apt-install-brain.dev/';
const out = join(dirname(fileURLToPath(import.meta.url)), '..', 'webApp/src/webMain/resources/og-image.png');
const chrome = process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

// A fresh profile, so nothing is left of an earlier visit.
const profile = await mkdtemp(join(tmpdir(), 'og-image-'));
const browser = spawn(chrome, [
    '--headless', '--remote-debugging-port=0', `--user-data-dir=${profile}`,
    '--no-first-run', '--hide-scrollbars', 'about:blank',
], { stdio: 'ignore' });

try {
    const port = await devToolsPort(profile);
    const pages = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    const send = await connect(pages.find((t) => t.type === 'page').webSocketDebuggerUrl);

    await send('Emulation.setDeviceMetricsOverride', { width: 1200, height: 630, deviceScaleFactor: 1, mobile: false });
    await send('Page.navigate', { url });
    // The app removes #loader once its fonts are in and the page is drawn, and Pip leaves #pl-loader.
    const loaded = () => send('Runtime.evaluate', {
        expression: "document.readyState === 'complete' && !document.querySelector('#loader, #pl-loader')",
        returnByValue: true,
    }).then((r) => r.result.value);
    const deadline = Date.now() + 60_000;
    while (!(await loaded())) {
        if (Date.now() > deadline) throw new Error(`${url} didn't finish loading in 60 s`);
        await sleep(250);
    }
    await sleep(5000); // Pip lands, the phone comes apart, and the toys come to rest

    const { data } = await send('Page.captureScreenshot', { format: 'png' });
    await writeFile(out, Buffer.from(data, 'base64'));
    console.log(`Wrote ${out}`);
} finally {
    // Chrome keeps writing to its profile while it shuts down, so wait for it before deleting it.
    const exited = new Promise((resolve) => browser.once('exit', resolve));
    browser.kill();
    await exited;
    await rm(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}

/** Chrome writes the port it picked into the profile once it's listening. */
async function devToolsPort(dir) {
    for (let i = 0; i < 100; i++) {
        try {
            return (await readFile(join(dir, 'DevToolsActivePort'), 'utf8')).split('\n')[0];
        } catch {
            await sleep(100);
        }
    }
    throw new Error(`Chrome didn't start (${chrome})`);
}

/** Opens a DevTools protocol connection; returns send(method, params), which resolves to the result. */
function connect(wsUrl) {
    const ws = new WebSocket(wsUrl);
    const pending = new Map();
    let lastId = 0;
    ws.onmessage = (event) => {
        const message = JSON.parse(event.data);
        const call = pending.get(message.id);
        if (!call) return;
        pending.delete(message.id);
        if (message.error) call.reject(new Error(message.error.message));
        else call.resolve(message.result);
    };
    return new Promise((resolve, reject) => {
        ws.onerror = () => reject(new Error(`Couldn't connect to ${wsUrl}`));
        ws.onopen = () => resolve((method, params = {}) => new Promise((res, rej) => {
            const id = ++lastId;
            pending.set(id, { resolve: res, reject: rej });
            ws.send(JSON.stringify({ id, method, params }));
        }));
    });
}
