// What the engine and its scenes share, besides three.js.
/** The page's developer options, as the scene called "page" is told them. */
export const dev = { bounds: false, frames: false, scale: 1 };
/** False in the production build, which says so itself (webpack/minify-stage.cjs). */
export const developing = typeof PRODUCTION === 'undefined';
export const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
export const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
