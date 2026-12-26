/*
 * What shows while a scene isn't there yet: its toys, standing where they will stand, in unpainted clay of the ground's own
 * colour. When the scene is ready, engine.js has the paint run over them, and life begins.
 *
 * The clay is a photograph of the scene itself, taken by scripts/unpainted (see there): how light it is in grey, and how solid.
 * It says nothing about colour, so one file serves on any ground. Two pictures of one scene lie over each other in a file, lit
 * from the left and from the right: they fade into one another while the visitor waits, as if the lamp went round it.
 *
 * host.js fetches this file, tells it when something on the page has moved, and what has become of the scenes.
 */
import { mix as mixHere } from './mix.js';

const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v)), lerp = (a, b, t) => a + (b - a) * t, numbers = (told) => String(told ?? '').split(',').map(Number), even = (v) => Math.round(v / 2) * 2;
/** Several places in px, as the page tells them: see K.places. */
const places = (told) => String(told ?? '').split(' ').map(numbers).filter((p) => p.length === 4).map(([x, y, w, h]) => ({ x, y, w, h }));
/** What the scenes' rules may use. scripts/unpainted/bake.mjs takes it from here too. */
export const help = { clamp, lerp, numbers, even, places };

/**
 * By scene, written by scripts/unpainted/table.mjs, which says what each word means: where the paint begins, the shade of its shadows,
 * its stills, { file, size: of the browser window it was taken in, box: the part of the scene it holds, in units from the anchor }, and
 * the rule by which the scene is fitted into its window.
 */
const SCENES = {
/*scenes*/
  apps: { from: [0,0.2], shade: "#0A1670", stills: [{"file":"apps-412x823","size":[412,823],"box":[-4.7031,-3.4147,4.6788,4.6218],"far":8.88},{"file":"apps-1024x768","size":[1024,768],"box":[-5.5883,-3.3464,5.1708,4.2756],"far":13.203},{"file":"apps-1440x900","size":[1440,900],"box":[-5.4321,-3.3882,5.094,4.4766],"far":10.15}],
    fit(told, w, h) {
      const [u, x, y] = numbers(told('frame'));
      return { u, x, y, far: h / u };
    } },
  'apps/badge': { from: [0,0.1], shade: "#0A1670", stills: [{"file":"apps-badge-412x823","size":[412,823],"box":[-1.9921,-0.4768,2.0523,5.4218],"far":6.571},{"file":"apps-badge-1440x900","size":[1440,900],"box":[-2.0393,-0.4818,2.0527,5.9693],"far":6.544}],
    fit(told, w, h) {
      const [u, x, y, strap] = numbers(told('frame'));
      return { u, x, y, far: h / u, narrow: strap < 1.6 };
    } },
  'apps/reader': { from: [0,-0.3], shade: "#0A1670", stills: [{"file":"apps-reader-412x823","size":[412,823],"box":[-2.8302,-1.0174,2.3343,2.415],"far":6.003},{"file":"apps-reader-1440x900","size":[1440,900],"box":[-3.278,-1.0105,2.3121,2.427],"far":5.702}],
    fit(told, w, h) {
      const [u, x, y] = numbers(told('frame'));
      return { u, x, y, far: h / u, narrow: +told('close') === 1 };
    } },
  contact: { from: [0,-0.6], shade: "#7E1C05", sill: 0, stills: [{"file":"contact-390x844","size":[390,844],"box":[-2.6032,-3.742,4.1942,0.0013],"far":5.5},{"file":"contact-768x1024","size":[768,1024],"box":[-6.4961,-3.104,10.5071,0.0036],"far":8.037},{"file":"contact-1024x768","size":[1024,768],"box":[-6.498,-2.6969,10.5052,0.0099],"far":10.353},{"file":"contact-1280x720","size":[1280,720],"box":[-6.4997,-2.7451,10.5027,0.0005],"far":16.923},{"file":"contact-1440x900","size":[1440,900],"box":[-6.4989,-2.7321,10.51,-0.0021],"far":13.378},{"file":"contact-1536x730","size":[1536,730],"box":[-6.4939,-2.7181,10.509,-0.004],"far":19.925},{"file":"contact-1920x1080","size":[1920,1080],"box":[-6.5032,-2.856,10.5016,-0.0016],"far":12.4},{"file":"contact-2560x1440","size":[2560,1440],"box":[-6.5011,-3.0726,10.4995,-0.0004],"far":10.475}],
    fit(told, w, h) {
      const foot = even(numbers(told('panel'))[2]), high = even(numbers(told('foot'))[0]), below = even(h) - high, clear = below - foot - 6;
      const wide = clamp((w - 390) / 1050), unit = w / lerp(5.5, 12.4, wide ** 0.8);
      const u = Math.max(56, Math.min(unit * lerp(1, 1.28, clamp((clear / unit - 3) / 1.2) * clamp((w - 560) / 200)), clear / 2.75)), far = w / u;
      // Pip stands this far left of the middle.
      return { u, x: w / 2 * (1 - 0.3122 - 0.072 / far), y: h - high, far, within: true };
    } },
  frames: { from: [1.2,0], shade: "#000000", stills: [{"file":"frames-320x568","size":[320,568],"box":[-5.106,-4.0463,5.1048,4.3916],"far":14.952,"view":[4.24,1.536]},{"file":"frames-412x823","size":[412,823],"box":[-5.099,-4.0218,5.1144,4.4008],"far":14.979,"view":[4.11,1.536]},{"file":"frames-600x960","size":[600,960],"box":[-5.1027,-3.8355,5.1027,4.4079],"far":15.187,"view":[3.2716,1.536]},{"file":"frames-768x1024","size":[768,1024],"box":[-15.0975,-3.8304,10.253,8.3989],"far":15.207,"view":[3.2,1.536]},{"file":"frames-1024x1366","size":[1024,1366],"box":[-15.1053,-3.7793,10.4982,8.0746],"far":23.362,"view":[2.88,1.536]},{"file":"frames-1024x768","size":[1024,768],"box":[-15.1053,-3.7073,10.4981,8.3145],"far":18.603,"view":[2.88,1.536]},{"file":"frames-1112x834","size":[1112,834],"box":[-15.1032,-3.6791,10.5071,8.3416],"far":17.131,"view":[2.88,1.536]},{"file":"frames-1180x820","size":[1180,820],"box":[-15.0978,-3.6453,10.5034,8.3625],"far":16.144,"view":[2.88,1.428]},{"file":"frames-1280x720","size":[1280,720],"box":[-15.0993,-3.6337,10.5148,8.3515],"far":15.599,"view":[2.88,1.2984]},{"file":"frames-1366x768","size":[1366,768],"box":[-15.0972,-3.6417,10.5183,8.3534],"far":15.599,"view":[2.88,1.02]},{"file":"frames-1440x900","size":[1440,900],"box":[-15.0951,-3.6324,10.5134,8.3589],"far":15.599,"view":[2.88,1.1472]},{"file":"frames-1512x860","size":[1512,860],"box":[-15.0953,-3.6362,10.4971,8.3658],"far":15.599,"view":[2.88,1.0752]},{"file":"frames-1536x730","size":[1536,730],"box":[-15.0989,-3.6346,10.5204,8.3586],"far":15.599,"view":[2.88,0.9444]},{"file":"frames-1920x1080","size":[1920,1080],"box":[-15.102,-3.6339,10.4977,8.3614],"far":15.599,"view":[2.88,1.4064]},{"file":"frames-1920x950","size":[1920,950],"box":[-15.1012,-3.6372,10.4989,8.3593],"far":15.599,"view":[2.88,1.1904]}],
    fit(told, w) {
      const v = numbers(told('view'));
      const stood = /"pos":([-\d.]+),"shift":(-?\d+),"playing":false/.exec(told('kept') ?? ''); // the scene writes this itself, in its first frame too
      if (v.length < 19 || told('lane') === 'after' || (stood && (+stood[1] !== 34.55 || +stood[2]))) return {};
      const [ex, ey, ez, ax, ay, az, yaw, , , , , zoom, dx, dy, tall, scale] = v, far = Math.hypot(ex - ax, ey - ay, ez - az);
      return { u: tall / 2 / Math.tan(31 * Math.PI / 360) * zoom / far, x: w / 2 + dx, y: tall / 2 + dy, far, view: [4 * yaw, 12 * scale] };
    } },
  beacon: { from: [0.1,-3], shade: "#7A4A00", stills: [{"file":"lighthouse-412x823","size":[412,823],"box":[-6.4773,-6.5894,6.4305,3.6059],"far":12.644,"view":[0,0,1]},{"file":"lighthouse-768x1024","size":[768,1024],"box":[-7.0505,-6.5847,6.5712,3.8239],"far":11.689,"view":[-0.8892,0,1]},{"file":"lighthouse-820x1180","size":[820,1180],"box":[-7.0411,-6.5886,6.5726,3.789],"far":11.662,"view":[-0.9494,0,1]},{"file":"lighthouse-1024x1366","size":[1024,1366],"box":[-7.0414,-6.5892,6.5626,3.7516],"far":11.554,"view":[-1.1702,0,1]},{"file":"lighthouse-1024x768","size":[1024,768],"box":[-7.1087,-6.5974,6.571,3.5058],"far":14.22,"view":[-0.944,-0.1966,0]},{"file":"lighthouse-1100x800","size":[1100,800],"box":[-8.5705,-6.6002,6.5789,4.0999],"far":15.44,"view":[-1.2,-0.2513,0]},{"file":"lighthouse-1440x789","size":[1440,789],"box":[-8.3742,-6.5892,6.5599,3.6831],"far":11.521,"view":[-1.2,-0.2488,0]},{"file":"lighthouse-1440x900","size":[1440,900],"box":[-8.2351,-6.5926,6.5599,3.5764],"far":12.849,"view":[-1.2,-0.2449,0]},{"file":"lighthouse-1920x1080","size":[1920,1080],"box":[-7.5064,-6.5927,6.5701,3.586],"far":12.845,"view":[-1.2,-0.2211,0]}],
    fit(told, w, h) {
      const foot = +told('foot'), [word] = places(told('word')), [box] = places(told('box')), small = w <= 560;
      if (!foot || !word || !box) return {};
      if (+told('stacked')) {
        const u = Math.min(w / (small ? 8.4 : 10.2), (foot - 78) / 9.52);
        return { u, x: w * 0.5, y: foot - 2.9 * u, far: h / u, view: small ? [0, 0, 1] : [0.2 * Math.max(-6, 1.2 - w / 2 / u), 0, 1], narrow: small };
      }
      const wrap = Math.min(w, 1400), left = (w - wrap) / 2, gap = word.x + word.w * 0.735, end = box.x + box.w;
      let u, y;
      const rise = (size) => {
        u = size;
        y = foot - 2.95 * u;
        y -= clamp(y - 6.62 * u - (word.y + word.h * 0.3), 0, 140);
        return clamp((y - 6.62 * u - word.y - word.h * 0.12) / (word.h * 0.18));
      };
      const most = Math.min(wrap * 0.0595, foot * 0.0945, (w - end - 22) / (5.75 + 4.72));
      let low = rise(most);
      if (low < 1) low = rise(Math.min(most, (w - 4 - gap) / 5.75));
      const x = clamp(lerp(gap, left + wrap * 0.7, low), end + 10 + 4.72 * u, w - 4 - 5.75 * u);
      return { u, x, y, far: h / u, view: [0.2 * Math.max(-6, (end + 18 - x) / u), 0.03 * (end - 90 - x) / u, 0], narrow: small };
    } },
  modules: { from: [-1,-2.8], shade: "#3b2a80", stills: [{"file":"modules-412x823","size":[412,823],"box":[-6.8325,-6.7172,6.909,6.2842],"far":17.429},{"file":"modules-768x1024","size":[768,1024],"box":[-7.2868,-6.7926,7.4105,6.3049],"far":14.949},{"file":"modules-1024x1366","size":[1024,1366],"box":[-7.3439,-6.6271,7.4421,6.2203],"far":22.215},{"file":"modules-1024x768","size":[1024,768],"box":[-7.3087,-6.7336,7.4005,6.2691],"far":17.041},{"file":"modules-1440x900","size":[1440,900],"box":[-7.2942,-6.782,7.4208,6.2779],"far":15.134}],
    fit(told, w, h) {
      const [room] = places(told('room')), said = (key, usual) => String(told(key) ?? usual);
      if (!room || +said('server', 0) || +said('layer', 5) !== 5 || said('act', 'rest') !== 'rest') return {};
      let d = 30, u, l, t, r, b;
      for (let n = 0; n < 9; n++) {
        u = h / d / 0.38876;
        l = t = 1e9; r = b = -1e9;
        for (const [x, y, z] of [[-5.773, -2.459, 1.09], [5.335, -1.242, 1.608], [3.509, -6.458, 2.779], [3.476, 6.069, 1.205]]) {
          const k = u * d / (d - z);
          l = Math.min(l, x * k); r = Math.max(r, x * k); t = Math.min(t, y * k); b = Math.max(b, y * k);
        }
        if (n < 8) d *= Math.max((r - l) / room.w, (b - t) / room.h);
      }
      return { u, x: room.x + (room.w - l - r) / 2, y: room.y + (room.h - t - b) / 2, far: h / u };
    } },
  notes: { from: [0,0], shade: "#39405a", stills: [{"file":"notes-360x740","size":[360,740],"box":[-4.4499,-2.1251,5.0078,6.7708],"far":12.594,"view":[0,0,0.1835]},{"file":"notes-375x667","size":[375,667],"box":[-4.4476,-2.1317,5.0038,6.9137],"far":12.09,"view":[0,0,0.2427]},{"file":"notes-390x844","size":[390,844],"box":[-4.4367,-2.1338,5.0094,6.2726],"far":11.85,"view":[0,1,0.2708]},{"file":"notes-412x823","size":[412,823],"box":[-4.4418,-2.1447,5.0069,6.3785],"far":11.5,"view":[0,1,0.3119]},{"file":"notes-768x1024","size":[768,1024],"box":[-4.7094,-2.1366,5.9953,6.3579],"far":11.5,"view":[0,1,0.2883]},{"file":"notes-1024x768","size":[1024,768],"box":[-4.7328,-2.1768,6.0173,7.0438],"far":12.63,"view":[1,0,0.3786]},{"file":"notes-1280x720","size":[1280,720],"box":[-4.748,-2.1572,6.0057,6.9756],"far":12.626,"view":[1,0,0.3239]},{"file":"notes-1366x768","size":[1366,768],"box":[-4.7484,-2.1585,6.0097,6.9509],"far":12.634,"view":[1,0,0.3093]},{"file":"notes-1440x900","size":[1440,900],"box":[-4.7393,-2.1503,5.9987,6.879],"far":12.803,"view":[1,0,0.2804]},{"file":"notes-1536x864","size":[1536,864],"box":[-4.7586,-2.1395,5.9982,6.7414],"far":13.227,"view":[1,0,0.2216]},{"file":"notes-1600x900","size":[1600,900],"box":[-4.7698,-2.1403,6.0045,6.6562],"far":13.465,"view":[1,0,0.1878]},{"file":"notes-1728x1000","size":[1728,1000],"box":[-4.7614,-2.1416,5.9989,6.8182],"far":12.931,"view":[1,0,0.2461]},{"file":"notes-1920x1080","size":[1920,1080],"box":[-4.7202,-2.1496,6.0101,7.0822],"far":12.151,"view":[1,0,0.3319]},{"file":"notes-2560x1300","size":[2560,1300],"box":[-4.7065,-2.1585,5.9983,6.4868],"far":11.5,"view":[1,1,0.4036]}],
    fit(told, wide, tall) {
      if (!told('frame') || told('desk')) return {};
      const [left, below, head] = numbers(told('frame')), w = wide - left, h = tall - below, broad = w / h > 0.66;
      const unit = Math.min(h / 11.5, w / (broad ? 7.9 : 7.75)), far = h / unit, d = far / 0.49866, m = far / 2 - head / unit;
      const lift = 6.35 - (m * (d + 1.63783) - 0.69246 * d) / (0.92106 * d + 0.38942 * m), u = unit * d / (d - (2.1 - lift) * 0.38942);
      return { u, x: left + w / 2 + 0.05 * u, y: h / 2 - (2.1 - lift) * 0.92106 * u, far, view: [+(left > 0), +broad, 0.25 * lift] };
    } },
  'notes/duck': { from: [0,0], shade: "#06103F", on: "field", stills: [{"file":"notes-duck-412x823","size":[412,823],"box":[-3.2716,-2.6468,3.0361,2.7037],"far":5.971,"view":[1,0]},{"file":"notes-duck-1024x768","size":[1024,768],"box":[-2.7082,-2.6603,2.7902,2.7401],"far":5.5,"view":[0,-0.119]},{"file":"notes-duck-1440x900","size":[1440,900],"box":[-2.7055,-2.6608,2.8138,2.7398],"far":5.5,"view":[0,-0.0906]},{"file":"notes-duck-2560x1440","size":[2560,1440],"box":[-2.7072,-2.6575,2.78,2.7373],"far":5.5,"view":[0,-0.1286]}],
    fit(told, w, tall) {
      const over = +told('over') || 0, h = tall + over;
      if (!told('words')) return {};
      if (innerWidth <= 860) {
        const unit = Math.min((h - 44) / 5.35, w / 4.2), far = h / unit, d = far / 0.49866, up = 0.145 * h / (h - 44) - 0.2, u = unit * d / (d - up * 0.19867);
        return { u, x: w / 2 - 0.12 * u, y: h / 2 - over - up * 0.98007 * u, far, view: [1, 0] };
      }
      const u = h / 5.5, x = w - innerWidth / 4 + u * (0.22 + 0.26 * clamp((1440 - innerWidth) / 340));
      return { u, x, y: h / 2 - over, far: 5.5, view: [0, 0.13 * (w / 2 - x) / u] };
    } },
  'notes/stamp': { from: [0,0], shade: "#12306b", on: "card", stills: [{"file":"notes-stamp-412x823","size":[412,823],"box":[-4.0208,-5.5694,4.2512,2.1606],"far":26.759,"view":[0.0721,0.5853,1]},{"file":"notes-stamp-768x1024","size":[768,1024],"box":[-4.0252,-5.5727,4.2393,2.179],"far":21.681,"view":[0.1003,0.5662,1]},{"file":"notes-stamp-1024x768","size":[1024,768],"box":[-3.2899,-5.1077,4.4431,3.0277],"far":36.363,"view":[0.2578,0.4644,0]},{"file":"notes-stamp-1280x720","size":[1280,720],"box":[-3.2906,-5.1135,4.4603,3.0285],"far":30.108,"view":[0.3113,0.4529,0]},{"file":"notes-stamp-1440x900","size":[1440,900],"box":[-3.2938,-5.1063,4.4426,3.0306],"far":29.211,"view":[0.3012,0.4361,0]},{"file":"notes-stamp-1920x1080","size":[1920,1080],"box":[-3.2897,-5.1033,4.4551,3.0224],"far":30.63,"view":[0.0688,0.4231,0]},{"file":"notes-stamp-2560x1440","size":[2560,1440],"box":[-3.2897,-5.1033,4.4551,3.0224],"far":30.63,"view":[-0.2187,0.4231,0]}],
    fit(told, w, h) {
      const [card, mark] = places(told('card')), over = +told('over') || 0, aside = +told('aside') || 0, narrow = +told('narrow') === 1;
      if (!mark) return {};
      const u = mark.w / 5.9, W = w - aside, H = h + over, far = H / u / 0.4987;
      const x = card.x + card.w * (narrow ? 0.56 : 0.85), y = narrow ? card.y + card.h - 1.7 * u : card.y + card.h * 0.57;
      return { u, x, y, far, view: [4 * (x - aside - W / 2) / u / far, 4 * (y + over - H / 2) / u / far, +narrow] };
    } },
  pair: { from: [0.7,-0.5], shade: "#2c5f97", stills: [{"file":"pair-412x823","size":[412,823],"box":[-2.5622,-2.4266,2.7416,2.6172],"far":13.044,"view":[0]},{"file":"pair-768x1024","size":[768,1024],"box":[-3.5317,-2.426,3.927,2.6008],"far":12.867,"view":[1]},{"file":"pair-1024x1366","size":[1024,1366],"box":[-3.0952,-2.4794,3.4891,2.4963],"far":24.046,"view":[0]},{"file":"pair-1024x768","size":[1024,768],"box":[-3.5786,-2.4575,3.9862,2.5312],"far":17.488,"view":[1]},{"file":"pair-1440x900","size":[1440,900],"box":[-3.5619,-2.4383,3.9524,2.5647],"far":14.634,"view":[1]}],
    fit(told, w, h) {
      if (+told('linked')) return {};
      const poster = !!+(told('poster') ?? 1), wide = w / h > 1.05, T = Math.tan(Math.PI * 12 / 180), N = Math.hypot(0.15, 0.98), { sin, cos } = Math;
      const [cx, cz, turn, tx, ty] = wide ? [1.72, -0.42, -0.42, poster ? 0.05 : 0.18, poster ? 2.2 : 2.15] : [0.72, -0.5, -0.34, poster ? 0.05 : -0.05, poster ? 2.2 : 2.15], H = h - 64;
      const right = Math.max(0, ...String(told('headline') ?? '').split(' ').map(numbers).filter((l) => l.length === 2).map((l) => l[0]));
      let u = poster ? Math.min(H / 5.75, w / 9.15) : wide ? Math.min(h / 5.25, w / 5.75) : Math.min(h / 5.35, w / 3.95), fy = poster ? 0.516 * H / h : 0.475, airy = 1;
      const far = () => h / u / 2 / T, at = (x, y, z) => {
        const d = far(), fx = poster ? clamp((right - 12 - (cx - 1.33 - tx) * u) / w, 0.668, 0.705) : 0.5, X = x - tx, Y = y - ty, Z = z - 0.2, k = u * d / (N * d - (0.15 * Y + 0.98 * Z) / N);
        return [fx * w + X * k, fy * h - (0.98 * Y - 0.15 * Z) / N * k, k];
      };
      // The upper corners of the widest radio arcs: all of it gets smaller until there is room for them, on the same floor.
      const crest = () => Math.min(...[-0.5, 0.5].map((e) => {
        const a = e * airy, b = 0.32 + 0.34 * airy, X = a * cos(0.12) - b * sin(0.12) - 0.62, Y = a * sin(0.12) + b * cos(0.12) + 4.14;
        return at(cx + X * cos(turn) - 0.05 * sin(turn), Y, cz - X * sin(turn) - 0.05 * cos(turn))[1];
      })), top = poster ? 66 : 8, floor = () => at(0, 0, 1.6)[1];
      while (airy > 0.75 && crest() < top) airy -= 0.05;
      for (let i = 0, high; i < 4 && (high = crest()) < top; i++) { const low = floor(); u *= (low - top) / (low - high); fy += (low - floor()) / h; }
      const [x, y, k] = at(0, 2.15, 0.2); return { u: k, x, y, far: far(), view: [+wide] };
    } },
  shelf: { from: [0,-0.4], shade: "#8a1c45", stills: [{"file":"shelf-412x823","size":[412,823],"box":[-2.3972,-2.6786,2.4012,0.6963],"far":3.969,"view":[0,0]},{"file":"shelf-734x300","size":[734,300],"box":[-6.9255,-2.7948,6.8892,0.6589],"far":6.382,"view":[0,0]},{"file":"shelf-768x1024","size":[768,1024],"box":[-5.8731,-2.6712,5.8183,0.7018],"far":3.832,"view":[0,0]},{"file":"shelf-820x1180","size":[820,1180],"box":[-5.8731,-2.6712,5.8183,0.7018],"far":3.832,"view":[0,0]},{"file":"shelf-823x412","size":[823,412],"box":[-6.348,-2.7473,6.348,0.674],"far":4.97,"view":[0,0]},{"file":"shelf-932x360","size":[932,360],"box":[-6.6235,-2.7669,6.559,0.6642],"far":5.435,"view":[0,0]},{"file":"shelf-1024x768","size":[1024,768],"box":[-5.9977,-2.6862,5.9475,0.6964],"far":4.063,"view":[0,0]},{"file":"shelf-1180x820","size":[1180,820],"box":[-6.3993,-2.8061,6.4056,2.2881],"far":6.736,"view":[0.1909,0.5915]},{"file":"shelf-1280x720","size":[1280,720],"box":[-6.3981,-2.8223,6.3981,2.4531],"far":7.398,"view":[0.2498,0.7398]},{"file":"shelf-1280x800","size":[1280,800],"box":[-6.4012,-2.8092,6.4012,2.3541],"far":6.883,"view":[0.2048,0.6367]},{"file":"shelf-1366x768","size":[1366,768],"box":[-6.4041,-2.8168,6.4112,2.3895],"far":7.138,"view":[0.2279,0.6878]},{"file":"shelf-1440x789","size":[1440,789],"box":[-6.4013,-2.8111,6.4081,2.3778],"far":6.966,"view":[0.2125,0.6534]},{"file":"shelf-1440x900","size":[1440,900],"box":[-6.4024,-2.7868,6.4024,2.0151],"far":6.284,"view":[0.1421,0.562]},{"file":"shelf-1470x840","size":[1470,840],"box":[-6.4002,-2.8002,6.4002,2.2133],"far":6.613,"view":[0.1781,0.5944]},{"file":"shelf-1512x860","size":[1512,860],"box":[-6.4035,-2.7941,6.4093,2.1429],"far":6.494,"view":[0.1656,0.5815]},{"file":"shelf-1680x1050","size":[1680,1050],"box":[-6.3985,-2.7644,6.3985,1.6323],"far":5.613,"view":[0.062,0.5025]},{"file":"shelf-1728x1000","size":[1728,1000],"box":[-6.3973,-2.7735,6.3973,1.7503],"far":5.826,"view":[0.0878,0.5215]},{"file":"shelf-1920x1080","size":[1920,1080],"box":[-6.4022,-2.7635,6.4022,1.5717],"far":5.501,"view":[0.0475,0.494]},{"file":"shelf-1920x950","size":[1920,950],"box":[-6.3997,-2.7835,6.3997,1.8691],"far":6.062,"view":[0.1151,0.5423]},{"file":"shelf-2560x1440","size":[2560,1440],"box":[-6.4018,-2.7574,6.4018,1.5044],"far":5.367,"view":[0.0292,0.4816]}],
    fit(told, w) {
      const [tall, y, u, front] = numbers(told('stand')), ticket = told('ticket');
      const aside = ticket ? (numbers(ticket)[0] - w / 2) / u : 0;
      return { u, x: w / 2, y, far: tall / u, view: [0.3 * Math.log(front / u || 1), 0.5 * aside], narrow: w < 700 };
    } },
  story: { from: [-2,-0.3], shade: "#6d6a60", on: "card", stills: [{"file":"story-390x664","size":[390,664],"box":[-4.3067,-3.4062,5.8018,2.9843],"far":5.1,"view":[1,0.269]},{"file":"story-412x823","size":[412,823],"box":[-4.3602,-3.4032,5.7917,2.9898],"far":5.1,"view":[1,0.3619]},{"file":"story-600x960","size":[600,960],"box":[-4.2489,-3.4022,5.7877,2.9732],"far":5.1,"view":[1,0.2096]},{"file":"story-768x1024","size":[768,1024],"box":[-4.1367,-9.4008,6.7373,2.9658],"far":5.1,"view":[1,0.0608]},{"file":"story-844x390","size":[844,390],"box":[-6.0025,-7.74,6.8201,9.0412],"far":21.816,"view":[0,0]},{"file":"story-1024x1366","size":[1024,1366],"box":[-6.1165,-7.8083,6.8657,8.9682],"far":27.84,"view":[0,0]},{"file":"story-1440x900","size":[1440,900],"box":[-5.9603,-7.6683,6.8326,9.1644],"far":17.9,"view":[0,0]}],
    fit(told, w, h, top) {
      const [over, col, shown] = numbers(told('stand'));
      if (!told('stand') || +told('read') > 0) return {};
      if (over) {
        const u = clamp(w / 5.1, 62, h / 5.1), side = Math.max(0, 3.95 - (w / 2 - 14) / u), far = h / u, d = far / 0.38876;
        const near = u * d / (d - side * 0.31212);
        return { u: near, x: w / 2 + side * 0.94275 * near, y: clamp(shown - 70, h * 0.34, h * 0.55) + side * 0.11749 * near, far, view: [1, 0.23 * side] };
      }
      const strip = w <= 1000 && h <= 600 ? 70 : 0, u = Math.min((h - strip) / 17.9, w * 0.46 / 9.6), far = h / u, d = far / 0.38876;
      const x = w - Math.min(w * 0.235, 0.3 * h + 60), y = strip + (h - strip) * 0.505, lines = places(told('heading')), up = Math.min(0, top);
      let by = 0;
      // EDGE in story.js: x and z of what can be the tower's left edge, and from where to where it goes up.
      for (const [ex, ez, y0, y1] of [
        [-4.3, 1.2, -1.27, -0.95], [-3.85, 0.75, -0.95, 0], [-3.96, 0.82, -0.28, 0], [-3.85, -0.75, 0, 4.8], [-3.96, -0.63, 4.52, 4.8],
        [-3.85, -3.75, 4.8, 9.6], [-3.96, -3.63, 9.32, 9.6], [-3.95, -1.85, 5.1, 6.1], [-3.6, -2.05, 6.1, 6.8], [-3.75, -0.1, 0, 1.5],
        [-3.62, -4.9, 9.6, 12.3], [-2.6, -7.85, 9.6, 15.4], [-3.75, -8.1, 15.2, 16], [-2.35, -7.85, 16, 16.8],
      ]) for (let n = Math.ceil((y1 - y0) / 0.24 - 1e-6), i = 0; i <= n; i++) {
        const a = ex - 0.4, b = lerp(y0, y1, i / n) - 5.95, c = ez + 3, k = u * d / (d - 0.45356 * a - 0.32404 * b - 0.83023 * c);
        const px = x + (0.87758 * a - 0.47943 * c) * k, py = y + (0.15535 * a - 0.94604 * b + 0.28437 * c) * k;
        const way = (limit, off) => { if (off < 48) by = Math.max(by, (limit + 24 - px) * (1 - Math.max(0, off) / 48)); };
        way(col, Math.max(-py, py - h));
        for (const l of lines) way(l.x + l.w, Math.max(l.y + up - py, py - l.y - l.h - up));
      }
      return { u, x: x + by, y, far, view: [0, 0] };
    } },
  top: { from: [0,-0.6], shade: "#7E1C05", stills: [{"file":"top-360x740","size":[360,740],"box":[-0.8527,-1.2752,1.0924,1.4081],"far":6.694,"view":[0.0681,1.0366,1]},{"file":"top-390x664","size":[390,664],"box":[-0.8594,-1.3091,1.065,1.4906],"far":5.545,"view":[0.0681,1.3344,1]},{"file":"top-390x844","size":[390,844],"box":[-0.8507,-1.2445,1.0986,1.3712],"far":7.048,"view":[0.0681,0.8695,1]},{"file":"top-412x823","size":[412,823],"box":[-0.8525,-1.2566,1.0866,1.4026],"far":6.505,"view":[0.0681,0.9887,1]},{"file":"top-430x932","size":[430,932],"box":[-0.8491,-1.2226,1.0985,1.3472],"far":7.058,"view":[0.0681,0.7475,1]},{"file":"top-768x1024","size":[768,1024],"box":[-0.8712,-1.2456,1.0266,1.5401],"far":4.342,"view":[0.0681,1.3085,1]},{"file":"top-820x1180","size":[820,1180],"box":[-0.8663,-1.2318,1.0398,1.4837],"far":4.787,"view":[0.0681,1.1263,1]},{"file":"top-844x390","size":[844,390],"box":[-0.8467,-1.1353,1.0579,1.2626],"far":6.963,"view":[0.8596,0.1617,0]},{"file":"top-1024x1366","size":[1024,1366],"box":[-0.8673,-1.1159,1.1921,1.2016],"far":9.989,"view":[0.3272,0.0396,0]},{"file":"top-1024x768","size":[1024,768],"box":[-0.8643,-1.1784,1.0771,1.2672],"far":5.802,"view":[0.5943,0.0681,0]},{"file":"top-1180x820","size":[1180,820],"box":[-0.8596,-1.1796,1.0621,1.2687],"far":5.802,"view":[0.6708,0.0681,0]},{"file":"top-1280x720","size":[1280,720],"box":[-0.8495,-1.1789,1.0235,1.2689],"far":5.802,"view":[0.8596,0.0681,0]},{"file":"top-1440x900","size":[1440,900],"box":[-0.8539,-1.178,1.0355,1.2703],"far":5.802,"view":[0.7872,0.0681,0]},{"file":"top-1920x1080","size":[1920,1080],"box":[-0.8406,-1.1774,0.9976,1.2666],"far":5.802,"view":[0.9925,0.0681,0]},{"file":"top-2560x1440","size":[2560,1440],"box":[-0.8333,-1.1777,0.9784,1.2678],"far":5.802,"view":[1.0923,0.0681,0]}],
    fit(told, w, h, top) {
      const mids = numbers(told('mids')), narrow = +told('narrow') === 1, low = +told('sideways') || 0, p = -top / Math.max(1, mids[0] - h / 2);
      if (mids.length < 2 || !(p <= (narrow ? 0.3 : 0.12))) return {};
      let u, x, y, far;
      if (narrow) {
        const px = 2 * 9.4 * Math.tan(Math.PI / 12) / h, step = h / 2 - (70 + +told('captionTop')) / 2;
        u = Math.min(w * 0.573, 460); far = 9.4 / u / px; x = w / 2 + 0.16 / px;
        y = h / 2 - step + Math.log1p(Math.exp((step - (h / 2 - +told('wordsBottom') - 1.25 * u) + top) / 36)) * 36;
      } else {
        const across = Math.max(0, w - 1440) * 0.15, seen = Math.max(w / h, Math.min(1.7, 1.33 + ((+told('headlineRight') - across) / w - 0.492) * 4.4));
        const back = seen * h / w, one = h / (2 * 9.4 * back * Math.tan(Math.PI * 14 / 180)), k = 1.62 - low * 0.27;
        u = one * k; far = 9.4 * back / k; x = w / 2 + across + lerp(1, 2.02, clamp((seen - 1.1) / 0.6)) * one; y = h / 2 + (0.16 + low * 0.22) * one;
      }
      // In a window that is wide and low for its narrow layout the phone is seen from so near that no still fits.
      if (far < 3.6) return {};
      return { u, x, y, far, view: [4 * (x - w / 2) / u / far, 4 * (y - h / 2) / u / far, +narrow], whole: narrow };
    } },
/*scenes*/
};

/**
 * In ms: how long a place on screen may be empty before its clay fades in, and how long the clay leaves the scene alone under the
 * loading screen. The scene of a link is mostly there before that screen goes, and then its clay would have been mixed for nobody.
 */
const WAIT = 150, SPARE = 250;
/** So many scenes that aren't near keep the pictures that were mixed for them, 3 to 6 MB each on a phone and up to 15 on a laptop. */
const MOST = 2;
/** In ms, how long the worker may take for a picture. A slow phone needs a tenth to half a second; one that takes longer than this has probably never started. */
const PATIENCE = 2000;
const base = new URL('./clay/', import.meta.url), files = new Map(); // by name: a promise of the picture's bytes

function get(file, priority = 'auto') {
  if (!files.has(file)) files.set(file, fetch(new URL(`${file}.avif`, base), { priority }).then((r) => (r.ok ? r.blob() : Promise.reject(new Error(r.status)))).catch(() => { files.delete(file); return null; }));
  return files.get(file);
}

/** Has the clay mixed by a worker, which goes again when there has been nothing to do for a while. */
const jobs = new Map(); let worker = null, last = 0, rest = 0;
/** Lets the worker go. What it still had to do the page does itself. */
function dismiss() { clearTimeout(rest); worker?.terminate(); worker = null; for (const done of jobs.values()) done(); jobs.clear(); }
/** Starts the worker, or has the one there is stay on. False where there can be none. */
function hire() {
  if (!window.Worker || !window.OffscreenCanvas) return false; clearTimeout(rest); rest = setTimeout(dismiss, 10000);
  if (!worker) {
    try { worker = new Worker(new URL('./mix.js', import.meta.url), { type: 'module' }); } catch { return false; }
    worker.onmessage = ({ data }) => { jobs.get(data.id)?.(data.got); jobs.delete(data.id); };
    worker.onerror = dismiss;
  }
  return true;
}
function mixer(...what) {
  const here = () => mixHere(...what, () => document.createElement('canvas')); if (!hire()) return here();
  return new Promise((done) => { const late = setTimeout(dismiss, PATIENCE); jobs.set(++last, (got) => { clearTimeout(late); done(got); }); worker.postMessage({ id: last, what }); }).then((got) => got ?? here());
}

/** scenes, covered and going are those of host.js: what the page has told, whether the loading screen is over it, and the chapter it is on its way to. */
export function unpainted({ scenes, covered, going, reduced }) {
  const out = new Map(), mixed = new Map(), over = new Set(); // the clays on the page; their pictures; the scenes that need none
  const bare = new Map(); // since when a place on screen has had neither its scene nor clay, by scene
  let shut = false, early = false, sought = ''; // sought: the chapter that the page has jumped to, for whoever wants no motion
  const chapterOf = (name) => name.split('/')[0], colorOf = (s) => { const { ground, panels } = scenes.get(chapterOf(s.name)); return panels.get(SCENES[s.name].on)?.color ?? ground.color; }, onScreen = (win) => !!win && win.y < innerHeight && win.y + win.h > 0;

  /** How the scene would stand by now. top: where its chapter's top edge is, in px from the window's. */
  function fit(s, top = scenes.get(chapterOf(s.name))?.ground?.y ?? 0) {
    const it = SCENES[s.name], win = s.window; if (!it || !win || win.w < 2 || win.h < 2) return null;
    const f = it.fit((key) => s.values.get(key), win.w, win.h, top); if (!(f.u > 0) || !Number.isFinite(f.x + f.y + f.far)) return null;
    f.still = it.stills.reduce((a, b) => (off(b, f) < off(a, f) ? b : a)); return f;
  }
  /** How much a still differs from what is needed: seen from another distance, things far behind stand elsewhere. */
  function off(still, f) {
    const further = Math.log(still.far / f.far), phone = still.size[0] < 700, like = Math.abs(Math.log(still.size[0] / innerWidth)) * 0.01; // of two that fit alike, the one from a window like this
    if ((f.within && further > 0.035) || (f.narrow ?? phone) !== phone) return 9 + Math.abs(further);
    return (f.view ?? []).reduce((sum, v, i) => sum + Math.abs(v - still.view[i]), Math.abs(further) + like);
  }
  /**
   * Which part of a still can be seen through the scene's window: [left, top, right, bottom], each 0..1. On a phone that is mostly less
   * than half of it. It goes in steps, for a window that grows by a few px needs no other.
   */
  function seen(f, win) {
    if (f.whole) return [0, 0, 1, 1];
    const [x0, y0, x1, y1] = f.still.box, share = (px, at, from, to) => ((px - at) / f.u - from) / (to - from) * 50, down = (v) => clamp(Math.floor(v - 0.5) / 50), up = (v) => clamp(Math.ceil(v + 0.5) / 50);
    return [down(share(0, f.x, x0, x1)), down(share(0, f.y, y0, y1)), up(share(win.w, f.x, x0, x1)), up(share(win.h, f.y, y0, y1))];
  }
  const holds = (a, b) => !!a && a[0] <= b[0] && a[1] <= b[1] && a[2] >= b[2] && a[3] >= b[3];
  /** On the way to a chapter: does the page end with this window on screen? */
  const arrives = (s) => going() === chapterOf(s.name) && s.window.y - scenes.get(going()).ground.y < innerHeight;

  /**
   * Lays the clay of whatever is on screen, or nearly, and isn't built, and moves it along with the page. While the page is on its
   * way to a chapter that one's is made ready at once, and none for what only goes by: it would take its time from the scene.
   */
  function place() {
    if (shut) return; const goal = going();
    for (const s of scenes.values()) {
      const c = out.get(s.name); if (!SCENES[s.name] || (over.has(s.name) && !c)) continue;
      const chapter = chapterOf(s.name), ground = scenes.get(chapter)?.ground, win = s.window;
      const near = win && ground && ((win.y < innerHeight * 1.5 && win.y + win.h > -innerHeight * 0.5) || arrives(s));
      if (!near) { if (c) remove(c); bare.delete(s.name); continue; }
      if (!c && goal && goal !== chapter && !mixed.has(s.name)) continue;
      const f = fit(s); if (!f) { if (c) leave(c); else lack(s); continue; }
      if (c?.left && !over.has(s.name)) { clearTimeout(c.timer); c.left = c.on = false; } // it fits again
      if (c) lay(c, f, ground); else begin(s, f, ground);
    }
    if (early) ahead();
  }

  /** Its rule has nothing for how the scene would stand by now, such as for a reader who has gone on: the clay goes, unless the paint is on it. */
  function leave(c) {
    if (c.left || over.has(c.s.name)) return;
    c.left = true; clearTimeout(c.timer); c.e.classList.remove('on', 'now'); c.timer = setTimeout(remove, 400, c);
  }
  /** The same where there is no clay yet. The way up to the opening shows its place long before the rule fits: what will stand there is mixed meanwhile. */
  function lack(s) {
    if (!onScreen(s.window)) return void bare.delete(s.name);
    if (bare.has(s.name)) return; bare.set(s.name, performance.now());
    const f = !covered() && arrives(s) && fit(s, 0); if (f) order(s, f.still, seen(f, s.window));
  }

  function begin(s, f, ground) {
    const e = document.createElement('div'), c = { s, e, f, y: s.window.y, file: '', part: null, box: null, shown: null, on: false, since: bare.get(s.name) ?? 0, timer: 0 }; bare.delete(s.name); e.className = 'clay'; e.dataset.scene = s.name; out.set(s.name, c);
    lay(c, f, ground);
  }

  /** Whether the clay is wanted by now: where the page stands still beside a scene, or only goes past, it isn't. */
  function wanted(c) {
    const { s, y } = c, win = s.window; if (!covered()) return going() ? arrives(s) : onScreen(win) || win.y !== y;
    if (!onScreen(win)) return false; c.from ??= performance.now(); const left = SPARE - (performance.now() - c.from); if (left <= 0) return true;
    c.later ??= setTimeout(() => { c.later = null; if (!c.gone) place(); }, left); return false;
  }

  function lay(c, f, ground) {
    const { s, e } = c, win = s.window, box = scenes.get(chapterOf(s.name)).box; c.f = f; if (!box) return;
    if (e.parentNode !== box) box.append(e);
    const part = seen(f, win); if ((c.file !== f.still.file || !holds(c.part, part)) && !over.has(s.name) && wanted(c)) mould(c, f.still, part);
    const css = `transform:translate(${win.x - ground.x}px,${win.y - ground.y}px);width:${win.w}px;height:${win.h}px`;
    if (css !== c.css) { e.style.transform = `translate(${win.x - ground.x}px,${win.y - ground.y}px)`; e.style.width = `${win.w}px`; e.style.height = `${win.h}px`; c.css = css; }
    if (c.a) {
      // On whole px of the screen, where the browser would put it anyway: the paint goes by the same numbers, and nothing stirs when it takes over.
      const k = devicePixelRatio || 1, whole = (v, from) => Math.round((v + from) * k) / k - from, [x0, y0, x1, y1] = c.box, l = whole(f.x + x0 * f.u, win.x), t = whole(f.y + y0 * f.u, win.y);
      c.at = [l, t, whole(f.x + x1 * f.u, win.x) - l, whole(f.y + y1 * f.u, win.y) - t]; c.soft = c.shown.file === c.file ? null : [l > 0, l + c.at[2] < win.w, t > 0, t + c.at[3] < win.h];
      const spot = `left:${l}px;top:${t}px;width:${c.at[2]}px;height:${c.at[3]}px${melt(c.soft)}`; for (const p of [c.a, c.b]) if (p.spot !== spot) p.style.cssText = p.spot = spot;
    }
    show(c);
  }

  /** While the picture for a narrower window stands in a wide one, until its own is there: where it is cut off it melts into the ground. */
  const melt = (soft) => { if (!soft?.some(Boolean)) return ''; const [l, r, t, b] = soft.map((s) => (s ? '#0000' : '#000')), over = (way, from, to) => `linear-gradient(${way},${from},#000 12% 88%,${to})`; return `;mask:${over('to right', l, r)},${over('to bottom', t, b)};mask-composite:intersect`; };

  /** Two canvases with the clay on them, see mix.js: the lamp is on the left of one, and on the right of the other. box: the part of the scene on them, as in SCENES. */
  async function mix(s, still, part, priority) {
    const blob = await get(still.file, priority), got = blob && await mixer(blob, SCENES[s.name].shade, colorOf(s), part).catch(() => null); if (!got) return null;
    // Drawn, not handed over to a 'bitmaprenderer': some Android phones (Mali graphics, Chrome 159) show such a canvas on black wherever it is transparent.
    const sheets = got.pair.map((im) => { const p = document.createElement('canvas'); p.width = im.width; p.height = im.height; p.getContext('2d').drawImage(im, 0, 0); im.close(); return p; }); sheets[1].className = 'round';
    const [x0, y0, x1, y1] = still.box, [l, t, r, b] = got.part; sheets.box = [lerp(x0, x1, l), lerp(y0, y1, t), lerp(x0, x1, r), lerp(y0, y1, b)]; return sheets;
  }

  /** The same as melt(), for the picture that the paint gets. */
  function fade(g, w, h, [l, r, t, b]) {
    g.globalCompositeOperation = 'destination-in';
    for (const [x, y, from, to] of [[w, 0, l, r], [0, h, t, b]]) { const run = g.createLinearGradient(0, 0, x, y); [[0, from], [0.12], [0.88], [1, to]].forEach(([at, s]) => run.addColorStop(at, s ? '#0000' : '#000')); g.fillStyle = run; g.fillRect(0, 0, w, h); }
  }

  /** The pictures for this part of a still. On a jump through the page a window comes and goes and comes again: what has been mixed stays until its scene is there, or others need the room. */
  function order(s, still, part) {
    const { file } = still, { name } = s, had = mixed.get(name); let m = had;
    if (had?.file !== file || !holds(had.part, part)) {
      if (had !== out.get(name)?.shown) shrink(had); // it was for a window of another shape
      m = { file, part, pair: mix(s, still, part, onScreen(s.window) && !covered() ? 'high' : 'low') };
      m.pair.then((pair) => { if (pair) m.size = pair[0].width * pair[0].height; else if (mixed.get(name) === m) mixed.delete(name); });
    }
    mixed.delete(name); mixed.set(name, m); const idle = [...mixed.keys()].filter((n) => !out.has(n)); for (const n of idle.slice(0, Math.max(0, idle.length - MOST))) discard(n);
    return m;
  }

  async function mould(c, still, part) {
    const { name } = c.s, m = order(c.s, still, part); c.file = still.file; c.part = m.part; const pair = await m.pair;
    // What the visitor sees stays until the next one is there, however often the window changes meanwhile, and for good if that never comes or the paint is on it already.
    if (!pair || c.gone || over.has(name) || c.file !== still.file || c.part !== m.part) return;
    c.a?.remove(); c.b?.remove(); if (c.shown !== m) shrink(c.shown); c.shown = m; [c.a, c.b] = pair; c.box = pair.box; c.e.append(...pair); const { ground: now } = scenes.get(chapterOf(name)); if (now) lay(c, c.f, now);
  }
  /** Some browsers keep a canvas's memory until they feel like tidying up, unless it is made small. */
  const shrink = (m) => m?.pair.then((pair) => { for (const p of pair ?? []) p.width = p.height = 0; });
  function discard(name) { shrink(mixed.get(name)); mixed.delete(name); }

  /** At once under the loading screen, where the page scrolls it in, and where it jumps there in one step. Where it would appear out of nothing, only if the scene isn't there a moment later. */
  function show(c) {
    if (c.on) return; const seen = onScreen(c.s.window); if (seen) c.since ||= performance.now(); if (!c.a) return;
    const go = (now) => { c.on = true; if (now) c.e.classList.add('now'); c.e.classList.add('on'); };
    if (!seen || covered() || sought === chapterOf(c.s.name)) return go(true); clearTimeout(c.timer); const left = WAIT - (performance.now() - c.since); if (left <= 0) go(false); else c.timer = setTimeout(() => !c.gone && go(false), left);
  }

  function remove(c) { c.gone = true; clearTimeout(c.timer); clearTimeout(c.later); c.e.remove(); if (c.shown !== mixed.get(c.s.name)) shrink(c.shown); if (out.get(c.s.name) === c) out.delete(c.s.name); if (over.has(c.s.name)) discard(c.s.name); }

  /** A scene that shows, or is about to, isn't there yet: the line is for its own files. */
  const awaited = () => [...scenes.values()].some((s) => s.window && !over.has(s.name) && (onScreen(s.window) || going() === chapterOf(s.name)));
  /** Gets the stills for this shape of window, one after another and after everything else. When a scene that was awaited is there, it goes on. */
  let busy = false; const asked = new Set();
  async function ahead() {
    if (busy || navigator.connection?.saveData) return; busy = true;
    for (const s of [...scenes.values()]) { if (shut || awaited()) break; if (!SCENES[s.name] || over.has(s.name) || asked.has(s.name)) continue; const f = fit(s); if (f) { asked.add(s.name); await get(f.still.file, 'low'); } }
    busy = false;
  }

  return {
    place,
    /** What has become of a scene: 'loading', 'ready' or 'off'. '' is all of them. */
    status(name, value) {
      if (value === 'loading') { over.delete(name); place(); return; }
      if (name) { over.add(name); if (!out.has(name)) discard(name); if (early) ahead(); } else shut = value === 'off';
      if (value === 'off') for (const c of [...out.values()]) if (!name || c.s.name === name) { c.e.classList.remove('on', 'now'); setTimeout(remove, 400, c); }
    },
    /**
     * For the engine, when a scene is ready: the clay that the visitor sees in its place, over which the paint may run, or null. There
     * is none if the scene was built ahead or behind the loading screen, or was quicker than the clay; and then none comes any more.
     * file: the still, for a scene that begins as it is there; at: its place in the scene's window; from: where the paint begins;
     * full: how far it has faded in. It stays on the page until hide(), and is thrown away with done(). sent(): the graphics card has
     * the picture now.
     */
    take(name) {
      over.add(name); const c = out.get(name); if (!c || c.left) { discard(name); return null; } c.e.getAnimations?.({ subtree: true }).forEach((a) => a.pause()); const full = c.on && c.a && onScreen(c.s.window) && !covered() ? +getComputedStyle(c.e).opacity : 0;
      if (full < 0.04) { remove(c); return null; }
      const { a, b, f } = c, [x, y] = SCENES[name].from; let picture = a;
      // As the lamp stands just now, and there it stays: the two pictures mixed as the browser mixes them.
      const k = +getComputedStyle(b).opacity, soft = c.soft?.some(Boolean), own = soft || (!reduced && k > 0.004); if (own) { picture = document.createElement('canvas'); picture.width = a.width; picture.height = a.height; const g = picture.getContext('2d'); g.drawImage(a, 0, 0); if (!reduced) { g.globalAlpha = k; g.drawImage(b, 0, 0); g.globalAlpha = 1; } if (soft) fade(g, a.width, a.height, c.soft); }
      const sent = () => { if (own) picture.width = picture.height = 0; };
      return { file: c.shown.file, picture, full, ground: colorOf(c.s), get at() { return c.at; }, get from() { return [c.f.x + x * c.f.u, c.f.y + y * c.f.u]; }, unit: f.u, get sill() { const { sill } = SCENES[name]; return sill === undefined ? undefined : c.f.y + sill * c.f.u; }, hide: () => { c.e.style.visibility = 'hidden'; }, sent, done: () => { remove(c); sent(); } };
    },
    /** From now on, the stills for the other chapters are fetched too, one after another. */
    ahead() { early = true; ahead(); },
    get early() { return early; },
    /** The still that the way to a chapter ends at, before the page has said where anything is there. On a jump the worker starts too: the page is busy for a second then, and a worker that starts after that may be too late. */
    soon(name) {
      if (shut) return;
      const it = SCENES[name], away = ({ size: [w, h] }) => Math.abs(Math.log(w / innerWidth)) + Math.abs(Math.log(h / innerHeight)); if (!covered() && reduced) sought = name; if (!it || over.has(name)) return;
      get(it.stills.reduce((a, b) => (away(b) < away(a) ? b : a)).file, covered() ? 'low' : 'high'); if (!covered()) hire();
    },
    /** In MB, what the mixed pictures take. */
    weight() { let px = 0; for (const { size = 0 } of mixed.values()) px += size; return px * 8 / 1048576; },
    close() { shut = true; for (const c of [...out.values()]) remove(c); for (const name of [...mixed.keys()]) discard(name); },
  };
}
