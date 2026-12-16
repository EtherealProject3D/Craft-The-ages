// Original 64 x 64 human skins. Each box is unfolded onto the standard wide-arm UV map.
import {crc32,deflateSync} from 'node:zlib'
import {mkdirSync,writeFileSync} from 'node:fs'
const out='src/preview/resources/assets/crafttheages/textures/entity/resident/'
mkdirSync(out,{recursive:true})
const int=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(tag,data){
 const body=Buffer.concat([Buffer.from(tag),data])
 return Buffer.concat([int(data.length),body,int(crc32(body))])
}
const roles={
 // complexion, hair, eyes, shirt, outer garment, trim, headwear
 innkeeper:['efae7c','552828','448481','ead6ab','8f2744','eeb457','831f3b'],
 smith:    ['b87450','392725','89aeb2','585961','763d28','d89b56','502d21'],
 grocer:   ['e4a675','a55625','456451','d8b475','427045','d9be5c','635029'],
 weaver:   ['995936','281b29','674736','ebe0c9','315686','65c8c1','335685'],
 florist:  ['f7bb92','ae5526','448576','a3b26a','27584a','f18691','33644e'],
 baker:    ['cb895f','513122','735038','a35837','e4d9c2','9a5438','ede0c5'],
 butcher:['cc8b69','583021','668f7f','8b3932','eee0bb','b34932','744132'],
 clerk:['dfaa81','53352d','6b913f','eac891','253f69','d29834','324772'],
 sexton:['a4684c','ac9d89','586a87','dfd2ad','4e384f','e3bc63','38283c'],
 miller:['a1674a','211827','99b2bc','a8c4bd','dfd1ab','8b4824','e9dea9'],
 farmer:['d7996a','844622','6f7b4b','dfc484','596637','935535','dda747'],
 guard:['915637','251f1c','82af7b','716453','365975','c5cace','7b8890'],
 herder:['e7a977','af5a34','5f7534','d9cfb3','90482e','ebc387','55432d'],
 groom:['cea07b','422b1a','6f9677','728e81','63412c','dfb573','3e4331'],
 store:['a56643','352524','879565','a8b1b2','285f49','e5af55','285f49'],
 carpenter:['d8966b','7e3d26','679696','ead9b6','985231','c08946','985231'],
 tannery:['8b4e35','c49966','879565','ead9b6','684431','c89459','684431'],
 tailor:['eca77b','4e2a24','679696','a8b1b2','723956','f2c068','723956'],
 apothecary:['bd7751','352524','879565','ead9b6','405837','d5da89','405837'],
 jeweler:['a56643','7e3d26','679696','ead9b6','533876','e5ba47','533876'],
 bookshop:['d8966b','c49966','879565','a8b1b2','804733','deba72','804733'],
 warehouse:['8b4e35','4e2a24','679696','ead9b6','4c6466','c28649','4c6466'],
 coop:['eca77b','352524','879565','ead9b6','8b4539','e3b75b','8b4539'],
 granary:['bd7751','7e3d26','679696','a8b1b2','be863a','734632','be863a'],
 brewery:['a56643','c49966','879565','ead9b6','73492d','d79432','73492d'],
 fishery:['d8966b','4e2a24','679696','ead9b6','284d6d','8dbab7','284d6d'],
 watermill:['8b4e35','352524','879565','a8b1b2','347878','c0d1b4','347878'],
 sawmill:['eca77b','7e3d26','679696','ead9b6','6e4428','ca643a','6e4428'],
 court:['bd7751','c49966','879565','ead9b6','643049','bfb898','643049'],
 bounty:['a56643','4e2a24','679696','a8b1b2','4b4c49','ab8546','4b4c49'],
 treasury:['d8966b','352524','879565','ead9b6','35385c','eac049','35385c'],
 barracks:['8b4e35','7e3d26','679696','ead9b6','424e70','d7b368','424e70'],
 library:['eca77b','c49966','879565','a8b1b2','764838','dbcb85','764838'],
 townhouse:['bd7751','4e2a24','679696','ead9b6','516438','cca253','516438'],
 manor:['a56643','352524','879565','ead9b6','772e40','e3bc56','772e40'],
 bandit:['bb7957','462627','62836e','6b4835','423729','bb7542','342827'],
 tracker:['c38b68','40252b','36514c','243537','60352a','deb664','33251b'],
 fugitive:['dd9367','412d25','7c5245','755f43','423729','a37746','271c20'],
 peddler:['b57450','3d2922','dfb269','305565','662c27','d6aa58','3c2923'],
 highwayman:['e5a276','663527','546678','343742','4d242f','bba262','262332'],
 farmstead:['d8966b','7e3d26','679696','a8b1b2','45703b','d5b962','45703b']
}
function tint(color,value){
 return color.match(/../g).map(c=>Math.min(255,Math.max(0,parseInt(c,16)+value)).toString(16).padStart(2,'0')).join('')
}
for(const [job,[skin,hair,eyes,shirt,cloth,trim,cap]] of Object.entries(roles)){
 const raw=Buffer.alloc(64*257), smith=job==='smith', baker=job==='baker', flowers=job==='florist'
 const long=flowers||['weaver','innkeeper','miller','clerk','farmer','groom','store','tailor','apothecary','tannery','court','library','farmstead'].includes(job)
 function dot(x,y,c,light=0){
  const grain=((x*41+y*13+x*y*17)%13)-6
  if(c)raw.writeUInt32BE(parseInt(tint(c,grain+light)+'ff',16),y*257+x*4+1)
 }
 function box(x,y,w,h,d,paint){
  for(const [name,u,v,width,height,light] of [
   ['top',d,0,w,d,8],['bottom',d+w,0,w,d,-18],['right',0,d,d,h,-9],
   ['front',d,d,w,h,0],['left',d+w,d,d,h,-7],['back',2*d+w,d,w,h,-13]]){
   for(let j=0;j<height;j++)for(let i=0;i<width;i++)
    dot(x+u+i,y+v+j,paint(name,i,j),light+(i===0?-6:0))
  }
 }
 box(0,0,8,8,8,(face,x,y)=>{
  if(face==='bottom')return skin
  if(face!=='front'){
   if(face==='top'||face==='back'||y<3)return hair
   const f=face==='left'?x:7-x
   return f===3&&(y===4||y===5)?skin:f<3&&(y>4||f===0)?skin:hair
  }
  if(y===0||y===1&&x!==4||x===0&&y<4||x===7&&y<3)return hair
  if(y===3&&(x===1||x===2||x===5||x===6))return tint(hair,10)
  if(y===4&&(x===1||x===6))return 'fff4db'
  if(y===4&&(x===2||x===5))return eyes
  if(y===5&&(x===0||x===7))return tint(skin,-15)
  if(y===6&&(x===3||x===4))return long?'994033':'754236'
  if((smith||job==='grocer')&&(y===7||y===6&&x!==3&&x!==4||y===5&&(x<2||x>5)))return hair
  return tint(skin,y===2?-10:0)
 })
 box(32,0,8,8,8,(face,x,y)=>{
  if(face==='bottom')return null
  if(face==='top')return flowers?hair:cap
  if(flowers&&y===1&&x%3!==1)return x%2===0?'f67792':'ffdf77'
  if(y===(smith?1:2))return baker?'c9b794':trim
  if(y<(smith?1:2))return cap
  if(job==='bandit'||job==='highwayman'||job==='fugitive'||job==='tracker')return face!=='front'||y<=2||x===0||x===7?cap:y>4?cloth:null
  if(face==='front')return y<5&&long&&(x===0||x===7)?hair:null
  return long&&face==='back'?hair:null
 })
 box(16,16,8,12,4,(face,x,y)=>{
  if(face==='front'&&y<2&&Math.abs(x-3.5)<2-y)return skin
  return shirt
 })
 box(16,32,8,12,4,(face,x,y)=>{
  if(face==='bottom'||face==='top')return null
  if(y===7||y===8)return face==='front'&&(x===3||x===4)?'edb852':'4c2b24'
  if(face==='back'&&long&&y<4&&x>=2&&x<=5)return hair
  if(y===11)return trim
  if(face==='front'){
   if(y<3&&x>1&&x<6)return null
   if((smith||baker)&&y<3)return x===1||x===6?cloth:null
   if((smith||baker)&&y===3&&(x===1||x===6))return 'f5c071'
   if(job==='guard'&&y<7&&x>3&&x<7&&y>=3)return y===6&&x!==5?cloth:'e1bc66'
   if(job==='butcher'&&y<4&&x>1&&x<6)return 'f1e0c1'
   if(job==='sexton'&&y<7&&(x===2||x===5))return trim
   if(y===5&&smith&&x>3)return '4a2922'
   if(y===6&&flowers&&x>0&&x<7)return x%2===0?trim:'f7d99b'
   if(!smith&&!baker&&y<7&&x===3)return y%2===0?trim:'35252d'
   if(y>=9&&x>1&&x<6&&job==='innkeeper')return 'f6e4c7'
  }
  return cloth
 })
 for(const left of [true,false]){
  box(left?32:40,left?48:16,4,12,4,(face,x,y)=>face==='bottom'||y>=(smith?5:9)?skin:shirt)
  box(left?48:40,left?48:32,4,12,4,(face,x,y)=>{
   if(face==='bottom')return smith?'392423':null
   if(face==='top'||y<2)return cloth
   if(y===2||y===8)return trim
   if(smith&&y>8)return '503024'
   if(y===7)return tint(shirt,-20)
   return null
  })
  box(left?16:0,left?48:16,4,12,4,(face,x,y)=>{
   if(face==='bottom')return '241c1f'
   if(y===7)return '815133'
   if(y>=8)return y===11?'2b2024':'50302a'
   return long?cloth:'3d3540'
  })
  box(0,left?48:32,4,12,4,(face,x,y)=>{
   if(face==='top'||face==='bottom')return null
   if(y===8)return '6e4431'
   if(y<(long?6:4)&&(face==='front'||long))return y===(long?5:3)?trim:cloth
   return null
  })
 }
 writeFileSync(out+job+'.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
  chunk('IHDR',Buffer.concat([int(64),int(64),Buffer.from([8,6,0,0,0])])),
  chunk('IDAT',deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]))
}
