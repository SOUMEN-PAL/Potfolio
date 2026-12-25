// Packs the toys' loading screen: its modules into one file, and all of it without comments, spaces and long names. It moves
// before the app is there, so it must not cost a request per module. The dev server has the modules as written.
//
// usage: node pack-loader.cjs <webpack's folder> <terser's folder> <from> <to>
const { mkdirSync, readFileSync, rmSync, writeFileSync } = require('node:fs');
const { join, resolve } = require('node:path');

const [webpackPath, terserPath, from, to] = process.argv.slice(2).map((path) => resolve(path));
const webpack = require(webpackPath), { minify } = require(terserPath);

const pack = (entry) => new Promise((done, fail) => webpack({
    mode: 'production',
    entry: join(from, entry),
    // start.js imports it, so it has to stay a module that exports what it did.
    output: { path: to, filename: entry, module: true, library: { type: 'module' } },
    experiments: { outputModule: true },
    optimization: { minimize: false },
    performance: false,
}).run((error, stats) => (error || stats.hasErrors() ? fail(error ?? new Error(stats.toString('errors-only'))) : done())));

(async () => {
    rmSync(to, { recursive: true, force: true });
    mkdirSync(to, { recursive: true });
    await pack('lap.js');
    for (const [file, folder, module] of [['lap.js', to, true], ['start.js', from, false]]) {
        const { code } = await minify(readFileSync(join(folder, file), 'utf8'), { module, compress: { passes: 3 } });
        writeFileSync(join(to, file), code);
    }
    // Enough for this one style sheet: it has no strings with spaces or signs in them.
    const css = readFileSync(join(from, 'loader.css'), 'utf8')
        .replace(/\/\*[^]*?\*\//g, '').replace(/\s+/g, ' ').replace(/ ?([{};,>]) ?/g, '$1').replace(/: /g, ':').replace(/;}/g, '}');
    writeFileSync(join(to, 'loader.css'), css.trim());
})().catch((error) => { console.error(error); process.exit(1); });
