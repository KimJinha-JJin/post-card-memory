const fs=require('fs'),path=require('path'),crypto=require('crypto');
const sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
const root=__dirname,res=path.resolve(root,'../../../../app/src/main/res/drawable-nodpi');
async function main(){
 fs.mkdirSync(path.join(root,'assets'),{recursive:true});const report=[];
 for(const id of ['photo','background','text','sticker','tape','stamp','doodle']){
  const name='editor_cutout_'+id+'.png',bytes=fs.readFileSync(path.join(root,'source-icons',name));const {data,info}=await sharp(bytes).ensureAlpha().raw().toBuffer({resolveWithObject:true});let l=info.width,t=info.height,r=-1,b=-1;
  for(let y=0;y<info.height;y++)for(let x=0;x<info.width;x++)if(data[(y*info.width+x)*4+3]>16){l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);}
  const crop={left:l,top:t,width:r-l+1,height:b-t+1};await sharp(bytes).extract(crop).png().toFile(path.join(root,'assets',id+'.png'));
  report.push({source:name,sha256:crypto.createHash('sha256').update(bytes).digest('hex'),crop});
 }
 fs.copyFileSync(path.join(res,'gallery_paper_tile.png'),path.join(root,'assets','paper.png'));
 fs.writeFileSync(path.join(root,'asset-sources.json'),JSON.stringify({policy:'Existing app icons, same alpha>16 crop as EditorBottomTabBar. Unmodified paper texture copy. No generated art.',icons:report},null,2)+'\n');console.log('7 existing icons cropped; paper copied.');
}
main().catch(e=>{console.error(e);process.exitCode=1;});
