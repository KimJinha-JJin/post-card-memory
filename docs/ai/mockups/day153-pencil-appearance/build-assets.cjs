const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const sharp = require(process.env.RESEARCH_NODE_MODULES + '/sharp');
const root = __dirname;
const colors = {black:'#252525',red:'#B33A32',navy:'#30415F',sepia:'#704E38',green:'#365C4A',white:'#FFFFFF'};
const hash = b => crypto.createHash('sha256').update(b).digest('hex');
const ids = ['p1','p2','c1','c2'];
const out = path.join(root,'assets');
fs.mkdirSync(out,{recursive:true});
async function main(){
 const report={created:'2026-12-05',status:'STOP 2 research only',policy:'Originals immutable. Reuse day151 alpha remap (96..240), largest connected silhouette + 1px edge, proportional resize to 640px height. No body repaint. Masks isolate neutral paint/core; natural wood and fixed ivory remain unchanged. Reuse multiply/mask compositing with a material-relative diffuse shade layer. Browser reference height 112px is not Android dp.',colors,assets:[],checks:[]};
 for(const id of ids){
  const original=fs.readFileSync(path.join(root,'originals',id+'.png'));
  const {data,info}=await sharp(original).ensureAlpha().raw().toBuffer({resolveWithObject:true});
  const w=info.width,h=info.height,n=w*h,labels=new Int32Array(n),queue=new Int32Array(n);
  let largest=0,best=0,count=0;
  for(let p=0;p<n;p++)data[p*4+3]=Math.round(Math.max(0,Math.min(1,(data[p*4+3]-96)/144))*255);
  for(let p=0;p<n;p++)if(!labels[p]&&data[p*4+3]>64){
   count++;let head=0,tail=1;queue[0]=p;labels[p]=count;
   while(head<tail){const q=queue[head++],x=q%w;for(const t of [x>0?q-1:-1,x<w-1?q+1:-1,q-w,q+w])if(t>=0&&t<n&&!labels[t]&&data[t*4+3]>64){labels[t]=count;queue[tail++]=t;}}
   if(tail>largest){largest=tail;best=count;}
  }
  let left=w,top=h,right=0,bottom=0;const clean=Buffer.from(data),mask=Buffer.alloc(n*4);
  let maskSourcePixels=0;
  for(let p=0;p<n;p++){
   const x=p%w,y=Math.floor(p/w),i=p*4;
   let keep=labels[p]===best;
   if(!keep)for(const t of [x>0?p-1:-1,x<w-1?p+1:-1,p-w,p+w])if(t>=0&&t<n&&labels[t]===best)keep=true;
   if(!keep)clean[i+3]=0;
   if(clean[i+3]){left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);}
   const chroma=Math.max(clean[i],clean[i+1],clean[i+2])-Math.min(clean[i],clean[i+1],clean[i+2]);
   // Source-coordinate material gates. The wood cone has warm chroma; neutral paint/core is gray.
   const region=id==='c1'?(y<=103||y>=182):id==='c2'?y<=410:false;
   if(region&&chroma<=18&&clean[i+3]){mask[i]=mask[i+1]=mask[i+2]=255;mask[i+3]=clean[i+3];maskSourcePixels++;}
  }
  const crop={left,top,width:right-left+1,height:bottom-top+1};
  const oh=640,ow=Math.round(crop.width*oh/crop.height);
  const png=await sharp(clean,{raw:{width:w,height:h,channels:4}}).extract(crop).resize(ow,oh).png().toBuffer();
  const webp=await sharp(png).webp({lossless:true,effort:6}).toBuffer();
  fs.writeFileSync(path.join(out,id+'.png'),png);fs.writeFileSync(path.join(out,id+'.webp'),webp);
  const rgba=await sharp(png).ensureAlpha().raw().toBuffer();
  const entry={id,original:{width:w,height:h,bytes:original.length,sha256:hash(original)},crop,width:ow,height:oh,pngBytes:png.length,webpBytes:webp.length,rgbaBytes:ow*oh*4,maskSourcePixels};
  if(id.startsWith('c')){
   const mb=await sharp(mask,{raw:{width:w,height:h,channels:4}}).extract(crop).resize(ow,oh).ensureAlpha().raw().toBuffer();
   const shade=Buffer.alloc(rgba.length);let countMask=0;
   const materialLuminance=[];
   for(let i=0;i<mb.length;i+=4)if(mb[i+3]>240)materialLuminance.push(.2126*rgba[i]+.7152*rgba[i+1]+.0722*rgba[i+2]);
   materialLuminance.sort((a,b)=>a-b);
   const shadeReference=materialLuminance[Math.floor(materialLuminance.length*.95)];
   entry.shadePolicy='Original neutral material luminance normalized to its 95th percentile, diffuse shade=0.55+0.45*normalizedLuminance (clamped); same multiply/mask compositing as day151. Wood and fixed ivory excluded.';
   entry.shadeReference=shadeReference;
   for(let i=0;i<mb.length;i+=4){mb[i+3]=Math.min(mb[i+3],rgba[i+3]);if(mb[i+3])countMask++;const lum=.2126*rgba[i]+.7152*rgba[i+1]+.0722*rgba[i+2];shade[i]=shade[i+1]=shade[i+2]=Math.min(255,Math.round((.55+.45*lum/shadeReference)*255));shade[i+3]=mb[i+3];}
   await sharp(mb,{raw:{width:ow,height:oh,channels:4}}).png().toFile(path.join(out,id+'-mask.png'));
   await sharp(shade,{raw:{width:ow,height:oh,channels:4}}).png().toFile(path.join(out,id+'-shade.png'));
   entry.maskPixels=countMask;entry.colorChecks=[];
   for(const [name,hex]of Object.entries(colors)){
    const rgb=[1,3,5].map(p=>parseInt(hex.slice(p,p+2),16)),result=Buffer.from(rgba);let outsideChanged=0,alphaChanged=0;
    for(let i=0;i<rgba.length;i+=4){const m=mb[i+3]/255,ba=rgba[i+3]/255,sa=shade[i+3]/255;if(m){const oa=m+ba*(1-m);for(let c=0;c<3;c++){const ink=rgb[c]/255*(1-sa*(1-shade[i+c]/255));result[i+c]=Math.round((ink*m+rgba[i+c]/255*ba*(1-m))/oa*255);}result[i+3]=Math.round(oa*255);}if(!mb[i+3]&&!result.subarray(i,i+4).equals(rgba.subarray(i,i+4)))outsideChanged++;if(result[i+3]!==rgba[i+3])alphaChanged++;}
    await sharp(result,{raw:{width:ow,height:oh,channels:4}}).png().toFile(path.join(out,id+'-'+name+'.png'));
    entry.colorChecks.push({name,outsideMaskChangedPixels:outsideChanged,alphaChangedPixels:alphaChanged,sha256:hash(result)});
    if(outsideChanged)throw Error(id+' fixed material changed');
   }
  }
  const decoded=await sharp(webp).ensureAlpha().raw().toBuffer();
  let visibleMismatch=0,transparentRgbDifference=0;
  for(let i=0;i<rgba.length;i+=4){if(decoded[i+3]!==rgba[i+3]||(rgba[i+3]>0&&!decoded.subarray(i,i+3).equals(rgba.subarray(i,i+3))))visibleMismatch++;else if(!rgba[i+3]&&!decoded.subarray(i,i+3).equals(rgba.subarray(i,i+3)))transparentRgbDifference++;}
  entry.losslessPixelMatch=visibleMismatch===0;entry.transparentRgbDifference=transparentRgbDifference;
  if(visibleMismatch)throw Error('visible RGBA lossless mismatch');
  report.assets.push(entry);
 }
 // Same-height previews, plus enlarged inspection. No tray implementation in STOP 2.
 const bg=(w,h,dark=false)=>Buffer.from(`<svg width="${w}" height="${h}"><rect width="100%" height="100%" fill="${dark?'#38332e':'#f2ecdf'}"/></svg>`);
 async function img(id,ht){return sharp(path.join(out,id+'.png')).resize({height:ht}).png().toBuffer();}
 const layers=[];
 for(let j=0;j<4;j++){const id=ids[j],large=await img(id,550),small=await img(id,112),m=await sharp(large).metadata(),s=await sharp(small).metadata();layers.push({input:large,left:j*240+105-Math.floor(m.width/2),top:65},{input:small,left:j*240+184-Math.floor(s.width/2),top:615-112});}
 layers.push({input:Buffer.from(`<svg width="960" height="700"><g font-family="Malgun Gothic, sans-serif" fill="#493e32" text-anchor="middle" font-size="22">${ids.map((id,j)=>`<text x="${j*240+120}" y="39">${id.toUpperCase()}</text>`).join('')}</g><text x="24" y="660" font-family="Malgun Gothic, sans-serif" font-size="16" fill="#695944">확대 관찰 + 112px 축소 비교 · 브라우저 px은 Android dp가 아님</text></svg>`),left:0,top:0});
 await sharp(bg(960,700)).composite(layers).png().toFile(path.join(root,'appearance-contact.png'));
 for(const dark of [false,true]){
  const ls=[];let j=0;
  for(const name of Object.keys(colors)){for(let k=0;k<2;k++){const id='c'+(k+1),b=await img(id+'-'+name,280),m=await sharp(b).metadata();ls.push({input:b,left:j*150+45+k*55-Math.floor(m.width/2),top:65});}j++;}
  ls.push({input:Buffer.from(`<svg width="900" height="400"><g fill="${dark?'#eee5d7':'#493e32'}" font-family="Malgun Gothic, sans-serif" font-size="16" text-anchor="middle">${Object.keys(colors).map((name,j)=>`<text x="${j*150+75}" y="35">${name}</text>`).join('')}</g><text x="20" y="380" font-family="Malgun Gothic, sans-serif" font-size="15" fill="${dark?'#eee5d7':'#493e32'}">각 쌍 왼쪽 C1 · 오른쪽 C2 / 목재·아이보리 고정부 보존</text></svg>`),left:0,top:0});
  await sharp(bg(900,400,dark)).composite(ls).png().toFile(path.join(root,'six-colors-'+(dark?'dark':'ivory')+'.png'));
 }
 const context=[];const contextItems=[['b_pen',112],['b_highlighter',98],['b_dotted',112],['p1',112],['p2',112],['c1-red',112],['c2-red',112],['b_eraser',63]];
 for(let j=0;j<contextItems.length;j++){const [id,ht]=contextItems[j],src=id.startsWith('b_')?path.join(root,'../day151-doodle-stationery/assets',id+'.png'):path.join(out,id+'.png');const b=await sharp(src).resize({height:ht}).png().toBuffer(),m=await sharp(b).metadata();context.push({input:b,left:j*100+50-Math.floor(m.width/2),top:160-ht});}
 context.push({input:Buffer.from(`<svg width="800" height="200"><g font-family="Malgun Gothic, sans-serif" font-size="13" text-anchor="middle" fill="#493e32">${['펜','형광펜','점선','P1','P2','C1','C2','지우개'].map((t,j)=>`<text x="${j*100+50}" y="185">${t}</text>`).join('')}</g></svg>`),left:0,top:0});
 await sharp(bg(800,200)).composite(context).png().toFile(path.join(root,'b-family-scale.png'));
 fs.writeFileSync(path.join(root,'asset-report.json'),JSON.stringify(report,null,2)+'\n');
 console.log(JSON.stringify(report.assets.map(a=>({id:a.id,size:[a.width,a.height],png:a.pngBytes,webp:a.webpBytes,lossless:a.losslessPixelMatch,colorChecks:a.colorChecks})),null,2));
}
main().catch(e=>{console.error(e);process.exitCode=1;});
