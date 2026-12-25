// Works around WebKit bug 329421 (Safari 27.2, fixed in 27.3): when JavaScript tail-calls a Wasm
// function that takes f32/f64 arguments, JavaScriptCore can pass it wrong values once the call is
// JIT-compiled. Every Skia call from Compose goes through a wrapper in skiko.mjs that does exactly
// that, so in Safari 27.2 layouts get absurd sizes and the page stays blank after the loader.
// Both bundles use these wrappers: the Kotlin/Wasm app imports them, the Kotlin/JS app calls them.
//
//   export let X = (...a) => (X = loadedWasm._["X"])(...a)
//
// A call inside `try` is never in tail position (ECMA-262, HasCallInTailPosition), so wrapping the
// call keeps JavaScriptCore off the broken path. Arguments, return value and the rethrown error
// are unchanged; other engines don't do tail calls, so for them it is one extra stack frame.
// Remove once Safari 27.2 is no longer in use.
// https://youtrack.jetbrains.com/issue/CMP-10986 · https://bugs.webkit.org/show_bug.cgi?id=329421
//
// Where trim-skiko.cjs has cut skiko.wasm, the option `keep` is its list of the exports that stayed, and the wrappers of all
// others go too, with the variables that skiko.mjs has for them.
//
// And for a script's own address webpack writes where the file lies on the computer that builds, for every visitor to read.
// skiko.mjs would only look there for a skiko.wasm that isn't the one webpack gives it, so a production build says nothing.
const { readFileSync } = require("node:fs");

const WRAPPER = /\(\.\.\.a\) => \((\w+) = loadedWasm\._\["\1"\]\)\(\.\.\.a\)/g;

// The whole line of a wrapper, before it is changed, and the variable.
const UNUSED = [
    /^export let (\w+) = \(\.\.\.a\) => \(\1 = loadedWasm\._\["\1"\]\)\(\.\.\.a\)\n?/gm,
    /var \w+=(?:Module\["\w+"\]=)?wasmExports\["(\w+)"\];/g,
];

const OWN_ADDRESS = "var _scriptName = import.meta.url;";

function trim(source, keep) {
    for (const pattern of UNUSED) {
        let dropped = 0;
        source = source.replace(pattern, (all, name) => keep.has(name) ? all : (dropped++, ""));
        if (dropped === 0) throw new Error("skiko.mjs changed: what trim-skiko.cjs cut from skiko.wasm was not found in it");
    }
    return source;
}

module.exports = function (source) {
    const { keep } = this.getOptions();
    if (keep) {
        this.addDependency(keep);
        source = trim(source, new Set(JSON.parse(readFileSync(keep, "utf8"))));
    }
    if (this.mode === "production") {
        if (!source.includes(OWN_ADDRESS)) throw new Error("skiko.mjs changed: its own address was not found in it");
        source = source.replace(OWN_ADDRESS, 'var _scriptName = "";');
    }
    let patched = 0;
    const result = source.replace(WRAPPER, (_, name) => {
        patched++;
        return `(...a) => { try { return (${name} = loadedWasm._["${name}"])(...a) } catch (e) { throw e } }`;
    });
    if (patched === 0) {
        throw new Error("skiko.mjs wrapper format changed: the WebKit 329421 workaround was not applied");
    }
    return result;
};
