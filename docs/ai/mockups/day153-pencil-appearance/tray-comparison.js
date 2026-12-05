(() => {
 const tools=[['pen','펜',112,39/640],['highlighter','형광펜',98,104/560],['dotted','점선',112,45/640],['pencil','연필',112,35/640],['colored','색연필',112,49/640],['eraser','지우개',63,138/360]];
 const colors={black:['검정','#252525'],red:['빨강','#B33A32'],navy:['남색','#30415F'],sepia:['갈색','#704E38'],green:['초록','#365C4A'],white:['흰색','#FFFFFF']};
 const state={mode:'product',tool:null,color:'black'};
 const slots=document.querySelector('#slots'),swatches=document.querySelector('#swatches');
 for(const [id,name,height]of tools){const b=document.createElement('button');b.className='slot';b.dataset.tool=id;b.type='button';b.setAttribute('aria-label',name);b.setAttribute('aria-pressed','false');b.innerHTML=`<span class="tool" style="--height:${height}px"><img alt=""></span>`;b.addEventListener('click',()=>{state.tool=state.tool===id?null:id;updateSelection();});slots.append(b);}
 for(const [id,[name,hex]]of Object.entries(colors)){const b=document.createElement('button');b.type='button';b.dataset.color=id;b.setAttribute('aria-label',name);b.style.setProperty('--color',hex);b.innerHTML='<i aria-hidden="true"></i>';b.onclick=()=>{state.color=id;renderArt();updateSelection();};swatches.append(b);}
 function temporary(colored){
  const canvas=document.createElement('canvas'),s=4,w=8,h=112;canvas.width=w*s;canvas.height=h*s;const ctx=canvas.getContext('2d');ctx.scale(s,s);
  const cone=h*.15,tip=h*.055,ink=colored?colors[state.color][1]:'#3B3F45';
  ctx.fillStyle='#DDBF94';ctx.beginPath();ctx.moveTo(w/2,0);ctx.lineTo(w,cone);ctx.lineTo(0,cone);ctx.closePath();ctx.fill();
  ctx.fillStyle=ink;ctx.beginPath();ctx.moveTo(w/2,0);ctx.lineTo(w/2+w/2*tip/cone,tip);ctx.lineTo(w/2-w/2*tip/cone,tip);ctx.closePath();ctx.fill();
  if(colored){ctx.fillStyle='#E9E1D2';ctx.fillRect(0,cone,w,h-cone);ctx.fillStyle='#D5CBB8';ctx.fillRect(w*.7,cone,w*.3,h-cone);ctx.fillStyle=ink;ctx.fillRect(0,cone+h*.03,w,h*.07);ctx.strokeStyle='#473A2833';ctx.lineWidth=.6;ctx.strokeRect(0,cone+h*.03,w,h*.07);}
  else{ctx.fillStyle='#C9A26E';ctx.fillRect(0,cone,w,h-cone);ctx.fillStyle='#D9B98A';ctx.fillRect(w*.33,cone,w*.34,h-cone);ctx.fillStyle='#B48C5A';ctx.fillRect(0,cone,w*.18,h-cone);}
  return canvas;
 }
 function renderArt(){
  for(const [id,,height,ratio]of tools){const e=slots.querySelector(`[data-tool=${id}] .tool`),isPencil=id==='pencil'||id==='colored';e.style.setProperty('--width',(state.mode==='temporary'&&isPencil?8:height*ratio)+'px');
   if(state.mode==='temporary'&&isPencil)e.replaceChildren(temporary(id==='colored'));
   else{const img=document.createElement('img');img.alt='';img.src=id==='pencil'?'assets/p2.webp':id==='colored'?`assets/c1-${state.color}.png`:id==='eraser'?'../day151-doodle-stationery/assets/b_eraser.webp':`tray-assets/${id}-${state.color}.png`;e.replaceChildren(img);}
  }
 }
 function updateSelection(){
  for(const b of slots.children){const selected=b.dataset.tool===state.tool;b.setAttribute('aria-pressed',String(selected));b.setAttribute('aria-description',selected?'집어 듦':'내려놓음');}
  document.querySelectorAll('.names span').forEach((s,i)=>s.classList.toggle('active',tools[i][0]===state.tool));
  for(const b of swatches.children){b.disabled=state.tool==='pencil';b.setAttribute('aria-pressed',String(b.dataset.color===state.color));}
  document.querySelector('#ink-note').textContent=state.tool==='pencil'?'연필은 흑연색 고정':'기존 6색';
  document.querySelector('#selection').textContent=state.tool?tools.find(t=>t[0]===state.tool)[1]+' 집어 듦 · 다시 누르면 내려놓아':'선택 없음';
 }
 document.querySelectorAll('[data-mode]').forEach(b=>b.onclick=()=>{state.mode=b.dataset.mode;document.querySelectorAll('[data-mode]').forEach(v=>v.setAttribute('aria-pressed',String(v===b)));renderArt();});
 document.querySelector('#preview-width').onchange=e=>document.querySelector('#frame').style.width=e.target.value+'px';
 document.querySelector('#font-scale').onchange=e=>document.querySelector('#frame').style.setProperty('--font-scale',e.target.value);
 renderArt();updateSelection();window.trayStudy={state,tools,colors};
})();
