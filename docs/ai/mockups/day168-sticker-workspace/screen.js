// 화면 배치. 단위 dp. 근거: DetailScreen.kt 2606~2626, 4977~5007, 6593~6606 / EditorBottomTabBar.kt
const INK = '#1A1324', INK2 = '#5B5046', GOLD = '#8C5F00', RED = '#C0392B', DIV = '#DBCBB0';
const ICON = {
  back: 'M20 11H7.830l5.590-5.590L12 4l-8 8 8 8 1.410-1.410L7.830 13H20z',
  save: 'M17 3H5c-1.110 0-2 .9-2 2v14c0 1.100.890 2 2 2h14c1.100 0 2-.9 2-2V7zM12 19a3 3 0 1 1 0-6 3 3 0 0 1 0 6zM15 9H5V5h10z',
  down: 'M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2z',
  share: 'M18 16a3 3 0 0 0-2 .8L8.900 12.700a3 3 0 0 0 0-1.400L16 7.200A3 3 0 1 0 15 5l.1.700L8 9.800a3 3 0 1 0 0 4.400l7.100 4.200A2.900 2.900 0 1 0 18 16z',
  more: 'M12 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4zm0 2a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z',
  flip: 'M15 21h2v-2h-2zM19 9h2V7h-2zM3 5v14c0 1.100.9 2 2 2h4v-2H5V5h4V3H5a2 2 0 0 0-2 2zM19 3v2h2a2 2 0 0 0-2-2zM11 23h2V1h-2zM19 17h2v-2h-2zM15 5h2V3h-2zM19 13h2v-2h-2zM19 21a2 2 0 0 0 2-2h-2z',
  undo: 'M12.500 8c-2.650 0-5.050.990-6.900 2.600L2 7v9h9l-3.620-3.620A7.900 7.900 0 0 1 12.500 10.500c3.540 0 6.550 2.310 7.600 5.500l2.370-.78A10.500 10.500 0 0 0 12.500 8z',
  plus: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6z'
};
const PHOTOS = [{ cut: 'berry' }, { cut: 'cat' }, { v: 1 }, { cut: 'flower' }, { paper: 'torn', v: 2 }, { cut: 'cup' }, { cut: 'leaf' }, { v: 3 }];
const TEXTS = [{ t: '안녕!', line: '#FFB3E1' }, { t: '고마워', line: '#8FFFDA' }, { t: '( ˶ˆᗜˆ˵ )', line: '#FFFFFF' }, { t: '오늘', line: '#AAD4FF' }, { t: '생일 축하해', line: '#FFE566' }, { t: '또 만나', line: '#D9C7F5' }];
const LABELS = [{ t: 'SUMMER', c: 'black' }, { t: '바다', c: 'blue' }, { t: 'MY FAVORITE', c: 'red' }, { t: '2026', c: 'yellow' }, { t: '우리 집', c: 'green' }, { t: 'COFFEE', c: 'white' }];
const EDGES = ['기본', '폴라로이드', '가위 오림', '찢은 종이', '잡지 오림'];
const many = (a, n) => Array.from({ length: n }, (_, i) => a[i % a.length]);
// n = 통에 담긴 [사진, 텍스트, 라벨] 수(가상 데이터), old = 비교할 지금 화면
const STATES = {
  empty: { name: '빈 통', old: 'stash', n: [0, 0, 0] },
  one: { name: '하나씩', old: 'stash', n: [1, 1, 1] },
  many: { name: '여러 개', old: 'stash', n: [8, 6, 6] },
  wide: { name: '여러 개 · 사진 칸 넓힘', old: 'stash', n: [8, 6, 6], wide: 0 },
  flood: { name: '사진만 많을 때', old: 'stash', n: [48, 1, 2] },
  making: { name: '만드는 중 · 라벨 문구', old: 'making', n: [8, 6, 6], mode: 'making' },
  aiming: { name: '만드는 중 · 자리 잡기', old: 'aiming', n: [8, 6, 6], mode: 'aiming' },
  editText: { name: '편집 중 · 텍스트', old: 'editText', n: [8, 6, 6], mode: 'editText' },
  editPhoto: { name: '편집 중 · 사진', old: 'editPhoto', n: [8, 6, 6], mode: 'editPhoto' }
};
const SIZES = {
  s936: { name: '네 폰(S936N) 384×750', w: 384, h: 750, fs: .9 },
  small: { name: '작은 화면 360×640', w: 360, h: 640, fs: 1 },
  tiny: { name: '작은 화면에서 시스템 줄까지 뺀 360×558', w: 360, h: 558, fs: 1 }
};

/** 새 화면 치수. over > 0 이면 그만큼 넘친다. 작업대는 최소 120, 통은 128(두 줄) 또는 80(한 줄). */
function layout(W, H) {
  const card = .8 * (W - 40), cardY = 116, rowY = cardY + card + 6, deskY = rowY + 48;
  const avail = H - deskY - 4 - 8, S = avail >= 248 ? 128 : 80, D = Math.max(120, avail - S);
  return { W, H, card, cardX: (W - card) / 2, cardY, rowY, deskX: 20, deskW: W - 40, deskY, D, stashX: 12, stashW: W - 24, stashY: deskY + D + 4, S, avail, over: Math.max(0, 120 + S - avail) };
}

let uid = 0;
function makeScreen(kind, stateKey, sizeKey, opt) {
  opt = opt || {};
  const st = STATES[stateKey], z = SIZES[sizeKey], W = z.w, H = z.h, f = z.fs, G = layout(W, H), id = 's' + (++uid);
  const out = [], defs = [], hits = [];
  const hit = (name, x, y, w, h, group, soft) => hits.push({ name, x, y, w, h, group, soft });
  const T = (s, x, y, size, o) => { o = o || {}; return `<text x="${x}" y="${y}" font-family="${SANS}" font-size="${size * f}" font-weight="${o.w || 500}" fill="${o.c || INK}" text-anchor="${o.a || 'start'}"${o.op ? ` opacity="${o.op}"` : ''}>${esc(s)}</text>`; };
  const icon = (n, cx, cy, s, c, extra) => `<path d="${ICON[n]}" fill="${c || INK}" fill-rule="evenodd" transform="translate(${cx} ${cy}) ${extra || ''} scale(${s / 24}) translate(-12 -12)"/>`;
  const box = (x, y, w, h, fill, more) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="${fill}" ${more || ''}/>`;
  const aim = st.mode === 'aiming', eP = st.mode === 'editPhoto', eT = st.mode === 'editText';

  // ── 공통: 바탕, 행동바, 기능줄, 엽서 (기존 화면 그대로)
  out.push(box(0, 0, W, H, '#F1E5D1'), box(0, 0, W, H, '#000', 'filter="url(#fPaper)" opacity=".5"'), box(0, 0, W, 112, '#F4ECDE'), icon('back', 32, 28, 24));
  ['flip', 'save', 'share', 'down', 'more'].forEach((n, i) => out.push(icon(n, W - 32 - 48 * (4 - i), 28, 24, n === 'save' ? GOLD : INK)));
  out.push(box(0, 56, W, 1, DIV));
  ['사진', '배경', '글귀', '스티커', '테이프', '도장', '낙서'].forEach((t, i) => {
    const w = W / 7, s = i === 3, y = 64 + (s ? 4 : 0);
    if (s) out.push(box(i * w + 2, y + 2, w - 2, 44, '#4B3218', 'opacity=".3" filter="url(#fTight)"'));
    out.push(box(i * w + 1, y, w - 2, 44, s ? '#EADFC9' : '#D5CAB2') + T(t, i * w + w / 2, y + 27, 11, { a: 'middle', w: s ? 700 : 600, c: s ? INK : '#5B4E3F' }));
  });
  out.push(box(0, 57, W, 12, '#CDC1A7') + `<path d="M4 66H${W - 4}" stroke="#A89A7D" stroke-dasharray="4 3"/>`);
  const c = G.card, cx = G.cardX, cy = G.cardY;
  out.push(box(cx + 1, cy + 2, c, c, '#4B3218', 'opacity=".22" filter="url(#fSoft)"'), box(cx, cy, c, c, '#FFFBF3'), `<g transform="translate(${cx + 16} ${cy + 16})">${scene(c - 32, c * .7, 0)}</g>`, T('2026-12-21', cx + c - 16, cy + c - 18, 11, { a: 'end', c: INK2 }));
  // 점선 칼선(167일차 확정: 1.5dp, 간격 5dp, 밝은 보조선). k = 그림 배율 보정
  const die = (d, k) => `<path d="${d}" fill="none" stroke="#FFFBF3" stroke-width="${3 / k}" stroke-dasharray="${5 / k}"/><path d="${d}" fill="none" stroke="#4A372A" stroke-width="${1.5 / k}" stroke-dasharray="${5 / k}"/>`;
  const px = cx + c * .3, py = cy + c * .6, pk = 104 / 46;
  out.push(`<g transform="translate(${px} ${py})"${aim ? ' opacity=".72"' : ''}>${photoPiece(eP ? { plain: 1, v: 1 } : { cut: 'cat' }, 104)}${eP ? `<g transform="scale(${pk})">${die('M-17-23.5H17Q23.5-23.5 23.5-17V17Q23.5 23.5 17 23.5H-17Q-23.5 23.5-23.5 17V-17Q-23.5-23.5-17-23.5Z', pk)}</g>` : ''}</g>`);
  if (aim) out.push(`<path d="M${px - 11} ${py}h22M${px} ${py - 11}v22" stroke="#fff" stroke-width="4"/><path d="M${px - 11} ${py}h22M${px} ${py - 11}v22" stroke="#4A372A" stroke-width="1.6"/>`);
  out.push(`<g transform="translate(${cx + c * .55} ${cy + c * .22}) rotate(-6)">${textPiece({ t: '안녕!', line: '#FFB3E1' }, 32 * f)}${eT ? die(`M-9-23H${textW('안녕!', 32 * f) + 9}V22H-9Z`, 1) : ''}</g><g transform="translate(${cx + 22} ${cy + c - 24}) rotate(3)">${labelPiece({ t: 'SUMMER', c: 'black' }, 15 * f)}</g>`);

  /** 글자 버튼 줄(EditorTextAction: 14sp, 옆 여백 12dp, 높이 44dp) */
  function actions(list, x, y, group) {
    let ax = x;
    list.forEach((a, i) => {
      const w = textW(a[0], 14 * f) * .97 + 24;
      out.push(T(a[0], ax + w / 2, y + 22 + 5 * f, 14, { a: 'middle', w: 600, c: a[1] || INK, op: a[2] }));
      hit(a[0], ax, y, w, 44, group);
      ax += w;
      if (i < list.length - 1) { out.push(box(ax, y + 12, 1, 20, DIV)); ax += 1; }
    });
    return ax;
  }
  function undo(y, r) {
    out.push(icon('undo', r - 68, y + 24, 18, INK), icon('undo', r - 24, y + 24, 18, INK2, 'scale(-1 1)'));
    hit('실행 취소', r - 92, y, 46, 48, 'row'); hit('다시 실행', r - 46, y, 46, 48, 'row');
  }

  if (kind === 'new') drawNew(); else drawOld();

  function drawNew() {
    const g = G, ax = g.deskX - 8, ay = g.rowY + 2;
    // 동작 줄: 테이프·도장 탭과 같은 문법(왼쪽 안내나 동작, 오른쪽 실행 취소). 실행 취소는 자리만 표시한다.
    undo(g.rowY, g.deskX + g.deskW + 8);
    if (aim) actions([['취소'], ['원본 복원'], ['붙이기']], ax, ay, 'row');
    else if (eP) actions([['복제'], ['통에 넣기'], ['삭제', RED]], ax, ay, 'row');
    else if (eT) actions([['수정'], ['통에 넣기'], ['삭제', RED]], ax, ay, 'row');
    else out.push(T(st.n[0] ? '붙인 스티커는 엽서에서 눌러 골라.' : '도구를 눌러 스티커를 만들어 봐.', g.deskX, g.rowY + 28, 11, { c: INK2 }));
    // 코르크 작업대
    const r = rng(168); let sp = '';
    for (let i = 0; i < 260; i++) {
      const s = .6 + r() * 1.7;
      sp += `<ellipse cx="${(r() * g.deskW).toFixed(1)}" cy="${(r() * (g.D - 7)).toFixed(1)}" rx="${s.toFixed(1)}" ry="${(s * .6).toFixed(1)}" fill="${['#A87E4F', '#E7CDA6', '#8D6438'][i % 3]}" opacity="${(.25 + r() * .35).toFixed(2)}"/>`;
    }
    out.push(`<g data-part="desk" transform="translate(${g.deskX} ${g.deskY})">${box(2, 4, g.deskW, g.D, '#4B3218', 'opacity=".3" filter="url(#fSoft)"')}${box(0, 0, g.deskW, g.D, '#9A7143')}${box(0, 0, g.deskW, g.D - 5, 'url(#gCork)')}${sp}${box(0, 0, g.deskW, 1.2, '#F0DBB8', 'opacity=".8"')}</g>`);
    // 만드는 도구 3종: 그림 상자(ob×ob)와 누르는 칸(작업대 1/3 전체)은 따로다
    const cell = g.deskW / 3, cap = 20, ob = Math.min(cell - 4, g.D - 5 - cap - 4), k = ob / 100;
    ['photo', 'text', 'label'].forEach((n, i) => {
      const nm = ['사진', '텍스트', '라벨'][i];
      out.push(`<g data-object="${n}" transform="translate(${g.deskX + cell * i + (cell - ob) / 2} ${g.deskY + 3 + (g.D - 5 - cap - 4 - ob) / 2}) scale(${k})">${SLOTS[n]()}</g>`);
      if (!aim) out.push(T(nm, g.deskX + cell * (i + .5), g.deskY + g.D - 11, 12, { a: 'middle', w: 700, c: '#4A2F16' }));
      if (!eP) hit(nm + ' 만들기', g.deskX + cell * i, g.deskY, cell, g.D, 'desk');
    });
    if (aim) out.push(T('엽서를 눌러 자리를 고르고, 두 손가락으로 돌리거나 키워봐.', W / 2, g.deskY + g.D - 11, 11, { a: 'middle', w: 600, c: '#4A2F16' }));
    if (eP) trimSheet(g);
    drawTin(g);
    if (st.mode === 'making') dialog();
  }

  /** 붙인 사진 스티커를 고르면 도구 앞에 놓이는 다듬기 종이(지금 있는 배경 제거·순서·오림 5종). 높이 120 */
  function trimSheet(g) {
    const y = g.deskY + g.D - 120, x = g.deskX + 6, w = g.deskW - 12, tile = 52, gap = (w - 16 - 5 * tile) / 4;
    out.push(`<g data-part="trim">${box(x + 1, y - 1, w, 120, '#4B3218', 'opacity=".45" filter="url(#fSoft)"')}${box(x, y, w, 120, '#FFFBF1')}<path d="M${x} ${y + 44}H${x + w}" stroke="${DIV}" stroke-dasharray="4 3"/></g>`);
    actions([['배경 제거'], ['뒤로'], ['앞으로']], x, y, 'trim');
    const art = [
      photoPiece({ plain: 1, v: 1 }, 42), photoPiece({ v: 1 }, 42),
      `<path d="M-21-19L20-22L22 19L-19 22Z" fill="#fff" stroke="${DIV}" stroke-width=".6"/><g transform="translate(-17 -17)">${scene(34, 34, 1)}</g>`, photoPiece({ paper: 'torn', v: 1 }, 42),
      `<path d="M-22-14L-8-22L21-18L22 16L4 22L-20 18Z" fill="#E1D4BB"/><g transform="translate(-15 -15)">${scene(30, 30, 1)}</g>`];
    EDGES.forEach((n, i) => {
      const tx = x + 8 + i * (tile + gap);
      out.push(`<g transform="translate(${tx + 26} ${y + 71})">${art[i]}</g>` + T(n, tx + 26, y + 107, 10, { a: 'middle', w: 600 }));
      hit('오림 ' + n, tx, y + 45, tile, 74, 'trim');
    });
    out.push(box(x + 8 + 14, y + 112, 24, 2, GOLD, 'rx="1"'));
  }

  /** 양철통: 뒤판 → 조각 → 칸막이 → 앞판. 층을 따로 그려 이미지로 바꿔도 순서가 같다. */
  function drawTin(g) {
    const x = g.stashX, y = g.stashY, w = g.stashW, S = g.S, two = S === 128, front = two ? 30 : 24, top = 8, wall = 8, dv = 5, inH = S - front - top, rows = two ? 2 : 1;
    const inner = w - 2 * wall - 2 * dv, ws = [0, 1, 2].map(i => st.wide == null ? inner / 3 : i === st.wide ? inner - 128 : 64);
    out.push(`<g data-part="tin-back">${box(x + 1, y + 5, w, S - 2, '#4B3218', 'rx="11" opacity=".42" filter="url(#fSoft)"')}${box(x, y, w, S, '#7A5A3C', 'rx="10"')}${box(x + 1.5, y + 1.5, w - 3, S - 3, '#F3EADA', 'rx="9"')}${box(x + 5, y + 5.5, w - 10, S - 14, 'url(#gTinIn)', 'rx="6"')}${box(x + 5, y + 5.5, w - 10, 9, '#4B3218', 'rx="6" opacity=".28" filter="url(#fTight)"')}</g>`);
    let ix = x + wall; const names = ['사진', '텍스트', '라벨'], fronts = [];
    ws.forEach((cw, i) => {
      const x0 = ix, iy = y + top, n = st.n[i], list = many([PHOTOS, TEXTS, LABELS][i], n), rr = rng(40 + i), rh = inH / rows; let art = '';
      defs.push(`<clipPath id="${id}c${i}"><rect x="${x0}" y="${iy - 3}" width="${cw}" height="${inH + 12}"/></clipPath>`);
      const put = (a, b, svg) => { art += `<g transform="translate(${a} ${b}) rotate(${((rr() - .5) * 7).toFixed(1)})">${svg}</g>`; };
      // 44dp 이상 보이는 조각만 바로 집을 수 있다고 센다
      const pick = (k, hx, hy, hw, hh) => { const l = Math.max(hx, x0), v = Math.min(hx + hw, x0 + cw) - l; if (v >= 44) hit(names[i] + ' 조각 ' + (k + 1), l, hy, v, hh, 'tin' + i); };
      if (!n) { // 비었을 때: 담길 모양을 점선 칼선으로 보여 준다
        const mx = x0 + cw / 2, my = iy + inH / 2, d = 'fill="#fff" fill-opacity=".12" stroke="#FFF6E2" stroke-width="1.5" stroke-dasharray="5 4"';
        art = i === 0 ? `<path transform="translate(${mx} ${my}) scale(${two ? 1.4 : .95})" d="${SUBJECTS.cat.out}" ${d}/>` : i === 1 ? `<text x="${mx}" y="${my + (two ? 17 : 13)}" text-anchor="middle" font-family="${SERIF}" font-weight="700" font-size="${two ? 48 : 36}" fill="#FFF6E2" fill-opacity=".14" stroke="#FFF6E2" stroke-width="1.2" stroke-dasharray="3 2">가</text>` : `<rect x="${mx - 38}" y="${my - 12}" width="76" height="24" ${d}/>`;
      } else if (i === 0) { // 사진: 뒤에 겹친 조각, 앞줄은 하나씩 집는다
        const step = two ? 50 : 47, s = two ? 54 : 42, per = Math.ceil(cw / step);
        if (two) list.slice(per, per * 2).forEach((p, k) => put(x0 + 30 + k * step, iy + 21, photoPiece(p, 42)));
        list.forEach((p, k) => { const hx = x0 + 3 + k * step; if (hx > x0 + cw) return; put(hx + step / 2, iy + inH - s / 2 + (two ? 0 : 1), photoPiece(p, s)); pick(k, hx, iy, step, inH); });
      } else { // 텍스트·라벨: 눕혀서 두 줄(낮은 화면은 한 줄)
        const fs = i === 1 ? 19 : 11.5, widthOf = i === 1 ? textW : labelW, fx = [x0 + 7, x0 + 10];
        list.forEach((p, k) => { const row = k % rows, pw = widthOf(p.t, fs), sx = fx[row]; fx[row] = sx + pw + 10; if (sx > x0 + cw) return; put(sx, iy + rh * (row + .5) + 2, i === 1 ? textPiece(p, fs) : labelPiece(p, fs)); pick(k, sx - 5, iy + rh * row, Math.max(46, pw + 10), rh); });
      }
      out.push(`<g data-part="tin-pieces-${i}" clip-path="url(#${id}c${i})">${art}</g>`);
      if (i < 2) out.push(`<g data-part="tin-divider">${box(x0 + cw + dv, iy, 5, inH, '#4B3218', 'opacity=".3" filter="url(#fTight)"')}${box(x0 + cw, y + 6, dv, S - front, '#E8DCC4')}${box(x0 + cw, y + 6, 1.3, S - front, '#FFFBF0')}</g>`);
      fronts.push([x0, cw, names[i], n]); ix += cw + dv;
    });
    const fy = y + S - front, b = y + S, r = x + w;
    out.push(`<g data-part="tin-front"><path d="M${x} ${fy}H${r}V${b - 10}Q${r} ${b} ${r - 10} ${b}H${x + 10}Q${x} ${b} ${x} ${b - 10}Z" fill="#7A5A3C"/><path d="M${x + 1.5} ${fy + 2}H${r - 1.5}V${b - 10}Q${r - 1.5} ${b - 1.5} ${r - 10} ${b - 1.5}H${x + 10}Q${x + 1.5} ${b - 1.5} ${x + 1.5} ${b - 10}Z" fill="url(#gEnamel)"/>${box(x + 1.5, fy + 2, w - 3, 1.2, '#fff')}</g>`);
    fronts.forEach(([a, cw, nm, n]) => {
      const by = fy + front / 2 + 5;
      out.push(cw < 80 ? T(nm, a + cw / 2, by, 11, { a: 'middle', w: 700, c: '#4A372A' }) : T(nm, a + 6, by, 11.5, { w: 700, c: '#4A372A' }) + T(n || '비었어', a + 13 + textW(nm, 11.5 * f), by, 11, { w: 600, c: '#7A5A3C' }));
      hit(nm + ' 칸 앞판(넓히기, 제안)', a, fy, cw, front + 8, 'front', 1);
    });
  }

  function dialog() { // 지금 있는 "라벨 뽑기" 창 그대로
    const w = Math.min(312, W - 48), x = (W - w) / 2, h = 300, y = (H - h) / 2, lw = labelW('SUMMER', 15 * f);
    out.push(box(0, 0, W, H, '#000', 'opacity=".34"'), box(x, y, w, h, '#FFFBF3'), T('라벨 뽑기', x + 24, y + 40, 18, { w: 600 }), `<g transform="translate(${W / 2 - lw / 2} ${y + 84})">${labelPiece({ t: 'SUMMER', c: 'black' }, 15 * f)}</g>`,
      box(x + 24, y + 120, w - 48, 52, '#FAF4E9', `stroke="${GOLD}" stroke-width="1.5"`), T('SUMMER', x + 38, y + 152, 16), T('6 / 14 · 짧은 한 줄만 들어가.', x + 24, y + 190, 11, { c: INK2 }), T('테이프 색', x + 24, y + 226, 13, { w: 600 }));
    ['#262626', '#A8362B', '#21507C', '#2C6B4E', '#E3BE33'].forEach((q, i) => out.push(box(x + 110 + i * 26, y + 210, 30, 24, q, 'stroke="#FFFBF3"')));
    out.push(T('취소', x + w - 100, y + 274, 14, { a: 'middle', c: INK2 }), T('저장', x + w - 44, y + 274, 14, { a: 'middle', w: 700, c: GOLD }));
  }

  // ── 지금 앱의 화면(코드 치수로 옮긴 비교용)
  function drawOld() {
    const L = 20 + (W - 40) * .04, R = W - L, v = st.old, sub = { stash: 3, making: 2, aiming: 0, editText: 1, editPhoto: 0 }[v]; let y = G.rowY;
    const tile = (x, svg, s) => { out.push(`<g transform="translate(${x + 28} ${y + 28})">${svg}</g>`); if (s) out.push(box(x + 16, y + 60, 24, 2, GOLD, 'rx="1"')); };
    const add = x => out.push(icon('plus', x + 28, y + 22, 18, INK2), T('추가', x + 28, y + 44, 10, { a: 'middle', w: 600 }));
    if (v === 'stash') {
      out.push(T(st.n[0] + '조각', R, y + 14, 12, { a: 'end', w: 600, c: INK2 })); y += 32;
      if (!st.n[0]) out.push(T('아직 스티커 통이 비어 있어. 스티커 › 사진에서', L, y + 10, 11, { c: INK2 }), T("스티커를 고르고 '통에 넣기'를 누르면 여기 모여.", L, y + 28, 11, { c: INK2 }));
      else { many(PHOTOS, st.n[0]).slice(0, 5).forEach((p, i) => tile(L + i * 64, photoPiece(p, 44))); out.push(T('조각을 누르면 엽서 위로 집어 와.', L, y + 84, 11, { c: INK2 }), T('통에 있는 조각은 그대로 남아.', L, y + 102, 11, { c: INK2 })); }
      out.push(`<g opacity=".85">${T('비교 설명: 지금은 사진만 담을 수 있어', W / 2, y + 140, 11, { a: 'middle', w: 700, c: RED })}</g>`);
    } else {
      const lab = v === 'making' || v === 'editText';
      undo(y, R - 18); out.push(T(lab ? '1개' : '1장', R, y + 28, 12, { a: 'end', w: 600, c: INK2 }));
      if (v === 'editPhoto') actions([['복제'], ['통에 넣기'], ['삭제', RED]], L - 8, y + 2, 'old');
      y += 60;
      if (v === 'aiming') { out.push(T('엽서를 눌러 자리를 고르고,', L, y + 10, 11, { c: INK2 }), T('두 손가락으로 돌리거나 크기를 바꿔봐.', L, y + 28, 11, { c: INK2 })); actions([['취소'], ['원본 복원'], ['붙이기']], L - 8, y + 40, 'old'); }
      if (v === 'making') { out.push(`<g transform="translate(${L} ${y + 28})">${labelPiece({ t: 'SUMMER', c: 'black' }, 11)}</g>`); add(L + 90); }
      if (v === 'editText') { out.push(`<g transform="translate(${L + 8} ${y + 28})">${textPiece({ t: '안녕!', line: 'none' }, 13)}</g>`, box(L + 16, y + 60, 24, 2, GOLD)); add(L + 64); out.push(T('선택한 텍스트 스티커', L, y + 90, 13, { w: 600 })); actions([['수정'], ['삭제', RED]], L - 8, y + 104, 'old'); }
      if (v === 'editPhoto') {
        tile(L, photoPiece({ plain: 1, v: 1 }, 44), 1); add(L + 64); actions([['배경 제거'], ['뒤로'], ['앞으로']], L - 8, y + 78, 'old');
        EDGES.forEach((n, i) => out.push(`<g transform="translate(${L + 26 + i * 60} ${y + 158})">${photoPiece({ v: 1, plain: i === 0, paper: i === 3 ? 'torn' : '' }, 40)}</g>`, T(n, L + 26 + i * 60, y + 196, 10, { a: 'middle', w: 600 })));
      }
    }
    const ny = H - 52, nw = (W - 40) * .92 / 4, nx = (W - nw * 4) / 2; out.push(box(0, ny - 4, W, 56, '#F1E5D1'));
    ['사진', '텍스트', '라벨', '스티커 통'].forEach((t, i) => { const s = i === sub, a = nx + i * nw; out.push(`<path d="M${a + 4} ${ny + 7}L${a + nw - 5} ${ny + 5}L${a + nw - 3} ${ny + 38}L${a + 3} ${ny + 37}Z" fill="${s ? '#B99B74' : '#E6D8BE'}" stroke="#A98F6B" stroke-width=".7"/>`, T(t, a + nw / 2, ny + 26, 12.5, { a: 'middle', w: s ? 700 : 500 })); });
    if (v === 'making') dialog();
  }

  if (opt.guides && kind === 'new') {
    [[0, 112, '상단 112', '#444'], [G.cardY, c, '엽서 ' + c.toFixed(0), '#1F6FB2'], [G.rowY, 48, '동작 줄 48', '#2C6B4E'], [G.deskY, G.D, '작업대 ' + G.D.toFixed(0), '#B05A00'], [G.stashY, G.S, '스티커 통 ' + G.S, '#8A2F6B']]
      .forEach(([y0, h, t, col]) => out.push(box(0, y0, W, h, col, 'opacity=".13"'), `<path d="M0 ${y0}H${W}M0 ${y0 + h}H${W}" stroke="${col}"/>`, box(2, y0 + 2, t.length * 8 + 8, 15, col), `<text x="6" y="${y0 + 13}" font-size="10" font-weight="700" fill="#fff" font-family="${SANS}">${t}</text>`));
  }
  if (opt.touch && kind === 'new') hits.forEach(q => out.push(box(q.x + 1, q.y + 1, q.w - 2, q.h - 2, '#1F6FB2', `fill-opacity="${q.soft ? 0 : .14}" stroke="#1F6FB2"${q.soft ? ' stroke-dasharray="3 3"' : ''}`)));
  return { svg: `<svg class="screen" data-kind="${kind}" viewBox="0 0 ${W} ${H}" width="${W}" height="${H}" role="img" aria-label="${kind === 'new' ? '새 화면' : '지금 앱'} ${st.name}"><defs>${defs.join('')}</defs>${out.join('')}</svg>`, G, hits };
}
