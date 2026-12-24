// 확정 D안의 기울기·배율·바닥 그림자를 그대로 구워 앱용 PNG 3장을 만든다.
// 실행: node bake-tools.cjs <임시 폴더> <chrome 실행 파일>. 그림자가 잘리지 않게 100 상자 둘레에 10씩 여백을 둔다(앱에서 1.2배로 그린다).
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const [tmp, chrome] = process.argv.slice(2), here = __dirname, out = path.join(here, '../../../../app/src/main/res/drawable-nodpi');
const { VARIANTS, STYLE_DEFS, toolSlots } = new Function(fs.readFileSync(path.join(here, 'style.js'), 'utf8') + ';return { VARIANTS, STYLE_DEFS, toolSlots };')();
const slots = toolSlots(VARIANTS.D, 0);
for (const key of Object.keys(slots)) {
  const art = slots[key]().replace(/href="([^"]+)"/, (_, f) => `href="data:image/png;base64,${fs.readFileSync(path.join(here, f)).toString('base64')}"`);
  const page = path.join(tmp, `tool-${key}.html`);
  fs.writeFileSync(page, `<body style="margin:0"><svg xmlns="http://www.w3.org/2000/svg" style="display:block" width="512" height="512" viewBox="-10 -10 120 120"><defs>${STYLE_DEFS}</defs>${art}</svg>`);
  execFileSync(chrome, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--default-background-color=00000000', '--user-data-dir=' + path.join(tmp, 'cp'), '--window-size=512,512', '--screenshot=' + path.join(out, `sticker_workspace_${key}.png`), 'file:///' + page.replace(/\\/g, '/')], { stdio: 'ignore' });
}
