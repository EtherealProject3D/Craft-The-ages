// Deterministic fur swatches and original inventory sprites.
import {crc32,deflateSync} from 'node:zlib'
import {mkdirSync,writeFileSync} from 'node:fs'
const out='src/preview/resources/assets/crafttheages/textures/'
mkdirSync(out,{recursive:true})
const int=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(tag,data){
 const body=Buffer.concat([Buffer.from(tag),data])
 return Buffer.concat([int(data.length),body,int(crc32(body))])
}
function png(file,size,pixel){
 const stride=size*4+1, raw=Buffer.alloc(stride*size)
 for(let y=0;y<size;y++)for(let x=0;x<size;x++){
  const c=pixel(x,y)
  if(c)raw.writeUInt32BE(parseInt(c+'ff',16),y*stride+x*4+1)
 }
 writeFileSync(out+file+'.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
  chunk('IHDR',Buffer.concat([int(size),int(size),Buffer.from([8,6,0,0,0])])),
  chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]))
}
const coats=['b96d38','62412d','77554a']
const colors=['f6d8a2','38252a','e7a864','19141c','d28679','865439','e6cea3','332323']
function tint(c,d){
 return c.match(/../g).map(v=>Math.min(255,Math.max(0,parseInt(v,16)+d)).toString(16).padStart(2,'0')).join('')
}
png('entity/wildlife',128,(x,y)=>{
 const c=x<88?coats[Math.floor(y/40)%3]:colors[y>>4]
 const fleck=(x*31+(y>>1)*83+x*(y>>1)*13)%19-9
 return tint(c,fleck+(x<88?Math.floor((y%40)/6)*-2:0))
})
const cuts=[
 '      ###   ',
 '    ##aaa## ',
 '  ##aabbba# ',
 ' #aaabbcba# ',
 '#aabbaabca# ',
 '#abbccaaba# ',
 '#abcccbba#  ',
 ' #abbbaa#   ',
 '  ######    ']
const hide=[
 ' ##     ## ',
 '#ba#####ab#',
 '#baaabbabb#',
 ' #bbaaabb# ',
 '  #bbaab#  ',
 '  #aabbb#  ',
 ' #aabbabb# ',
 '#abbbaaabb#',
 '#bb#####ba#',
 ' ##     ## ']
const bundle=[
 '    #####  ',
 '  ##aaabb# ',
 ' #ababbcb# ',
 ' #bbabccb# ',
 ' #bbabccc# ',
 '  #bbaac#  ',
 '  ##abbc#  ',
 ' #ab####   ',
 ' ###       ']
function sprite(name,rows,palette,torn=false){
 png('item/'+name,16,(x,y)=>{
  if(torn&&x>=9&&x<14&&y>=9&&y<=14)return y===x||x+y===23?'ec5041':'411e28'
  const key=rows[y-3]?.[x-2]
  return key==='#'?'382229':palette['abc'.indexOf(key)]
 })
}
sprite('raw_game',cuts,['ffd09d','cc5354','8c263e'])
sprite('roast_game',cuts,['f9ac59','a14f2e','692824'])
sprite('wild_hide',hide,['ca8240','945035'])
for(const [i,id] of ['deer','bear','boar'].entries())for(const torn of [false,true])
 sprite((torn?'damaged_':'')+id+'_carcass',bundle,['efc38d',coats[i],tint(coats[i],-26)],torn)
