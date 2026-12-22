// Raster layers are sized independently of the existing screen layout.
const materialAssets = {
  back: { file: 'tin-back.png', width: 2014, height: 367 },
  front: { file: 'tin-front.png', width: 2014, height: 179 },
  divider: { file: 'tin-divider.png', width: 76, height: 2102 }
};

function materialSlice(asset, x, y, w, h, sx, sy, sw, sh) {
  return `<svg x="${x}" y="${y}" width="${w}" height="${h}" viewBox="${sx} ${sy} ${sw} ${sh}" preserveAspectRatio="none" overflow="hidden"><image href="assets/${asset.file}" width="${asset.width}" height="${asset.height}" preserveAspectRatio="none"/></svg>`;
}

// Keep the rim and side walls at fixed displayed widths while the inner floor expands.
function tinPanel(asset, x, y, w, h, sourceTop, targetTop) {
  const sourceX = [0, 60, asset.width - 60, asset.width];
  const targetX = [x, x + 8, x + w - 8, x + w];
  const sourceY = [0, sourceTop, asset.height];
  const targetY = [y, y + targetTop, y + h];
  let result = '';
  for (let row = 0; row < 2; row++) {
    for (let col = 0; col < 3; col++) {
      result += materialSlice(asset, targetX[col], targetY[row], targetX[col + 1] - targetX[col], targetY[row + 1] - targetY[row], sourceX[col], sourceY[row], sourceX[col + 1] - sourceX[col], sourceY[row + 1] - sourceY[row]);
    }
  }
  return result;
}

function corkStrip(file, x, y, w, h) {
  // Clip a fixed-size, isotropic raster instead of stretching its cork granules.
  return `<svg x="${x}" y="${y}" width="${w}" height="${h}" overflow="hidden"><image href="assets/${file}" width="344" height="344"/></svg>`;
}

function materialDesk(g) {
  const x = g.deskX, y = g.deskY, w = g.deskW, h = g.D;
  return `<g data-part="desk"><rect x="${x + 2}" y="${y + 4}" width="${w}" height="${h}" fill="#4B3218" opacity=".3" filter="url(#fSoft)"/>${corkStrip('cork-top.png', x, y, w, h - 5)}${corkStrip('cork-edge.png', x, y + h - 5, w, 5)}<path d="M${x} ${y + .7}H${x + w}" stroke="#F3DBB4" stroke-opacity=".75" stroke-width="1.2"/><path d="M${x} ${y + h - 5}H${x + w}" stroke="#8A603C" stroke-opacity=".7" stroke-width=".7"/></g>`;
}

function materialDivider(x, y, height) {
  const a = materialAssets.divider, end = 42, cap = 2;
  const body = materialSlice(a, x, y, 5, cap, 0, 0, a.width, end)
    + materialSlice(a, x, y + cap, 5, height - 2 * cap, 0, end, a.width, a.height - 2 * end)
    + materialSlice(a, x, y + height - cap, 5, cap, 0, a.height - end, a.width, end);
  return `<g data-part="tin-divider"><rect x="${x + 5}" y="${y + 2}" width="3" height="${height - 2}" fill="#4B3218" opacity=".20" filter="url(#fTight)"/>${body}</g>`;
}

function applyMaterials(screen, scenario) {
  const g = screen.G, x = g.stashX, y = g.stashY, w = g.stashW, height = g.S;
  const front = height === 128 ? 30 : 24, fy = y + height - front;
  const back = `<g data-part="tin-back"><rect x="${x + 1}" y="${y + 5}" width="${w}" height="${height - 2}" rx="11" fill="#4B3218" opacity=".36" filter="url(#fSoft)"/>${tinPanel(materialAssets.back, x, y, w, height - front + 1, 43, 8)}</g>`;
  const face = `<g data-part="tin-front">${tinPanel(materialAssets.front, x, fy, w, front, 31, 5)}</g>`;
  const inner = w - 2 * 8 - 2 * 5, wide = STATES[scenario].wide;
  let nextX = x + 8;
  const dividers = [];
  for (let i = 0; i < 2; i++) {
    const cell = wide == null ? inner / 3 : i === wide ? inner - 128 : 64;
    nextX += cell;
    dividers.push(materialDivider(nextX, y + 6, height - front - 6));
    nextX += 5;
  }

  // These four original groups contain only primitive drawing elements. Swap
  // their artwork in place so pieces, captions, hit regions and order stay intact.
  const replacements = {
    desk: [materialDesk(g)], 'tin-back': [back], 'tin-divider': dividers, 'tin-front': [face]
  };
  const svg = screen.svg.replace(/<g data-part="(desk|tin-back|tin-divider|tin-front)"[^>]*>[\s\S]*?<\/g>/g, (original, part) => {
    const replacement = replacements[part].shift();
    if (!replacement) throw new Error(`Unexpected ${part} layer`);
    return replacement;
  });
  if (Object.values(replacements).some(parts => parts.length)) throw new Error('Missing material layer');
  return {...screen, svg};
}
