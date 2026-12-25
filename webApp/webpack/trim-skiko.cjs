// Makes the skiko.wasm that the production build of the Wasm app ships, without what the page never uses. Skiko is the same
// for every app, so it exports all of Skia, and nothing behind those exports can go until they do.
//
//  - The word lists for Thai, Khmer, Lao and Burmese are blanked: half a megabyte that hardly packs. ICU, which looks for the
//    ends of words and lines, does without a list that it can't read. In the message field these four then have no
//    selection by word, and a long phrase breaks wherever the line is full; their letters show as before.
//  - Of the exports, those stay that the app's own .wasm imports and that skiko.mjs itself calls. Binaryen, which the Kotlin
//    plugin brings along, then drops the functions that nothing leads to. All others stay as they were.
//
// The names of the exports that stayed go into keep.json, for skiko-no-tail-call-loader.cjs. The JavaScript app, for older
// browsers, calls Skia in ways of its own and keeps the whole file.
//
// It looks for each thing where this version of Skiko has it. A new version may have it elsewhere, and then this stops the
// build, since a wrong cut would only show in the browser. To build with the whole file meanwhile, set `trimmed` to false in
// webpack.config.d/skiko-no-tail-call.js and take the line with inputs.files(trimSkiko) out of webApp/build.gradle.kts.
//
// usage: node trim-skiko.cjs <wasm-opt> <folder with skiko.wasm and skiko.mjs> <the app's .wasm> <to>
const { execFileSync } = require('node:child_process');
const { mkdirSync, readFileSync, rmSync, writeFileSync } = require('node:fs');
const { join } = require('node:path');

const DICTIONARIES = ['burmesedict', 'khmerdict', 'laodict', 'thaidict'];
// What Skiko is compiled with. Binaryen refuses a file that needs more than it is told of, and with everything on it writes
// files that Chrome refuses.
const FEATURES = ['bulk-memory', 'exception-handling', 'mutable-globals', 'nontrapping-float-to-int', 'sign-ext'];

const [wasmOpt, skiko, appFile, to] = process.argv.slice(2);

function stop(what) {
    console.error(`trim-skiko.cjs: ${what}\nHas Skiko changed? See the top of webApp/webpack/trim-skiko.cjs.`);
    process.exit(1);
}

/** A number of LEB128, as .wasm files have them, and where it ends. */
function number(bytes, at) {
    let value = 0, shift = 0, byte;
    do {
        byte = bytes[at++];
        value += (byte & 127) * 2 ** shift;
        shift += 7;
    } while (byte & 128);
    return [value, at];
}

function written(value) {
    const bytes = [];
    do {
        bytes.push((value & 127) | (value > 127 ? 128 : 0));
        value = Math.floor(value / 128);
    } while (value);
    return Buffer.from(bytes);
}

/** The sections of a .wasm file: { id, start, body, end }. */
function sections(bytes) {
    const all = [];
    for (let at = 8; at < bytes.length;) {
        const start = at, [size, body] = number(bytes, start + 1);
        at = body + size;
        all.push({ id: bytes[start], start, body, end: at });
    }
    return all;
}

function section(bytes, id) {
    return sections(bytes).find((s) => s.id === id) ?? stop(`the file has no section ${id}`);
}

/** ICU's data is one block: a header, then a table of names and places, both counted from the table's start. */
function blankDictionaries(bytes) {
    const data = section(bytes, 11), headers = [];
    for (let at = data.body; (at = bytes.indexOf('CmnD', at)) >= 0 && at < data.end; at++) {
        if (bytes[at - 10] === 0xda && bytes[at - 9] === 0x27) headers.push(at - 12);
    }
    if (headers.length !== 1) stop(`${headers.length} tables of ICU data instead of one`);
    const table = headers[0] + bytes.readUInt16LE(headers[0]);
    const entries = Array.from({ length: bytes.readUInt32LE(table) }, (_, i) => {
        const name = table + bytes.readUInt32LE(table + 4 + 8 * i);
        return { name: bytes.toString('latin1', name, bytes.indexOf(0, name)), at: table + bytes.readUInt32LE(table + 8 + 8 * i) };
    });
    for (const dictionary of DICTIONARIES) {
        const i = entries.findIndex(({ name }) => name.endsWith(`/${dictionary}.dict`)), { at } = entries[i] ?? {};
        // Each has a header like the table's. Its end is where the next one begins.
        const end = entries[i + 1]?.at;
        if (!at || !(end > at) || end > data.end || bytes.toString('latin1', at + 12, at + 16) !== 'Dict') {
            stop(`${dictionary}.dict isn't in ICU's table, or isn't a dictionary`);
        }
        bytes.fill(0, at, end);
    }
}

/** The file with only these exports. */
function withExports(bytes, keep) {
    const { start, body, end } = section(bytes, 7), kept = [];
    let [left, at] = number(bytes, body);
    for (; left > 0; left--) {
        const from = at, [length, name] = number(bytes, from);
        at = number(bytes, name + length + 1)[1];    // after the name its kind, one byte, and its number
        if (keep.has(bytes.toString('utf8', name, name + length))) kept.push(bytes.subarray(from, at));
    }
    if (at !== end) stop('the list of exports isn\'t as it should be');
    const list = Buffer.concat([written(kept.length), ...kept]);
    return Buffer.concat([bytes.subarray(0, start), Buffer.from([7]), written(list.length), list, bytes.subarray(end)]);
}

function compiled(bytes, what, options) {
    try {
        return new WebAssembly.Module(bytes, options);
    } catch (error) {
        return stop(`${what} doesn't compile: ${error.message}`);
    }
}
const names = (list) => list.map(({ name }) => name).sort();
const { exports: exportsOf, imports: importsOf } = WebAssembly.Module;

rmSync(to, { recursive: true, force: true });
mkdirSync(to, { recursive: true });
const bytes = readFileSync(join(skiko, 'skiko.wasm'));
const whole = compiled(bytes, 'skiko.wasm');
const app = compiled(readFileSync(appFile), 'the app\'s .wasm', { builtins: ['js-string'], importedStringConstants: '\'' });

// What the app calls goes through a wrapper each in skiko.mjs. That file has a variable for every export too, and only what
// is left without these two lists says which it uses itself.
const VARIABLE = /var (\w+)=(?:Module\["\1"\]=)?wasmExports\["(\w+)"\];/g;
const WRAPPER = /^export let (\w+) = \(\.\.\.a\) => \(\1 = loadedWasm\._\["\1"\]\)\(\.\.\.a\)$/gm;
const glue = readFileSync(join(skiko, 'skiko.mjs'), 'utf8');
const variables = new Map([...glue.matchAll(VARIABLE)].map(([, variable, name]) => [name, variable]));
const wrappers = new Set([...glue.matchAll(WRAPPER)].map(([, name]) => name));
const words = new Set(glue.replace(VARIABLE, '').replace(WRAPPER, '').match(/[\w$]+/g));

const asked = importsOf(app).filter(({ module }) => module === './skiko.mjs').map(({ name }) => name);
if (!asked.length) stop('the app imports nothing from skiko.mjs');
const offered = exportsOf(whole).filter(({ kind }) => kind === 'function').map(({ name }) => name);
const missing = asked.filter((name) => !offered.includes(name) || !wrappers.has(name));
if (missing.length) stop(`the app wants what skiko.wasm or skiko.mjs doesn't have: ${missing.join(', ')}`);
const unknown = offered.filter((name) => !variables.has(name));
if (unknown.length) stop(`skiko.mjs doesn't take over these exports as it did: ${unknown.slice(0, 5).join(', ')}`);
// Skia may also be handed its own functions, by name, through its imports.
const own = new Set(names(importsOf(whole)));
const keep = new Set([...asked, ...offered.filter((name) => words.has(name) || words.has(variables.get(name)) || own.has(name))]);

blankDictionaries(bytes);
const cut = join(to, 'cut.wasm'), result = join(to, 'skiko.wasm');
writeFileSync(cut, withExports(bytes, keep));
try {
    execFileSync(wasmOpt, ['--mvp-features', ...FEATURES.map((name) => `--enable-${name}`), cut, '--remove-unused-module-elements', '-o', result],
        { stdio: ['ignore', 'inherit', 'inherit'] });
} catch (error) {
    stop(`Binaryen can't read or write the file: ${error.message}`);
}
rmSync(cut);

const trimmed = compiled(readFileSync(result), 'the trimmed skiko.wasm');
if (names(exportsOf(trimmed)).join() !== [...keep].sort().join()) stop('the trimmed skiko.wasm has other exports than it should');
const before = new Set(importsOf(whole).map(({ module, name }) => `${module} ${name}`));
if (importsOf(trimmed).some(({ module, name }) => !before.has(`${module} ${name}`))) stop('the trimmed skiko.wasm wants new imports');
// How much memory and table it needs. skiko.mjs reads it before it starts the file.
const needs = (module) => Buffer.from(WebAssembly.Module.customSections(module, 'dylink.0')[0] ?? stop('there is no dylink.0 section'));
if (!needs(whole).equals(needs(trimmed))) stop('the trimmed skiko.wasm says otherwise what it needs');
writeFileSync(join(to, 'keep.json'), JSON.stringify([...keep].sort(), null, 1));
