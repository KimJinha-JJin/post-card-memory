/* 152일차 물성 목업 헤드리스 검증. 연구 폴더만 쓴다(검증 JSON·PNG).
 * 실행: node verify-pencil.cjs  (PLAYWRIGHT_DIR 미지정 시 전역 npm playwright 사용) */
const path = require('path'), fs = require('fs');
const pw = require(process.env.PLAYWRIGHT_DIR || path.join(process.env.APPDATA || '', 'npm/node_modules/playwright'));
const root = __dirname, url = 'file:///' + path.join(root, 'index.html').replace(/\\/g, '/');
const result = { created: new Date().toISOString().slice(0, 10), browser: 'headless Chromium (Playwright)', note: '브라우저 측정값. Android 성능·렌더 일치의 근거가 아님.', checks: {} };

async function open(browser, opts) {
  const page = await browser.newPage(opts);
  const errors = [];
  page.on('pageerror', e => errors.push(String(e)));
  page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
  await page.goto(url); await page.waitForFunction(() => window.__lastRender);
  return { page, errors };
}
const lumaAt = (page, rects) => page.evaluate(rects => {
  const v = document.querySelector('#stage canvas'), ctx = v.getContext('2d'), N = v.width;
  return rects.map(([x0, y0, x1, y1]) => { const d = ctx.getImageData(Math.round(x0 * N), Math.round(y0 * N), Math.round((x1 - x0) * N), Math.round((y1 - y0) * N)).data; let s = 0; for (let i = 0; i < d.length; i += 4) s += .2126 * d[i] + .7152 * d[i + 1] + .0722 * d[i + 2]; return +(s / (d.length / 4)).toFixed(1); });
}, rects);

(async () => {
  const browser = await pw.chromium.launch();

  // 1) 재현성·기록 (데스크톱 단일 보기)
  {
    const { page, errors } = await open(browser, { viewport: { width: 1280, height: 1200 } });
    await page.evaluate(() => __pencilStudy.set('view', 'single'));
    const r = {};
    for (const tool of ['pencil', 'color']) {
      await page.evaluate(t => { __pencilStudy.set('tool', t); __pencilStudy.set('variant', 'D'); }, tool);
      const h0 = await page.evaluate(() => __pencilStudy.hash());
      const again = await page.evaluate(() => { __pencilStudy.renderAll(); return __pencilStudy.hash(); });
      const variantRoundTrip = await page.evaluate(() => { __pencilStudy.set('variant', 'A'); __pencilStudy.set('variant', 'B'); __pencilStudy.set('variant', 'D'); return __pencilStudy.hash(); });
      const zoomRoundTrip = await page.evaluate(() => { __pencilStudy.set('zoom', 4); __pencilStudy.set('zoom', 1); return __pencilStudy.hash(); });
      const reload = await page.evaluate(() => { __pencilStudy.loadSample('basic'); return __pencilStudy.hash(); });
      r[tool] = { first: h0, rerender: again === h0, variantSwitchBack: variantRoundTrip === h0, zoomBack: zoomRoundTrip === h0, sampleReload: reload === h0 };
    }
    // 다른 획이 추가돼도 기존 획 픽셀이 변하지 않는지(시드가 순서가 아니라 id에서 옴)
    r.independentOfOtherStrokes = await page.evaluate(() => {
      const S = __pencilStudy, base = S.makeSample('basic').filter(s => s.id === 'basic-circle');
      S.setStrokes(base); const v = document.querySelector('#stage canvas'), N = v.width, ctx = v.getContext('2d');
      const crop = () => Array.from(ctx.getImageData(Math.round(N * .7), 0, Math.round(N * .3), Math.round(N * .3)).data).join(',');
      const a = crop();
      S.setStrokes(base.concat([{ id: 'far', tool: 'pencil', color: '#252525', width: 'thick', points: [{ x: .1, y: .9 }, { x: .4, y: .95 }] }]));
      return a === crop();
    });
    // 되돌리기·다시 하기
    r.undoRedo = await page.evaluate(() => {
      const S = __pencilStudy; S.loadSample('basic'); const h0 = S.hash();
      S.setStrokes(S.strokes.concat([{ id: 'extra', tool: 'pencil', color: '#252525', width: 'medium', points: [{ x: .2, y: .2 }, { x: .8, y: .8 }] }]));
      const h1 = S.hash(); S.undo(); const u = S.hash(); S.redo(); const re = S.hash(); S.clearAll(); const c = S.strokes.length; S.undo(); const back = S.hash();
      return { undoRestores: u === h0, redoRestores: re === h1, clearEmpties: c === 0, undoClear: back === h1 };
    });
    // 실제 포인터 입력으로 그리기 + 스크롤 충돌
    r.pointerDraw = await (async () => {
      await page.evaluate(() => __pencilStudy.set('tool', 'pencil'));
      const box = await page.locator('#stage canvas').boundingBox(), before = await page.evaluate(() => [__pencilStudy.strokes.length, scrollY]);
      await page.mouse.move(box.x + 40, box.y + 40); await page.mouse.down();
      for (let i = 1; i <= 30; i++) await page.mouse.move(box.x + 40 + i * 8, box.y + 40 + i * 6);
      await page.mouse.up();
      const after = await page.evaluate(() => [__pencilStudy.strokes.length, scrollY, __pencilStudy.strokes.at(-1).points.length]);
      return { strokeAdded: after[0] === before[0] + 1, points: after[2], pageScrolled: after[1] !== before[1] };
    })();
    r.consoleErrors = errors;
    result.checks.reproducibility = r;
    await page.close();
  }

  // 2) 빠른 획·느린 획 밀도, 덧긋기 농도, 흰색
  {
    const { page, errors } = await open(browser, { viewport: { width: 1280, height: 1200 } });
    await page.evaluate(() => __pencilStudy.set('view', 'single'));
    const speed = {};
    for (const tool of ['pencil', 'color']) for (const v of ['A', 'B', 'C', 'D']) {
      speed[tool + v] = await page.evaluate(([tool, v]) => {
        const S = __pencilStudy; S.set('tool', tool); S.set('variant', v);
        const mk = (id, step, y) => { const pts = []; for (let x = .1; x <= .9 + 1e-9; x += step) pts.push({ x, y: y + Math.sin(x * 12) * .02 }); return { id, tool, color: '#B33A32', width: 'medium', points: pts }; };
        S.setStrokes([mk('fast', .03, .3), mk('slow', .002, .6)]);
        const st = S.stats(); const f = st[v + ':fast'], s = st[v + ':slow'];
        return { fastMean: +f.meanAlpha.toFixed(3), slowMean: +s.meanAlpha.toFixed(3), diffPct: +(Math.abs(f.meanAlpha - s.meanAlpha) / s.meanAlpha * 100).toFixed(1), fastVoid: +f.voidRatio.toFixed(3), slowVoid: +s.voidRatio.toFixed(3) };
      }, [tool, v]);
    }
    result.checks.fastVsSlow = speed;

    const ladder = {};
    for (const tool of ['pencil', 'color']) for (const v of ['A', 'D']) {
      await page.evaluate(([t, v]) => { const S = __pencilStudy; S.set('tool', t); S.set('variant', v); S.loadSample('basic'); }, [tool, v]);
      ladder[tool + v] = await lumaAt(page, [0, 1, 2, 3].map(b => [.76, .4 + b * .045 - .004, .9, .4 + b * .045 + .004]));
    }
    result.checks.overlapLadderLuma = { note: '1·2·3·4번 덧그은 막대의 평균 밝기(낮을수록 진함)', values: ladder };

    const white = {};
    for (const v of ['A', 'D']) {
      white[v] = await page.evaluate(async v => {
        const S = __pencilStudy; S.set('tool', 'color'); S.set('variant', v);
        const all = S.makeSample('white'), noWhite = all.filter(s => !s.id.includes('-w'));
        const cv = document.querySelector('#stage canvas'), ctx = cv.getContext('2d'), N = cv.width;
        const luma = (x0, y0, x1, y1) => { const d = ctx.getImageData(Math.round(x0 * N), Math.round(y0 * N), Math.round((x1 - x0) * N), Math.round((y1 - y0) * N)).data; let s = 0; for (let i = 0; i < d.length; i += 4) s += .2126 * d[i] + .7152 * d[i + 1] + .0722 * d[i + 2]; return s / (d.length / 4); };
        const regions = { ivoryFill: [.1, .72, .4, .92], overBrownFill: [.66, .74, .86, .88], overNavyLine: [.08, .17, .22, .195] };
        const out = {};
        for (const paper of ['ivory', 'dark']) {
          S.set('paper', paper);
          S.setStrokes(noWhite); const before = Object.fromEntries(Object.entries(regions).map(([k, r]) => [k, luma(...r)]));
          S.setStrokes(all); const after = Object.fromEntries(Object.entries(regions).map(([k, r]) => [k, luma(...r)]));
          out[paper] = Object.fromEntries(Object.keys(regions).map(k => [k, +(after[k] - before[k]).toFixed(1)]));
        }
        S.set('paper', 'ivory');
        return out;
      }, v);
    }
    result.checks.whiteLumaGain = { note: '흰색 획을 넣기 전후 평균 밝기 증가량(0~255). 클수록 잘 보임', values: white };
    result.checks.measureErrors = errors;
    await page.close();
  }

  // 3) 모바일 폭·성능 (dpr 3)
  {
    const layout = {};
    for (const width of [360, 390, 412]) {
      const { page, errors } = await open(browser, { viewport: { width, height: 800 }, deviceScaleFactor: 3, isMobile: true, hasTouch: true });
      layout[width] = await page.evaluate(() => ({ overflowX: document.documentElement.scrollWidth > innerWidth, canvasCss: Math.round(document.querySelector('#stage canvas').getBoundingClientRect().width), canvasPx: document.querySelector('#stage canvas').width, view: __pencilStudy.state.view, variantButtonsMinH: Math.min(...[...document.querySelectorAll('#variant-seg button')].map(b => Math.round(b.getBoundingClientRect().height))), fullRenderMs: Math.round(window.__lastRender[0].strokes) }));
      layout[width].consoleErrors = errors;
      if (width === 390) {
        await page.screenshot({ path: path.join(root, 'mobile-390.png') });
        const perf = {};
        for (const tool of ['pencil', 'color']) for (const v of ['A', 'B', 'C', 'D']) {
          perf[tool + v] = await page.evaluate(([tool, v]) => {
            const S = __pencilStudy; S.set('tool', tool);
            const pts = []; for (let i = 0; i <= 900; i++) { const t = i / 900 * Math.PI * 14, rr = .05 + .38 * i / 900; pts.push({ x: .5 + Math.cos(t) * rr, y: .5 + Math.sin(t) * rr }); }
            const s = { id: 'long-spiral', tool, color: '#30415F', width: 'medium', points: pts };
            const ms = []; for (let k = 0; k < 3; k++) { s._poly = null; ms.push(S.timeStroke(s, v)); }
            return { logicalLength: Math.round(s._poly.at(-1).s), ms: Math.round(Math.min(...ms)) };
          }, [tool, v]);
        }
        perf.stampVsGrid = await page.evaluate(() => { const S = __pencilStudy, o = {}; S.set('tool', 'pencil'); S.set('variant', 'D'); S.loadSample('basic'); for (const p of ['grid', 'stamp']) { S.set('placement', p); o[p] = Math.round(window.__lastRender[0].strokes); } S.set('placement', 'grid'); return o; });
        result.checks.performance390dpr3 = { note: '한 획(나선) 렌더 ms, 최솟값 3회. 기본 견본 전체 렌더는 layout.fullRenderMs. PC 헤드리스 기준', values: perf };
      }
      await page.close();
    }
    result.checks.mobileLayout = layout;
  }

  // 4) 비교 화면 캡처(넷 나란히)
  {
    const { page } = await open(browser, { viewport: { width: 1280, height: 1300 } });
    await page.evaluate(() => __pencilStudy.set('view', 'grid'));
    await page.evaluate(() => { __pencilStudy.set('tool', 'pencil'); __pencilStudy.loadSample('basic'); });
    await page.locator('#stage').screenshot({ path: path.join(root, 'compare-pencil.png') });
    await page.evaluate(() => __pencilStudy.set('tool', 'color'));
    await page.locator('#stage').screenshot({ path: path.join(root, 'compare-color.png') });
    await page.evaluate(() => __pencilStudy.loadSample('white'));
    await page.locator('#stage').screenshot({ path: path.join(root, 'compare-white-ivory.png') });
    await page.evaluate(() => __pencilStudy.set('paper', 'dark'));
    await page.locator('#stage').screenshot({ path: path.join(root, 'compare-white-dark.png') });
    await page.close();
  }

  await browser.close();
  fs.writeFileSync(path.join(root, 'pencil-verification.json'), JSON.stringify(result, null, 2) + '\n');
  console.log(JSON.stringify(result, null, 1));
})().catch(e => { console.error(e); process.exitCode = 1; });
