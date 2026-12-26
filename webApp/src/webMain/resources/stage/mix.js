// Mixes the unpainted clay for unpainted.js: from a still, which only says how light and how solid the toys are, to pictures in the
// colour of the ground they stand on. A large one takes a slow phone's processor 0.2 s, just when it is building the scene, so this
// runs in a worker, and on the page itself only where there is none.
const lerp = (a, b, t) => a + (b - a) * t, rgb = (hex) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));

/** Against fingerprinting some browsers hand out noise for a canvas's pixels (Firefox's resistFingerprinting). Better no clay than clay made of that. */
function honest(g) {
  g.fillStyle = '#40c080'; g.fillRect(0, 0, 1, 1); const dot = g.getImageData(0, 0, 1, 1).data;
  return [64, 192, 128, 255].every((v, i) => Math.abs(dot[i] - v) < 5);
}

/**
 * The two pictures of a still, one for each side the lamp stands on, as something that a canvas can take: the ground's colour, on to
 * white where the still is light, and to the shade that the scene's own shadows have where it is dark. The second only has what is
 * solid: it fades in over the first, whose soft shadows and edges stay as they are.
 * part: how much of the still is wanted, [left, top, right, bottom], each 0..1. Gives { pair, part: the same in whole pixels }.
 * canvas() makes one.
 */
export async function mix(blob, shade, ground, [l, t, r, b], canvas) {
  const sheet = canvas(), g = sheet.getContext('2d', { willReadFrequently: true }); if (!honest(g)) throw new Error('no pixels');
  const im = await createImageBitmap(blob), W = im.width, H = im.height / 2, x = Math.floor(l * W), y = Math.floor(t * H), w = Math.min(W, Math.ceil(r * W)) - x, h = Math.min(H, Math.ceil(b * H)) - y;
  const dark = rgb(shade), mid = rgb(ground), tint = new Uint32Array(256);
  for (let i = 0; i < 256; i++) { const t = (i - 128) / 127, [r, g, b] = mid.map((v, n) => Math.round(t < 0 ? lerp(v, dark[n], -t) : lerp(v, 255, t))); tint[i] = (b << 16) | (g << 8) | r; }
  sheet.width = w; sheet.height = h;
  g.drawImage(im, x, y, w, h, 0, 0, w, h); const one = g.getImageData(0, 0, w, h); g.clearRect(0, 0, w, h); g.drawImage(im, x, H + y, w, h, 0, 0, w, h); const two = g.getImageData(0, 0, w, h); im.close();
  const A = new Uint32Array(one.data.buffer), B = new Uint32Array(two.data.buffer);
  for (let i = 0; i < A.length; i++) { const a = A[i] >>> 24, solid = a < 230 ? 0 : (a - 230) * 10.2; A[i] = (a << 24) | tint[A[i] & 255]; B[i] = (solid << 24) | tint[B[i] & 255]; }
  // By way of the sheet: Firefox shows a picture made of the bare numbers as if nothing in it were transparent, and all soft shadows glow.
  const flat = (px) => { g.putImageData(px, 0, 0); return sheet.transferToImageBitmap ? sheet.transferToImageBitmap() : createImageBitmap(sheet); };
  const pair = [await flat(one), await flat(two)]; sheet.width = sheet.height = 0; return { pair, part: [x / W, y / H, (x + w) / W, (y + h) / H] };
}

if (typeof document === 'undefined') onmessage = async ({ data: { id, what } }) => {
  try { const got = await mix(...what, () => new OffscreenCanvas(1, 1)); postMessage({ id, got }, got.pair); } catch { postMessage({ id }); }
};
