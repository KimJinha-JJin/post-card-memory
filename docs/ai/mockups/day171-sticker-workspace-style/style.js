// A 170일차까지의 앱 / B 바닥·그림자·배치만 / C B + 사진 도구 새 그림 / D B + 기존 딸기 색만 차분하게. 화면 틀은 168일차 screen.js를 그대로 쓴다.
const APP = '../../../../app/src/main/res/drawable-nodpi/sticker_workspace_';
const TOOL = { photo: 'assets/before-photo.png', text: 'assets/before-text.png', label: 'assets/before-label.png' };
const VARIANTS = {
  A: { name: 'A. 바꾸기 전', cork: 'assets/before-cork.png', edge: 'assets/before-cork_edge.png', tools: TOOL },
  B: { name: 'B. 그림은 그대로, 바닥·그림자·배치만', calm: true, cork: 'assets/cork-calm.png', edge: 'assets/cork-edge-calm.png', tools: TOOL },
  C: { name: 'C. B + 사진 도구 새 그림', calm: true, cork: 'assets/cork-calm.png', edge: 'assets/cork-edge-calm.png', tools: { ...TOOL, photo: 'assets/photo-new.png' } },
  D: { name: 'D. B + 딸기 색만 차분하게 (확정)', calm: true, cork: 'assets/cork-calm.png', edge: 'assets/cork-edge-calm.png', tools: { ...TOOL, photo: 'assets/photo-soft.png' } }
};
// 100×100 상자 안의 자리: 기울기, 배율, 가로 이동, 세로 이동(남는 높이에 대한 비율), 물건 높이에 따른 그림자 세기
const PLACE = {
  photo: { r: -2, s: 1, x: 1, y: -.3, h: .8 },
  text: { r: 3, s: .97, x: 0, y: .34, h: .7 },
  label: { r: 5, s: .95, x: -1, y: -.12, h: 1.5 }
};
const STYLE_DEFS = Object.entries(PLACE).map(([key, { h }]) => `<filter id="ground-${key}" x="-20%" y="-20%" width="145%" height="150%">
<feGaussianBlur in="SourceAlpha" stdDeviation=".7" result="a"/><feOffset in="a" dx=".5" dy=".9" result="a1"/><feFlood flood-color="#3F2811" flood-opacity=".5"/><feComposite in2="a1" operator="in" result="tight"/>
<feGaussianBlur in="SourceAlpha" stdDeviation="${1.9 * h + .5}" result="b"/><feOffset in="b" dx="${1.9 * h}" dy="${2.7 * h}" result="b1"/><feFlood flood-color="#4B3218" flood-opacity=".36"/><feComposite in2="b1" operator="in" result="soft"/>
<feMerge><feMergeNode in="soft"/><feMergeNode in="tight"/><feMergeNode in="SourceGraphic"/></feMerge></filter>`).join('');

function toolSlots(v, room) {
  return Object.fromEntries(Object.entries(v.tools).map(([key, file]) => [key, () => {
    const image = `<image href="${file}" width="100" height="100"/>`, p = PLACE[key];
    return v.calm ? `<g filter="url(#ground-${key})"><g transform="translate(${50 + p.x} ${50 + p.y * room}) rotate(${p.r}) scale(${p.s}) translate(-50 -50)">${image}</g></g>` : image;
  }]));
}
function slice(file, W, H, x, y, w, h, sx, sy, sw, sh) {
  return `<svg x="${x}" y="${y}" width="${w}" height="${h}" viewBox="${sx} ${sy} ${sw} ${sh}" preserveAspectRatio="none" overflow="hidden"><image href="${file}" width="${W}" height="${H}" preserveAspectRatio="none"/></svg>`;
}
/** StickerWorkspace.kt drawTinPanel과 같은 여섯 조각 나누기 */
function tin(file, H, x, y, w, h, top, sourceTop) {
  const sx = [0, 30, 994, 1024], dx = [x, x + 8, x + w - 8, x + w], sy = [0, sourceTop, H], dy = [y, y + top, y + h];
  let s = '';
  for (let r = 0; r < 2; r++) for (let c = 0; c < 3; c++) s += slice(file, 1024, H, dx[c], dy[r], dx[c + 1] - dx[c], dy[r + 1] - dy[r], sx[c], sy[r], sx[c + 1] - sx[c], sy[r + 1] - sy[r]);
  return s;
}
function desk(v, g) {
  const { deskX: x, deskY: y, deskW: w, D } = g, k = 1024 / 344, h = D - 5;
  const base = slice(v.cork, 1024, 500, x, y, w, h, 0, 0, w * k, h * k) + slice(v.edge, 1024, 16, x, y + h, w, 5, 0, 0, w * k, 16);
  return v.calm ? `<rect x="${x + 1}" y="${y + 3}" width="${w}" height="${D}" fill="#4B3218" opacity=".3" filter="url(#fSoft)"/>${base}<path d="M${x} ${y + .6}H${x + w}" stroke="#F6E6CB" stroke-opacity=".7" stroke-width="1.2"/>` : base;
}
function renderVariant(key, scenario, size, options) {
  const v = VARIANTS[key], z = SIZES[size], g = layout(z.w, z.h), ob = Math.min(g.deskW / 3 - 4, g.D - 29);
  const original = { ...SLOTS };
  Object.assign(SLOTS, toolSlots(v, (g.D - 29 - ob) / ob * 100));
  let screen;
  try { screen = makeScreen('new', scenario, size, options); } finally { Object.assign(SLOTS, original); }
  const x = g.stashX, y = g.stashY, w = g.stashW, S = g.S, front = S === 128 ? 30 : 24, inner = w - 26, wide = STATES[scenario].wide;
  const cells = [0, 1].map(i => wide == null ? inner / 3 : i === wide ? inner - 128 : 64);
  const dividers = [x + 8 + cells[0], x + 13 + cells[0] + cells[1]].map(dx => `<image href="${APP}tin_divider.png" x="${dx}" y="${y + 6}" width="5" height="${S - front - 6}" preserveAspectRatio="none"/>`);
  const parts = { desk: [desk(v, g)], 'tin-back': [tin(APP + 'tin_back.png', 187, x, y, w, S - front + 1, 8, 22)], 'tin-divider': dividers, 'tin-front': [tin(APP + 'tin_front.png', 91, x, y + S - front, w, front, 5, 16)] };
  screen.svg = screen.svg.replace(/<g data-part="(desk|tin-back|tin-divider|tin-front)"[^>]*>[\s\S]*?<\/g>/g, (_, part) => `<g data-part="${part}">${parts[part].shift()}</g>`);
  if (Object.values(parts).some(p => p.length)) throw new Error('빠진 층이 있어');
  return screen;
}
