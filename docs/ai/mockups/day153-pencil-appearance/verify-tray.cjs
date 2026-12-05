const fs=require('fs'),path=require('path'),{pathToFileURL}=require('url');
const {chromium}=require(process.env.RESEARCH_NODE_MODULES+'/playwright');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname;
async function main(){
 const browser=await chromium.launch({headless:true,executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe'});
 const context=await browser.newContext({viewport:{width:390,height:844},deviceScaleFactor:2});
 const page=await context.newPage(),checks=[],errors=[],external=[];
 const check=(name,pass,detail)=>{checks.push({name,pass:!!pass,detail});if(!pass)console.log('FAIL',name,JSON.stringify(detail));};
 page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()==='error')errors.push(m.text());});
 page.on('request',r=>{if(/^https?:/.test(r.url()))external.push(r.url());});
 const ready=()=>page.waitForFunction(()=>Array.from(document.images).every(i=>i.complete&&i.naturalWidth));
 const state=()=>page.evaluate(()=>({...trayStudy.state}));
 const tap=async id=>{await page.locator(`[data-tool=${id}]`).click();await page.waitForFunction(id=>Array.from(document.querySelectorAll('.slot')).every(b=>Math.abs(new DOMMatrix(getComputedStyle(b.querySelector('.tool')).transform).m42-(trayStudy.state.tool===b.dataset.tool?-17:0))<.01),id);};
 const geometry=()=>page.evaluate(()=>{const rect=e=>{const r=e.getBoundingClientRect();return {x:r.x,y:r.y,w:r.width,h:r.height}};return {card:rect(document.querySelector('.postcard')),tray:rect(document.querySelector('.tray')),front:rect(document.querySelector('.front')),slots:Array.from(document.querySelectorAll('.slot')).map(b=>({id:b.dataset.tool,...rect(b),art:rect(b.querySelector('.tool')),motion:getComputedStyle(b.querySelector('.tool')).transitionDuration}))};});
 const cropTray=async file=>{await page.locator('#tray-region').screenshot({path:path.join(root,file)});};
 try{
  await page.goto(pathToFileURL(path.join(root,'tray-comparison.html')).href);await ready();
  check('initial no selection',(await state()).tool===null&&await page.locator('.slot[aria-pressed=true]').count()===0);
  for(const width of [360,390,412]){
   await page.setViewportSize({width,height:844});await page.locator('#preview-width').selectOption(String(width));
   const g=await geometry();check('fixed geometry '+width,g.tray.h===148&&g.front.h===30&&g.slots.length===6&&g.slots.every(s=>s.w>=48&&s.h===148&&s.motion==='0.24s'),g);
   check('no horizontal overflow '+width,await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
   const original=g.card;await page.locator('[data-mode=temporary]').click();await ready();const after=await geometry();
   check('same postcard and tray on comparison '+width,JSON.stringify(original)===JSON.stringify(after.card)&&JSON.stringify(g.tray)===JSON.stringify(after.tray));
   await page.locator('[data-mode=product]').click();await ready();
  }
  await page.setViewportSize({width:390,height:844});await page.locator('#preview-width').selectOption('390');
  for(const mode of ['temporary','product']){
   await page.locator(`[data-mode=${mode}]`).click();await ready();await cropTray('tray-'+mode+'-rest.png');
   for(const id of ['pencil','colored']){
    const before=await geometry();await tap(id);const after=await geometry();const b=before.slots.find(s=>s.id===id),a=after.slots.find(s=>s.id===id);
    check(mode+' '+id+' rises 17 and single selection',Math.abs((a.art.y-after.tray.y)-(b.art.y-before.tray.y)+17)<.01&&await page.locator('.slot[aria-pressed=true]').count()===1,{beforeRelativeY:b.art.y-before.tray.y,afterRelativeY:a.art.y-after.tray.y});
    await cropTray('tray-'+mode+'-'+id+'.png');await tap(id);check(mode+' '+id+' second tap deselects',(await state()).tool===null);
   }
  }
  await page.locator('[data-mode=product]').click();await tap('colored');
  const colorSnapshots=[];
  for(const color of ['black','red','navy','sepia','green','white']){
   await page.locator(`[data-color=${color}]`).click();await ready();const src=await page.locator('[data-tool=colored] img').getAttribute('src');
   check('colored pencil '+color,(await state()).color===color&&src==='assets/c1-'+color+'.png');
   const name='tray-color-'+color+'.png';await cropTray(name);colorSnapshots.push(name);
  }
  await tap('pencil');check('graphite pencil disables color changes',await page.locator('#swatches button:disabled').count()===6);
  const color=(await state()).color;await page.locator('[data-mode=temporary]').click();check('mode preserves state',(await state()).tool==='pencil'&&(await state()).color===color);await page.locator('[data-mode=product]').click();
  await page.evaluate(()=>{for(let i=0;i<40;i++)document.querySelector(`[data-tool=${['pen','highlighter','dotted','pencil','colored','eraser'][i%6]}]`).click();});
  await page.waitForFunction(()=>Array.from(document.querySelectorAll('.slot')).every(b=>Math.abs(new DOMMatrix(getComputedStyle(b.querySelector('.tool')).transform).m42-(trayStudy.state.tool===b.dataset.tool?-17:0))<.01));
  check('rapid switching settles single selection',(await state()).tool==='pencil'&&await page.locator('.slot[aria-pressed=true]').count()===1);
  // The final rapid item is pencil. Keyboard access must also toggle the same slot.
  await page.locator('[data-tool=pencil]').focus();await page.keyboard.press('Enter');check('keyboard deselects',(await state()).tool===null);
  await page.keyboard.press('Space');check('keyboard selects',(await state()).tool==='pencil');await tap('pencil');
  for(const scale of ['1.5','2']){await page.locator('#font-scale').selectOption(scale);check('large labels no horizontal overflow '+scale,await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth&&Array.from(document.querySelectorAll('.names span')).every(s=>s.scrollWidth<=s.clientWidth)));}
  await page.locator('#font-scale').selectOption('1');await page.emulateMedia({reducedMotion:'reduce'});check('reduced motion no transition',await page.locator('.tool').first().evaluate(e=>getComputedStyle(e).transitionDuration==='0s'));
  await page.emulateMedia({reducedMotion:'no-preference'});await page.evaluate(()=>document.activeElement.blur());await ready();await page.locator('#frame').screenshot({path:path.join(root,'tray-mobile-390.png')});
  check('all images loaded',await page.evaluate(()=>Array.from(document.images).every(i=>i.complete&&i.naturalWidth>0)));
  check('no runtime or resource errors',errors.length===0,errors);check('no network requests',external.length===0,external);
  const cells=[];for(let row=0;row<3;row++)for(let col=0;col<2;col++){const mode=['temporary','product'][col],pose=['rest','pencil','colored'][row];const b=await sharp(path.join(root,`tray-${mode}-${pose}.png`)).resize({width:378}).toBuffer();cells.push({input:b,left:col*398+10,top:row*206+36});}
  const labels=Buffer.from(`<svg width="796" height="650"><g font-family="Malgun Gothic,sans-serif" fill="#493e32" font-size="15"><text x="10" y="23">기존 임시 외형</text><text x="408" y="23">P2 연필 · C1 색연필</text><text x="10" y="235">연필 선택</text><text x="408" y="235">연필 선택</text><text x="10" y="441">색연필 선택</text><text x="408" y="441">색연필 선택</text></g></svg>`);cells.push({input:labels,left:0,top:0});
  await sharp({create:{width:796,height:650,channels:4,background:'#f2ecdf'}}).composite(cells).png().toFile(path.join(root,'tray-states.png'));
  const cs=[];for(let i=0;i<6;i++){const b=await sharp(path.join(root,colorSnapshots[i])).resize({width:378}).toBuffer();cs.push({input:b,left:(i%2)*398+10,top:Math.floor(i/2)*206+30});}
  cs.push({input:Buffer.from(`<svg width="796" height="650"><g font-family="Malgun Gothic,sans-serif" font-size="14" fill="#493e32">${['검정','빨강','남색','갈색','초록','흰색'].map((t,i)=>`<text x="${(i%2)*398+10}" y="${Math.floor(i/2)*206+20}">${t}</text>`).join('')}</g></svg>`),left:0,top:0});
  await sharp({create:{width:796,height:650,channels:4,background:'#f2ecdf'}}).composite(cs).png().toFile(path.join(root,'tray-six-colors.png'));
 }finally{await browser.close();}
 const pass=checks.every(c=>c.pass);fs.writeFileSync(path.join(root,'tray-verification.json'),JSON.stringify({pass,environment:'Headless desktop Chrome, file URL, no server. Browser px simulation only; no Android device/TalkBack verification.',checks,errors,external},null,2)+'\n');
 console.log(JSON.stringify({pass,checks:checks.length,errors:errors.length}));if(!pass)process.exitCode=1;
}
main().catch(e=>{console.error(e);process.exitCode=1;});
