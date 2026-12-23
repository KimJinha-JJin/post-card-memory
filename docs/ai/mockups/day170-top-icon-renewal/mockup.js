const $=i=>document.getElementById(i),Q=new URLSearchParams(location.search);
const NAMES={back:'뒤로',flip:'뒤집기',save:'저장',share:'공유',export:'내보내기',more:'더보기',bookmark:'기억 책갈피',mail:'미래 우체통',del:'삭제'};
const WHY={flip:'좌우 반전 기호를 빼고, 엽서 한 장을 넘기는 모양으로.',save:'금갈색은 그대로, 채운 면을 선으로.',share:'세 점을 잇는 공유 기호는 그대로, 점만 고리로.',export:'화살표가 받침에 담기는 모양. 공유와 윤곽이 달라.',bookmark:'둥근 모서리를 직각으로.',mail:'둥근 모서리를 직각으로, 폭은 다른 아이콘과 같게.',del:'붉은색은 그대로, 채운 면을 선으로.'};
const isNew=(k,n)=>n&&NEW[k];
const path=(k,n)=>isNew(k,n)?`<path d="${NEW[k]}" fill="none" stroke="currentColor" stroke-width="2" stroke-miterlimit="10"/>`:`<path d="${OLD[k]}" fill="currentColor"/>`;
const svg=(k,n,extra='')=>`<svg viewBox="0 0 24 24" aria-hidden="true">${extra}${path(k,n)}</svg>`;
function bar(n,st){
  const label={back:'뒤로',flip:st==='back'?'앞면으로 뒤집기':'뒷면으로 뒤집기',save:'꾸미기 완료 저장',share:'공유',export:'파일 내보내기',more:'더보기'};
  const off=['disabled','sharing','exporting'].includes(st)?'disabled':'';
  const b=k=>`<button class="b ${k}" data-k="${k}" ${off} aria-label="${label[k]}">${(k==='share'&&st==='sharing')||(k==='export'&&st==='exporting')?'<span class="spin"></span>':svg(k,n)}</button>`;
  return `<div class="bar">${b('back')}<span class="sp"></span>${['flip','save','share','export','more'].map(b).join('')}</div>`;
}
const two=f=>[['기존',false],['개선안',true]].map(([t,n])=>f(t,n)).join('');
const NOTE={front:'',back:'뒷면에서도 뒤집기 그림은 같아. 음성 안내만 "앞면으로 뒤집기"로 바뀌어.',disabled:'지금 앱처럼 못 누를 때도 색이 그대로야. 상단 아이콘에는 선택 상태가 따로 없어.',sharing:'공유 자리에 진행 표시가 나와. 지금 앱과 같아.',exporting:'내보내기 자리에 진행 표시가 나와. 지금 앱과 같아.'};
function render(){
  const [w,h]=$('size').value.split('x').map(Number),st=$('state').value,t=$('touch').checked?'touch':'';
  $('note').textContent=NOTE[st];
  $('phones').innerHTML=two((c,n)=>`<figure><figcaption>${c}</figcaption><div class="scroll"><div class="phone ${t}" style="width:${w}px;height:${h}px">${bar(n,st)}<div class="div"></div><div class="tabs">${['사진','배경','글귀','스티커','테이프','도장','낙서'].map(x=>`<span>${x}</span>`).join('')}</div><div class="card ${st==='back'?'k':'f'}">${st==='back'?'':'2026-12-23'}</div></div></div></figure>`);
  $('menu').innerHTML=two((c,n)=>`<figure><figcaption>${c}</figcaption><div class="menu">${[['bookmark','기억 책갈피 만들기'],['mail','미래 우체통'],['del','삭제']].map(([k,t])=>`<div class="${k}">${svg(k,n)}${t}</div>`).join('')}</div></figure>`);
  $('bars').innerHTML=two((c,n)=>`<figure style="margin-bottom:18px"><figcaption>${c}</figcaption><div class="scroll"><div class="strip ${t}" style="zoom:2;width:${w}px">${bar(n,st)}</div></div></figure>`);
  $('real').innerHTML=two((c,n)=>`<figure><figcaption>${c}</figcaption><div class="strip" style="zoom:.6;width:${w}px">${bar(n,st)}</div></figure>`);
}
// 24 격자를 20배로 그려 실제로 칠해진 픽셀을 잰다.
function measure(k,n){
  const s=20,c=document.createElement('canvas');c.width=c.height=24*s;const g=c.getContext('2d');g.scale(s,s);const p=new Path2D(isNew(k,n)?NEW[k]:OLD[k]);
  if(isNew(k,n)){g.lineWidth=2;g.miterLimit=10;g.stroke(p)}else g.fill(p);
  const d=g.getImageData(0,0,24*s,24*s).data;let x0=1e9,y0=1e9,x1=-1,y1=-1,a=0,mx=0,my=0;
  for(let y=0;y<24*s;y++)for(let x=0;x<24*s;x++){const v=d[(y*24*s+x)*4+3]/255;if(v>.5){x0=Math.min(x0,x);x1=Math.max(x1,x+1);y0=Math.min(y0,y);y1=Math.max(y1,y+1)}a+=v;mx+=v*(x+.5);my+=v*(y+.5)}
  const r=v=>+(v/s).toFixed(1);return{w:r(x1-x0),h:r(y1-y0),cx:+((x0+x1)/2/s).toFixed(2),cy:+((y0+y1)/2/s).toFixed(2),mx:+(mx/a/s).toFixed(2),my:+(my/a/s).toFixed(2),area:Math.round(a/s/s),x0:r(x0),x1:r(x1),y0:r(y0),y1:r(y1)}
}
const M={};for(const k in OLD)M[k]={old:measure(k,false),new:measure(k,true)};
const guide='<path d="M12 0V24M0 12H24" stroke="#39c" stroke-width=".08"/><path d="M0 0H24V24H0Z" fill="none" stroke="#b9ab93" stroke-width=".1"/>';
$('zoom').innerHTML=Object.keys(NEW).map(k=>`<div><b>${NAMES[k]}</b><div class="two" style="color:${k==='save'?'var(--gold)':k==='del'?'#C0392B':'var(--ink)'}"><div>${svg(k,false,guide)}기존</div><div>${svg(k,true,guide)}개선안</div></div><p>${WHY[k]}</p></div>`).join('');
$('table').innerHTML='<tr><th>아이콘<th>그림 크기, 기존<th>개선안<th>칠해진 면적, 기존<th>개선안</tr>'+Object.keys(OLD).map(k=>{const o=M[k].old,n=M[k].new,c=NEW[k];return `<tr><td>${NAMES[k]}<td>${o.w}×${o.h}<td>${c?`${n.w}×${n.h}`:'그대로'}<td>${o.area}<td>${c?n.area:'그대로'}</tr>`}).join('');
for(const k of ['size','state'])if(Q.get(k))$(k).value=Q.get(k);
$('touch').checked=Q.has('touch');
document.querySelectorAll('.ctl select,.ctl input').forEach(e=>e.onchange=render);render();
// ?check: 모든 화면 크기·상태에서 배치 불변을 확인하고 결과를 문서에 적는다.
if(Q.has('check')){
  const out={measure:M,combos:0,fail:[]};
  for(const s of $('size').options)for(const t of $('state').options){$('size').value=s.value;$('state').value=t.value;render();
    const [a,b]=[...document.querySelectorAll('.phone')].map(p=>{const r=p.getBoundingClientRect();return{w:r.width,bar:p.querySelector('.bar').getBoundingClientRect().height,b:[...p.querySelectorAll('.b')].map(e=>{const q=e.getBoundingClientRect();return[e.dataset.k,q.left-r.left,q.top-r.top,q.width,q.height,e.getAttribute('aria-label'),e.disabled].join()})}});
    out.combos++;const id=s.value+'/'+t.value;
    if(JSON.stringify(a)!==JSON.stringify(b))out.fail.push(id+' 배치 다름');
    if(b.bar!==56)out.fail.push(id+' 바 높이 '+b.bar);
    b.b.forEach(v=>{const f=v.split(',');if(f[3]!=='48'||f[4]!=='48'||+f[1]<0||+f[1]+48>b.w)out.fail.push(id+' 칸 '+v)})}
  out.pageOverflow=document.documentElement.scrollWidth>innerWidth;out.resources=performance.getEntriesByType('resource').map(r=>r.name.split('/').pop());
  document.body.innerHTML='<pre id="r">'+JSON.stringify(out)+'</pre>';
}
