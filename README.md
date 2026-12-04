# Portfolio

A personal portfolio written in Compose Multiplatform and compiled to Kotlin/Wasm (with a JS
fallback for older browsers). The look is "Drafted": an engineering drawing sheet with large Swiss
type, and a **Construction lines** switch that outlines each block and names the Compose layout
behind it.

## Editing the content

Everything the page says is in
[`shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt`](./shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt).
Replace the `[bracketed]` placeholders with your details. A `null` url renders the link but does
nothing when clicked.

The page is drawn on a canvas, so search engines and link previews only see the `<title>` and
`<meta>` tags in [`webApp/src/webMain/resources/index.html`](./webApp/src/webMain/resources/index.html).
Keep those in step with `Portfolio.kt`.

Fig. 0 is the page's index: every chapter has a numbered marker on its year band (set in
`glance.chapters`), and its phones, store icons, milestones and job link to their place further
down. Each project there is a small phone showing one screen from the project's creative, cut
out as `project_<name>_screen_light.webp` and `…_dark.webp`. When a creative changes, cut them
again with `python3 scripts/cut-glance-screens.py` (it needs Pillow); the script says which
phone each screen comes from.

## Where things are

| Path (under `shared/src/commonMain/kotlin/com/devbot/potfolio/`) | What it holds |
|---|---|
| `App.kt` | Waits for the fonts, then lays out the sheet and its sections |
| `theme/Theme.kt` | Colours, the two bundled typefaces and every text style; `Metrics.fluid()` mirrors CSS `clamp()` |
| `construction/ConstructionLines.kt` | `Modifier.construction(label)`, `DimensionLine`, `ConstructionSpacer` and the on/off state |
| `ui/` | Rules, grid paper, hatching, links, `Split` (row that stacks on phones) and `Grid` |
| `sections/` | One file per section: title block, story, Fig. 0 (the index), Fig. 1, SDKs, work, projects, experience, notes, contact |

Fonts live in `shared/src/commonMain/composeResources/font/`: Inter Tight (400, 500, 700, 800) and
IBM Plex Mono (400), both under the SIL Open Font License.

## Running

- Wasm (modern browsers): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
- JS (older browsers): `./gradlew :webApp:jsBrowserDevelopmentRun`
- Production build: `./gradlew :webApp:wasmJsBrowserDistribution`, output in
  `webApp/build/dist/wasmJs/productionExecutable/`. Any static host works; it must serve `.wasm`
  files as `application/wasm`.

## Deploying

The site is served by GitHub Pages from the `gh-pages` branch, at
<https://soumen-pal.github.io/Potfolio/>. To publish the current commit:

```bash
scripts/deploy-pages.sh
```

It builds Compose's compatibility distribution
(`./gradlew :webApp:composeCompatibilityBrowserDistribution`): the Wasm app where the browser
supports WebAssembly GC, the JS app everywhere else. The build runs in a throwaway worktree, so a
dev server running from your checkout isn't disturbed. `gh-pages` only ever holds the latest
build; each deploy replaces it.

Don't run a production JS build while a JS dev server is running from the same checkout: both
write to `build/js/packages/`, and the dev server ends up serving a mix of the two.

## Tests

- Wasm: `./gradlew :shared:wasmJsTest`
- JS: `./gradlew :shared:jsTest`
