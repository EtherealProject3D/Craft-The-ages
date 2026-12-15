// Original 16 px sprites for the settlements preview.
import {crc32,deflateSync} from 'node:zlib'
import {mkdirSync,writeFileSync} from 'node:fs'
const base='src/preview/resources/assets/crafttheages'
for(const part of ['items','textures/item','models/item'])mkdirSync(base+'/'+part,{recursive:true})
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

function draw(id,palette,rows){
 const model='crafttheages:item/'+id
 const json=(file,value)=>writeFileSync(base+'/'+file+'/'+id+'.json',JSON.stringify(value,null,2)+'\n')
 json('items',{model:{type:'minecraft:model',model}})
 json('models/item',{parent:'minecraft:item/generated',textures:{layer0:model}})
 const pixels=Array(256).fill(null)
 rows.forEach((row,y)=>[...row].forEach((v,x)=>pixels[(y+1)*16+x+1]=palette[v]))
 png(base+'/textures/item/'+id+'.png',16,16,pixels)
}
const coin=['....kkkkkk....','..kkhhhhhhkk..','.khhmmmmlmmdk.','.khmllddmmmdk.','khmmlmddmmmmdk','khmlldhhddmmdk','khmmdhhhhddmdk','khmmdhmmhdmmdk','klmmmdhhddmmdk','kdmmmmddmmmddk','.kdmmmmmllmdk.','.kddmmmmdddbk.','..kkddddbbkk..','....kkkkkk....']
draw('nickel_coin',{k:'202837',b:'39485a',d:'596d7d',m:'a5bdbe',l:'d1e7e2',h:'f4ffff'},coin)
draw('gold_coin',{k:'502616',b:'8e491c',d:'b97019',m:'efac21',l:'ffdb56',h:'fff7a2'},coin)
draw('flour',{k:'51352b',b:'8f5434',d:'bd8050',m:'dba76c',l:'e8d5a4',h:'fffae3'},
 ['...kkkkkkk....','...khhhhlk....','...kllhlmk....','....kbbbk.....','...kddmdkk....','..kmmmmmdkk...','..kmmhhhmdbk..','.kmmhhhlhmdbk.','.kmhhhlhllmbk.','kmmlhhlhhlmdk.','kdmmlllllmmdk.','kbddmmmmmmdbk.','.kbbbbbbbbbk..','..kkkkkkkkk...'])
