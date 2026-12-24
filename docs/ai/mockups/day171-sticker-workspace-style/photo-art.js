// 171일차 C안 사진 도구: 이형지 시트 + 인쇄된 딸기 스티커 + 작은 가위. 512×512, 빛은 왼쪽 위.
// assets/photo-new.png의 원본이다. 바닥 그림자는 style.js에서 따로 넣는다.
function photoArt() {
  const berry = 'M200 186C160 156 99 180 98 246C97 312 150 384 200 408C250 384 303 312 302 246C301 180 240 156 200 186Z';
  const leaf = (r, l, w) => `<path transform="translate(200 184) rotate(${r})" d="M0 4C${-w} ${-l * .3} ${-w * .8} ${-l * .7} 0 ${-l}C${w * .8} ${-l * .7} ${w} ${-l * .3} 0 4Z"/>`;
  const leaves = [[-98, 78, 21], [98, 80, 21], [-56, 66, 20], [58, 68, 20], [-150, 50, 17], [148, 52, 17]];
  const stem = 'M194 186C196 160 190 146 178 130L192 122C206 140 209 160 207 186Z';
  const shape = `<path d="${berry}"/><path d="${stem}"/>${leaves.map(a => leaf(...a)).join('')}`;
  const outline = `<g stroke-width="30" stroke-linejoin="round">${shape}</g>`;
  // 들린 끝: 접힌 선(n·p = c) 너머를 실제로 되접어 뒷면을 그린다.
  const nx = .5, ny = .866, c = 427, k = 1.8;
  const fold = `matrix(${1 - k * nx * nx} ${-k * nx * ny} ${-k * nx * ny} ${1 - k * ny * ny} ${k * c * nx} ${k * c * ny})`;
  const at = (t, d) => `${(c + d) * nx - ny * t} ${(c + d) * ny + nx * t}`;
  const keep = `M${at(-600, 0)}L${at(600, 0)}L${at(600, -900)}L${at(-600, -900)}Z`;
  const gone = `M${at(-600, 0)}L${at(600, 0)}L${at(600, 900)}L${at(-600, 900)}Z`;
  const seeds = [];
  for (let row = 0; row < 7; row++) for (let i = -3; i <= 3; i++) {
    const y = 222 + row * 26, half = [84, 90, 86, 74, 56, 38, 18][row], x = 200 + (i + (row % 2 ? .5 : 0)) * 33;
    if (Math.abs(x - 200) < half) seeds.push(`<g transform="translate(${x} ${y}) rotate(${(200 - x) * .16})"><ellipse cy="1.6" rx="4" ry="6" fill="#8E3A32" opacity=".45"/><ellipse rx="3" ry="5" fill="#EBCB8C"/></g>`);
  }
  const loop = (x, r) => {
    const e = `cx="${x}" cy="112" rx="25" ry="38" transform="rotate(${r} ${x} 112)" fill="none"`, s = x < 0 ? -1 : 1;
    const shank = `M${-s * 2} 10C${s * 2} 38 ${s * 8} 58 ${s * 16} 80`;
    return `<g stroke-linecap="round"><path d="${shank}" fill="none" stroke="#4F3227" stroke-width="21"/><ellipse ${e} stroke="#4F3227" stroke-width="17"/><path d="${shank}" fill="none" stroke="#80584A" stroke-width="18"/><ellipse ${e} stroke="#80584A" stroke-width="14"/><g transform="translate(-2.4 -2.4)" filter="url(#pB1)" opacity=".6"><path d="${shank}" fill="none" stroke="#C49A87" stroke-width="5"/><ellipse ${e} stroke="#C49A87" stroke-width="4"/></g></g>`;
  };
  const blade = s => `<path d="M${-9 * s} 22C${-13 * s} -30 ${-10 * s} -96 ${3 * s} -146C${8 * s} -100 ${11 * s} -30 ${10 * s} 22Z" fill="url(#pSteel)" stroke="#77736C" stroke-width="1.2"/><path d="M${3 * s} -146C${8 * s} -100 ${11 * s} -30 ${10 * s} 14L${5 * s} 14C${6 * s} -36 ${5 * s} -96 ${3 * s} -146Z" fill="#F7F4EC" opacity=".85"/>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs>
<linearGradient id="pSheet" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#F7F0E2"/><stop offset="1" stop-color="#E6D9C1"/></linearGradient>
<linearGradient id="pBerry" x1=".1" y1="0" x2=".85" y2="1"><stop offset="0" stop-color="#D67465"/><stop offset=".55" stop-color="#C65F52"/><stop offset="1" stop-color="#AB4C43"/></linearGradient>
<linearGradient id="pLeaf" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#93A06C"/><stop offset="1" stop-color="#6C7B4E"/></linearGradient>
<linearGradient id="pSteel" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#D9D6CE"/><stop offset=".5" stop-color="#B4B0A8"/><stop offset="1" stop-color="#98948C"/></linearGradient>
<linearGradient id="pBack" gradientUnits="userSpaceOnUse" x1="${c * nx}" y1="${c * ny}" x2="${(c - 48) * nx}" y2="${(c - 48) * ny}"><stop offset="0" stop-color="#D8C9AE"/><stop offset=".28" stop-color="#FFFCF4"/><stop offset="1" stop-color="#E9DDC7"/></linearGradient>
<filter id="pB1" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="1.3"/></filter>
<filter id="pB5" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="5"/></filter>
<filter id="pB12" x="-40%" y="-40%" width="180%" height="180%"><feGaussianBlur stdDeviation="12"/></filter>
<filter id="pGrain" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".09 .13" numOctaves="3" seed="7"/><feColorMatrix values="0 0 0 0 .42  0 0 0 0 .32  0 0 0 0 .2  .9 0 0 0 -.4"/><feComposite in2="SourceAlpha" operator="in"/></filter>
<clipPath id="pKeep"><path d="${keep}"/></clipPath><clipPath id="pGone"><path d="${gone}"/></clipPath><clipPath id="pBody"><path d="${berry}"/></clipPath></defs>
<g transform="rotate(-6 200 268)">
 <path d="M42 84H362V452H42Z" fill="#BFAC8D" transform="translate(1.6 2.8)"/>
 <path d="M42 84H362V452H42Z" fill="url(#pSheet)"/><path d="M42 84H362V452H42Z" filter="url(#pGrain)" opacity=".28"/>
 <path d="M43 451V85H361" fill="none" stroke="#FFFDF7" stroke-width="2.4"/>
 <g fill="#C9B896" stroke="#C9B896">${outline}</g><g fill="#F1E8D8" stroke="#F1E8D8"><g stroke-width="27" stroke-linejoin="round">${shape}</g></g>
 <g clip-path="url(#pKeep)"><g fill="#5A3C20" stroke="#5A3C20" opacity=".5" transform="translate(3 5)" filter="url(#pB5)">${outline}</g></g>
 <g clip-path="url(#pKeep)">
  <g fill="#FFFCF5" stroke="#FFFCF5">${outline}</g>
  <path d="${berry}" fill="url(#pBerry)"/>
  <g clip-path="url(#pBody)"><ellipse cx="150" cy="232" rx="36" ry="46" fill="#F0A493" opacity=".5" filter="url(#pB12)"/><path d="M304 220C300 320 240 390 196 412L320 420Z" fill="#83342E" opacity=".28" filter="url(#pB12)"/><ellipse cx="200" cy="190" rx="78" ry="17" fill="#7C2F2A" opacity=".35" filter="url(#pB5)"/></g>
  ${seeds.join('')}
  <path d="${stem}" fill="#7C8B58"/><g fill="url(#pLeaf)" stroke="#5F6D44" stroke-width="1.4">${leaves.map(a => leaf(...a)).join('')}</g>
  <g stroke="#B5C08E" stroke-width="2.2" opacity=".75">${leaves.map(([r, l]) => `<path transform="translate(200 184) rotate(${r})" d="M0 -6V${-l * .78}"/>`).join('')}</g>
  <g transform="${fold}" fill="#43210F" opacity=".5" filter="url(#pB5)"><g clip-path="url(#pGone)" stroke="#43210F">${outline}</g></g>
 </g>
 <g transform="${fold}"><g clip-path="url(#pGone)"><g fill="#BFAE90" stroke="#BFAE90" stroke-width="32" stroke-linejoin="round">${shape}</g></g></g>
 <clipPath id="pFlap"><path d="${gone}" transform="${fold}"/></clipPath>
 <mask id="pMask"><g transform="${fold}" fill="#fff" stroke="#fff"><g clip-path="url(#pGone)">${outline}</g></g></mask><rect width="512" height="512" fill="url(#pBack)" mask="url(#pMask)"/>
</g>
<g transform="translate(392 262) rotate(14)">
 <g fill="#4A2F18" stroke="#4A2F18" opacity=".5" transform="translate(6 7)" filter="url(#pB5)"><path d="M-9 22L6 -140L10 22Z"/><ellipse cx="-36" cy="112" rx="25" ry="38" fill="none" stroke-width="15"/><ellipse cx="36" cy="112" rx="25" ry="38" fill="none" stroke-width="15"/></g>
 <g transform="rotate(-8)">${blade(-1)}${loop(34, -12)}</g><g transform="rotate(8)">${blade(1)}${loop(-34, 12)}</g>
 <circle r="10" cy="4" fill="#77736C"/><circle r="8.500" cy="3" fill="#C9C5BC"/><path d="M-5 6L5 0" stroke="#77736C" stroke-width="2"/>
</g></svg>`;
}
if (typeof module !== 'undefined') module.exports = photoArt;
