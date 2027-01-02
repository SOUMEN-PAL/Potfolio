// The page while the light goes: all that is written on it is there twice then, once as it is by day and once as it glows at night, and
// the light decides which of the two shows where. The headline is copied, for each letter of it can go by itself. All else is on the
// page's own canvas (#app), and a picture of that is taken before it changes.
import { maskDay, maskNight, pools, JOIN } from './masks.js';

/** Whether this browser can cut the one out of the other. */
export const able = CSS.supports('mask-composite', 'intersect');

/** page: what stage/host.js knows of the chapter. */
export function makeSides(page, shade) {
  const app = document.getElementById('app'), make = (name, inside, first) => { const e = document.createElement('div'); e.className = name; if (inside) inside[first ? 'prepend' : 'append'](e); return e; };
  /** Compose's canvas, wherever in #app it has put that. */
  const canvasIn = (n) => { const c = n.querySelector('canvas'); if (c) return c; for (const e of n.querySelectorAll('*')) { const d = e.shadowRoot && canvasIn(e.shadowRoot); if (d) return d; } return null; };
  /** The headline: of all the words on the ground the first ones. */
  const headline = () => { let first = null; for (const w of page.words.values()) if (w.box && (!first || w.y < first.y)) first = w; return first; };
  const wear = (e, night, first) => { const join = night ? JOIN.night : JOIN.day; e.style.maskComposite = (first ? ['intersect', ...join] : join).join(','); };
  let still = null, turning = null, aura = null, looks = null, leaving = 0;

  /** Takes a picture of the page. Only right after it was drawn is there something on its canvas to take. False if there is no canvas. */
  function take() {
    end(); const from = canvasIn(app.shadowRoot ?? app); if (!from?.width) return false; still ??= document.createElement('canvas'); still.className = 'still'; still.setAttribute('aria-hidden', 'true');
    still.width = from.width; still.height = from.height; still.getContext('2d').drawImage(from, 0, 0); still.style.cssText = ''; app.after(still); return true;
  }
  /** The glow under the headline at night: a layer of its own that only fades, for a blur that wide is dear to draw again. */
  function glow(on, fresh = false) {
    const w = on ? headline() : null; if (!w) { aura?.remove(); aura = null; return; }
    if (!aura || aura.parentNode !== page.box) { aura?.remove(); aura = make('words aura', page.box, true); aura.told = ''; } if (fresh) aura.classList.add('fresh');
    if (aura.told !== w.box.told) { aura.textContent = w.text; aura.style.cssText = aura.told = w.box.told; }
  }
  /** Sets the page up for a turn, `y` px down. Returns the headline as it is by day and by night, and the glow; or null without one. */
  function begin(y, w, h, toNight) {
    const title = headline(); if (!title) return null; const { box } = page, style = `top:${y}px;width:${w}px;height:${h}px`; const pool = make('pool', box, true); pool.style.cssText = style;
    const copy = (night) => { const side = make('side', box), push = make('push', side), sheet = make('sheet', push), words = title.box.cloneNode(true); side.style.cssText = style; sheet.style.top = `${-y}px`; wear(side, night); words.style.color = night ? '#F8F2E8' : shade.ink; let halo = null; if (night) { halo = words.cloneNode(true); halo.classList.add('aura'); sheet.append(halo); } sheet.append(words); return { side, push, words, halo }; };
    const day = copy(false), dusk = copy(true); box.classList.add('turning'); turning = { box, pool, day, dusk }; looks = { app: toNight, still: !toNight }; wear(app, looks.app, true); if (still?.isConnected) wear(still, looks.still, true); return { day: day.words, dusk: dusk.words, halo: dusk.halo, both: [day.push, dusk.push] };
  }
  /** Cuts both sides along the light: `o` are its three ovals. wave: how far, in px from x, y, the night is switched on for what is written on the page's canvas; -1 for all of it. */
  function paint(o, spark, wave, x, y) {
    const day = maskDay(o, spark), dusk = maskNight(o, spark), on = wave < 0 ? 'linear-gradient(#000 0 0)' : `radial-gradient(circle at ${x.toFixed(1)}px ${y.toFixed(1)}px, #000 ${Math.max(0, wave - 40).toFixed(1)}px, #0000001f ${Math.max(1, wave + 20).toFixed(1)}px)`;
    turning.pool.style.background = `${pools(o, spark, shade)}, ${shade.night}`; turning.day.side.style.maskImage = day; turning.dusk.side.style.maskImage = dusk; for (const [e, night] of [[app, looks.app], [still, looks.still]]) if (e?.isConnected) e.style.maskImage = `${night ? on : 'linear-gradient(#000 0 0)'}, ${night ? dusk : day}`;
  }
  /** Whether what lies on the page's own canvas is the night's look. */
  const shows = () => looks?.app;
  /** The turn was broken off and went back: until the page has drawn itself as it was, its picture stands in for it. */
  function cover() { app.style.maskComposite = ''; app.style.maskImage = 'linear-gradient(#0000 0 0)'; if (still) still.style.cssText = ''; }
  const plain = () => { app.style.maskImage = app.style.maskComposite = ''; turning?.box.classList.remove('turning'); };
  /** All of it goes, and the page is as it says itself. */
  function end() { clearTimeout(leaving); leaving = 0; plain(); if (turning) { turning.pool.remove(); turning.day.side.remove(); turning.dusk.side.remove(); turning = looks = null; } if (still) { still.remove(); still.width = still.height = 0; } }
  /** The same, but gently, for when somebody can't wait. */
  function leave() { if (!turning) return end(); plain(); for (const e of [turning.pool, turning.day.side, turning.dusk.side, still]) if (e) { e.style.transition = 'opacity .2s'; e.style.opacity = 0; } leaving = setTimeout(end, 220); }
  return { take, glow, begin, paint, shows, cover, end, leave, leaving: () => !!leaving, headline, free() { end(); aura?.remove(); still = aura = null; } };
}
