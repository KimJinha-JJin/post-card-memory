const fs=require('fs'),path=require('path'),crypto=require('crypto');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
(async()=>{
 const report=JSON.parse(fs.readFileSync(path.join(__dirname,'asset-report.json'))),checks=[];
 const assert=(name,pass,detail)=>checks.push({name,pass:!!pass,detail});
 assert('eight independent generated originals',report.assets.length===8);
 for(const a of report.assets){
  const orig=fs.readFileSync(path.join(__dirname,'originals',a.id+'.png'));
  assert(a.id+' original unchanged',crypto.createHash('sha256').update(orig).digest('hex')===a.original.sha256);
  const png=await sharp(path.join(__dirname,'assets',a.id+'.png')).ensureAlpha().raw().toBuffer();
  const webp=await sharp(path.join(__dirname,'assets',a.id+'.webp')).ensureAlpha().raw().toBuffer();
  let diff=0,fringe=0,alpha0=0,alpha255=0;
  for(let i=0;i<png.length;i+=4){if(png[i+3]===0)alpha0++;if(png[i+3]===255)alpha255++;if(png[i+3]!==webp[i+3]||(png[i+3]&&png.subarray(i,i+3).some((v,j)=>v!==webp[i+j])))diff++;if(png[i+3]>32&&Math.max(...png.subarray(i,i+3))-Math.min(...png.subarray(i,i+3))>90)fringe++;}
  assert(a.id+' actual transparency',alpha0>0&&alpha255>0,{transparent:alpha0,opaque:alpha255});
  assert(a.id+' lossless visible RGBA equality',diff===0,{differentPixels:diff});
  assert(a.id+' no saturated alpha fringe',a.id==='b_eraser'||fringe===0,{saturatedPixels:fringe});
  if(a.maskBytes){const mask=await sharp(path.join(__dirname,'assets',a.id+'-mask.png')).ensureAlpha().raw().toBuffer();let outside=0,count=0;for(let i=0;i<mask.length;i+=4)if(mask[i+3]){count++;if(!png[i+3])outside++;}assert(a.id+' mask stays within silhouette',outside===0&&count>0,{outside,count});}
 }
 const sum=key=>report.assets.reduce((n,a)=>n+(a[key]||0),0);
 const result={checks,passed:checks.filter(c=>c.pass).length,failed:checks.filter(c=>!c.pass),totals:{originalBytes:sum('original.bytes'),pngBytes:sum('pngBytes'),webpBytes:sum('webpBytes'),rgbaBytes:sum('rgbaBytes'),maskFileBytes:sum('maskBytes'),shadeFileBytes:sum('shadeBytes'),maskRgbaBytes:sum('maskRgbaBytes'),shadeRgbaBytes:sum('maskRgbaBytes')},note:'RGBA sums are estimates, not Android process/GPU measurements. Both materials count in totals; app would use only chosen material.'};
 result.totals.originalBytes=report.assets.reduce((n,a)=>n+a.original.bytes,0);
 fs.writeFileSync(path.join(__dirname,'asset-verification.json'),JSON.stringify(result,null,2)+'\n');console.log(JSON.stringify({passed:result.passed,failed:result.failed,totals:result.totals},null,2));if(result.failed.length)process.exitCode=1;
})().catch(e=>{console.error(e);process.exitCode=1});
