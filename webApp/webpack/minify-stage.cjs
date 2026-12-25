// Writes the scenes' own scripts without their comments and long names. The visitor's browser loads them as they are, one
// by one (see stage/host.js), so webpack, which does this for the app, never sees them.
//
// usage: node minify-stage.cjs <terser's folder> <from> <to>
const { mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } = require('node:fs');
const { dirname, join, resolve } = require('node:path');

const [terser, from, to] = process.argv.slice(2).map((path) => resolve(path));
const { minify } = require(terser);

(async () => {
    rmSync(to, { recursive: true, force: true });
    for (const file of readdirSync(from, { recursive: true })) {
        // three.js comes minified.
        if (!file.endsWith('.js') || file.endsWith('.min.js')) continue;
        // All are modules but the host, which index.html loads before the app. For PRODUCTION see stage/state.js.
        const { code } = await minify(readFileSync(join(from, file), 'utf8'), {
            module: file !== 'host.js',
            compress: { global_defs: { PRODUCTION: true } },
        });
        mkdirSync(dirname(join(to, file)), { recursive: true });
        writeFileSync(join(to, file), code);
    }
})();
