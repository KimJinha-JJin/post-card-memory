const fs=require('fs'),path=require('path'),sharp=require(process.env.RESEARCH_NODE_MODULES+'/sharp');
(async()=>{
 const report=JSON.parse(fs.readFileSync(path.join(__dirname,'asset-report.json')));
 const layers=[];const W=1200,H=920;
 const bg=Buffer.from(`<svg width="${W}" height="${H}"><rect width="1200" height="920" fill="#f2ecdf"/><path d="M0 460H1200" stroke="#b5a692"/><g fill="#4c4135" font-family="sans-serif" font-size="20"><text x="30" y="35">A / Printed photograph · 160px mobile scale + 2x observation</text><text x="30" y="495">B / Product illustration · 160px mobile scale + 2x observation</text></g></svg>`);
 for(const a of report.assets){const style=a.id[0],kind=a.id.slice(2),col=['pen','highlighter','dotted','eraser'].indexOf(kind),row=style==='a'?0:460;const ht=kind==='eraser'?88:kind==='highlighter'?140:160;const src=path.join(__dirname,'assets',a.id+'.png');const img=await sharp(src).resize({height:ht}).toBuffer();const big=await sharp(src).resize({height:ht*2}).toBuffer();const m=await sharp(img).metadata(),b=await sharp(big).metadata();layers.push({input:img,left:col*300+50-Math.floor(m.width/2),top:row+410-ht});layers.push({input:big,left:col*300+180-Math.floor(b.width/2),top:row+410-ht*2});}
 await sharp(bg).composite(layers).png().toFile(path.join(__dirname,'asset-contact.png'));
})().catch(e=>{console.error(e);process.exitCode=1});
