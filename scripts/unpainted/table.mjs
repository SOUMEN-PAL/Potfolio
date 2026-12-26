#!/usr/bin/env node
// The scenes that have clay: one file for each in scenes/, so that several can be made at the same time. This puts them together, into
// the one table in stage/unpainted.js that a visitor downloads. stills.py runs it. Run it yourself after changing a rule by hand, or
// where two people's tables meet: what stands in unpainted.js is never worth merging, for all of it comes from scenes/.
//
// usage: node scripts/unpainted/table.mjs          writes the table
//        node scripts/unpainted/table.mjs --list   prints all scenes as JSON, for the Python scripts
//
// scenes/<file>.mjs is written by hand. <file> is what the stills are called, so no slash, and nothing that ad blockers stop: the
// scene "beacon" is lighthouse.mjs. It has:
//   name        the scene, as host.js calls it: "notes/stamp" is the window called stamp in the chapter notes
//   sizes       the browser windows that get a still. The page takes the one that fits best
//   tall, wide  under 700 px and from there on. box: the part of the scene that is photographed, left, top, right and bottom from its
//               anchor, in units of its world, y down; the still is cut to what is in it. k: pixels of the still for one px of the window,
//               fewer where it would be wider than 2800. look: as below, for these windows alone
//   aim, reach  for a scene that is taller or deeper than most: where the lamps point, [x, y, z] in its world, and how far from there
//               they still throw shadows, 9.5 if it isn't said
//   from        where the paint begins, in units from the anchor
//   shade       the colour of the deepest shadow, as on the scene's own ground
//   on          the panel that the scene stands on (see panelBehind in StageModifiers.kt), if it isn't the chapter's ground: the clay
//               has the colour of that
//   sill        under this, in units from the anchor, the page itself has something in its real colours while it waits: no clay there
//   look        only what the usual one, LOOK in stills.py, has otherwise. mid: how much light, 0..1, gives the clay the ground's own
//               colour; less makes all of it lighter. On white ground nothing can be lighter than it: 0.75, which hardly any clay
//               reaches. dark, light: how far it goes towards the shade and towards white, 0..1, 0.5 being the ground; less far to
//               white where the page's white words lie on it. shade, ink: how strong the shadow on the ground is, and how dark
//   dim         how much darker than the rest the clay of black things is, 0.14 if it isn't said. More where white words of the page lie on
//               something black
//   lamps       how many light it for the photograph, 420 if it isn't said. More where the edges of their shadows show, as on a black ground
//   quality     of the still, see AVIF. The usual one is in stills.py
//   grain       where large even faces show patches: they are smoothed, and get fine grain, this much of it, in 1/255 of the still's
//               greys. It weighs nothing, for the browser adds it as it decodes the still
//   still       true: only for whoever wants no motion does the scene come to rest at once
//   pose        what gives, in the page, how the scene's parts lie, and null until they lie still. It goes into scenes/<file>-piles.js
//   changes     what bake.mjs changes in the site's scripts for that, by their address: [[from, to], …]
//   fit         how the scene finds its scale and place, by the same rule as in its own file. It runs in the visitor's browser, before
//               there is a scene, so it only knows what the page has told, told(key), the window's size, and top: how far the
//               chapter's upper edge is from the browser window's. It may use what `help` in unpainted.js has. It gives { u: px for
//               one unit of the scene's world, x, y: where the stills' anchor goes, in px from the window's top left, far: from how
//               many units away it is seen }, and may add view: [numbers that say from where else it is seen, each as large as it
//               matters; a still is taken that has nearly the same], narrow: whether a phone's still is needed, within: true, if a
//               still from further away would miss something, and whole: true, where the scene moves in its window as the page
//               scrolls, so that all of the still is coloured at once and not again and again
//   anchor      only where that rule is not quite what the scene does: the same [u, x, y] measured on the scene, by bake.mjs in the page
//
// scenes/<file>.json is written by stills.py: where the stills stand.

import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url)), folder = join(here, 'scenes');

/** All of them: what is in both files, and the name of the files. */
export async function scenes() {
    const files = readdirSync(folder).filter((f) => f.endsWith('.mjs')).map((f) => f.slice(0, -4)).sort();
    return Promise.all(files.map(async (file) => {
        const stills = join(folder, `${file}.json`);
        return { ...(await import(join(folder, `${file}.mjs`))).default, file, stills: existsSync(stills) ? JSON.parse(readFileSync(stills, 'utf8')) : [] };
    }));
}

/** A rule as it is written, moved in as far as the table is, by two spaces a step. */
const code = (rule) => String(rule).replace(/\n( +)/g, (_, by) => '\n' + ' '.repeat(by.length / 2 + 2));

async function write() {
    const table = resolve(here, '../../webApp/src/webMain/resources/stage/unpainted.js'), mark = /(\/\*scenes\*\/\n)[^]*?( *\/\*scenes\*\/)/;
    const before = readFileSync(table, 'utf8');
    if (!mark.test(before)) throw new Error('unpainted.js has no place for the table.');
    const rows = (await scenes()).filter((s) => s.stills.length).map((s) => {
        const facts = ['from', 'shade', 'on', 'sill', 'stills'].filter((key) => s[key] !== undefined).map((key) => `${key}: ${JSON.stringify(s[key])}`);
        return `  ${/^\w+$/.test(s.name) ? s.name : `'${s.name}'`}: { ${facts.join(', ')},\n    ${code(s.fit)} },\n`;
    });
    writeFileSync(table, before.replace(mark, (_, a, b) => a + rows.join('') + b));
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
    if (process.argv.includes('--list')) console.log(JSON.stringify(await scenes()));
    else await write();
}
