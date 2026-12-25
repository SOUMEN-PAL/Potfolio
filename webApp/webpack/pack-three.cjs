// Packs three.js into one file with only what the scenes use. As it comes it is two files, and a quarter of what is in
// them has nothing to do here. The dev server has them whole.
//
// The scenes reach three.js as THREE, which kit.js hands on, and its add-ons in stage/three/ import from it by name. So this
// reads all of those scripts and collects every THREE.Name. It stops the build where it can't tell which name is meant, and
// for a name that three.js doesn't have, since either would be undefined in the browser.
//
// usage: node pack-three.cjs <webpack's folder> <terser's folder> <the stage folder> <to>
const { mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } = require('node:fs');
const { createRequire } = require('node:module');
const { basename, join, resolve } = require('node:path');

const [webpackPath, terserPath, stage, to] = process.argv.slice(2).map((path) => resolve(path));
const webpack = require(webpackPath), { minify } = require(terserPath);
// The parser that webpack itself reads scripts with.
const { parse } = createRequire(join(webpackPath, 'package.json'))('acorn');

const FILE = 'three.module.min.js', library = join(stage, 'three', FILE);
const PARTS = /(^|\/)three\.\w+\.min\.js$/;    // that file, and the one that it takes in here
const syntax = (file) => parse(readFileSync(file, 'utf8'), { ecmaVersion: 'latest', sourceType: 'module', locations: true });
const used = new Map();    // each name, and where it was first seen

/** THREE, or K.THREE. */
const isThree = (node) => node?.type === 'Identifier' ? node.name === 'THREE'
    : node?.type === 'MemberExpression' && (node.computed ? node.property.value : node.property.name) === 'THREE';

const children = (node) => Object.values(node).flat().filter((child) => typeof child?.type === 'string');

function collect(file) {
    const at = (node) => `stage/${file}:${node.loc.start.line}`;
    const unclear = (node) => { throw new Error(`${at(node)} uses THREE in a way that pack-three.cjs can't follow. Write THREE.Name.`); };
    const use = (node, name) => used.has(name) || used.set(name, at(node));
    const functions = new Map();    // the parameters of each, by its name

    function gather(node) {
        if (node.type === 'FunctionDeclaration' && node.id) functions.set(node.id.name, node.params);
        if (node.type === 'VariableDeclarator' && node.init?.params) functions.set(node.id.name, node.init.params);
        children(node).forEach(gather);
    }

    function walk(node, parent) {
        if (PARTS.test(node.source?.value)) {
            if (node.type !== 'ImportDeclaration' || basename(node.source.value) !== FILE) unclear(node);
            for (const { type, imported, local } of node.specifiers) {
                if (type === 'ImportSpecifier') use(node, imported.name);
                else if (local.name !== 'THREE') unclear(node);
            }
        } else if (isThree(node)) {
            passed(node, parent);
        } else {
            for (const child of children(node)) walk(child, node);
        }
    }

    /** THREE itself: what is taken from it, or whether it goes on under the same name, so that it is found there. */
    function passed(node, parent) {
        const { type } = parent;
        if (type === 'MemberExpression' && parent.object === node && !parent.computed) {
            use(parent, parent.property.name);
        } else if (type === 'VariableDeclarator' && parent.init === node && parent.id.type === 'ObjectPattern') {
            for (const { type, computed, key } of parent.id.properties) type === 'Property' && !computed ? use(parent, key.name) : unclear(parent);
        } else if (type === 'CallExpression') {
            if (!isThree(functions.get(parent.callee.name)?.[parent.arguments.indexOf(node)])) unclear(node);
        } else if (type === 'Property') {
            if (!isThree(parent.key) || !isThree(parent.value)) unclear(node);
        } else if (type === 'ImportSpecifier' || type === 'ExportSpecifier') {
            if (!isThree(parent.local) || !isThree(parent.imported ?? parent.exported)) unclear(node);
        } else if (!parent.params?.includes(node)) {
            unclear(node);
        }
    }

    const script = syntax(join(stage, file));
    gather(script);
    walk(script, null);
}

(async () => {
    rmSync(to, { recursive: true, force: true });
    mkdirSync(to, { recursive: true });
    for (const file of readdirSync(stage, { recursive: true })) if (file.endsWith('.js') && !file.endsWith('.min.js')) collect(file);
    if (!used.size) throw new Error('No scene uses THREE. Has it another name now?');

    const offered = new Set();
    for (const node of syntax(library).body) {
        if (node.type === 'ExportNamedDeclaration') for (const { exported } of node.specifiers) offered.add(exported.name);
    }
    const missing = [...used].filter(([name]) => !offered.has(name));
    if (missing.length) throw new Error(`three.js has no ${missing.map(([name, at]) => `${name} (${at})`).join(', ')}`);

    const entry = join(to, 'entry.mjs'), packed = join(to, FILE);
    writeFileSync(entry, `export { ${[...used.keys()].sort().join(', ')} } from ${JSON.stringify(library)};`);
    await new Promise((done, fail) => webpack({
        mode: 'production',
        entry,
        output: { path: to, filename: FILE, module: true, library: { type: 'module' } },
        experiments: { outputModule: true },
        // Nothing in three.js has to run for the sake of what it does to others.
        module: { rules: [{ include: join(stage, 'three'), sideEffects: false }] },
        optimization: { minimize: false },
        performance: false,
    }).run((error, stats) => (error || stats.hasErrors() ? fail(error ?? new Error(stats.toString('errors-only'))) : done())));
    const { code } = await minify(readFileSync(packed, 'utf8'), { module: true, compress: { passes: 3 } });
    writeFileSync(packed, code);
    rmSync(entry);
})().catch((error) => { console.error(error); process.exit(1); });
