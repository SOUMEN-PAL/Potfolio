# Portfolio

A personal portfolio written in Compose Multiplatform and compiled to Kotlin/Wasm (with a JS
fallback for older browsers). The look is "Drafted": an engineering drawing sheet with large Swiss
type, and a **Construction lines** switch that outlines each block and names the Compose layout
behind it.

A second look, **Manga**, is one switch away in the index bar and remembered in `localStorage`
(`look`). The same page is redrawn as a manga page: inked, slanted panels with gutters, a
screentone backdrop, caption-box kickers, italic lettering with a hard spot-red shadow, chapter
numbers in focus-line panels, pull quotes in speech bubbles, stamps as sound-effect bursts, and
every picture printed in halftone dots. The construction lines belong to the drawing sheet: the
manga page has none, and their switch gives way to a panel of screentone. It has its own light
(cream page, sumi ink) and dark (the page printed negative). Switching between them splats ink
across the page and then paints it into the new theme in six quick brush strokes, with bristly
fronts and dry, streaky edges: three broad ones along the screen, back and forth from the switch,
and between them two across it and one on the slant. Switching into manga slashes the sheet into
slabs that tumble away in 3D (perspective drawn with Skia, after a three.js prototype) over a
montage of glaring eyes in wedge-cut panels; the hero eye awakens and its pupil opens onto the
manga page. It plays with synthesised sound (Web Audio, no files), and the switch is shut while it
plays. Everything it draws is cheap for Skia on WebGL: shaders for tone, irises and speed lines,
convex fills and round-capped strokes, no masked clips, and the page underneath isn't drawn while
the transition hides it. The page's own shader effects (halftone, dry brush) are cropped to their
elements: Skia can't tell what a runtime shader does to transparent pixels, so uncropped, each one
was filtered across the whole screen on every frame the page redrew. Its big titles are brushed in
Ma Shan Zheng with a dry-brush shader on them, and its labels and captions are set in Shippori
Mincho (both SIL OFL, cut down to Latin like Inter Tight, and loaded only once the page is manga or
the pointer reaches its switch). The look lives in `Palette.look`; the drawing kit is
`ui/Manga.kt`, the light ↔ dark ink `motion/InkPaint.kt` (its shader in `motion/InkShader.web.kt`),
the switch into manga `motion/EyeCut.kt` (its shaders in `motion/EyeCutShaders.web.kt`) and the
halftone and dry-brush shaders `ui/MangaEffects.web.kt`.

## Editing the content

Everything the page says is in
[`shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt`](./shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt).
Replace the `[bracketed]` placeholders with your details. A `null` url renders the link but does
nothing when clicked.

The page is drawn on a canvas, which search engines and link previews can't read. Production
builds therefore also put the page into `index.html` as plain HTML, with its schema.org data:
`content/StaticPage.kt` writes both from `Portfolio.kt`, and the `seo` module runs it during the
build. The copy is out of sight, and once the app is running it is hidden from screen readers too,
since they read Compose's own accessibility tree. Browsers without JavaScript show it as a plain
column. The dev server leaves the `<!-- seo:… -->` placeholders as they are.

The `<title>`, descriptions and Open Graph tags in
[`webApp/src/webMain/resources/index.html`](./webApp/src/webMain/resources/index.html) are still
written by hand, so keep them in step with `Portfolio.kt`. The link-preview image, `og-image.png`,
is the top of the page at 1200 × 630; when the title block or the headline changes, take it again
with `node scripts/capture-og-image.mjs` (needs Google Chrome).

Fig. 0 is the page's index: every chapter has a numbered marker on its year band (set in
`glance.chapters`), and its phones, store icons, milestones and job link to their place further
down. Each project there is a small phone showing one screen from the project's creative, cut
out as `project_<name>_screen_light.webp` and `…_dark.webp`. When a creative changes, cut them
again with `python3 scripts/cut-glance-screens.py` (it needs Pillow); the script says which
phone each screen comes from.

## The résumé

The **Résumé** button stays in the bottom-right corner of the window. It opens the résumé over the
page, with a button that downloads it as a PDF. The source is [`resume/resume.tex`](./resume/resume.tex).
After changing it, typeset it again and commit what the script writes:

```bash
scripts/build-resume.sh
```

That makes the PDF visitors download (`webApp/src/webMain/resources/Soumen-Pal-Resume.pdf`), and
from that PDF the page images the viewer shows and the places of their links
(`content/ResumePages.kt`). It needs macOS with `brew install tectonic webp`; building and
deploying the site needs neither. Setting `resumeUrl` to `null` in `Portfolio.kt` takes the button
off the page.

## Where things are

| Path (under `shared/src/commonMain/kotlin/com/devbot/potfolio/`) | What it holds |
|---|---|
| `App.kt` | Waits for the fonts, then lays out the sheet and its sections |
| `theme/Theme.kt` | Colours, the two bundled typefaces and every text style; `Metrics.fluid()` mirrors CSS `clamp()` |
| `construction/ConstructionLines.kt` | `Modifier.construction(label)`, `DimensionLine`, `ConstructionSpacer` and the on/off state |
| `ui/` | Rules, grid paper, hatching, links, `Split` (row that stacks on phones) and `Grid` |
| `sections/` | One file per section: title block, story, Fig. 0 (the index), Fig. 1, SDKs, work, projects, experience, notes, contact |

Fonts live in `shared/src/commonMain/composeResources/font/`: Inter Tight (400, 500, 700, 800) and
IBM Plex Mono (400), both under the SIL Open Font License. The Inter Tight files there are cut
down to Latin, punctuation, arrows and a few symbols, about a third of their full size, so the
page can draw sooner; the full fonts are in `fonts/`. To use a character outside those ranges, add
its range to `RANGES` in `scripts/subset-fonts.py` and run it again (it needs fontTools). Until
then `scripts/deploy.sh` refuses to deploy, since Compose would draw the character as a blank box.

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

- Wasm: `./gradlew :shared:wasmJsTest`
- JS: `./gradlew :shared:jsTest`
