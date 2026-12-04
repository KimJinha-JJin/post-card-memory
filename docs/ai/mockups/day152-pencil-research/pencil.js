/* 152일차 연필·색연필 물성 연구 목업. 연구 전용 — 실제 앱 코드가 아니다.
 * 좌표는 앱과 같은 2048 논리 엽서 좌표. 화면·확대·내보내기 해상도가 달라도
 * 종이 결과 입자는 논리 좌표에 고정된다. */
'use strict';
(function () {
const LOGICAL = 2048, TAU = Math.PI * 2;
const WIDTHS = { thin: 16, medium: 30, thick: 50 };            // DoodleStrokeWidth와 같은 값
const INKS = [['#252525', '검정'], ['#B33A32', '빨강'], ['#30415F', '남색'], ['#704E38', '갈색'], ['#365C4A', '초록'], ['#FFFFFF', '흰색']];
const GRAPHITE = '#4E535A';
const PAPERS = { ivory: [251, 248, 238], white: [255, 255, 255], dark: [46, 50, 54] };
const MAX_PX = 1400;

/* 도구 고유 성격(연구 슬라이더와 별개로 고정). 같은 종이 결이라도 반응하는 크기가 다르다. */
const PROFILES = {
  pencil: { fineWeight: .78, th: .40, soft: .07, peak: .30, blur: .05, sp: .8, perW: 5, rMin: .45, rMax: 1.25, cell: 2.0, prob: .80,
            alphas: [.45, .65, .85, 1], pBase: .10, pGain: 1.35, dBase: .28, dGain: 1.05, jitter: 0, edgeFall: .75 },
  color:  { fineWeight: .32, th: .50, soft: .16, peak: .18, blur: .05, sp: 2.1, perW: 8, rMin: 1.2, rMax: 3.3, cell: 5.2, prob: .85, blotch: true,
            alphas: [.32, .5, .68, .86], pBase: .34, pGain: 1.05, dBase: .46, dGain: .9, jitter: .30, edgeFall: .6 }
};
const DEFAULT_PARAMS = {
  pencil: { strength: .85, size: 1, density: 1, base: .62, edge: .6, overlap: .5 },
  color:  { strength: .85, size: 1, density: 1, base: .74, edge: .5, overlap: .6 }
};
const SLIDERS = [
  ['strength', '질감 강도', 0, 1, .05], ['size', '입자 크기', .5, 2, .05], ['density', '입자 밀도', .4, 2, .05],
  ['base', '기본 농도', .15, 1, .01], ['edge', '가장자리 불규칙', 0, 1, .05], ['overlap', '겹침 농도 변화', 0, 1, .05],
  ['grain', '종이 결 크기', .6, 2, .05]
];
const NOTES = {
  pencil: {
    A: 'A 기준 — 균일한 흑연색. 비교용 바닥값이야. 덧그으면 진해지는 것만 확인할 수 있어.',
    B: 'B 흑연 입자 — 획 안에 고운 흑연 알갱이를 이동 거리마다 찍어. 종이 결과 상관없이 입자만 보여.',
    C: 'C 종이 결 — 엽서에 고정된 종이 요철 중 솟은 곳에만 흑연이 묻어. 같은 자리를 다시 그으면 같은 골이 비어.',
    D: 'D 혼합 — 종이 결 + 흑연 입자 + 들쭉날쭉한 가장자리. 덧그을 때마다 다른 골이 조금씩 메워져.'
  },
  color: {
    A: 'A 기준 — 균일한 반투명 색. 비교용 바닥값이야.',
    B: 'B 색소 입자 — 연필보다 크고 성긴 색소 덩어리, 발색이 고르지 않아.',
    C: 'C 종이 결 — 왁스가 잔결은 덮고 큰 결의 골은 건너뛰어. 넓게 칠하면 종이 무늬가 살아나.',
    D: 'D 혼합 — 큰 종이 결 + 색소 덩어리 + 발색 얼룩 + 가장자리. 반복해서 칠하면 색이 쌓여.'
  }
};

const state = {
  tool: 'pencil', variant: 'D', view: innerWidth >= 820 ? 'grid' : 'single', color: '#B33A32', width: 'medium',
  paper: 'ivory', showGrain: true, override: true, blend: 'normal', zoom: 1, cx: LOGICAL / 2, cy: LOGICAL / 2,
  mode: 'draw', sample: 'basic', grain: 1, placement: 'grid',
  params: JSON.parse(JSON.stringify(DEFAULT_PARAMS))
};
let strokes = [], undoStack = [], redoStack = [], views = [], current = null, activeView = null, liveQueued = false;
const lastStats = new Map();

/* ---------- 결정적 난수·노이즈 ---------- */
function fnv(str) { let h = 2166136261; for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 16777619); } return h >>> 0; }
function mulberry(a) { return function () { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
function hash2(x, y) { let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); h ^= h >>> 16; return (h >>> 0) / 4294967296; }
function vnoise(x, y) {
  const xi = Math.floor(x), yi = Math.floor(y), xf = x - xi, yf = y - yi;
  const u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
  const a = hash2(xi, yi), b = hash2(xi + 1, yi), c = hash2(xi, yi + 1), d = hash2(xi + 1, yi + 1);
  return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
}
function hash3(x, y, s) { return hash2(x + Math.imul(s, 92821), y ^ Math.imul(s, 48271)); }
/* 입자 장: 엽서 좌표 격자마다 고정 시드로 점 하나를 둘지 정한다(획마다 시드로 격자를 밀어 다른 입자).
 * 이동 거리·입력 이벤트와 무관하고, Android에서는 시드 오프셋을 준 타일 Shader로 옮길 수 있는 형태다. */
function particleAt(lx, ly, seed, prof, P, aa) {
  const cs = prof.cell * P.size, prob = Math.min(.95, prof.prob * P.density);
  if (prof.blotch) {
    // 색연필: 둥근 점이 아니라 불규칙한 색소 덩어리 — 시드로 밀린 노이즈의 문턱
    const ox = (seed & 4095) * .731, oy = (seed >>> 12 & 4095) * .577;
    const n = .62 * vnoise(lx / cs + ox, ly / cs + oy) + .38 * vnoise(lx / (cs * .42) + oy, ly / (cs * .42) + ox);
    const t = .62 - .2 * Math.min(1.5, P.density);
    return smooth(t - .08, t + .08, n);
  }
  const r0 = prof.rMin * P.size, r1 = prof.rMax * P.size;
  const ix = Math.floor(lx / cs), iy = Math.floor(ly / cs);
  let keep = 1;
  for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
    const cx = ix + dx, cy = iy + dy, h = hash3(cx, cy, seed);
    if (h >= prob) continue;
    const px = (cx + hash3(cx * 7 + 3, cy * 13 + 1, seed)) * cs, py = (cy + hash3(cx * 31 + 5, cy * 17 + 7, seed)) * cs;
    const rad = r0 + (r1 - r0) * hash3(cx + 11, cy * 5 + 2, seed);
    const cv = clamp01((rad - Math.hypot(lx - px, ly - py)) / aa + .5);
    if (cv > 0) keep *= 1 - prof.alphas[Math.floor(h / prob * 4) & 3] * cv;
  }
  return 1 - keep;
}
function noise1(seed, t) { const i = Math.floor(t), f = t - i, u = f * f * (3 - 2 * f); const a = hash2(i, seed | 0), b = hash2(i + 1, seed | 0); return a + (b - a) * u; }
const clamp01 = v => v < 0 ? 0 : v > 1 ? 1 : v;
function smooth(e0, e1, x) { const t = clamp01((x - e0) / (e1 - e0)); return t * t * (3 - 2 * t); }
function hexRgb(h) { const n = parseInt(h.slice(1), 16); return [n >> 16 & 255, n >> 8 & 255, n & 255]; }

/* ---------- 획 경로: 앱의 smoothDoodlePath(중점 2차 곡선)와 같은 모양을 이동 거리 1 단위로 재표본 ---------- */
function polyOf(s) {
  if (s._poly) return s._poly;
  const P = s.points.map(p => ({ x: p.x * LOGICAL, y: p.y * LOGICAL }));
  const dense = [P[0]];
  const quad = (p0, c, p1) => { const len = Math.hypot(c.x - p0.x, c.y - p0.y) + Math.hypot(p1.x - c.x, p1.y - c.y); const n = Math.max(1, Math.ceil(len / .5)); for (let i = 1; i <= n; i++) { const t = i / n, m = 1 - t; dense.push({ x: m * m * p0.x + 2 * m * t * c.x + t * t * p1.x, y: m * m * p0.y + 2 * m * t * c.y + t * t * p1.y }); } };
  if (P.length === 2) quad(P[0], { x: (P[0].x + P[1].x) / 2, y: (P[0].y + P[1].y) / 2 }, P[1]);
  else if (P.length > 2) {
    let prev = P[0];
    for (let i = 1; i < P.length - 1; i++) { const mid = { x: (P[i].x + P[i + 1].x) / 2, y: (P[i].y + P[i + 1].y) / 2 }; quad(prev, P[i], mid); prev = mid; }
    quad(prev, { x: (prev.x + P[P.length - 1].x) / 2, y: (prev.y + P[P.length - 1].y) / 2 }, P[P.length - 1]);
  }
  const out = [{ x: dense[0].x, y: dense[0].y, s: 0 }];
  let acc = 0, want = 1;
  for (let i = 1; i < dense.length; i++) {
    const a = dense[i - 1], b = dense[i], seg = Math.hypot(b.x - a.x, b.y - a.y);
    while (seg > 0 && acc + seg >= want) { const t = (want - acc) / seg; out.push({ x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t, s: want }); want += 1; }
    acc += seg;
  }
  const last = dense[dense.length - 1], tail = out[out.length - 1];
  if (dense.length > 1 && Math.hypot(last.x - tail.x, last.y - tail.y) > .05) out.push({ x: last.x, y: last.y, s: acc });
  let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
  for (const p of out) { if (p.x < minX) minX = p.x; if (p.y < minY) minY = p.y; if (p.x > maxX) maxX = p.x; if (p.y > maxY) maxY = p.y; }
  s._poly = out; s._box = [minX, minY, maxX, maxY]; s._seed = fnv(s.id);
  return out;
}

/* ---------- 재사용 오프스크린 ---------- */
const scratch = {};
function off(name, w, h) {
  let c = scratch[name];
  if (!c) { c = scratch[name] = document.createElement('canvas'); c._ctx = c.getContext('2d', { willReadFrequently: true }); }
  if (c.width !== w || c.height !== h) { c.width = w; c.height = h; } else c._ctx.clearRect(0, 0, w, h);
  c._ctx.setTransform(1, 0, 0, 1, 0, 0);
  return c._ctx;
}
function boxBlur(a, w, h, r) {
  if (r < 1) return a;
  const tmp = new Float32Array(a.length), span = 2 * r + 1;
  for (let pass = 0; pass < 2; pass++) {
    for (let y = 0; y < h; y++) { let sum = 0; const row = y * w; for (let x = -r; x <= r; x++) sum += a[row + Math.min(w - 1, Math.max(0, x))]; for (let x = 0; x < w; x++) { tmp[row + x] = sum / span; sum += a[row + Math.min(w - 1, x + r + 1)] - a[row + Math.max(0, x - r)]; } }
    for (let x = 0; x < w; x++) { let sum = 0; for (let y = -r; y <= r; y++) sum += tmp[Math.min(h - 1, Math.max(0, y)) * w + x]; for (let y = 0; y < h; y++) { a[y * w + x] = sum / span; sum += tmp[Math.min(h - 1, y + r + 1) * w + x] - tmp[Math.max(0, y - r) * w + x]; } }
  }
  return a;
}

/* ---------- 종이 결(엽서 좌표 고정) ---------- */
function ensureGrain(view) {
  const r = view.rect, key = [view.px, r.x, r.y, r.w, state.grain, state.paper, state.showGrain].join('|');
  if (view.grainKey === key) return;
  const N = view.px, k = view.k, c = 3.2 * state.grain;
  const fine = new Float32Array(N * N), coarse = new Float32Array(N * N);
  const bg = new ImageData(N, N), d = bg.data, paper = PAPERS[state.paper];
  for (let py = 0; py < N; py++) {
    const ly = r.y + (py + .5) / k;
    for (let px = 0; px < N; px++) {
      const lx = r.x + (px + .5) / k, i = py * N + px;
      let f = .62 * vnoise(lx / c, ly / c) + .38 * vnoise(lx / (c * .55) + 17.3, ly / (c * .55) + 5.1);
      f = clamp01((f - .5) * 2.1 + .5);
      let q = .6 * vnoise(lx / (c * 4.5), ly / (c * 1.7)) + .4 * vnoise((lx + ly * .35) / (c * 2.4) + 3.7, ly / (c * 6.5) + 9.2);
      q = clamp01((q - .5) * 2.2 + .5);
      fine[i] = f; coarse[i] = q;
      const shade = state.showGrain ? 1 - .075 * (1 - (.6 * f + .4 * q)) : 1;
      d[i * 4] = paper[0] * shade; d[i * 4 + 1] = paper[1] * shade; d[i * 4 + 2] = paper[2] * shade; d[i * 4 + 3] = 255;
    }
  }
  view.fine = fine; view.coarse = coarse; view.bg = bg; view.grainKey = key;
}

/* ---------- 획 하나 렌더 ---------- */
function toolOf(s) { return state.override ? state.tool : s.tool; }
function renderStroke(view, s, ctx) {
  const tool = toolOf(s), prof = PROFILES[tool], P = state.params[tool], v = view.variant;
  const w = WIDTHS[s.width], poly = polyOf(s), seed = s._seed, r = view.rect, k = view.k, N = view.px;
  const pad = w * .5 * (1 + P.edge * .5) + w * .25 + 3;
  const bx0 = Math.max(0, Math.floor((s._box[0] - pad - r.x) * k)), by0 = Math.max(0, Math.floor((s._box[1] - pad - r.y) * k));
  const bx1 = Math.min(N, Math.ceil((s._box[2] + pad - r.x) * k)), by1 = Math.min(N, Math.ceil((s._box[3] + pad - r.y) * k));
  const bw = bx1 - bx0, bh = by1 - by0;
  if (bw <= 0 || bh <= 0) return;
  const X = p => (p.x - r.x) * k - bx0, Y = p => (p.y - r.y) * k - by0;

  // 1) 덮개: 한 획 전체를 한 번에 — 자기 자신과 겹쳐도 진해지지 않음
  const m = off('mask', bw, bh);
  m.strokeStyle = m.fillStyle = '#fff'; m.lineCap = m.lineJoin = 'round';
  if (poly.length === 1) { m.beginPath(); m.arc(X(poly[0]), Y(poly[0]), w * k / 2, 0, TAU); m.fill(); }
  else if (v === 'D' && P.edge > 0) {
    for (let i = 0; i < poly.length - 1; i += 2) {
      const j = Math.min(poly.length - 1, i + 2), nz = noise1(seed, poly[i].s / (w * .7));
      m.lineWidth = Math.max(.6, w * k * (1 + P.edge * .45 * (nz * 2 - 1)));
      m.beginPath(); m.moveTo(X(poly[i]), Y(poly[i])); for (let q = i + 1; q <= j; q++) m.lineTo(X(poly[q]), Y(poly[q])); m.stroke();
    }
  } else { m.lineWidth = w * k; m.beginPath(); m.moveTo(X(poly[0]), Y(poly[0])); for (let i = 1; i < poly.length; i++) m.lineTo(X(poly[i]), Y(poly[i])); m.stroke(); }
  const md = m.getImageData(0, 0, bw, bh).data, cov = new Float32Array(bw * bh);
  for (let i = 0; i < cov.length; i++) cov[i] = md[i * 4 + 3] / 255;
  boxBlur(cov, bw, bh, Math.round(prof.blur * w * k * (v === 'A' ? .4 : 1)));

  // 2) 입자: 입력 이벤트가 아니라 이동 거리(sp)마다, 획 고정 시드로
  let part = null;
  const wantParticles = v === 'B' || v === 'D', gridParticles = wantParticles && state.placement === 'grid';
  if (wantParticles && !gridParticles) {
    const pc = off('part', bw, bh), rng = mulberry(seed ^ 0x9E3779B9);
    const sp = prof.sp / P.density, n = Math.max(1, Math.round(w / prof.perW * P.density));
    const buckets = [new Path2D(), new Path2D(), new Path2D(), new Path2D()];
    const total = poly[poly.length - 1].s;
    for (let d = 0; d <= total + 1e-6; d += sp) {
      const idx = Math.min(poly.length - 1, Math.round(d)), a = poly[Math.max(0, idx - 1)], b = poly[Math.min(poly.length - 1, idx + 1)];
      let tx = b.x - a.x, ty = b.y - a.y; const tl = Math.hypot(tx, ty) || 1; tx /= tl; ty /= tl;
      const p = poly[idx];
      for (let c = 0; c < n; c++) {
        const off1 = (rng() - .5) * w * 1.02, off2 = (rng() - .5) * sp;
        const rad = (prof.rMin + rng() * (prof.rMax - prof.rMin)) * P.size * k, bucket = Math.floor(rng() * 4);
        const cx = X(p) + (-ty * off1 + tx * off2) * k, cy = Y(p) + (tx * off1 + ty * off2) * k;
        const path = buckets[bucket]; path.moveTo(cx + rad, cy); path.arc(cx, cy, Math.max(.3, rad), 0, TAU);
      }
    }
    pc.fillStyle = '#fff';
    for (let b = 0; b < 4; b++) { pc.globalAlpha = prof.alphas[b]; pc.fill(buckets[b]); }
    pc.globalAlpha = 1;
    part = pc.getImageData(0, 0, bw, bh).data;
  }

  // 3) 합성 — 종이 결 반응, 입자, 발색 얼룩
  const oc = off('out', bw, bh), img = oc.createImageData(bw, bh), o = img.data;
  const rgb = hexRgb(tool === 'pencil' ? GRAPHITE : s.color);
  const sgt = P.strength, base = P.base, ov = P.overlap * .45, cF = 3.2 * state.grain;
  const ox = (seed & 1023) * 1.37, oy = ((seed >>> 10) & 1023) * 1.91;
  const useTooth = v === 'C' || v === 'D', jitter = tool === 'color' && v !== 'A' ? prof.jitter * sgt : 0;
  const isWhite = rgb[0] > 250 && rgb[1] > 250 && rgb[2] > 250;
  const th = prof.th * sgt, pB = v === 'D' ? prof.dBase : prof.pBase, pG = v === 'D' ? prof.dGain : prof.pGain;
  const aa = .7 / k, ss = k < .8 ? .25 / k : 0;   // 화면 픽셀이 입자보다 크면 2×2 표본 평균
  let sumA = 0, cnt = 0, voids = 0;
  for (let yy = 0; yy < bh; yy++) {
    const ly = r.y + (by0 + yy + .5) / k, grow = (by0 + yy) * N + bx0;
    for (let xx = 0; xx < bw; xx++) {
      const i = yy * bw + xx, c = cov[i];
      if (c <= .002) continue;
      let a;
      if (v === 'A') a = c * base;
      else {
        let mult = 1;
        const gi = grow + xx, f = view.fine[gi], co = view.coarse[gi];
        const lx = r.x + (bx0 + xx + .5) / k;
        if (useTooth) {
          let g = prof.fineWeight * f + (1 - prof.fineWeight) * co;
          if (ov > 0) g = g * (1 - ov) + ov * vnoise((lx + ox) / cF, (ly + oy) / cF);
          const e = g + (c - 1) * prof.edgeFall;
          mult = smooth(th - prof.soft, th + prof.soft, e) * (1 - prof.peak + prof.peak * g);
        }
        if (wantParticles && mult > 0) {
          let p;
          if (gridParticles) {
            p = ss ? (particleAt(lx - ss, ly - ss, seed, prof, P, aa) + particleAt(lx + ss, ly - ss, seed, prof, P, aa) +
                      particleAt(lx - ss, ly + ss, seed, prof, P, aa) + particleAt(lx + ss, ly + ss, seed, prof, P, aa)) / 4
                   : particleAt(lx, ly, seed, prof, P, aa);
          } else p = part[i * 4 + 3] / 255;
          mult *= (1 - sgt) + sgt * clamp01(pB + pG * p);
        }
        a = c * base * mult;
        if (jitter) {
          // 발색 얼룩: 흰색은 회색으로 더럽히지 않도록 농도만 흔들고, 다른 색은 밝기도 흔든다
          const n2 = .5 * co + .5 * vnoise((lx + ox * 1.7) / 18, (ly + oy) / 18), f2 = jitter * (n2 - .5) * 2;
          a *= 1 + f2 * .8;
          const g2 = isWhite ? 0 : f2;
          o[i * 4] = g2 < 0 ? rgb[0] * (1 + g2) : rgb[0] + (255 - rgb[0]) * g2 * .6;
          o[i * 4 + 1] = g2 < 0 ? rgb[1] * (1 + g2) : rgb[1] + (255 - rgb[1]) * g2 * .6;
          o[i * 4 + 2] = g2 < 0 ? rgb[2] * (1 + g2) : rgb[2] + (255 - rgb[2]) * g2 * .6;
        }
      }
      a = clamp01(a);
      if (!jitter) { o[i * 4] = rgb[0]; o[i * 4 + 1] = rgb[1]; o[i * 4 + 2] = rgb[2]; }
      o[i * 4 + 3] = Math.round(a * 255);
      if (c > .5) { sumA += a; cnt++; if (a < .15 * base) voids++; }
    }
  }
  oc.putImageData(img, 0, 0);
  const multiply = tool === 'color' && state.blend === 'multiply' && s.color.toUpperCase() !== '#FFFFFF';
  ctx.globalCompositeOperation = multiply ? 'multiply' : 'source-over';
  ctx.drawImage(oc.canvas, bx0, by0);
  ctx.globalCompositeOperation = 'source-over';
  lastStats.set(view.variant + ':' + s.id, { meanAlpha: cnt ? sumA / cnt : 0, voidRatio: cnt ? voids / cnt : 0, pixels: cnt });
}

/* ---------- 뷰 ---------- */
function viewRect() { const w = LOGICAL / state.zoom; const x = Math.min(LOGICAL - w, Math.max(0, state.cx - w / 2)), y = Math.min(LOGICAL - w, Math.max(0, state.cy - w / 2)); return { x, y, w }; }
function buildViews() {
  const stage = document.getElementById('stage');
  stage.innerHTML = ''; stage.dataset.view = state.view;
  const variants = state.view === 'grid' ? ['A', 'B', 'C', 'D'] : [state.variant];
  views = variants.map(v => {
    const fig = document.createElement('figure'); fig.className = 'paper-view';
    const canvas = document.createElement('canvas'); canvas.setAttribute('aria-label', '그리기 종이 ' + v);
    fig.appendChild(canvas);
    if (state.view === 'grid') { const cap = document.createElement('figcaption'); fig.appendChild(cap); }
    stage.appendChild(fig);
    const view = { variant: v, fig, canvas, ctx: canvas.getContext('2d'), committed: document.createElement('canvas') };
    attachInput(view);
    return view;
  });
  renderAll();
}
function sizeView(view) {
  const css = view.canvas.getBoundingClientRect().width || view.fig.clientWidth || 320;
  const dpr = Math.min(window.devicePixelRatio || 1, 3);
  const px = Math.min(MAX_PX, Math.max(64, Math.round(css * dpr)));
  if (view.canvas.width !== px) { view.canvas.width = view.canvas.height = px; }
  view.px = px; view.css = css; view.rect = viewRect(); view.k = px / view.rect.w;
}
function renderView(view) {
  sizeView(view); ensureGrain(view);
  const t0 = performance.now();
  view.ctx.putImageData(view.bg, 0, 0);
  for (const s of strokes) renderStroke(view, s, view.ctx);
  view.committed.width = view.committed.height = view.px;
  view.committed.getContext('2d').drawImage(view.canvas, 0, 0);
  return performance.now() - t0;
}
function renderAll() {
  const times = views.map(v => { const t0 = performance.now(); const strokeMs = renderView(v); return { v: v.variant, total: performance.now() - t0, strokes: strokeMs, px: v.px }; });
  updateCaptions();
  document.getElementById('perf').textContent = '마지막 전체 렌더 — ' + times.map(t => `${t.v} ${t.strokes.toFixed(0)}ms(${t.px}px)`).join(' · ') + ` · 획 ${strokes.length}개 · 이 기기 브라우저 기준이라 Android 성능과는 달라`;
  window.__lastRender = times;
  updateButtons();
}
function commitStrokeToViews(s) {
  for (const view of views) {
    view.ctx.drawImage(view.committed, 0, 0);
    renderStroke(view, s, view.ctx);
    view.committed.getContext('2d').drawImage(view.canvas, 0, 0);
  }
  updateButtons();
}
function updateCaptions() {
  for (const view of views) { const cap = view.fig.querySelector('figcaption'); if (cap) cap.innerHTML = '<b>' + { A: 'A 기준', B: 'B 입자', C: 'C 종이 결', D: 'D 혼합' }[view.variant] + '</b>' + (state.tool === 'pencil' ? '연필' : '색연필'); }
  document.getElementById('variant-note').textContent = state.view === 'grid'
    ? '넷 모두 같은 좌표의 같은 획이야. 아무 종이에나 그리면 네 후보에 똑같이 들어가.'
    : NOTES[state.tool][state.variant];
}

/* ---------- 입력 ---------- */
function toLogical(view, e) {
  const b = view.canvas.getBoundingClientRect(), r = view.rect;
  return { x: r.x + (e.clientX - b.left) / b.width * r.w, y: r.y + (e.clientY - b.top) / b.height * r.w };
}
function attachInput(view) {
  const c = view.canvas;
  let pan = null;
  c.addEventListener('pointerdown', e => {
    if (e.button !== 0 && e.pointerType === 'mouse') return;
    if (current || pan) return;
    e.preventDefault(); c.setPointerCapture(e.pointerId);
    if (state.mode === 'pan') { pan = { x: e.clientX, y: e.clientY, cx: state.cx, cy: state.cy }; return; }
    const p = toLogical(view, e);
    current = { id: 'u-' + Date.now().toString(36) + '-' + Math.floor(Math.random() * 1e9).toString(36), tool: state.tool, color: state.color, width: state.width, points: [{ x: clamp01(p.x / LOGICAL), y: clamp01(p.y / LOGICAL) }] };
    activeView = view; queueLive();
  });
  c.addEventListener('pointermove', e => {
    if (pan) { const b = c.getBoundingClientRect(), r = view.rect; const dx = (e.clientX - pan.x) / b.width * r.w, dy = (e.clientY - pan.y) / b.height * r.w; c.style.transform = `translate(${e.clientX - pan.x}px,${e.clientY - pan.y}px)`; pan.dx = dx; pan.dy = dy; return; }
    if (!current || activeView !== view) return;
    const p = toLogical(view, e), q = { x: clamp01(p.x / LOGICAL), y: clamp01(p.y / LOGICAL) }, last = current.points[current.points.length - 1];
    if (Math.hypot((q.x - last.x) * LOGICAL, (q.y - last.y) * LOGICAL) < .8) return;
    current.points.push(q); current._poly = null; queueLive();
  });
  const end = () => {
    if (pan) { c.style.transform = ''; if (pan.dx !== undefined) { state.cx = pan.cx - pan.dx; state.cy = pan.cy - pan.dy; const w = LOGICAL / state.zoom; state.cx = Math.min(LOGICAL - w / 2, Math.max(w / 2, state.cx)); state.cy = Math.min(LOGICAL - w / 2, Math.max(w / 2, state.cy)); renderAll(); } pan = null; return; }
    if (!current || activeView !== view) return;
    const s = current; current = null; activeView = null; s._poly = null;
    pushHistory(); strokes = strokes.concat([s]); commitStrokeToViews(s);
  };
  c.addEventListener('pointerup', end); c.addEventListener('pointercancel', end);
}
function queueLive() {
  if (liveQueued) return; liveQueued = true;
  requestAnimationFrame(() => { liveQueued = false; if (!current || !activeView) return; const v = activeView; v.ctx.drawImage(v.committed, 0, 0); renderStroke(v, current, v.ctx); });
}

/* ---------- 기록 ---------- */
function pushHistory() { undoStack.push(strokes); if (undoStack.length > 200) undoStack.shift(); redoStack = []; }
function undo() { if (!undoStack.length) return; redoStack.push(strokes); strokes = undoStack.pop(); renderAll(); }
function redo() { if (!redoStack.length) return; undoStack.push(strokes); strokes = redoStack.pop(); renderAll(); }
function clearAll() { if (!strokes.length) return; pushHistory(); strokes = []; renderAll(); }
function updateButtons() { document.getElementById('undo').disabled = !undoStack.length; document.getElementById('redo').disabled = !redoStack.length; document.getElementById('clear').disabled = !strokes.length; }

/* ---------- 견본(정규화 좌표, 고정 id → 고정 시드) ---------- */
function line(x0, y0, x1, y1, step) { const n = Math.max(1, Math.round(Math.hypot(x1 - x0, y1 - y0) / step)); return Array.from({ length: n + 1 }, (_, i) => ({ x: x0 + (x1 - x0) * i / n, y: y0 + (y1 - y0) * i / n })); }
function poly(fn, n) { return Array.from({ length: n + 1 }, (_, i) => fn(i / n)); }
function scribble(x0, y0, x1, y1, gap, angle) {
  const pts = [], cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, hw = (x1 - x0) / 2, hh = (y1 - y0) / 2, ca = Math.cos(angle), sa = Math.sin(angle);
  const rows = Math.round((2 * hh) / gap);
  for (let i = 0; i <= rows; i++) { const t = -hh + i * gap; const xs = i % 2 ? [hw, -hw] : [-hw, hw]; for (const x of xs) { const px = x * ca - t * sa, py = x * sa + t * ca; pts.push({ x: Math.min(x1, Math.max(x0, cx + px)), y: Math.min(y1, Math.max(y0, cy + py)) }); } }
  const out = []; for (let i = 0; i < pts.length - 1; i++) out.push(...line(pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y, .006).slice(i ? 1 : 0)); return out;
}
function makeSample(name) {
  const S = [], add = (id, points, width, extra) => S.push(Object.assign({ id: name + '-' + id, tool: state.tool, color: state.color, width: width || 'medium', points }, extra || {}));
  if (name === 'basic') {
    for (let i = 0; i < 5; i++) add('short' + i, line(.06 + i * .05, .08, .09 + i * .05, .25, .004));
    add('curve', poly(t => ({ x: .38 + t * .26, y: .17 + Math.sin(t * TAU * 1.2) * .07 }), 80));
    add('circle', poly(t => ({ x: .83 + Math.cos(t * TAU) * .1, y: .165 + Math.sin(t * TAU) * .1 }), 90));
    add('long1', line(.05, .325, .95, .325, .004));
    add('zigzag', [[.05, .55], [.1, .4], [.15, .55], [.2, .4], [.25, .55], [.3, .4]].flatMap((p, i, a) => i ? line(a[i - 1][0], a[i - 1][1], p[0], p[1], .004).slice(1) : [{ x: p[0], y: p[1] }]));
    for (let i = 0; i < 7; i++) add('hatchA' + i, line(.38 + i * .035, .55, .44 + i * .035, .39, .004), 'thin');
    for (let i = 0; i < 7; i++) add('hatchB' + i, line(.38 + i * .035, .39, .44 + i * .035, .55, .004), 'thin');
    for (let bar = 0; bar < 4; bar++) for (let rep = 0; rep <= bar; rep++) add('ladder' + bar + '-' + rep, line(.72, .4 + bar * .045, .95, .4 + bar * .045, .004));
    add('long2', line(.05, .64, .95, .64, .004));
    add('fill1', scribble(.05, .69, .27, .93, .011, 0), 'medium');
    add('fill2', scribble(.14, .7, .3, .94, .011, -.7), 'medium');
    add('fast', poly(t => ({ x: .37 + t * .26, y: .74 + Math.sin(t * TAU * 1.5) * .03 }), 12));
    add('slow', poly(t => ({ x: .37 + t * .26, y: .86 + Math.sin(t * TAU * 1.5) * .03 }), 130));
    add('loops', poly(t => ({ x: .7 + t * .22 + Math.cos(t * TAU * 5) * -.025, y: .82 + Math.sin(t * TAU * 5) * .06 }), 260));
  } else if (name === 'white') {
    const c = { tool: 'color' };
    add('navy', scribble(.05, .06, .42, .46, .008, .3), 'thick', Object.assign({ color: '#30415F' }, c));
    add('red', scribble(.3, .22, .66, .58, .008, -.4), 'thick', Object.assign({ color: '#B33A32' }, c));
    add('green', scribble(.6, .05, .95, .4, .008, .9), 'thick', Object.assign({ color: '#365C4A' }, c));
    for (let i = 0; i < 6; i++) add('wline' + i, poly(t => ({ x: .03 + t * .94, y: .1 + i * .085 + Math.sin(t * 9 + i) * .008 }), 90), 'medium', Object.assign({ color: '#FFFFFF' }, c));
    add('wfillIvory', scribble(.06, .68, .44, .95, .008, .2), 'thick', Object.assign({ color: '#FFFFFF' }, c));
    add('brown', scribble(.54, .66, .95, .95, .008, 0), 'thick', Object.assign({ color: '#704E38' }, c));
    add('wfillBrown', scribble(.62, .7, .9, .92, .008, .6), 'thick', Object.assign({ color: '#FFFFFF' }, c));
  }
  return S;
}
function loadSample(name) {
  state.sample = name;
  if (name === 'white' && state.tool !== 'color') { state.tool = 'color'; syncButtons(); renderSliders(); }
  pushHistory(); strokes = makeSample(name); renderAll(); syncButtons();
}

/* ---------- 조절 UI ---------- */
function renderSliders() {
  const box = document.getElementById('sliders'); box.innerHTML = '';
  for (const [key, label, min, max, step] of SLIDERS) {
    const global = key === 'grain', val = global ? state.grain : state.params[state.tool][key];
    const row = document.createElement('label'); row.className = 'slider';
    row.innerHTML = `<span>${label}${global ? ' (공통)' : ''}</span><input type="range" min="${min}" max="${max}" step="${step}" value="${val}" data-key="${key}"><output>${(+val).toFixed(2)}</output>`;
    const input = row.querySelector('input'), out = row.querySelector('output');
    let tm = 0;
    input.addEventListener('input', () => { const v = +input.value; out.textContent = v.toFixed(2); if (global) state.grain = v; else state.params[state.tool][key] = v; clearTimeout(tm); tm = setTimeout(renderAll, 60); });
    box.appendChild(row);
  }
}
function syncButtons() {
  const press = (sel, attr, val) => document.querySelectorAll(sel).forEach(b => b.setAttribute('aria-pressed', String(b.dataset[attr] === String(val))));
  press('[data-tool]', 'tool', state.tool); press('[data-view]', 'view', state.view); press('[data-variant]', 'variant', state.variant);
  press('[data-width]', 'width', state.width); press('[data-sample]', 'sample', state.sample); press('[data-zoom]', 'zoom', state.zoom);
  press('[data-mode]', 'mode', state.mode); press('[data-paper]', 'paper', state.paper); press('[data-blend]', 'blend', state.blend); press('[data-placement]', 'placement', state.placement);
  document.querySelectorAll('#swatches button').forEach(b => { b.setAttribute('aria-pressed', String(state.tool === 'color' && b.dataset.color === state.color)); b.disabled = state.tool === 'pencil'; });
  document.getElementById('graphite-note').hidden = state.tool !== 'pencil';
  document.getElementById('stage').dataset.mode = state.mode;
  document.querySelectorAll('[data-view]').forEach(b => { if (b.tagName === 'BUTTON') b.setAttribute('aria-pressed', String(b.dataset.view === state.view)); });
}
function bind() {
  const sw = document.getElementById('swatches');
  for (const [hex, name] of INKS) { const b = document.createElement('button'); b.type = 'button'; b.dataset.color = hex; b.style.background = hex; b.setAttribute('aria-label', name); b.title = name; sw.appendChild(b); }
  document.addEventListener('click', e => {
    const b = e.target.closest('button'); if (!b || b.disabled) return;
    const d = b.dataset;
    if (d.tool) { state.tool = d.tool; renderSliders(); renderAll(); }
    else if (d.view && b.parentElement.getAttribute('aria-label') === '보기 방식') { state.view = d.view; syncButtons(); buildViews(); }
    else if (d.variant) { state.variant = d.variant; if (state.view === 'single') { views[0].variant = d.variant; renderAll(); } }
    else if (d.color) { state.color = d.color; }
    else if (d.width) { state.width = d.width; }
    else if (d.sample) { loadSample(d.sample); return; }
    else if (d.zoom) { state.zoom = +d.zoom; renderAll(); }
    else if (d.mode) { state.mode = d.mode; }
    else if (d.paper) { state.paper = d.paper; renderAll(); }
    else if (d.blend) { state.blend = d.blend; renderAll(); }
    else if (d.placement) { state.placement = d.placement; renderAll(); }
    else if (b.id === 'undo') undo(); else if (b.id === 'redo') redo(); else if (b.id === 'clear') clearAll();
    else if (b.id === 'reset-params') { state.params[state.tool] = Object.assign({}, DEFAULT_PARAMS[state.tool]); state.grain = 1; renderSliders(); renderAll(); }
    syncButtons();
  });
  document.getElementById('show-grain').addEventListener('change', e => { state.showGrain = e.target.checked; renderAll(); });
  document.getElementById('override').addEventListener('change', e => { state.override = e.target.checked; renderAll(); });
  document.addEventListener('keydown', e => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') { e.preventDefault(); e.shiftKey ? redo() : undo(); } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'y') { e.preventDefault(); redo(); } });
  let rt = 0, lastW = innerWidth;
  addEventListener('resize', () => { if (innerWidth === lastW) return; lastW = innerWidth; clearTimeout(rt); rt = setTimeout(renderAll, 150); });
}

/* ---------- 검증용 훅(연구 전용) ---------- */
function hashCanvas(i) { const v = views[i || 0], d = v.ctx.getImageData(0, 0, v.px, v.px).data; let h = 2166136261; for (let j = 0; j < d.length; j++) { h ^= d[j]; h = Math.imul(h, 16777619); } return (h >>> 0).toString(16); }
window.__pencilStudy = {
  state, get strokes() { return strokes; }, setStrokes(a) { pushHistory(); strokes = a.map(s => Object.assign({}, s)); renderAll(); },
  makeSample, loadSample, renderAll, hash: hashCanvas, undo, redo, clearAll, stats: () => Object.fromEntries(lastStats), views: () => views.map(v => ({ variant: v.variant, px: v.px, css: v.css })),
  set(k, v) { state[k] = v; if (k === 'view') buildViews(); else { if (k === 'variant' && state.view === 'single') views[0].variant = v; renderSliders(); renderAll(); } syncButtons(); },
  setParam(tool, k, v) { state.params[tool][k] = v; renderAll(); },
  timeStroke(s, variant) { const v = views[0]; const old = v.variant; if (variant) v.variant = variant; v.ctx.drawImage(v.committed, 0, 0); const t0 = performance.now(); renderStroke(v, s, v.ctx); const ms = performance.now() - t0; v.variant = old; return ms; }
};

bind(); renderSliders(); syncButtons();
strokes = makeSample('basic');
buildViews(); syncButtons();
})();
