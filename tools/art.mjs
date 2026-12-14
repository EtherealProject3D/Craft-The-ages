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
