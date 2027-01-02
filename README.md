# Portfolio

A personal portfolio written in Compose Multiplatform and compiled to Kotlin/Wasm (with a JS
fallback for older browsers). It is a page of toy machines: an opening and nine chapters, each with
3D toys to play with, such as a phone that comes apart into five layers, a lighthouse that sends
messages and a typewriter. Compose draws the page, its words and its controls on one canvas, with
windows cut in it; three.js draws the toys on a second canvas underneath, in front of the big
headlines, which are HTML. Pip, a small ball, hides in every chapter.

The two earlier looks, the engineering drawing sheet and the manga page, are in git, up to commit
d5586cc.

## Editing the content

The facts are in
[`shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt`](./shared/src/commonMain/kotlin/com/devbot/potfolio/content/Portfolio.kt).
How each chapter words them, and what else it says, is in the `…Copy.kt` file of its name beside
it; `ToyCopy.kt` has the chapters' names and the opening. Tests check that the facts in the
chapters are still those of `Portfolio.kt`.

The page is drawn on a canvas, which search engines and link previews can't read. Production
builds therefore also put it into `index.html` as plain HTML, with its schema.org data:
`content/StaticPage.kt` writes both from `Portfolio.kt`, and the `seo` module runs it during the
build. The copy is out of sight, and once the app is running it is hidden from screen readers too,
since they read Compose's own accessibility tree. Browsers without JavaScript or WebGL show it as a
plain column. The dev server leaves the `<!-- seo:… -->` placeholders as they are.

The `<title>`, descriptions and Open Graph tags in
[`webApp/src/webMain/resources/index.html`](./webApp/src/webMain/resources/index.html) are written
by hand, so keep them in step with `Portfolio.kt`. The link-preview image, `og-image.png`, is the
top of the page at 1200 × 630; when the opening changes, take it again with
`node scripts/capture-og-image.mjs` (needs Google Chrome).

## The résumé

The page links to a PDF, in the opening and in the last chapter. Its source is
[`resume/resume.tex`](./resume/resume.tex). After changing it, typeset it again and commit the
result, `webApp/src/webMain/resources/Soumen-Pal-Resume.pdf`:

```bash
scripts/build-resume.sh
```

It needs tectonic (`brew install tectonic`); building and deploying the site doesn't. Setting
`resumeUrl` to `null` in `Portfolio.kt` takes the links off the page.

## Where things are

| Path under `shared/src/commonMain/kotlin/com/devbot/potfolio/` | What it holds |
|---|---|
| `App.kt` | Waits for the fonts, then shows the page |
| `content/` | The facts, the chapters' words, the plain HTML copy, and where addresses such as `#story` lead (`ToyAddresses.kt`) |
| `toys/` | The page: `ToyPage.kt`, the list of chapters (`Chapters.kt`), and for each chapter files that start with its name; `ToyTheme.kt` has the colours and text styles |
| `stage/` | Compose's side of the 3D: `Stage.kt` says how the page and the scenes talk |

| Path under `webApp/src/webMain/resources/` | What it holds |
|---|---|
| `stage/` | The 3D: `host.js` (the browser's side of `Stage.kt`), `engine.js`, the shared kit `kit.js`, three.js in `three/`, and one file or more per chapter in `scenes/`. `lights/` has the night, the cord that switches it on, and what Pip does then. `unpainted.js` puts toys of unpainted clay (`clay/`) where a scene isn't built yet, and `paint.js` paints them over when it is |
| `img/` | The pictures on the toys' screens, and Pip's skin |
| `loader/` | The loading screen, in which Pip puts the phone together; `story.js` says what happens when |

The cat, the car, the duck and other soft shapes are sculpted in Blender by Python: a folder each in
`scripts/`, with `scripts/clay.py` for what most of them share. They write files that the scenes load,
such as `scenes/cat-shape.js`, and each script says at its top how to run it. `scripts/loader/` photographs the
loading screen's pieces from the same 3D kit.

When the headline changes, run `python3 scripts/letters/sculpt.py`: Pip eats its letters when the light goes, and he can only
eat those that `stage/lights/forms.js` has.

The clay that stands in for a scene is a photograph of that scene. When a scene looks or stands otherwise at its beginning, take
its pictures again, after a production build: `node scripts/unpainted/bake.mjs shelf`, and then `scripts/unpainted/stills.py`, which
says at its top how to run it. Each scene with clay has a file in `scripts/unpainted/scenes/`; `scripts/unpainted/table.mjs` says what
goes into it, and puts them all together in `unpainted.js`.

The fonts are Special Gothic, Special Gothic Expanded One and Spline Sans Mono, all under the SIL
Open Font License. Those in `shared/src/commonMain/composeResources/font/` are cut down to Latin,
punctuation, arrows and a few symbols, so the page can draw sooner; the full ones are in `fonts/`.
To use a character outside those ranges, add its range to `RANGES` in `scripts/subset-fonts.py` and
run it again (it needs fontTools). Until then `scripts/deploy.sh` refuses to deploy, since Compose
would draw the character as a blank box.

## Running

- Wasm (modern browsers): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
- JS (older browsers): `./gradlew :webApp:jsBrowserDevelopmentRun`
- Production build: `./gradlew :webApp:wasmJsBrowserDistribution`, output in
  `webApp/build/dist/wasmJs/productionExecutable/`. Any static host works; it must serve `.wasm`
  files as `application/wasm`.

The production build leaves out what the page never uses of Skia and of three.js, with the scripts in
[`webApp/webpack/`](./webApp/webpack/). An update of Compose can bring a Skiko in which `trim-skiko.cjs`
doesn't find its way. It then stops the build; its first lines say how to build without it.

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
