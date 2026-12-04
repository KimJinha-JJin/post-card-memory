/* Only this research directory is written. Original generated PNGs stay unchanged. */
const fs=require('fs'),path=require('path'),crypto=require('crypto');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname;
const shapes={
 a_pen:{height:640,polys:[[[394,333],[492,333],[492,362],[394,362]]]},
 b_pen:{height:640,polys:[[[301,465],[422,465],[422,498],[301,498]]]},
 a_highlighter:{height:560,polys:[[[364,104],[529,43],[530,164],[354,163]],[[399,1667],[484,1667],[484,1699],[399,1699]]]},
 b_highlighter:{height:560,polys:[[[280,162],[443,104],[444,222],[278,222]],[[312,2013],[409,2013],[409,2043],[312,2043]]]},
 a_dotted:{height:640,polys:[[[296,662],[427,662],[427,684],[296,684]]]},
 b_dotted:{height:640,polys:[[[296,605],[431,605],[431,644],[296,644]]]},
 a_eraser:{height:360,polys:[]}, b_eraser:{height:360,polys:[]}
};
function inside(x,y,p){let hit=false;for(let i=0,j=p.length-1;i<p.length;j=i++){const a=p[i],b=p[j];if(((a[1]>y)!=(b[1]>y))&&(x<(b[0]-a[0])*(y-a[1])/(b[1]-a[1])+a[0]))hit=!hit}return hit}
async function main(){
 fs.mkdirSync(path.join(root,'assets'),{recursive:true});
 const report={created:'2026-12-03',tool:'built-in image_gen; sharp deterministic alpha/crop/resize/mask/encoding',policy:'Originals immutable. Alpha <=96 removed, 96..240 remapped; largest connected silhouette with 1px soft edge. No object repaint.',assets:[]};
 for(const [name,spec]of Object.entries(shapes)){
  const source=path.join(root,'originals',name+'.png');const original=fs.readFileSync(source);
  const {data,info}=await sharp(original).ensureAlpha().raw().toBuffer({resolveWithObject:true});const w=info.width,h=info.height,n=w*h;
  const labels=new Int32Array(n),queue=new Int32Array(n);let id=0,best=0,bestSize=0,removedSaturated=0;
  for(let p=0;p<n;p++){let i=p*4,a=data[i+3];if(a>0&&a<100&&Math.max(...data.subarray(i,i+3))-Math.min(...data.subarray(i,i+3))>90)removedSaturated++; data[i+3]=Math.round(Math.max(0,Math.min(1,(a-96)/144))*255)}
  for(let p=0;p<n;p++)if(!labels[p]&&data[p*4+3]>64){id++;let head=0,tail=1;queue[0]=p;labels[p]=id;while(head<tail){const q=queue[head++],x=q%w;for(const t of [x>0?q-1:-1,x<w-1?q+1:-1,q-w,q+w])if(t>=0&&t<n&&!labels[t]&&data[t*4+3]>64){labels[t]=id;queue[tail++]=t}}if(tail>bestSize){best=id;bestSize=tail}}
  let left=w,top=h,right=0,bottom=0;const clean=Buffer.from(data);
  for(let p=0;p<n;p++){const x=p%w,y=Math.floor(p/w);let keep=labels[p]===best;if(!keep)for(const t of [x>0?p-1:-1,x<w-1?p+1:-1,p-w,p+w])if(t>=0&&t<n&&labels[t]===best)keep=true;if(!keep)clean[p*4+3]=0;if(clean[p*4+3]>0){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x);bottom=Math.max(bottom,y)}}
  const bbox={left,top,width:right-left+1,height:bottom-top+1};const outHeight=spec.height, outWidth=Math.round(bbox.width*outHeight/bbox.height);
  const base=await sharp(clean,{raw:{width:w,height:h,channels:4}}).extract(bbox).resize(outWidth,outHeight,{kernel:'lanczos3'}).png().toBuffer();
  fs.writeFileSync(path.join(root,'assets',name+'.png'),base);const webp=await sharp(base).webp({lossless:true,effort:6}).toBuffer();fs.writeFileSync(path.join(root,'assets',name+'.webp'),webp);
  let maskBytes=0,maskPixels=0,shadeBytes=0;
  if(spec.polys.length){const mask=Buffer.alloc(w*h*4);for(let y=top;y<=bottom;y++)for(let x=left;x<=right;x++){const i=(y*w+x)*4;if(spec.polys.some(p=>inside(x+.5,y+.5,p))&&clean[i+3]){mask[i]=mask[i+1]=mask[i+2]=255;mask[i+3]=clean[i+3];maskPixels++}}const mb=await sharp(mask,{raw:{width:w,height:h,channels:4}}).extract(bbox).resize(outWidth,outHeight).png().toBuffer();const maskRaw=await sharp(mb).ensureAlpha().raw().toBuffer();const baseRaw=await sharp(base).ensureAlpha().raw().toBuffer();for(let mi=3;mi<maskRaw.length;mi+=4)maskRaw[mi]=Math.min(maskRaw[mi],baseRaw[mi]);const clippedMask=await sharp(maskRaw,{raw:{width:outWidth,height:outHeight,channels:4}}).png().toBuffer();fs.writeFileSync(path.join(root,'assets',name+'-mask.png'),clippedMask);maskBytes=clippedMask.length;}
  const {data:rgba}=await sharp(base).raw().toBuffer({resolveWithObject:true});let transparent=0,partial=0,opaque=0,borderNonzero=0;for(let y=0;y<outHeight;y++)for(let x=0;x<outWidth;x++){let a=rgba[(y*outWidth+x)*4+3];if(a===0)transparent++;else if(a===255)opaque++;else partial++;if((x===0||y===0||x===outWidth-1||y===outHeight-1)&&a)borderNonzero++}
  if(maskBytes){const mb=await sharp(path.join(root,'assets',name+'-mask.png')).ensureAlpha().raw().toBuffer();const shade=Buffer.alloc(rgba.length);for(let i=0;i<rgba.length;i+=4){const lum=.2126*rgba[i]+.7152*rgba[i+1]+.0722*rgba[i+2];shade[i]=shade[i+1]=shade[i+2]=Math.round(195+lum*60/255);shade[i+3]=mb[i+3]};const sb=await sharp(shade,{raw:{width:outWidth,height:outHeight,channels:4}}).png().toBuffer();fs.writeFileSync(path.join(root,'assets',name+'-shade.png'),sb);shadeBytes=sb.length;}
  report.assets.push({id:name,original:{width:w,height:h,bytes:original.length,sha256:crypto.createHash('sha256').update(original).digest('hex')},crop:bbox,width:outWidth,height:outHeight,pngBytes:base.length,webpBytes:webp.length,rgbaBytes:outWidth*outHeight*4,maskBytes,shadeBytes,maskRgbaBytes:maskBytes?outWidth*outHeight*4:0,maskPixels,removedLowAlphaColorPixels:removedSaturated,alpha:{transparent,partial,opaque,borderNonzero},baseline:'bottom pixel; same bottom-aligned display box within each tool kind'});
 }
 fs.writeFileSync(path.join(root,'asset-report.json'),JSON.stringify(report,null,2)+'\n');
 const pageReport=structuredClone(report);for(const a of pageReport.assets)if(a.maskBytes)a.maskDataURL='data:image/png;base64,'+fs.readFileSync(path.join(root,'assets',a.id+'-mask.png')).toString('base64');
 fs.writeFileSync(path.join(root,'asset-data.js'),'window.ASSET_REPORT = '+JSON.stringify(pageReport)+';\n');
 console.log(JSON.stringify(report.assets.map(a=>({id:a.id,size:[a.width,a.height],png:a.pngBytes,webp:a.webpBytes,rgba:a.rgbaBytes,mask:a.maskBytes})),null,2));
}
main().catch(e=>{console.error(e);process.exitCode=1});
