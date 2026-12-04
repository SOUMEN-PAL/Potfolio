// Rewrites skiko.mjs's Skia wrappers so Safari 27.2 doesn't blank the page: see
// webApp/webpack/skiko-no-tail-call-loader.cjs. __dirname is build/{wasm,js}/packages/<package>
// under the root build directory, so four levels up is the repository root.
config.module.rules.push({
    test: /[\\/]skiko\.mjs$/,
    loader: require("path").resolve(__dirname, "../../../../webApp/webpack/skiko-no-tail-call-loader.cjs"),
});
