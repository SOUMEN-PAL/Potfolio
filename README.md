# Portfolio

A personal portfolio written in Compose Multiplatform and compiled to Kotlin/Wasm (with a JS
fallback for older browsers). The look is "Drafted": an engineering drawing sheet with large Swiss
type, and a **Construction lines** switch that outlines each block and names the Compose layout
behind it.

## Editing the content

Everything the page says is in
[`shared/content/src/commonMain/kotlin/com/devbot/potfolio/shared/content/Me.kt`](./shared/content/src/commonMain/kotlin/com/devbot/potfolio/shared/content/Me.kt),
and the images it shows are beside it in `shared/content/src/commonMain/composeResources/drawable/`.
Replace the `[bracketed]` placeholders with your details. A `null` url renders the link but does
nothing when clicked. The shape of that content (`Profile`, `Project`, `GlanceFigure` and the
rest) is in `core/model`.

The page is drawn on a canvas, which search engines and link previews can't read. Production
builds therefore also put the page into `index.html` as plain HTML, with its schema.org data:
`StaticPage.kt` and `StructuredData.kt`, next to `Me.kt`, write both from it, and the `seo` module
runs them during the build. The copy is out of sight, and once the app is running it is hidden from
screen readers too, since they read Compose's own accessibility tree. Browsers without JavaScript
show it as a plain column. The dev server leaves the `<!-- seo:… -->` placeholders as they are.

The `<title>`, descriptions and Open Graph tags in
[`webApp/src/webMain/resources/index.html`](./webApp/src/webMain/resources/index.html) are still
written by hand, so keep them in step with `Me.kt`. The link-preview image, `og-image.png`,
is the top of the page at 1200 × 630; when the title block or the headline changes, take it again
with `node scripts/capture-og-image.mjs` (needs Google Chrome).

Fig. 0 is the page's index: every chapter has a numbered marker on its year band (set in
`glance.chapters`), and its phones, store icons, milestones and job link to their place further
down. Each project there is a small phone showing one screen from the project's creative, cut
out as `project_<name>_screen_light.webp` and `…_dark.webp`. When a creative changes, cut them
again with `python3 scripts/cut-glance-screens.py` (it needs Pillow); the script says which
phone each screen comes from.

## Where things are

The code is split into modules in layers, the same way Fig. 7.2 on the page describes:

| Layer | Module | What it holds |
|---|---|---|
| Host | `webApp` | `main()`, `index.html`, the styles around the canvas; the shipped executable |
| Tool | `seo` | A Node program the production build runs to write the plain-HTML copy of the page |
| Shell | `composeApp` | `App()`: waits for the fonts, then lays out the sheet from the features, passing each chapter its figures; page chrome (progress bar, cursor readout, back-to-top) |
| Features | `feature/*` | One module per section: `title`, `story`, `glance` (Fig. 0, the index), `chapter`, `projects`, `milestone`, `phases`, `work`, `perf`, `stack`, `sdk`, `ble`, `notes`, `structure`, `contact`, `practice` |
| UI kit | `shared/ui` | Rules, grid paper, hatching, text, links, `Split` (row that stacks on phones), `Grid`, stamps and sketches; `construction/` (`Modifier.construction(label)`, `DimensionLine`, `ConstructionSpacer`); `navigation/` (link targets, anchors, the page navigator) |
| Design | `shared/designsystem` | Colours, the two bundled typefaces and every text style; `Metrics.fluid()` mirrors CSS `clamp()` |
| | `shared/motion` | Reveal on scroll, parallax, reduced motion, and the light ↔ dark morph |
| Data | `shared/content` | `Me.kt`, its images, and the static HTML written from it |
| Core | `core/model` | The content types |
| | `core/platform` | The browser: loading sheet, prefers-reduced-motion, the saved theme |

A module depends only on its own layer or a lower one, and no feature depends on another: when one
needs another, the shell passes a composable slot in. The build checks this on every run
(`ModuleRulesPlugin` in `build-logic`) and names any dependency that breaks it. The convention
plugins there (`potfolio.kmp.library`, `potfolio.compose.library`, `potfolio.feature`) keep each
module's build file to a few lines.

Fonts live in `shared/designsystem/src/commonMain/composeResources/font/`: Inter Tight (400, 500, 700, 800) and
IBM Plex Mono (400), both under the SIL Open Font License. The Inter Tight files there are cut
down to Latin, punctuation, arrows and a few symbols, about a third of their full size, so the
page can draw sooner; the full fonts are in `fonts/`. To use a character outside those ranges, add
its range to `RANGES` in `scripts/subset-fonts.py` and run it again (it needs fontTools). Until
then `scripts/deploy.sh` refuses to deploy, since Compose would draw the character as a blank box.
`index.html` preloads the fonts by their URL, which contains the design system's resource package
(`packageOfResClass` in its build file), so change both together.

## Running

- Wasm (modern browsers): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
- JS (older browsers): `./gradlew :webApp:jsBrowserDevelopmentRun`
- Production build: `./gradlew :webApp:wasmJsBrowserDistribution`, output in
  `webApp/build/dist/wasmJs/productionExecutable/`. Any static host works; it must serve `.wasm`
  files as `application/wasm`.

## Deploying

The site is served by Cloudflare Workers at <https://sudo-apt-install-brain.dev/> (and `www.`).
[`wrangler.jsonc`](./wrangler.jsonc) names the Worker and the domains it claims. To publish the
current commit:

```bash
scripts/deploy.sh
```

It builds Compose's compatibility distribution
(`./gradlew :webApp:composeCompatibilityBrowserDistribution`): the Wasm app where the browser
supports WebAssembly GC, the JS app everywhere else. The build runs in a throwaway worktree, so a
dev server running from your checkout isn't disturbed. Each deploy replaces the whole site.

The script also writes a `_headers` file that lets browsers keep the content-hashed `.wasm` files
for good; everything else is checked for a newer copy on each visit, so a deploy shows on the next
reload. It needs Node (for `npx`) and, once per machine, `npx wrangler login`.

## Tests

- Everything, Wasm and JS: `./gradlew allTests`
- One module: `./gradlew :feature:glance:allTests` (tests live in `core/model`, `shared/content` and
  `feature/glance`)
