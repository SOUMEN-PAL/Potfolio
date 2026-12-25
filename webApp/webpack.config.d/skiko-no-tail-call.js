// Rewrites skiko.mjs's Skia wrappers so Safari 27.2 doesn't blank the page: see
// webApp/webpack/skiko-no-tail-call-loader.cjs. __dirname is build/{wasm,js}/packages/<package>
// under the root build directory, so four levels up is the repository root.
;(function () {
    const path = require("path");
    const webApp = path.resolve(__dirname, "../../../../webApp");
    // The production build of the Wasm app gets the skiko.wasm that webApp/webpack/trim-skiko.cjs cut, and no wrappers for
    // what it lacks. The JavaScript app and the dev server keep the whole one.
    const trimmed = config.mode === "production" && path.basename(path.resolve(__dirname, "../..")) === "wasm";
    const skiko = path.join(webApp, "build/skiko");
    config.module.rules.push({
        test: /[\\/]skiko\.mjs$/,
        loader: path.join(webApp, "webpack/skiko-no-tail-call-loader.cjs"),
        options: trimmed ? { keep: path.join(skiko, "keep.json") } : {},
    });
    if (trimmed) {
        const { NormalModuleReplacementPlugin } = require("webpack");
        config.plugins.push(new NormalModuleReplacementPlugin(/(^|[\\/])skiko\.wasm$/, path.join(skiko, "skiko.wasm")));
    }
})();
