// Original 16x16 sprites and block models. Node 22+, no external packages.
import {save,names} from './data.mjs'
import {crc32,deflateSync} from 'node:zlib'
import {mkdirSync,writeFileSync} from 'node:fs'
const base='assets/crafttheages/',root='src/main/resources/'+base+'textures/'
for(const folder of ['block','item'])mkdirSync(root+folder,{recursive:true})
const word=x=>{const b=Buffer.alloc(4);b.writeUInt32BE(x);return b}
function chunk(tag,bytes){
 const body=Buffer.concat([Buffer.from(tag),bytes])
 return Buffer.concat([word(bytes.length),body,word(crc32(body))])
}
function png(file,w,h,pixels){
 const raw=Buffer.alloc(h*(4*w+1))
 pixels.forEach((c,i)=>{if(c)raw.writeUInt32BE(parseInt(c+'ff',16),1+i*4+Math.floor(i/w))})
 writeFileSync(file,Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
  chunk('IHDR',Buffer.concat([word(w),word(h),Buffer.from([8,6,0,0,0])])),
  chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]))
}
let pix
const palette={
 k:'30232a',w:'71402b',h:'a96035',g:'e49c58',s:'575266',m:'8a8690',l:'c2c1b2',
 f:'718ca0',b:'344759',a:'b7e2e1',t:'e3c49b',c:'fff0c3',r:'a03930',p:'ef8970',d:'774441'
}
const motifs={
 hatchet:[5,1,'...lm...','..llmm..','.llmmms.','llmmmss.','lmmss.hh','ms.s...w'],
 pickaxe:[4,1,'lllm.......','.mlmmm.....','..smmlms...','....shhms..','.....whmms.','........ms.','.........ms','.........ms','..........s'],
 hoe:[4,2,'llmmm.....','..slmmm...','....shhms.','.......sms','.........s'],
 club:[7,1,'...llm.','..llmms','.llmmms','llmmms.','lmmms..','shgh...','.wh....'],
 shovel:[7,1,'...llmm','..llmms','.llmmms','llmms..','smms...','.ss....'],
 knife:[5,1,'.........a','........af','......aaff','.....afffb','....afffb.','...afffb..','..afffb...','.gfffb....','..hg......','...g......'],
 spear:[9,1,'....aa','...aaf','..afff','.affb.','agfb..','.hg...'],
 loose_stone:[2,4,'....llmmm...','..lllmmmlm..','.lllmmmlmmm.','llmmmmmmmmms','lmmmmmmmmmss','mmmmmmmmssss','.mmmsssssss.','...ssssss...'],
 fire_starter:[1,2,'...a..........','..aaf......gg.','.aaff.....gh..','.affb..g..w...','afffb...h.....','fffb..w..lll..','bfb.....llmmm.','bb.....lmmmms.','......lmmmmss.','.....lmmmsss..','.....mmsss....'],
 hide:[2,1,'gt........tg','hgg..gg..ggh','.hggggggggh.','..hggggggh..','..hggggggh..','.hggggggggh.','.hggggggggh.','..hggggggh..','..hhgggghh..','.hggghhgggh.','hhg......ghh','hw........wh'],
 wool_blanket:[1,3,'..cccccctcccc.','.ccccccccccctt','tcttcctcttcttc','trrrrrrrrrrrrt','tppppppppppppt','cccccccccccctt','tccccccccccttg','.gggggggggggh.','ttttttttttttg.','.ghghghghghh..'],
 hide_tent:[1,2,'.....hw.hw....','......ggh.....','.....gtggh....','....gtwhggh...','...gtwkwhhgh..','..gtwkkkwhhgh.','.gtwkkkkkwhhgh','gtwkkkkkkkwhhh','wwwwwwwwwwwwww'],
 carcass:[2,1,'...cc..cc...','...tt..tt...','..ggghhggg..','.gggghhgggh.','.ghhgggghhh.','..ghhghhhw..','..hhhhhhhw..','.gghhhhhhhw.','ggghhhwhhhhw','gghhhhwhhhhw','.hhww..whhw.']
}
function stamp([x,y,...rows],replace={}){
 rows.forEach((row,j)=>[...row].forEach((ch,i)=>{if(ch!=='.')pix[(y+j)*16+x+i]=palette[replace[ch]||ch]}))
}
function outline(){
 const before=pix.slice()
 for(let i=0;i<256;i++)if(!before[i]&&[i-16,i+16,i%16?i-1:-1,i%16!==15?i+1:-1].some(j=>before[j]))pix[i]=palette.k
}
const sheet=Array(128*64).fill('292730')
names.forEach((name,index)=>{
 pix=Array(256).fill(null)
 const tool=name.split('_').pop()
 if(tool==='carcass'){
  const animal=name.replace('damaged_','').split('_')[0]
  const map={cow:{g:'h',h:'w',w:'d'},sheep:{g:'c',h:'t',w:'g'},pig:{g:'p',h:'d',w:'r'},rabbit:{g:'m',h:'s',w:'b'},chicken:{g:'t',h:'g',w:'h'}}[animal]
  stamp(motifs.carcass,map)
  stamp([3,6,'rrrrrrrrrr','ppppprrppp'])
  if(name.startsWith('damaged'))stamp([10,9,'g...g','.g.g.','..g..','.g.g.','g...g'])
 }else if(tool==='hide')stamp(motifs.hide,name==='pig_hide'?{g:'p',h:'d'}:{g:'h',h:'w'})
 else if(motifs[name])stamp(motifs[name])
 else{
   for(let i=1;i<=(tool==='knife'?6:11);i++){
    pix[(15-i)*16+i]=palette.h
    pix[(14-i)*16+i]=palette.g
   }
   stamp(motifs[tool],name.startsWith('cobblestone')?{l:'a',m:'f',s:'b'}:{})
 }
 outline()
 png(root+'item/'+name+'.png',16,16,pix)
 pix.forEach((c,i)=>{if(c)sheet[(Math.floor(index/8)*16+Math.floor(i/16))*128+(index%8)*16+i%16]=c})
})
const enlarged=[]
for(let y=0;y<256;y++)for(let x=0;x<512;x++)enlarged.push(sheet[Math.floor(y/4)*128+Math.floor(x/4)])
mkdirSync('docs',{recursive:true})
png('docs/field-kit.png',512,256,enlarged)
function blockTexture(name,colors){
 let seed=123
 pix=Array.from({length:256},(_,i)=>{
   seed=(seed*16807)%2147483647
   if(name==='tent'&&i%16<2)return i%16===0?'58342c':i%4===1&&i%32<16?'eac18d':'885433'
   return colors[seed%colors.length]
 })
 png(root+'block/'+name+'.png',16,16,pix)
}
blockTexture('tent',['bb7845','b57642','ae693e','bd7942','c9864f'])
blockTexture('charcoal',['24202a','363441','494655','27242d','332e3e'])
const prefix='crafttheages:block/'
save(base+'blockstates/tent',{multipart:[{apply:{model:prefix+'tent'}}]})
save(base+'models/block/tent',{parent:'minecraft:block/cube_all',textures:{all:prefix+'tent'}})
function box(from,to){
 return {from,to,faces:Object.fromEntries('up down north south east west'.split(' ').map(d=>[d,{texture:'#all'}]))}
}
for(const name of ['charcoal_pit','charcoal_pile']){
 save(base+'blockstates/'+name,{variants:{'':{model:prefix+name}}})
 save(base+'models/block/'+name,{textures:{all:prefix+'charcoal',particle:prefix+'charcoal'},
 elements:name==='charcoal_pit'?[box([0,0,0],[16,16,16])]:[
 box([1,0,2],[15,3,14]),box([2,3,4],[12,6,8]),box([4,3,8],[14,5,13]),box([5,5,8],[10,8,12])]})
}

// Workshop palette runs light to dark, with a contrasting band on every forged piece.
import {sprites,blocks,tiers} from './metals.mjs'
const colors={
 copper:['ffdfa7','ed9263','a74935','68c7a7'],tin:['ffffff','d8e5ff','6c7190','8c9baa'],
 nickel:['f6f1ba','b6c28a','5d8266','e3cd69'],bronze:['ffda86','c37e38','783c28','4bb29a'],
 iron:['fffaf3','bfbac0','766e7f','8e522c'],mild_steel:['ddf2fa','8cacc1','415975','ecc27b'],
 tool_steel:['bdeeff','5077a4','263957','64eedf'],diamond:['ecffff','4cded9','167a8a','d9ffed'],
 netherite:['b09ba5','675866','352838','edbd68'],coal:['727383','393542','201d29','a8a7b3']
}
Object.assign(motifs,{
 axe:motifs.hatchet,
 sword:[3,1,'.........llm','........llms','.......llms.','......llms..','.....llms...','u...llms....','su.llms.....','.suums......','..suu.......','...ssu......','.....su.....'],
 helmet:[2,3,'...llllll...','.lllmmmmmlm.','llmmmmlmmmms','lmmmmmlmmmms','lmmuuuuuumms','lmms..s..sms','lms...s...ms','lms.......ms','ss.........s'],
 chestplate:[1,2,'.llml....llml.','llmml....lmmms','lmmmsluulmmmms','lmllmmmmllmmms','smslmmmmmlmsms','...lmmlmlms...','...lmmmmmms...','...lmsmmsms...','...lmmmmmms...','...swwuuwws...','...mmmmmmms...','....ssssss....'],
 leggings:[3,2,'llllluulll','lmmwwuuwws','lmmmmmmmms','lmmmmmmmms','lmmssssmms','lms....mms','lms....mms','lms....mms','lus....mus','lms....mms','lms....mms','sss....sss'],
 boots:[1,4,'..lllm..lllm..','..muus..muus..','..lmms..lmms..','..lmms..lmms..','..lmms..lmms..','.llmms..lmmms.','lmmmms..lmmmms','ssssss..ssssss'],
 ingot:[1,4,'...llllllllll.','..llmmmmllmlms','.llmmmmllmlmms','llllllllllmmss','lmmmmmmmmmsms.','mmmmmmmmmmss..','sssssssssss...'],
 scrap:[2,3,'........lm..','.ll...llms..','.mml.lmms...','..sm.ms...lm','..ss...llmms','....um..sss.','.lm.ss..lm..','lms..ll..s..','ss..mmms....','.....ss.....'],
 raw:[2,3,'...lm...ll..','..llms.lmms.','..mmss.lms..','.lm..llss...','llmslmms.ll.','mms.mmsslmms','.ss..s..sms.','...llms..s..','...mms......'],
 dust:[2,5,'....l.m.....','..m..s..l...','....lmlm....','..mmmmlmms..','.lmmlmmsmms.','mmmsmsmsssms','.ssssssssss.'],
 pestle:[1,2,'..........llm.','.........lmm.','........lms..','.......lms...','......lms....','lllllllllllll','lmmmmmmmmmmms','.lmmmmmmmmms.','..smmsmmmss..','...sssssss...','...lmmmmms...'],
 book:[2,2,'..llllllll..','.mmbbbbbbbms','lmmbbbbbbbms','lmbbbuubbbms','lmbbuccubbms','lmbbuccubbms','lmbbbuubbbms','lmbbbbbbbbms','lmbbbbbbbbms','lmmmmmmmmms.','mcccccccccs.','sssssssssss.']
})
const sampler=[]
for(const name of sprites){
 const mat=[...tiers,'netherite','tin','nickel','coal'].find(m=>name.includes(m))||'iron'
 const [l,m,s,u]=colors[mat]
 Object.assign(palette,{l,m,s,u,a:l,f:m,b:s})
 pix=Array(256).fill(null)
 const part=name.endsWith('_head')||name.endsWith('_blade')
 const kind=name.startsWith('bound_')?'book':name.startsWith('raw_')?'raw':name.split('_').at(part?-2:-1)
 if(!part&&['axe','pickaxe','shovel','hoe','sword','spear','knife'].includes(kind)){
   const length=kind==='sword'?5:kind==='knife'?6:11
   for(let i=1;i<=length;i++){
     pix[(15-i)*16+i]=palette.w
     pix[(14-i)*16+i]=palette.h
   }
   pix[(15-Math.max(2,length-2))*16+Math.max(2,length-2)]=u
 }
 const [x,y,...lines]=motifs[kind]
 stamp([part?Math.floor((16-Math.max(...lines.map(q=>q.length)))/2):x,part?Math.floor((16-lines.length)/2):y,...lines])
 if(kind==='book'){
   const mark=name.split('_').at(-1)
   const [,,...rows]=motifs[mark]
   stamp([5,4,...rows.filter((_,i)=>i%2===0).map(r=>[...r].filter((_,i)=>i%2===0).map(v=>v==='.'?'.':'c').join(''))])
 }
 outline()
 png(root+'item/'+name+'.png',16,16,pix)
 if(!part&&!name.includes('bound'))sampler.push(pix)
}
for(const name of blocks){
 const ore=name.endsWith('ore'),deep=name.startsWith('deep'),anvil=name==='copper_anvil'
 const shades=ore?colors[name.includes('nickel')?'nickel':'tin']:anvil?colors.copper:
   name.startsWith('reinforced')?colors.mild_steel:name.startsWith('unfired')?['cfb8ab','a08c84','645d63','d8ccbf']:
   name.startsWith('brick')?['d58d64','995339','673b35','d09c75']:['f5b185','c5704d','914431','ffdb9b']
 const [l,m,s,u]=shades
 let seed=472
 pix=Array.from({length:256},(_,i)=>{
    const x=i%16,y=i>>4
    seed=seed*16807%2147483647
    if(ore)return (deep?['393c4a','474853','42434d']:['77777c','8d8988','848483'])[seed%3]
    if(anvil)return y===0||x===0?l:y===15||x===15?s:seed%9?m:u
    if(y%5===0||(x+4*Math.floor(y/5))%8===0)return s
    return seed%5===0?u:y%5===1?l:m
 })
 if(ore){
   for(const [x,y] of (name.includes('tin')?[[2,2],[10,3],[5,8],[12,12],[1,13]]:[[3,11],[10,2],[7,7],[12,9],[1,4]]))
     for(const [dx,dy,v] of [[0,0,l],[1,0,m],[0,1,m],[1,1,m],[2,1,s],[0,2,s],[1,2,s]])pix[(y+dy)*16+x+dx]=v
 }
 png(root+'block/'+name+'.png',16,16,pix)
 const tex=prefix+name
 let model={parent:'minecraft:block/cube_all',textures:{all:tex}}
 if(anvil)model={parent:'minecraft:block/block',textures:{particle:tex,all:tex},elements:[
    box([1,0,2],[15,3,14]),box([3,3,4],[13,5,12]),box([5,5,5],[11,10,11]),box([0,10,2],[16,16,14])]}
 else if(!ore){
    for(let y=3;y<=13;y++)for(let x=2;x<=13;x++){
      if(y<5&&(x<4||x>11))continue
      pix[y*16+x]=y===3||x===2||x===13||y===13?s:y===12?u:y===11&&x%2?'d96a32':y===10?'512e2a':'251f29'
    }
    png(root+'block/'+name+'_mouth.png',16,16,pix)
    const shape=box([0,0,0],[16,16,16])
    for(const dir of ['north','east','south','west'])shape.faces[dir].texture='#mouth'
    model={parent:'minecraft:block/block',textures:{all:tex,particle:tex,mouth:tex+'_mouth'},elements:[shape]}
 }
 sampler.push(pix)
 save(base+'models/block/'+name,model)
}
for(const tier of ['bronze','mild_steel','tool_steel']){
 const [l,m,s,u]=colors[tier]
 for(const layer of ['humanoid','humanoid_leggings']){
    const dir=root+'entity/equipment/'+layer+'/'
    mkdirSync(dir,{recursive:true})
    pix=Array(64*32).fill(null)
    // Texture islands for the helmet, breastplate, sleeves and legs.
    for(const [left,top,w,d,h] of [[0,0,8,8,8],[0,16,4,4,12],[16,16,8,4,12],[40,16,4,4,12]]){
      for(let y=0;y<h+d;y++)for(let x=0;x<2*(w+d);x++){
        if(y<d&&(x<d||x>=d+2*w))continue
        if(top===0&&x>=8&&x<16&&y>=12&&y<16&&x>=9&&x<=14)continue
        const row=y-d
        pix[(top+y)*64+left+x]=row===h-1||row===0?s:row===h-2||row===1?u:
        x%4===0?s:(x+y)%7===1?l:m
      }
    }
    png(dir+tier+'.png',64,32,pix)
 }
}
const rows=Math.ceil(sampler.length/10)
const chart=[]
for(let y=0;y<rows*64;y++)for(let x=0;x<640;x++)
 chart.push(sampler[Math.floor(y/64)*10+Math.floor(x/64)]?.[(y%64>>2)*16+(x%64>>2)]||'241f27')
png('docs/metallurgy.png',640,rows*64,chart)
