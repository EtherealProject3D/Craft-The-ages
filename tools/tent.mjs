// Match Tent.PANELS in save order. Each model faces north before blockstate rotation.
export function tentModels(save,base){
 const panels=[], variants={}, models=new Map()
 for(let z=0;z<7;z++)for(let x=-2;x<=2;x++){
  if(z===3&&x===0)continue
  const top=3-Math.abs(x)
  for(let y=0;y<=top;y++){
   const end=z===0||z===6, front=z===0, roof=y===top, side=Math.abs(x)===2
   if(!(roof||side||z===6||(front&&x!==0)))continue
   const elements=[]
   function panel(from,to,texture='hide',angle=0){
    const faces={}
    for(const face of ['up','down','north','south','west','east']){
     const [a,b]=['up','down'].includes(face)?[0,2]:['east','west'].includes(face)?[2,1]:[0,1]
     const u=texture==='hide'&&a===0&&from[0]>=0?from[0]:0
     faces[face]={texture:'#'+texture,uv:[u,0,Math.min(16,u+to[a]-from[a]),Math.min(16,to[b]-from[b])]}
    }
    const rotation=angle?{origin:[8,12,8],axis:'z',angle}:undefined
    elements.push({from,to,rotation,faces})
   }
   if(roof){
    if(!x){
     panel([0,3,0],[16,5,16])
     panel([6,1,0],[10,6,16],'wood')
     if(front)panel([0,-3,0],[16,3,3],'wood')
    }else{
     const angle=x<0?45:-45
     panel([-3.5,11,0],[19.5,13,16],'hide',angle)
     if(end)panel([-4,10,front?-1:14],[20,14,front?2:17],'wood',angle)
    }
   }
   if(side){
    const left=x<0?0:14
    panel([left,0,0],[left+2,roof?5:16,16])
    if(end||z===3){
     const a=x<0?0:13,b=front?0:z===6?13:7
     panel([a,0,b],[a+3,roof?5:16,b+3],'wood')
    }
   }
   if(end&&!(front&&!x)){
    const depth=front?1:13
    panel([0,0,depth],[16,roof?4:16,depth+2])
    // Fill the triangular gables just inside the sloping wooden trim.
    if(roof&&x)for(let i=0;i<8;i++){
     const l=x<0?2*i:14-2*i
     panel([l,4,depth],[l+2,5+2*i,depth+2])
    }
    if(front&&!side){
     const a=x<0?13:0
     panel([a,0,0],[a+3,16,4],'wood')
     const fold=x<0?9:3
     panel([fold,0,-1],[fold+4,16,1])
     if(y===1)panel([fold-1,1,-2],[fold+5,3,2],'tie')
    }
   }
   const key=JSON.stringify(elements)
   if(!models.has(key)){
    const name=models.size?'tent_'+models.size:'tent'
    save(base+'models/block/'+name,{ambientocclusion:false,textures:{particle:'crafttheages:block/tent',
     hide:'crafttheages:block/tent',wood:'minecraft:block/spruce_log',tie:'minecraft:block/stripped_oak_log'},elements})
    models.set(key,'crafttheages:block/'+name)
   }
   panels.push(models.get(key))
  }
 }
 for(let rot=0;rot<4;rot++)panels.forEach((model,i)=>{
  variants['panel='+(rot*panels.length+i)]={model,y:rot*90}
 })
 save(base+'blockstates/tent',{variants})
}
