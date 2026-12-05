(() => {
 const tabs=[['photo','사진'],['background','배경'],['text','글귀'],['sticker','스티커'],['tape','테이프'],['stamp','도장'],['doodle','낙서']];
 const colors={black:['검정','#252525'],red:['빨강','#B33A32'],navy:['남색','#30415F'],sepia:['갈색','#704E38'],green:['초록','#365C4A'],white:['흰색','#FFFFFF']};
 const tools=[['pen','펜',112,39/640],['highlighter','형광펜',98,104/560],['dotted','점선',112,45/640],['pencil','연필',112,35/640],['colored','색연필',112,49/640],['eraser','지우개',63,138/360]];
 const state={variant:'baseline',presentation:'icons',active:'photo',tool:null,color:'black',width:1,font:1,sub:{photo:0,background:0,sticker:0,tape:0},quote:'조용히 쌓이는 작은 순간들',background:'#FFFBF3',layout:'한 장',aim:null};
 const phone=document.querySelector('#phone'),panel=document.querySelector('#panel'),subtools=document.querySelector('#subtools');
 const desc={baseline:'현재 하단 기능줄과 하위 선택줄을 기준으로 해. 기준안의 아이콘과 선택 밑줄은 유지해.',woven:'D · 상단 가장자리에 봉제된 천 태그. 직조·박음질·짧은 천 끝을 살리고, 선택한 라벨만 4px 내려와.',rail:'E · 금속 레일에 작은 집게로 물린 종이표. 선택한 주문서만 5px 내려오고, 흔들림은 없어.'};
 function button(text,fn,selected=false,extra=''){const b=document.createElement('button');b.type='button';b.textContent=text;b.setAttribute('aria-pressed',String(selected));if(extra)b.className=extra;b.onclick=fn;return b;}
 function nav(){
  const n=document.createElement('nav');n.className='main-nav '+({baseline:'baseline',woven:'woven',rail:'rail'}[state.variant])+'-nav';n.setAttribute('role','tablist');n.setAttribute('aria-label','꾸미기 종류');
  for(const [id,name]of tabs){const b=document.createElement('button');b.type='button';b.className='nav-item';b.id='tab-'+id;b.setAttribute('role','tab');b.setAttribute('aria-controls','panel');b.setAttribute('aria-label',name+' 편집');b.setAttribute('aria-selected',String(state.active===id));b.tabIndex=state.active===id?0:-1;
   b.innerHTML=(state.variant==='rail'?'<span class="clip" aria-hidden="true"></span>':'')+`<span class="tag"><img alt="" src="assets/${id}.png"><span class="nav-label">${name}</span></span>`;
   b.onclick=()=>selectTab(id);b.onkeydown=e=>{const i=tabs.findIndex(t=>t[0]===state.active);let j;if(e.key==='ArrowRight')j=(i+1)%7;else if(e.key==='ArrowLeft')j=(i+6)%7;else if(e.key==='Home')j=0;else if(e.key==='End')j=6;else return;e.preventDefault();selectTab(tabs[j][0]);document.querySelector('#tab-'+tabs[j][0]).focus();};n.append(b);
  }
  return n;
 }
 function selectTab(id){if(state.active!==id){state.aim=null;state.active=id;document.querySelector('#aim-marker').hidden=true;}render();}
 function row(title){const e=document.createElement('div');e.className='panel-row';if(title){const s=document.createElement('span');s.textContent=title;e.append(s);}panel.append(e);return e;}
 function choices(title,values,current,change){const r=row(title);for(const v of values)r.append(button(v,()=>{change(v);if(state.active==='doodle')refreshDoodle();else render();},v===current,'mini-choice'));}
 function palette(){const r=row('잉크');for(const [id,[name,hex]]of Object.entries(colors)){const b=button('',()=>{state.color=id;refreshDoodle();},id===state.color,'color-choice');b.dataset.color=id;b.setAttribute('aria-label',name+' 잉크');b.disabled=state.tool==='pencil';b.style.setProperty('--ink',hex);b.innerHTML='<i aria-hidden="true"></i>';r.append(b);}}
 function content(){
  panel.replaceChildren();panel.setAttribute('aria-label',tabs.find(t=>t[0]===state.active)[1]+' 편집 도구');panel.setAttribute('aria-labelledby','tab-'+state.active);
  const h=document.createElement('h2');h.className='panel-title';h.textContent=tabs.find(t=>t[0]===state.active)[1];panel.append(h);
  if(state.active==='photo'){choices(state.sub.photo===0?'레이아웃':'사진 크기',state.sub.photo===0?['한 장','두 장','네 장']:['작게','기본','크게'],state.layout,v=>{state.layout=v;});const p=document.createElement('p');p.className='panel-note';p.textContent='사진 배치와 크기를 고르는 편집 영역';panel.append(p);}
  if(state.active==='background'){if(!state.sub.background){choices('종이',['아이보리','백색','연갈색'],state.background==='#FFFBF3'?'아이보리':state.background==='#FFFFFF'?'백색':'연갈색',v=>{state.background={'아이보리':'#FFFBF3','백색':'#FFFFFF','연갈색':'#E4D5BC'}[v];});}else choices('패턴',['없음','격자','줄'],state.pattern||'없음',v=>{state.pattern=v;});}
  if(state.active==='text'){const label=document.createElement('label');label.textContent='엽서에 남길 글귀';const input=document.createElement('input');input.type='text';input.value=state.quote;input.maxLength=30;input.oninput=()=>{state.quote=input.value;document.querySelector('#card-quote').textContent=state.quote;};label.append(input);panel.append(label);choices('서체',['명조','고딕'],state.typeface||'명조',v=>{state.typeface=v;});}
  if(state.active==='sticker'){choices('꾸밈',['기억','오늘','산책'],state.sticker||'',v=>{state.sticker=v;});row('').append(button('스티커 놓기',()=>{state.aim='sticker';document.querySelector('#aim-marker').hidden=false;},false),button('조준 취소',()=>{state.aim=null;document.querySelector('#aim-marker').hidden=true;}));}
  if(state.active==='tape'){choices('무늬',['줄무늬','격자','단색'],state.tape||'줄무늬',v=>{state.tape=v;});row('').append(button('테이프 놓기',()=>{state.aim='tape';document.querySelector('#aim-marker').hidden=false;}));}
  if(state.active==='stamp'){choices('도장',['별','발자국','하트'],state.stamp||'별',v=>{state.stamp=v;});row('').append(button('도장 조준',()=>{state.aim='stamp';document.querySelector('#aim-marker').hidden=false;}));}
  if(state.active==='doodle'){palette();choices('굵기',['가늘게','보통','굵게'],['가늘게','보통','굵게'][state.width],v=>{state.width=['가늘게','보통','굵게'].indexOf(v);});const p=document.createElement('p');p.className='panel-note';p.textContent=state.tool==='pencil'?'연필은 흑연색 고정':state.tool?tools.find(t=>t[0]===state.tool)[1]+' 선택됨':'필기구를 하나 집어 봐';panel.append(p);}
 }
 function lowerTools(){
  subtools.replaceChildren();
  if(state.active==='doodle'){
   const tray=document.createElement('div');tray.className='tray';tray.innerHTML='<div class="interior"></div><div class="slots"></div><div class="front"></div>';const slots=tray.querySelector('.slots');
   for(const [id,name,height,ratio]of tools){const b=button('',()=>{state.tool=state.tool===id?null:id;refreshDoodle();},id===state.tool,'slot');b.dataset.tool=id;b.setAttribute('aria-label',name);b.setAttribute('aria-description',id===state.tool?'집어 듦':'내려놓음');const src=id==='pencil'?'../day153-pencil-appearance/assets/p2.webp':id==='colored'?`../day153-pencil-appearance/assets/c1-${state.color}.png`:id==='eraser'?'../day151-doodle-stationery/assets/b_eraser.webp':`../day153-pencil-appearance/tray-assets/${id}-${state.color}.png`;b.innerHTML=`<span class="tool" style="--width:${height*ratio}px;--height:${height}px"><img src="${src}" alt=""></span>`;slots.append(b);}
   const names=document.createElement('div');names.className='names';names.setAttribute('aria-hidden','true');names.innerHTML=tools.map(([id,name])=>`<span class="${id===state.tool?'active':''}">${name}</span>`).join('');subtools.append(tray,names);
  }else{
   const options={photo:['레이아웃','사진 편집'],background:['색상','패턴'],sticker:['사진','텍스트','라벨','스티커 통'],tape:['기본 디자인','커스텀','사진']}[state.active];
   if(options){const n=document.createElement('div');n.className='subnav';n.setAttribute('role','group');n.setAttribute('aria-label','세부 종류');options.forEach((label,i)=>n.append(button(label,()=>{state.sub[state.active]=i;state.aim=null;render();},i===state.sub[state.active])));subtools.append(n);}
  }
 }
 function refreshDoodle(){
  content();for(const b of subtools.querySelectorAll('.slot')){const id=b.dataset.tool;b.setAttribute('aria-pressed',String(id===state.tool));b.setAttribute('aria-description',id===state.tool?'집어 듦':'내려놓음');if(id==='colored')b.querySelector('img').src=`../day153-pencil-appearance/assets/c1-${state.color}.png`;else if(['pen','highlighter','dotted'].includes(id))b.querySelector('img').src=`../day153-pencil-appearance/tray-assets/${id}-${state.color}.png`;}
  subtools.querySelectorAll('.names span').forEach((s,i)=>s.classList.toggle('active',tools[i][0]===state.tool));requestAnimationFrame(measure);
 }
 function updateCard(){const card=document.querySelector('#postcard');card.style.backgroundColor=state.background;card.dataset.layout={'한 장':'single','두 장':'double','네 장':'quad'}[state.layout]||'single';card.dataset.pattern={'격자':'grid','줄':'lines'}[state.pattern]||'none';card.dataset.tape={'단색':'solid','격자':'grid'}[state.tape]||'stripes';document.querySelector('#card-quote').textContent=state.quote;document.querySelector('#card-quote').style.fontFamily=state.typeface==='고딕'?'Malgun Gothic,sans-serif':'Batang,serif';document.querySelector('#card-sticker').hidden=!state.sticker;document.querySelector('#card-sticker').textContent=state.sticker||'';document.querySelector('#aim-marker').hidden=!state.aim;document.querySelector('.card-tape').style.opacity=state.tape==='단색'?'.8':'1';}
 function measure(){
  const top=document.querySelector('#top-menu').getBoundingClientRect().height,bottom=document.querySelector('#dock').getBoundingClientRect().height,p=phone.getBoundingClientRect(),c=document.querySelector('#postcard').getBoundingClientRect();
  const m={variant:state.variant,presentation:state.presentation,tab:state.active,width:p.width,height:p.height,topMenu:top,bottomTools:bottom,combined:top+bottom,percent:(top+bottom)/p.height*100,card:{width:c.width,height:c.height,top:c.top-p.top},panelHeight:panel.clientHeight,workspaceScrollable:document.querySelector('.workspace').scrollHeight>document.querySelector('.workspace').clientHeight};
  document.querySelector('#metrics').textContent=`메인 기능줄 상단 ${top.toFixed(0)}px · 하단 도구 ${bottom.toFixed(0)}px · 합계 ${(top+bottom).toFixed(0)}px (${m.percent.toFixed(1)}%)`;
  document.querySelector('#position').textContent=`엽서 ${c.width.toFixed(0)} × ${c.height.toFixed(0)}px · 화면 위에서 ${m.card.top.toFixed(0)}px · 편집 패널 ${m.panelHeight}px${m.workspaceScrollable?' · 세로 스크롤 필요':''}`;
  return m;
 }
 function render(){
  phone.dataset.variant=state.variant;phone.dataset.presentation=state.presentation;
  document.querySelector('#top-menu').replaceChildren();document.querySelector('#bottom-menu').replaceChildren();document.querySelector(state.variant==='baseline'?'#bottom-menu':'#top-menu').append(nav());
  content();lowerTools();updateCard();document.querySelector('#variant-description').textContent=desc[state.variant];
  document.querySelectorAll('[data-variant]').forEach(b=>{if(b.tagName==='BUTTON')b.setAttribute('aria-pressed',String(b.dataset.variant===state.variant));});
  requestAnimationFrame(measure);
 }
 document.querySelectorAll('button[data-variant]').forEach(b=>b.onclick=()=>{state.variant=b.dataset.variant;render();});
 document.querySelector('#presentation').onchange=e=>{state.presentation=e.target.value;render();};
 document.querySelector('#width').onchange=e=>{phone.style.width=e.target.value+'px';requestAnimationFrame(measure);};
 document.querySelector('#height').onchange=e=>{phone.style.height=e.target.value+'px';requestAnimationFrame(measure);};
 document.querySelector('#font').onchange=e=>{state.font=Number(e.target.value);phone.style.setProperty('--font',state.font);phone.style.setProperty('--nav-text',11*state.font+'px');phone.style.setProperty('--nav-line',15*state.font+'px');phone.style.setProperty('--nav-label-height',15*state.font*(state.font>1?2:1)+'px');requestAnimationFrame(measure);};
 document.addEventListener('keydown',()=>phone.classList.add('keyboard-input'));document.addEventListener('pointerdown',()=>phone.classList.remove('keyboard-input'));
 const ro=new ResizeObserver(measure);ro.observe(phone);ro.observe(panel);render();window.toolbarStudy={state,tabs,tools,measure};
})();
