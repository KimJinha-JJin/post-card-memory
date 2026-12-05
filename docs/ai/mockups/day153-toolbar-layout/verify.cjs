const fs=require('fs'),path=require('path'),{pathToFileURL}=require('url');
const {chromium}=require(process.env.RESEARCH_NODE_MODULES+'/playwright');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname;
async function main(){
 const browser=await chromium.launch({headless:true,executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe'});
 const context=await browser.newContext({viewport:{width:390,height:1300},deviceScaleFactor:2});
 const page=await context.newPage(),checks=[],errors=[],external=[],measurements=[];
 const check=(name,pass,detail)=>{checks.push({name,pass:!!pass,detail});if(!pass)console.log('FAIL',name,JSON.stringify(detail));};
 page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()==='error')errors.push(m.text());});page.on('request',r=>{if(/^https?:/.test(r.url()))external.push(r.url());});
 const ready=()=>page.waitForFunction(()=>window.toolbarStudy&&Array.from(document.images).every(i=>i.complete&&i.naturalWidth>0));
 const tab=async id=>{await page.locator('#tab-'+id).click();await ready();};
 const measure=()=>page.evaluate(()=>toolbarStudy.measure());
 try{
  await page.goto(pathToFileURL(path.join(root,'index.html')).href);await ready();
  check('initial photo and no doodle tool',await page.evaluate(()=>toolbarStudy.state.active==='photo'&&toolbarStudy.state.tool===null));
  for(const width of [360,390,412]){
   await page.setViewportSize({width,height:1300});await page.locator('#width').selectOption(String(width));
   for(const variant of ['baseline','woven','rail'])for(const presentation of ['icons','text']){
    await page.locator(`button[data-variant=${variant}]`).click();await page.locator('#presentation').selectOption(presentation);await ready();
    const sizes=[];
    for(const id of ['photo','background','text','sticker','tape','stamp','doodle']){
     await tab(id);const m=await measure();sizes.push(m.card.width);if(id==='photo'||id==='doodle')measurements.push(m);
     check(`${width}/${variant}/${presentation}/${id} panel and single selected tab`,await page.locator('[role=tab][aria-selected=true]').count()===1&&await page.locator('#tab-'+id).getAttribute('aria-selected')==='true'&&await page.locator('#panel').getAttribute('aria-labelledby')==='tab-'+id);
    }
    const g=await page.evaluate(()=>({overflow:document.documentElement.scrollWidth>innerWidth,nav:Array.from(document.querySelectorAll('[role=tab]')).map(b=>({width:b.getBoundingClientRect().width,height:b.getBoundingClientRect().height})),tray:document.querySelector('.tray').getBoundingClientRect().height,source:document.querySelector('[data-tool=colored] img').getAttribute('src'),pencil:document.querySelector('[data-tool=pencil] img').getAttribute('src')}));
    check(`${width}/${variant}/${presentation} layout`,!g.overflow&&g.tray===148&&new Set(sizes).size===1&&g.source.includes('c1-')&&g.pencil.endsWith('p2.webp')&&(variant==='baseline'||g.nav.every(b=>b.width>=47.99&&b.height>=48)),g);
   }
  }
  await page.setViewportSize({width:390,height:1300});await page.locator('#width').selectOption('390');await page.locator('#presentation').selectOption('icons');await page.locator('button[data-variant=woven]').click();
  await tab('doodle');await page.locator('[data-tool=colored]').click();
  for(const color of ['black','red','navy','sepia','green','white']){await page.locator('[data-color='+color+']').click();await ready();check('six-color C1 '+color,await page.locator('[data-tool=colored] img').getAttribute('src')==='../day153-pencil-appearance/assets/c1-'+color+'.png');}
  const art=await page.locator('[data-tool=colored] .tool').elementHandle();await page.locator('[data-tool=colored]').click();await page.waitForFunction(()=>Math.abs(new DOMMatrix(getComputedStyle(document.querySelector('[data-tool=colored] .tool')).transform).m42)<.01);await page.locator('[data-tool=colored]').click();await page.waitForFunction(()=>Math.abs(new DOMMatrix(getComputedStyle(document.querySelector('[data-tool=colored] .tool')).transform).m42+17)<.01);
  check('tool node retained and 17px lift',await page.evaluate(e=>e===document.querySelector('[data-tool=colored] .tool'),art));
  await tab('photo');await tab('doodle');check('tab round trip retains tool and ink',await page.evaluate(()=>toolbarStudy.state.tool==='colored'&&toolbarStudy.state.color==='white'));
  await tab('stamp');await page.getByRole('button',{name:'도장 조준',exact:true}).click();check('aim starts',await page.evaluate(()=>toolbarStudy.state.aim==='stamp'));await tab('photo');check('leaving cancels aim',await page.evaluate(()=>toolbarStudy.state.aim===null&&document.querySelector('#aim-marker').hidden));
  await page.locator('#tab-photo').focus();await page.keyboard.press('ArrowRight');check('arrow selects next tab',await page.locator('#tab-background').getAttribute('aria-selected')==='true'&&await page.locator('#tab-background').evaluate(e=>e===document.activeElement));await page.keyboard.press('End');check('End selects doodle',await page.locator('#tab-doodle').getAttribute('aria-selected')==='true');await page.keyboard.press('Home');check('Home selects photo',await page.locator('#tab-photo').getAttribute('aria-selected')==='true');
  for(const width of [360,390,412]){
   await page.setViewportSize({width,height:1300});await page.locator('#width').selectOption(String(width));
   for(const font of ['1.5','2'])for(const variant of ['baseline','woven','rail'])for(const presentation of ['icons','text']){
    await page.locator('#font').selectOption(font);await page.locator('button[data-variant='+variant+']').click();await page.locator('#presentation').selectOption(presentation);await tab('doodle');
    const g=await page.evaluate(()=>({overflow:document.documentElement.scrollWidth>innerWidth,labels:Array.from(document.querySelectorAll('.nav-label')).map(e=>({text:e.textContent,w:e.clientWidth,sw:e.scrollWidth,h:e.clientHeight,sh:e.scrollHeight})),m:toolbarStudy.measure()}));
    check(`font ${width}/${font}/${variant}/${presentation} names visible`,!g.overflow&&g.labels.every(l=>l.sw<=l.w+1&&l.sh<=l.h+1),g);
   }
  }
  await page.locator('#height').selectOption('740');check('short viewport exposes scroll instead of shrinking postcard',await page.evaluate(()=>{const m=toolbarStudy.measure();return m.workspaceScrollable&&m.card.width===m.card.height;}));
  await page.locator('#height').selectOption('844');await page.locator('#font').selectOption('1');await page.emulateMedia({reducedMotion:'reduce'});await tab('doodle');check('reduced motion',await page.locator('.tool').first().evaluate(e=>getComputedStyle(e).transitionDuration==='0s')&&await page.locator('.tag').first().evaluate(e=>getComputedStyle(e).transitionDuration==='0s'));await page.emulateMedia({reducedMotion:'no-preference'});
  await page.setViewportSize({width:390,height:1300});await page.locator('#width').selectOption('390');
  for(const presentation of ['icons','text'])for(const variant of ['baseline','woven','rail'])for(const id of ['photo','doodle']){
   await page.locator('button[data-variant='+variant+']').click();await page.locator('#presentation').selectOption(presentation);await tab(id);if(id==='doodle'){await page.locator('[data-color=red]').click();await ready();}
   await page.evaluate(()=>{document.activeElement.blur();document.querySelector('.workspace').scrollTop=0;});await page.locator('#phone').screenshot({path:path.join(root,`${variant}-${presentation}-${id}-390.png`)});
  }
  for(const variant of ['baseline','woven','rail']){
   await page.locator('button[data-variant='+variant+']').click();await page.locator('#presentation').selectOption('icons');await page.setViewportSize({width:360,height:1300});await page.locator('#width').selectOption('360');await page.locator('#height').selectOption('740');await page.locator('#font').selectOption('2');await tab('doodle');await page.evaluate(()=>document.activeElement.blur());await page.locator('#phone').screenshot({path:path.join(root,`${variant}-large-font-360.png`)});
  }
  check('no runtime/resource errors',errors.length===0,errors);check('local files only',external.length===0,external);
  for(const presentation of ['icons','text']){
   const layers=[];for(let i=0;i<3;i++){const variant=['baseline','woven','rail'][i];layers.push({input:await sharp(path.join(root,`${variant}-${presentation}-doodle-390.png`)).resize({width:300}).toBuffer(),left:i*320+10,top:38});}
   layers.push({input:Buffer.from(`<svg width="960" height="720"><g font-family="Malgun Gothic,sans-serif" font-size="17" fill="#493f32"><text x="10" y="25">기준안 · 하단</text><text x="330" y="25">D · 직조 라벨</text><text x="650" y="25">E · 주문서 집게</text></g></svg>`),left:0,top:0});
   await sharp({create:{width:960,height:720,channels:4,background:'#e9e3d7'}}).composite(layers).png().toFile(path.join(root,'comparison-'+presentation+'.png'));
  }
 }finally{await browser.close();}
 const pass=checks.every(c=>c.pass);fs.writeFileSync(path.join(root,'verification.json'),JSON.stringify({pass,environment:'Desktop headless Chrome, file URLs, no server. Browser px model, not Android dp or actual TalkBack.',checks,errors,external},null,2)+'\n');fs.writeFileSync(path.join(root,'measurements.json'),JSON.stringify(measurements,null,2)+'\n');console.log(JSON.stringify({pass,checks:checks.length,errors:errors.length,measurements:measurements.length}));if(!pass)process.exitCode=1;
}
main().catch(e=>{console.error(e);process.exitCode=1;});
