// 앱 코드의 치수·색을 1dp = 1px로 옮긴 재현 목업. 원본 이미지는 앱 리소스를 직접 가리킨다.
const RES='../../../../app/src/main/res/drawable-nodpi/';
const TOOLS=[['펜','doodle_tool_pen',460,394,112,1],['형광펜','doodle_tool_highlighter',0,0,98,1],['점선','doodle_tool_dotted',0,0,112,1],['연필','doodle_tool_pencil',0,0,112,0],['색연필','doodle_tool_colored_pencil',0,0,112,1],['지우개','doodle_tool_eraser',0,0,63,0]];
// 양철통: drawTinPanel과 같은 9조각 분할
function tinPanel(src,iw,ih,x,y,w,h,top,sTop){const sx=[0,30,iw-30,iw],dx=[x,x+8,x+w-8,x+w],sy=[0,sTop,ih],dy=[y,y+top,y+h];let o='';
 for(let r=0;r<2;r++)for(let c=0;c<3;c++)o+=`<svg x="${dx[c]}" y="${dy[r]}" width="${dx[c+1]-dx[c]+.4}" height="${dy[r+1]-dy[r]+.4}" viewBox="${sx[c]} ${sy[r]} ${sx[c+1]-sx[c]} ${sy[r+1]-sy[r]}" preserveAspectRatio="none"><image href="${RES+src}" width="${iw}" height="${ih}"/></svg>`;return o}
function tin(d,W,shadow){const w=W-24,h=128,f=30,cell=(w-26)/3;let s=`<svg viewBox="0 0 ${W} 146" width="${W}">`;
 if(shadow)s+=`<ellipse cx="${W/2}" cy="131" rx="${w/2-4}" ry="6" fill="#4B3218" opacity=".28"/>`;
 s+=tinPanel('sticker_workspace_tin_back.png',d.b[0],d.b[1],12,0,w,h-f+1,8,22);
 [0,1].forEach(i=>s+=`<image href="${RES}sticker_workspace_tin_divider.png" x="${20+cell*(i+1)+5*i}" y="6" width="5" height="${h-f-6}" preserveAspectRatio="none"/>`);
 s+=tinPanel('sticker_workspace_tin_front.png',d.f[0],d.f[1],12,h-f,w,f,5,16);
 ['사진','텍스트','라벨'].forEach((t,i)=>s+=`<text x="${24+(cell+5)*i}" y="118" font-size="11" font-weight="600" fill="#4A372A">${t}  비었어</text>`);
 return s+'</svg>'}
function desk(W){const w=W-40;let s=`<svg viewBox="0 0 ${W} 176" width="${W}">`;
 for(let i=3;i>-3;i--)s+=`<rect x="${21-i}" y="${3-i}" width="${w+2*i}" height="${165+2*i}" fill="#4B3218" opacity=".05"/>`;
 s+=`<svg x="20" y="0" width="${w}" height="160" viewBox="0 0 344 160" preserveAspectRatio="xMidYMin slice"><image href="${RES}sticker_workspace_cork.png" width="344"/></svg><svg x="20" y="160" width="${w}" height="5" viewBox="0 0 344 5" preserveAspectRatio="none"><image href="${RES}sticker_workspace_cork_edge.png" width="344" height="5" preserveAspectRatio="none"/></svg>`;
 ['photo','text','label'].forEach((n,i)=>{const c=w/3,z=Math.min(c-4,138)*1.2;s+=`<image href="${RES}sticker_workspace_${n}.png" x="${20+c*(i+.5)-z/2}" y="${72-z/2}" width="${z}" height="${z}"/><text x="${20+c*(i+.5)}" y="153" text-anchor="middle" font-size="12" font-weight="700" fill="#4A2F16">${['사진','텍스트','라벨'][i]}</text>`});
 return s+'</svg>'}
function tray(dim,W){const cw=(W-16)/6;let s=`<svg viewBox="0 0 ${W} 148" width="${W}"><defs><linearGradient id="p" x2="1" y2="1"><stop stop-color="#F3ECDF"/><stop offset="1" stop-color="#E6DAC4"/></linearGradient><linearGradient id="q" x2="0" y2="1"><stop stop-color="#E6D9C0"/><stop offset="1" stop-color="#D6C5A5"/></linearGradient></defs><rect x="8" y="20" width="${W-16}" height="128" fill="url(#p)"/>`;
 TOOLS.forEach(([n,f,,,h,m],i)=>{const [iw,ih]=dim[f],w=h*iw/ih,x=8+cw*(i+.5)-w/2,y=148-17-h-(i===0?17:0);
  s+=`<svg x="${x}" y="${y}" width="${w}" height="${h}" viewBox="0 0 ${iw} ${ih}"><image href="${RES+f}.webp" width="${iw}" height="${ih}"/>`;
  if(m)s+=`<mask id="m${i}" style="mask-type:alpha"><image href="${RES+f}_mask.png" width="${iw}" height="${ih}"/></mask><g mask="url(#m${i})"><rect width="${iw}" height="${ih}" fill="#B33A32"/><image href="${RES+f}_shade.png" width="${iw}" height="${ih}" style="mix-blend-mode:multiply"/></g>`;
  s+='</svg>'});
 return s+`<rect x="8" y="118" width="${W-16}" height="30" fill="url(#q)"/><rect x="8" y="118" width="${W-16}" height="2" fill="#F4E9D3"/></svg>`}
const btn=(t,c,w=500)=>`<span style="color:${c};font-weight:${w}">${t}</span>`;
function dialog(o){return `<div class="dlg" style="background:${o.bg||'#FFFBF3'};border-radius:${o.r||0}px"><div style="font-size:${o.ts}px;font-weight:${o.tw};line-height:1.3;margin-bottom:12px">${o.title}</div>${o.body||''}<div class="bt">${o.no||''}${o.yes||''}</div></div>`}
const I={undo:'<path d="M12.5 8c-2.650 0-5.050 .99-6.900 2.600L2 7v9h9l-3.620-3.620c1.390-1.160 3.160-1.880 5.120-1.880 3.540 0 6.550 2.310 7.600 5.500l2.370-.780C21.080 11.030 17.150 8 12.500 8z" fill="#1A1324"/>',
 trash:'<path d="M6 19c0 1.100.9 2 2 2h8c1.100 0 2-.9 2-2V7H6v12zM19 4h-3.500l-1-1h-5l-1 1H5v2h14V4z" fill="#C0392B"/>'};
const line=d=>`<path d="${d}" fill="none" stroke="#1A1324" stroke-width="2"/>`;
Object.assign(I,{save:line('M4 4H16L20 8V20H4ZM8 8.5H13M8 20V14H16V20').replace('#1A1324','#8C5F00'),share:line('M15.9 6.2L8.1 10.8M8.1 13.2L15.9 17.8M20.25 5A2.25 2.25 0 1 1 15.75 5A2.25 2.25 0 1 1 20.25 5ZM8.25 12A2.25 2.25 0 1 1 3.75 12A2.25 2.25 0 1 1 8.25 12ZM20.25 19A2.25 2.25 0 1 1 15.75 19A2.25 2.25 0 1 1 20.25 19Z'),exp:line('M12 3V15M6.5 9.5L12 15L17.5 9.5M4 16V20H20V16'),mail:line('M4 6H20V18H4ZM4 7L12 13L20 7'),del:line('M4 7H20M9 7V4H15V7M6 7V20H18V7M10 11V16M14 11V16').replace('#1A1324','#C0392B')});
const icon=(k,n)=>`<span style="text-align:center"><svg width="48" height="48" viewBox="0 0 24 24" style="margin:auto">${I[k]}</svg><span class="tap">${n}</span></span>`;
