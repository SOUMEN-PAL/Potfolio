// A cloud, sculpted in Blender (cloud-shape.js, by scripts/cloud/sculpt.py): eight round puffs of cotton, pressed together.
import { THREE, touch } from '../kit.js';
import { unpack, round } from '../clay.js';
import { CLOUD, PUFFS, SOFT } from './cloud-shape.js';

/** Puts every corner exactly on the puffs, facing the way they do there: so few triangles are enough, also in the seams. */
function settle(g) {
  const P = g.attributes.position, N = g.attributes.normal, p = new THREE.Vector3(), n = new THREE.Vector3(), m = new THREE.Vector3();
  for (let i = 0; i < P.count; i++) {
    p.fromBufferAttribute(P, i);
    for (let step = 0; step < 4; step++) {
      let d = Infinity; for (const [x, y, z, r] of PUFFS) { m.set(p.x - x, p.y - y, p.z - z); const q = m.length() - r; m.normalize(); const h = Math.max(0, 1 - Math.abs(d - q) / SOFT), k = h * h / 2; n.lerp(m, q < d ? 1 - k : k); d = Math.min(d, q) - h * k * SOFT / 3; }
      n.normalize(); if (step < 3) p.addScaledVector(n, -d);
    }
    P.setXYZ(i, p.x, p.y, p.z); N.setXYZ(i, n.x, n.y, n.z);
  }
  return g;
}

/** Pip's wool from three sides at once, as a cloud has no seams to hide one in. It moves the way the skin faces, a little, and how light it is, less. */
const COTTON = `#include <normal_fragment_maps>
  { vec3 on = normalize( vFrom ), w = pow( abs( on ), vec3( 4.0 ) ); w /= w.x + w.y + w.z; vec3 at = vAt * FINE;
    vec3 a = texture2D( cotton, at.zy ).rgb, b = texture2D( cotton, at.xz ).rgb, c = texture2D( cotton, at.xy ).rgb; a.rg -= 0.5; b.rg -= 0.5; c.rg -= 0.5;
    normal = normalize( normalMatrix * normalize( on + DEEP * ( w.x * vec3( 0.0, a.g, a.r ) + w.y * vec3( b.r, 0.0, b.g ) + w.z * vec3( c.r, c.g, 0.0 ) ) ) );
    diffuseColor.rgb *= mix( 0.92, 1.05, w.x * a.b + w.y * b.b + w.z * c.b ); }`;

/** 2.3 wide, with its middle at 0: its shape, and what it is made of. One warm white, a little deeper between the puffs. */
export function cloudParts(light = '#FFFFFF', deep = '#EFE3D4', { fine = 1.2, much = 1, glow = 0.24 } = {}) {
  const stuff = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.95, emissive: '#FFF4DC', emissiveIntensity: glow }), wool = touch();
  stuff.onBeforeCompile = (s) => {
    s.uniforms.cotton = { value: wool }; const both = 'varying vec3 vAt; varying vec3 vFrom;\n';
    s.vertexShader = both + s.vertexShader.replace('#include <begin_vertex>', '#include <begin_vertex>\nvAt = position; vFrom = normal;');
    s.fragmentShader = both + 'uniform sampler2D cotton; uniform mat3 normalMatrix;\n' + s.fragmentShader.replace('#include <normal_fragment_maps>', COTTON.replace('FINE', fine.toFixed(2)).replace('DEEP', much.toFixed(2)));
  };
  return [settle(round(unpack(CLOUD, [deep, light]))), stuff];
}

/**
 * Loose fibres for it, given what cloudParts() did: its shape `coats` times over, each a little larger and with less of it left, so that it ends in fluff and not in
 * a line. `long` is how far they stand out, `thick` how close the wool's strands lie. It goes into the cloud's own mesh.
 */
export function fluff([geometry, stuff], { coats = 8, long = 0.06, thick = 2.4 } = {}) {
  const loose = stuff.clone(), put = (code, at, more) => code.replace(at, () => more);
  // The page shows through where the canvas is, so what lies half over the cloud has to be mixed with it here.
  Object.assign(loose, { alphaToCoverage: true, premultipliedAlpha: true, blending: THREE.CustomBlending, blendSrc: THREE.OneFactor, blendDst: THREE.OneMinusSrcAlphaFactor });
  loose.onBeforeCompile = (s) => {
    stuff.onBeforeCompile(s);
    s.vertexShader = 'varying float vOut;\n' + put(s.vertexShader, 'vAt = position;', `vOut = float( gl_InstanceID + 1 ) / ${coats.toFixed(1)}; transformed += normal * vOut * ${long.toFixed(3)}; vAt = position;`);
    s.fragmentShader = 'varying float vOut;\n' + put(put(s.fragmentShader, '#include <color_fragment>', '#include <color_fragment>\ndiffuseColor.rgb *= mix( 0.84, 1.04, vOut );'), '#include <opaque_fragment>', `
      { vec3 w = pow( abs( normalize( vFrom ) ), vec3( 4.0 ) ); w /= w.x + w.y + w.z; vec3 at = vAt * ${thick.toFixed(2)} + 0.37;
        float a = w.x * texture2D( cotton, at.zy ).b + w.y * texture2D( cotton, at.xz ).b + w.z * texture2D( cotton, at.xy ).b - mix( 0.36, 0.66, vOut );
        a = clamp( a / max( fwidth( a ), 1e-4 ) + 0.5, 0.0, 1.0 ); if ( a <= 0.02 ) discard; diffuseColor.a = a; }
      #include <opaque_fragment>`);
  };
  const m = new THREE.InstancedMesh(geometry, loose, coats), same = new THREE.Matrix4(); for (let i = 0; i < coats; i++) m.setMatrixAt(i, same); return m;
}
