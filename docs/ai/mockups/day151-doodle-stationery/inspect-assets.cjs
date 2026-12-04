const fs = require('fs');
const path = require('path');
const sharp = require(process.env.RESEARCH_NODE_MODULES + '/sharp');
(async () => {
  for (const f of fs.readdirSync(path.join(__dirname, 'originals'))) {
    const {data, info} = await sharp(path.join(__dirname, 'originals', f)).ensureAlpha().raw().toBuffer({resolveWithObject:true});
    const counts = [0,0,0]; let saturated=0,lowAlpha=0;
    const box=[info.width,info.height,0,0];
    for(let y=0;y<info.height;y++)for(let x=0;x<info.width;x++){
      const i=(y*info.width+x)*4,a=data[i+3];counts[a===0?0:a===255?2:1]++;
      if(a>200){box[0]=Math.min(box[0],x);box[1]=Math.min(box[1],y);box[2]=Math.max(box[2],x);box[3]=Math.max(box[3],y)}
      if(a>0&&Math.max(data[i],data[i+1],data[i+2])-Math.min(data[i],data[i+1],data[i+2])>90){saturated++;if(a<100)lowAlpha++}
    }
    console.log(JSON.stringify({f,w:info.width,h:info.height,counts,box,saturated,lowAlpha}));
  }
})().catch(e=>{console.error(e);process.exitCode=1});
