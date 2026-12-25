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
export function cloudParts(light = '#FFFFFF', deep = '#EFE3D4', { fine = 1.2, much = 1 } = {}) {
  const stuff = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.95, emissive: '#FFF4DC', emissiveIntensity: 0.24 }), wool = touch();
  stuff.onBeforeCompile = (s) => {
    s.uniforms.cotton = { value: wool }; const both = 'varying vec3 vAt; varying vec3 vFrom;\n';
    s.vertexShader = both + s.vertexShader.replace('#include <begin_vertex>', '#include <begin_vertex>\nvAt = position; vFrom = normal;');
    s.fragmentShader = both + 'uniform sampler2D cotton; uniform mat3 normalMatrix;\n' + s.fragmentShader.replace('#include <normal_fragment_maps>', COTTON.replace('FINE', fine.toFixed(2)).replace('DEEP', much.toFixed(2)));
  };
  return [settle(round(unpack(CLOUD, [deep, light]))), stuff];
}
