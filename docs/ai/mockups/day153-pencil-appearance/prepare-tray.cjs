const fs=require('fs'),path=require('path');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname,colors=JSON.parse(fs.readFileSync(path.join(root,'asset-report.json'))).colors;
async function main(){
 fs.mkdirSync(path.join(root,'tray-assets'),{recursive:true});
 for(const id of ['pen','highlighter','dotted']){
  const src=path.join(root,'../day151-doodle-stationery/assets','b_'+id),{data:base,info}=await sharp(src+'.webp').ensureAlpha().raw().toBuffer({resolveWithObject:true});
  const mask=await sharp(src+'-mask.png').ensureAlpha().raw().toBuffer(),shade=await sharp(src+'-shade.png').ensureAlpha().raw().toBuffer();
  for(const [name,hex]of Object.entries(colors)){
   const rgb=[1,3,5].map(p=>parseInt(hex.slice(p,p+2),16)/255),result=Buffer.from(base);
   for(let i=0;i<base.length;i+=4){const m=mask[i+3]/255,ba=base[i+3]/255,sa=shade[i+3]/255;if(!m)continue;const oa=m+ba*(1-m);for(let c=0;c<3;c++)result[i+c]=Math.round((rgb[c]*(1-sa*(1-shade[i+c]/255))*m+base[i+c]/255*ba*(1-m))/oa*255);result[i+3]=Math.round(oa*255);}
   await sharp(result,{raw:info}).png().toFile(path.join(root,'tray-assets',id+'-'+name+'.png'));
  }
 }
 console.log('Prepared 18 B-tool color previews; source assets unchanged.');
}
main().catch(e=>{console.error(e);process.exitCode=1;});
