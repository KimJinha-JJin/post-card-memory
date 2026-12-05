const fs=require('fs'),path=require('path'),crypto=require('crypto');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname,sha=b=>crypto.createHash('sha256').update(b).digest('hex');
async function main(){
 const report=JSON.parse(fs.readFileSync(path.join(root,'asset-report.json'))),checks=[];
 for(const a of report.assets){
  const src=fs.readFileSync(path.join(root,'originals',a.id+'.png'));
  const originalUnchanged=sha(src)===a.original.sha256;
  const {data:base,info}=await sharp(path.join(root,'assets',a.id+'.png')).ensureAlpha().raw().toBuffer({resolveWithObject:true});
  const webp=await sharp(path.join(root,'assets',a.id+'.webp')).ensureAlpha().raw().toBuffer();
  let visibleDiff=0;for(let i=0;i<base.length;i+=4)if(base[i+3]!==webp[i+3]||(base[i+3]&&!base.subarray(i,i+3).equals(webp.subarray(i,i+3))))visibleDiff++;
  const result={id:a.id,originalUnchanged,height640:info.height===640,width:a.width,losslessVisibleDifferences:visibleDiff};
  if(a.id.startsWith('c')){
   const mask=await sharp(path.join(root,'assets',a.id+'-mask.png')).ensureAlpha().raw().toBuffer();
   let overflow=0;for(let i=3;i<mask.length;i+=4)if(mask[i]>base[i])overflow++;
   result.maskOverflowPixels=overflow;result.colors=[];
   for(const name of Object.keys(report.colors)){
    const b=await sharp(path.join(root,'assets',a.id+'-'+name+'.png')).ensureAlpha().raw().toBuffer();let fixedDiff=0;
    for(let i=0;i<b.length;i+=4)if(!mask[i+3]&&!b.subarray(i,i+4).equals(base.subarray(i,i+4)))fixedDiff++;
    result.colors.push({name,fixedMaterialChangedPixels:fixedDiff,hash:sha(b)});
   }
   result.sixDistinctColors=new Set(result.colors.map(c=>c.hash)).size===6;
  }
  checks.push(result);
 }
 const pass=checks.every(c=>c.originalUnchanged&&c.height640&&!c.losslessVisibleDifferences&&(!c.colors||(!c.maskOverflowPixels&&c.sixDistinctColors&&c.colors.every(k=>!k.fixedMaterialChangedPixels))));
 const result={pass,checks,scope:'Research file verification only; no Android build, device QA, performance measurement, tray or toolbar implementation.'};
 fs.writeFileSync(path.join(root,'asset-verification.json'),JSON.stringify(result,null,2)+'\n');
 console.log(JSON.stringify({pass,assets:checks.length,colorVariants:checks.reduce((n,c)=>n+(c.colors?.length||0),0)}));
 if(!pass)process.exitCode=1;
}
main().catch(e=>{console.error(e);process.exitCode=1;});
