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
const WRAPPER = /\(\.\.\.a\) => \((\w+) = loadedWasm\._\["\1"\]\)\(\.\.\.a\)/g;

module.exports = function (source) {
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
