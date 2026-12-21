// 168일차 스티커 작업 공간 목업 — 사물 그림(도형). 1단위 = 1dp.
// 169일차에 이미지로 바꿀 때는 SLOTS의 함수 하나를 <image>로 교체하면 된다. 자리·크기·누르는 칸은 screen.js가 정한다.
const SERIF = "'Noto Serif KR','Nanum Myeongjo',Batang,'Times New Roman',serif";
const SANS = "'Noto Sans KR','Malgun Gothic',sans-serif";
const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;');
function rng(seed) { let s = seed >>> 0; return () => ((s = (Math.imul(s, 1664525) + 1013904223) >>> 0) / 4294967296); }

const DEFS = `
<linearGradient id="gSteel" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#F3F3F0"/><stop offset=".5" stop-color="#C2C4C4"/><stop offset="1" stop-color="#8F9294"/></linearGradient>
<linearGradient id="gEnamel" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FBF5E8"/><stop offset=".75" stop-color="#F0E6D2"/><stop offset="1" stop-color="#D9CBB0"/></linearGradient>
<linearGradient id="gTinIn" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8E7A5E"/><stop offset=".25" stop-color="#B7A384"/><stop offset="1" stop-color="#CDBB9C"/></linearGradient>
<linearGradient id="gCork" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#D8B78C"/><stop offset="1" stop-color="#CBA678"/></linearGradient>
<linearGradient id="gBody" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#C97560"/><stop offset=".55" stop-color="#AF5946"/><stop offset="1" stop-color="#8A4032"/></linearGradient>
<linearGradient id="gGrip" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#A44F3E"/><stop offset="1" stop-color="#763427"/></linearGradient>
<radialGradient id="gDial" cx=".36" cy=".3" r=".8"><stop offset="0" stop-color="#FFF9EC"/><stop offset=".7" stop-color="#EBDFC8"/><stop offset="1" stop-color="#C6B596"/></radialGradient>
<linearGradient id="gPen" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFFDF6"/><stop offset=".55" stop-color="#EADFCB"/><stop offset="1" stop-color="#B7A78B"/></linearGradient>
<linearGradient id="gCap" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#F2A9BE"/><stop offset=".6" stop-color="#D97E9A"/><stop offset="1" stop-color="#A9536E"/></linearGradient>
<linearGradient id="gPeel" x1="1" y1="1" x2="0" y2="0"><stop offset=".3" stop-color="#BFB49C"/><stop offset=".5" stop-color="#E9E1D0"/><stop offset=".75" stop-color="#FFFFFF"/></linearGradient>
<linearGradient id="gSky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C9DEE6"/><stop offset=".7" stop-color="#F0DDC0"/></linearGradient>
<clipPath id="cRound"><rect width="42" height="42" rx="5.6"/></clipPath>
<filter id="fSoft" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="2.2"/></filter>
<filter id="fTight" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation=".8"/></filter>
<filter id="fPaper"><feTurbulence type="fractalNoise" baseFrequency=".035 .09" numOctaves="3" seed="7"/><feColorMatrix values="0 0 0 0 .55  0 0 0 0 .42  0 0 0 0 .26  .55 0 0 0 -.2"/></filter>`;

// ── 사진 스티커 그림(목업용 가상 그림, 개인 사진 아님). 약 44×44, 중심 (0,0)
const SUBJECTS = {
  berry: { out: 'M0 19C-13 13-18 0-15-8C-12-14-5-14 0-11C5-14 12-14 15-8C18 0 13 13 0 19Z',
    art: `<path d="M0 19C-13 13-18 0-15-8C-12-14-5-14 0-11C5-14 12-14 15-8C18 0 13 13 0 19Z" fill="#D2483F"/><path d="M-13-6C-14 2-9 10-4 14C-8 6-10 0-9-8Z" fill="#E8776A"/><path d="M0-10L-10-14L-5-16L-7-21L0-17L7-21L5-16L10-14Z" fill="#5C8A4C"/><g fill="#F6DDA0"><circle cx="-6" cy="-2" r="1"/><circle cx="2" cy="-4" r="1"/><circle cx="8" cy="0" r="1"/><circle cx="-2" cy="4" r="1"/><circle cx="5" cy="7" r="1"/><circle cx="-1" cy="12" r="1"/></g>` },
  cat: { out: 'M-15-6L-14-19L-5-13Q0-14 5-13L14-19L15-6Q18 8 11 17Q0 21-11 17Q-18 8-15-6Z',
    art: `<path d="M-15-6L-14-19L-5-13Q0-14 5-13L14-19L15-6Q18 8 11 17Q0 21-11 17Q-18 8-15-6Z" fill="#E3A566"/><path d="M-8 18Q-9 8 0 6Q9 8 8 18Q0 20-8 18Z" fill="#FBEBD3"/><path d="M0-13V-8M-4-12V-9M4-12V-9" stroke="#B9763C" stroke-width="1.6" stroke-linecap="round"/><g fill="#3A2A20"><circle cx="-6" cy="-2" r="1.6"/><circle cx="6" cy="-2" r="1.6"/><path d="M-1.6 2H1.6L0 4Z"/></g>` },
  flower: { out: 'M0-18C5-18 8-14 7-10C12-13 17-9 16-4C16 1 12 3 9 2C12 7 9 12 4 12L3 20H-3L-4 12C-9 12-12 7-9 2C-12 3-16 1-16-4C-17-9-12-13-7-10C-8-14-5-18 0-18Z',
    art: `<path d="M-1.5 6L-1.5 20H1.5L1.5 6Z" fill="#6E9058"/><g fill="#F0C6CF"><ellipse cx="0" cy="-12" rx="6.4" ry="6.6"/><ellipse cx="10" cy="-5" rx="6.4" ry="6"/><ellipse cx="6" cy="6" rx="6" ry="6"/><ellipse cx="-6" cy="6" rx="6" ry="6"/><ellipse cx="-10" cy="-5" rx="6.4" ry="6"/></g><circle cy="-2" r="5" fill="#E7B64B"/>` },
  cup: { out: 'M-14-12H10V-6C18-8 20 6 9 7C7 15-11 15-13 7Z',
    art: `<path d="M10-5C18-7 19 6 8 6" fill="none" stroke="#8FA9B5" stroke-width="3"/><path d="M-14-9H10C10 6 6 14-2 14C-10 14-14 6-14-9Z" fill="#A9C2CC"/><ellipse cx="-2" cy="-9" rx="12" ry="3.4" fill="#6B4630"/><path d="M-11-3C-11 5-8 10-5 12" stroke="#DCEAF0" stroke-width="2" fill="none"/>` },
  leaf: { out: 'M0-19C14-10 15 6 2 14L1 20H-1L-2 14C-15 6-14-10 0-19Z',
    art: `<path d="M0-19C14-10 15 6 0 15C-15 6-14-10 0-19Z" fill="#C98645"/><path d="M0-16V20M0-6L7-10M0-6L-7-10M0 2L9-3M0 2L-9-3" stroke="#8D5426" stroke-width="1.2" fill="none"/>` }
};
const scene = (w, h, v) => {
  const c = [['#7F9B6C', '#F6E7B8'], ['#6C93A8', '#F3D1B2'], ['#A78A6B', '#EFD9C0'], ['#8F8AAE', '#F7E3CF']][v % 4];
  return `<rect width="${w}" height="${h}" fill="url(#gSky)"/><circle cx="${w * .72}" cy="${h * .3}" r="${h * .11}" fill="${c[1]}"/><path d="M0 ${h * .66}Q${w * .3} ${h * .46} ${w * .58} ${h * .66}T${w} ${h * .6}V${h}H0Z" fill="${c[0]}"/>`;
};

/** 보관된 사진 스티커 한 조각. 중심 (0,0), 한 변 s. */
function photoPiece(p, s) {
  const k = s / 46;
  if (p.cut) {
    const o = SUBJECTS[p.cut];
    return `<g transform="scale(${k})"><path d="${o.out}" fill="#4B3A28" opacity=".3" stroke="#4B3A28" stroke-width="6" stroke-linejoin="round" transform="translate(1 1.8)" filter="url(#fTight)"/><path d="${o.out}" fill="#fff" stroke="#fff" stroke-width="6" stroke-linejoin="round"/>${o.art}</g>`;
  }
  if (p.plain) return `<g transform="scale(${k})"><rect x="-20" y="-19.5" width="42" height="42" rx="5.6" fill="#4B3A28" opacity=".3" filter="url(#fTight)"/><g transform="translate(-21 -21)" clip-path="url(#cRound)">${scene(42, 42, p.v)}</g></g>`;
  const sh = '<rect x="-20" y="-21" width="42" height="45" fill="#4B3A28" opacity=".3" filter="url(#fTight)"/>';
  if (p.paper === 'torn') return `<g transform="scale(${k})">${sh}<path d="M-21-20L-14-22L-6-20L3-22L12-20L21-21L20-10L22 0L20 11L21 21L11 20L3 22L-7 20L-15 22L-21 20L-20 8L-22-3Z" fill="#FBF6EA"/><g transform="translate(-17 -17)">${scene(34, 34, p.v)}</g></g>`;
  return `<g transform="scale(${k})">${sh}<rect x="-21" y="-23" width="42" height="46" fill="#FFFDF7"/><g transform="translate(-17.5 -19.5)">${scene(35, 32, p.v)}</g></g>`;
}
/** 텍스트 스티커: 앱과 같은 세리프 + 테두리. 왼쪽 가운데 기준. */
function textPiece(p, fs) {
  const a = `font-family="${SERIF}" font-size="${fs}" y="${fs * .35}"`, sw = Math.max(3, fs * .24);
  return `<g><text ${a} fill="none" stroke="#4B3A28" stroke-opacity=".32" stroke-width="${sw}" stroke-linejoin="round" transform="translate(.8 1.4)" filter="url(#fTight)">${esc(p.t)}</text><text ${a} fill="#2B2825" stroke="${p.line}" stroke-width="${sw}" stroke-linejoin="round" paint-order="stroke">${esc(p.t)}</text></g>`;
}
const textW = (t, fs) => [...t].reduce((w, c) => w + (c.charCodeAt(0) > 0x2E80 ? 1 : c === ' ' ? .32 : .58), 0) * fs;
const TAPES = { black: ['#262626', '#0D0D0D', '#F4F2ED'], red: ['#A8362B', '#6C1E16', '#F9EFEB'], blue: ['#21507C', '#12304E', '#EFF4F9'], green: ['#2C6B4E', '#17442F', '#EFF6F1'], yellow: ['#E3BE33', '#9A7A10', '#33290B'], white: ['#F1EDE2', '#B9B2A0', '#2B2825'] };
/** 라벨: 앱 비율(높이 1.85, 옆 여백 .62, 자간 .14em, 직각). 왼쪽 가운데 기준. */
const labelW = (t, fs) => Math.max(2.4 * fs, [...t].reduce((w, c) => w + (c.charCodeAt(0) > 0x2E80 ? 1 : c === ' ' ? .3 : .68) + .14, 0) * fs + 1.24 * fs);
function labelPiece(p, fs) {
  const w = labelW(p.t, fs), h = 1.85 * fs, [b, e, ink] = TAPES[p.c];
  const tx = `x="${w / 2}" y="${fs * .36}" text-anchor="middle" textLength="${w - 1.24 * fs}" lengthAdjust="spacing" font-family="${SANS}" font-weight="700" font-size="${fs}"`;
  return `<g><rect x="1" y="${-h / 2 + 1.6}" width="${w}" height="${h}" fill="#3B2B1C" opacity=".35" filter="url(#fTight)"/><rect y="${-h / 2}" width="${w}" height="${h}" fill="${b}"/><rect y="${-h / 2 + h * .13}" width="${w}" height="${h * .1}" fill="#fff" opacity=".16"/><rect y="${h / 2 - h * .1}" width="${w}" height="${h * .1}" fill="${e}" opacity=".7"/><rect width="1.4" height="${h}" y="${-h / 2}" fill="${e}"/><rect x="${w - 1.4}" width="1.4" height="${h}" y="${-h / 2}" fill="${e}"/><text ${tx} fill="#000" opacity=".35" transform="translate(.5 .8)">${esc(p.t)}</text><text ${tx} fill="${ink}">${esc(p.t)}</text></g>`;
}

// ── 작업대 위 사물 3종. 모두 100×100 상자 안. 빛은 왼쪽 위.
/** 사진: 칼선이 들어간 사진 스티커 시트 + 가위 */
function objPhoto() {
  const o = SUBJECTS.berry;
  return `<g data-slot="maker-photo">
  <path data-layer="shadow" d="M12 12L78 6L86 86L19 92Z" fill="#4B3218" opacity=".38" filter="url(#fSoft)" transform="translate(3 4)"/>
  <g data-layer="sheet" transform="rotate(-5 45 48)">
    <rect x="10" y="7" width="68" height="82" fill="#CDBF9F"/><path d="M10 6H78V67L58 87H10Z" fill="#FFFBF1"/>
    <g transform="translate(15 11)">${scene(58, 58, 0)}</g>
    <g transform="translate(42 42) scale(1.12)"><path d="${o.out}" fill="#fff" stroke="#fff" stroke-width="6.4" stroke-linejoin="round"/>${o.art}
      <path d="${o.out}" transform="scale(1.26)" fill="none" stroke="#6A5236" stroke-width=".9" stroke-dasharray="3 2.4"/></g>
    <path d="M58 87L78 67V88H58Z" fill="#B89B70"/><path d="M58 87L78 67L60.5 69.5Z" fill="#4B3218" opacity=".35" filter="url(#fTight)" transform="translate(-1.5 -1)"/><path d="M58 87L78 67L60.5 69.5Z" fill="url(#gPeel)"/>
  </g>
  <g data-layer="scissors" transform="translate(77 70) rotate(-24) scale(.92)">
    <g fill="#4B3218" opacity=".35" filter="url(#fTight)" transform="translate(2 3)"><path d="M-3 0L-1.5-46L3-4Z"/><path d="M3 0L4-46L-3-4Z"/></g>
    <path d="M-4 4L-6-44Q-1-30 3 2Z" fill="url(#gSteel)"/><path d="M4 4L6-44Q1-30-3 2Z" fill="#D9DBDA"/><path d="M4 4L6-44L4.4-20Z" fill="#9DA0A1"/>
    <g fill="none" stroke-linecap="round"><g stroke="#5A3A26" stroke-width="5.4"><path d="M-3 3L-7 10"/><path d="M3 3L7 10"/><ellipse cx="-10" cy="17" rx="6" ry="8" transform="rotate(22 -10 17)"/><ellipse cx="10" cy="17" rx="6" ry="8" transform="rotate(-22 10 17)"/></g>
    <path d="M-15 13Q-14 9-10 9.600M5 13Q7 9 10 9.600" stroke="#8B6246" stroke-width="1.6"/></g>
    <circle r="2.6" fill="#8F9294"/><circle cx="-.6" cy="-.6" r="1.1" fill="#F3F3F0"/>
  </g></g>`;
}
/** 텍스트: 테두리를 두른 글자가 놓인 이형지 + 젤리롤펜 */
function objText() {
  const big = (t, x, y, fs, line, r) => `<g transform="translate(${x} ${y}) rotate(${r || 0})">${textPiece({ t, line }, fs)}</g>`;
  return `<g data-slot="maker-text">
  <path data-layer="shadow" d="M8 22L92 16L96 70L12 76Z" fill="#4B3218" opacity=".36" filter="url(#fSoft)" transform="translate(2 4)"/>
  <g data-layer="sheet" transform="rotate(-4 50 46)"><rect x="8" y="17" width="85" height="57" fill="#C9BA9A"/><rect x="8" y="16" width="85" height="56" fill="#F7EFDD"/>
    <path d="M8 34.500H93M8 60.500H93" stroke="#E3D6BC" stroke-width=".8"/>
    ${big('오늘', 14, 29, 15, '#AAD4FF')}${big('안녕', 16, 53, 28, '#FFB3E1')}</g>
  <g data-layer="lifted" transform="translate(60 22) rotate(9)"><g opacity=".45" filter="url(#fSoft)" transform="translate(4 7)"><text font-family="${SERIF}" font-size="18" y="6" fill="#4B3218" stroke="#4B3218" stroke-width="5">좋아</text></g>${big('좋아', 0, 0, 18, '#FFE566')}</g>
  <g data-layer="pen" transform="translate(10 90) rotate(-12)"><rect x="4" y="2" width="78" height="7" rx="3" fill="#4B3218" opacity=".4" filter="url(#fTight)"/>
    <path d="M0 0L9-3.500V3.500Z" fill="#C2C4C4"/><path d="M0 0L3-1.200V1.200Z" fill="#D97E9A"/><rect x="9" y="-4" width="47" height="8" fill="url(#gPen)"/><rect x="13" y="-4" width="7" height="8" fill="#D97E9A" opacity=".85"/><rect x="56" y="-4.600" width="26" height="9.200" rx="2.600" fill="url(#gCap)"/><path d="M61-5.800H80" stroke="#A9536E" stroke-width="1.800" stroke-linecap="round"/></g></g>`;
}
/** 라벨: 글자판을 돌려 찍는 손 라벨기 + 뽑혀 나온 테이프 */
function objLabel() {
  let ring = '';
  [...'ABCDEFGHKLMNPRST'].forEach((c, i, l) => { ring += `<text transform="rotate(${i / l.length * 360}) translate(0 -17)" text-anchor="middle" font-family="${SANS}" font-weight="700" font-size="5.8" fill="#4A372A">${c}</text>`; });
  return `<g data-slot="maker-label">
  <path data-layer="shadow" d="M26 14H74Q88 16 88 30V50L98 80Q98 88 90 88L82 86L68 60H30Q22 58 22 48V22Q22 15 26 14Z" fill="#4B3218" opacity=".4" filter="url(#fSoft)" transform="translate(3 5)"/>
  <g data-layer="body"><path d="M66 48L84 42L98 78Q99 87 91 87.500Q84 88 81 82Z" fill="url(#gGrip)"/><path d="M70 50L78 47L91 80" stroke="#C97560" stroke-width="1.600" fill="none" opacity=".7"/>
    <path d="M22 16Q22 7 32 7H72Q88 7 88 24V46Q88 60 74 60H34Q22 60 22 48Z" fill="#6E3024"/><path d="M22 14Q22 4 32 4H72Q88 4 88 21V42Q88 55 74 55H34Q22 55 22 44Z" fill="url(#gBody)"/><path d="M25 16Q26 7 34 7H70" stroke="#EBAA99" stroke-width="1.600" fill="none" stroke-linecap="round"/></g>
  <g data-layer="tape"><rect x="26" y="50" width="32" height="7" rx="1" fill="#3A211A"/><path d="M29 55H55V63Q55 72 46 78L28 76Q29 70 29 55Z" fill="#262626"/><path d="M29 55H55V59H29Z" fill="#000" opacity=".45"/><path d="M31 60Q31 70 30 75" stroke="#fff" opacity=".22" stroke-width="1.500" fill="none"/>
    <g transform="translate(1 84) rotate(-5)">${labelPiece({ t: 'SUMMER', c: 'black' }, 11)}</g></g>
  <g data-layer="dial" transform="translate(55 29)"><circle r="24" cx="1.500" cy="2.500" fill="#4B1F15" opacity=".45" filter="url(#fTight)"/><circle r="23.500" fill="#B9A683"/><circle r="23" cy="-.8" fill="url(#gDial)"/>${ring}<circle r="10.500" fill="#C9B793"/><circle r="9.600" cy="-.6" fill="url(#gDial)"/><path d="M0-7V5" stroke="#AF5946" stroke-width="2.400" stroke-linecap="round"/></g></g>`;
}
const SLOTS = { photo: objPhoto, text: objText, label: objLabel };
