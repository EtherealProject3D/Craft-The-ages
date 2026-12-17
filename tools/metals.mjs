import {book,save} from './data.mjs'
const id='crafttheages:', mc='minecraft:', base='assets/crafttheages/', data='data/crafttheages/'
export const tiers=['copper','bronze','iron','mild_steel','tool_steel','diamond']
export const gear=['pickaxe','axe','shovel','hoe','sword','spear','knife','helmet','chestplate','leggings','boots']
const extras=['raw_tin','tin_ingot','raw_nickel','nickel_ingot','bronze_ingot','coal_dust','mild_steel_ingot','tool_steel_ingot','tool_steel_scrap','mortar_and_pestle','netherite_knife']
export const blocks=['tin_ore','deepslate_tin_ore','nickel_ore','deepslate_nickel_ore','unfired_clay_furnace','clay_furnace','brick_furnace','reinforced_furnace','copper_anvil']
export const sprites=[]
const custom=['bronze','mild_steel','tool_steel']
function title(name){return name.split('_').map(w=>w[0].toUpperCase()+w.slice(1)).join(' ')}
function sprite(name,hand=false){
 sprites.push(name)
 book['item.crafttheages.'+name]=title(name)+(name.startsWith('bound_')?' Book':'')
 save(base+'items/'+name,{model:{type:mc+'model',model:id+'item/'+name}})
 save(base+'models/item/'+name,{parent:mc+'item/'+(hand?'handheld':'generated'),textures:{layer0:id+'item/'+name}})
}
for(const name of extras)sprite(name,name.endsWith('knife'))
for(const tier of tiers){
 const vanilla=!custom.includes(tier)
 if(!vanilla){
  book['tag.item.crafttheages.repairs_'+tier]=title(tier)+' repair materials'
  save(data+'tags/item/repairs_'+tier,{values:tier==='tool_steel'?[]:[id+tier+'_ingot']})
  const layer=[{texture:id+tier}]
  save(base+'equipment/'+tier,{layers:{humanoid:layer,humanoid_leggings:layer}})
 }
 for(const [i,kind] of gear.entries()){
  const name=tier+'_'+kind
  if(!vanilla||kind==='knife')sprite(name,i<7)
  if(tier==='tool_steel')sprite('bound_'+name)
  if(vanilla&&kind!=='knife')save('data/minecraft/recipe/'+name,{type:id+'retired'})
  if(i>=7)continue
  const part=name+(['sword','knife'].includes(kind)?'_blade':'_head')
  sprite(part)
  save(data+'recipe/'+name,{type:mc+'crafting_shaped',category:'equipment',key:{H:id+part,I:mc+'stick'},
     pattern:['sword','knife'].includes(kind)?['H','I']:['H','I','I'],result:{id:(vanilla&&kind!=='knife'?mc:id)+name}})
 }
}
save(data+'recipe/netherite_knife',{type:mc+'smithing_transform',base:id+'diamond_knife',template:mc+'netherite_upgrade_smithing_template',addition:mc+'netherite_ingot',result:{id:id+'netherite_knife'}})
for(const [tag,part] of Object.entries({axes:'axe',pickaxes:'pickaxe',shovels:'shovel',hoes:'hoe',swords:'sword',spears:'spear',head_armor:'helmet',chest_armor:'chestplate',leg_armor:'leggings',foot_armor:'boots'})){
 const values=custom.map(t=>id+t+'_'+part)
 if(['axes','pickaxes','shovels','hoes'].includes(tag))values.push(...['stone_','cobblestone_'].map(t=>id+t+(tag==='axes'?'hatchet':part)))
 if(tag==='spears')values.push(id+'flint_spear')
 save('data/minecraft/tags/item/'+tag,{values})
}
function recipe(name,pattern,key){save(data+'recipe/'+name,{type:mc+'crafting_shaped',pattern,key,result:{id:id+name}})}
recipe('unfired_clay_furnace',['CCC','C C','CCC'],{C:mc+'clay_ball'})
recipe('brick_furnace',['BBB','B B','BBB'],{B:mc+'brick'})
recipe('reinforced_furnace',['IBI','BFB','IBI'],{I:mc+'iron_ingot',B:mc+'brick',F:id+'brick_furnace'})
recipe('copper_anvil',['CCC',' C ','CCC'],{C:mc+'copper_ingot'})
recipe('mortar_and_pestle',[' I ','C C',' C '],{I:mc+'stick',C:mc+'cobblestone'})
for(const block of blocks){
 book['block.crafttheages.'+block]=title(block)
 const model=id+'block/'+block
 save(base+'items/'+block,{model:{type:mc+'model',model}})
 save(base+'blockstates/'+block,{variants:{'':{model}}})
 const output=block.endsWith('_ore')?'raw_'+block.replace('deepslate_','').slice(0,-4):block
 save(data+'loot_table/blocks/'+block,{type:mc+'block',pools:[{rolls:1,entries:[{type:mc+'item',name:id+output}]}]})
}
save('data/minecraft/tags/block/mineable/pickaxe',{values:blocks.map(b=>id+b)})
save('data/minecraft/tags/block/ores',{values:blocks.slice(0,4).map(b=>id+b)})
for(const metal of ['tin','nickel']){
 const name=metal+'_ore',tin=metal==='tin'
 save(data+'worldgen/feature/'+name,{type:mc+'ore',size:tin?9:6,discard_chance_on_air_exposure:0,
 targets:['stone','deepslate'].map(s=>({state:id+(s==='stone'?'':'deepslate_')+name,target:{predicate_type:mc+'tag_match',tag:mc+s+'_ore_replaceables'}}))})
 save(data+'worldgen/placed_feature/'+name,{feature:id+name,placement:[
 {type:mc+'count',count:tin?16:9},{type:mc+'in_square'},
 {type:mc+'height_range',height:{type:mc+'uniform',min_inclusive:{absolute:tin?20:-48},max_inclusive:{absolute:tin?136:64}}},
 {type:mc+'biome'}]})
}
save(data+'worldgen/placed_feature/upper_nickel',{feature:id+'nickel_ore',placement:[
 {type:mc+'count',count:5},{type:mc+'in_square'},
 {type:mc+'height_range',height:{type:mc+'uniform',min_inclusive:{absolute:32},max_inclusive:{absolute:96}}},
 {type:mc+'biome'}]})
for(const tree of 'oak birch spruce poplar dark_oak acacia jungle cherry pine redwood willow'.split(' ')){
 const parts=['stem','limb']
 if(tree!=='poplar')parts.push('crown')
 if(['pine','redwood','willow'].includes(tree))parts.push('sapling')
 for(const part of parts)book['block.crafttheages.'+tree+'_'+part]=title(tree+'_'+part)
}
for(const c of ['red','yellow','orange'])book['block.crafttheages.'+c+'_poplar_crown']=title(c+'_poplar_crown')
save(base+'lang/en_us',book)
