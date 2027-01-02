// All that Pip needs for his act, which is more to fetch than the light and its cord together: lights.js asks for it once the page has
// nothing else to do, and shows the cord when it is here.
import * as K from '../kit.js';
import { makeStar } from './star.js';
import { makeLetters } from './letters.js';
export { opens, drinks, OPENS, DRINKS, OUT, BREATH, BURST, GULP, HIC } from './act.js';
export { WALL } from './star.js';
const { THREE } = K;

/** text: what the headline says. Null if it can't be done with these letters. */
export async function makeShow(stage, night, home, text, shade) {
  const { scene, camera } = stage, renderer = K.kit.renderer, star = await makeStar(stage, night, home, shade), letters = await makeLetters(stage, night, star, text, shade); if (!letters) { star.away(); star.free(); return null; }
  /** Has the graphics card build everything of his, a little at a time. */
  async function build() {
    const jobs = []; for (const o of [...star.mine, ...letters.mine]) { jobs.push(renderer.compileAsync(o, camera, scene)); await stage.rest(); }
    // What he draws for himself goes on pictures of its own, which takes other programs than the canvas does.
    for (const [things, eye, to] of star.studies) { const was = renderer.getRenderTarget(); renderer.setRenderTarget(to ?? spare); jobs.push(renderer.compileAsync(things, eye)); renderer.setRenderTarget(was); await stage.rest(); } spare.dispose(); await Promise.all(jobs);
  }
  const spare = new THREE.WebGLRenderTarget(1, 1);
  return { star, letters, build, free: star.free };
}
