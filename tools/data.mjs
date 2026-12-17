// Run with node tools/data.mjs. Outputs are committed so players only need the JDK.
import { mkdirSync, writeFileSync } from 'node:fs'
import { dirname } from 'node:path'
export function save(path, data) {
  const file='src/main/resources/'+path+'.json'
  mkdirSync(dirname(file),{recursive:true})
  writeFileSync(file,JSON.stringify(data,null,2)+'\n')
}
const mod='crafttheages:', mc='minecraft:', recipes='data/crafttheages/recipe/', vanilla='data/minecraft/recipe/'
export const book={
  'key.crafttheages.playtest':'Session 2 playtest checklist',
 'key.crafttheages.journal':'Adventurer’s Journal',
  'message.crafttheages.discovery':'Journal updated  ·  Press J to read',
  'message.crafttheages.shelter':'Sleep within five blocks of a lit campfire or under shelter.',
  'message.crafttheages.space':'Face a clear, flat area 5 blocks wide and 7 deep. Stand outside the entrance.',
  'block.crafttheages.charcoal_pit':'Covered Charcoal Pit',
  'block.crafttheages.charcoal_pile':'Charcoal Pile',
  'block.crafttheages.tent':'Hide Tent'
}
const pages=[
 ['intro','Adventurer’s Journal','Break leaves by hand for sticks.\n\nCarry discoveries in your inventory to record new pages.\n\nLook for gravel, birch trees and sand.'],
 ['sticks','Humble Beginnings','Dig gravel with a stick to gather loose stones.\n\nA shovel improves your chances of finding flint.','stick'],
 ['stone','Loose Stones','S = stone   I = stick\nDots are empty.\n\nAxe          Shovel\nS S             S .\nS I              I .\n\nPickaxe    Hoe\nS S             S S\nI .              I I',mod+'loose_stone'],
 ['tools','The Stone Age','Try birch, spruce or poplar. Craft a log with a stone axe for two planks.\n\nMake a campfire with a row of logs, a row of sticks above, and a stick at top center.',mc+'stone_axe'],
 ['flint','A Spark of Ingenuity','Combine flint and loose stone to make a fire starter. Use it on a campfire.\n\nFlint above a stick makes a knife. Bring it to a crafting table.','flint'],
 ['fire','The First Flame','Light a campfire in a hole with sand below and on four sides. Cover with sand.\n\nWhen smoke stops, dig up the cap and break the pile by hand.','campfire'],
 ['charcoal','Blackened Wood','Keep this charcoal for the next age.\n\nLook for clay near water and use a stone pickaxe to gather copper ore.','charcoal'],
 ['food','Camp Supper','At a crafting table, put a carcass and knife on opposite ends of one row. Leave the middle empty.\n\nA sheep supplies a blanket. Put it above two rows of tall grass.',mod+'flint_knife'],
 ['bed','A Place to Rest','Keep a lit campfire within five blocks or sleep under a roof surrounded by three walls. A hide tent also gives shelter.','straw_bed'],
 ['tent','Home Away From Home','H = cow hide\nI = stick\n\nH I H\nH I H\nI H I\n\nFace clear, level land. Place at the doorway. Break a panel to pack up.',mod+'hide_tent'],
 ['copper','Copper in the Hills','Make a ring of eight clay balls. Place the kiln and cure it with charcoal.','raw_copper'],
 ['clay','Playing with Clay','Click the kiln to select a job. Carry charcoal for curing and bricks. Click the bottom center to collect a finished batch.',mod+'unfired_clay_furnace'],
 ['smelt','The Copper Age','Seven copper ingots make an anvil. Forge a head and fit sticks below it at the bench. Mine tin with copper at Y 20 to 136.', 'copper_ingot'],
 ['tin','A Little Tin','Fire clay balls into bricks. Ring eight bricks around an empty slot. Alloy three copper and one tin in the brick furnace.',mod+'raw_tin'],
 ['bronze','The Bronze Age','Bronze opens hardwood, coal and iron. Break stone into loose stones. Fire raw iron with mineral coal.',mod+'bronze_ingot'],
 ['iron','The Iron Age','Mine nickel with iron. Search cave walls at Y 32 to 80 or deeper. Build an iron anvil. Grind coal with a mortar for steel.','iron_ingot'],
 ['stonework','Breaking Ground','A stone furnace cooks food. Use the brick furnace for stone and smooth stone. A blast furnace speeds up iron.','cobblestone'],
 ['nickel','Nickel Veins','Surround a brick furnace with iron at the corners and bricks on the sides. Keep nickel for the next alloy.',mod+'raw_nickel'],
 ['dust','Carbon Dust','Combine an iron ingot and coal dust in the brick furnace. Bring an extra piece of coal for fuel.',mod+'coal_dust'],
 ['steel','The Steel Age','Mild steel mines diamonds. Repair in hotbar slot 1 at the iron anvil. One ingot restores half durability.',mod+'mild_steel_ingot'],
 ['refined','Master Metallurgist','Refine mild steel with nickel and dust. Tool steel mines obsidian. Worn gear returns scrap and a book if enchanted.',mod+'tool_steel_ingot'],
 ['recycle','Waste Not, Want Not','Scraps return mild steel. Crouch and use an enchanting table with the matching item in hotbar 1 and book in 2.',mod+'tool_steel_scrap'],
 ['inherit','A Family Heirloom','A treasured enchantment lives on. Build a full library of fifteen shelves to bind the strongest books.',mod+'bound_tool_steel_pickaxe'],
 ['diamond','The Diamond Age','Use an iron anvil for diamond parts. Try a diamond pickaxe on ancient debris before firing it in a reinforced furnace.','diamond'],
 ['netherite','The Netherite Age','Use the smithing table to upgrade diamond equipment. A diamond knife can also be upgraded.','netherite_ingot']
]
const unlocks={
  stone:["stone_hatchet","stone_hoe","stone_shovel","stone_pickaxe","stone_club"].map(n=>mod+n),
  tools:[mc+"campfire"],flint:["flint_knife","flint_spear","fire_starter"].map(n=>mod+n),
  copper:[mod+'unfired_clay_furnace'],smelt:[mod+'copper_anvil'],tin:[mod+'brick_furnace'],iron:[mod+'mortar_and_pestle',mod+'reinforced_furnace'],
  food:[mc+"straw_bed"],tent:[mod+"hide_tent"]
}
for (const [name,title,text,icon] of pages) {
  book['journal.crafttheages.'+name]=title+'\n\n'+text
  if(!icon)continue
  const parent=({clay:'copper',smelt:'clay',tin:'smelt',bronze:'tin',iron:'bronze',stonework:'iron',nickel:'iron',dust:'iron',steel:'dust',refined:'steel',recycle:'refined',inherit:'recycle',diamond:'steel',netherite:'diamond',tools:'stone',stone:'sticks',flint:'tools',fire:'flint',charcoal:'fire',food:'flint',bed:'food',tent:'food',copper:'tools'})[name]
  save('data/crafttheages/advancement/'+name,{
    parent:parent?mod+parent:undefined,
    display:{icon:{id:icon.includes(':')?icon:mc+icon},title,description:text.split('\n')[0],
      announce_to_chat:false,background:parent?undefined:'minecraft:gui/advancements/backgrounds/stone'},
    rewards:unlocks[name]?{recipes:unlocks[name]}:undefined,
    criteria:{discover:{trigger:'minecraft:impossible'}}
  })
}
const stick=mc+'stick',stone=mod+'loose_stone',flint=mc+'flint',blanket=mod+'wool_blanket'
function shape(name,pattern,key,van=false,id=name){
  save((van?vanilla:recipes)+name,{type:mc+'crafting_shaped',pattern,key,result:{id:id.includes(':')?id:(van?mc:mod)+id}})
}
save(recipes+'processing',{type:mod+'processing'})
for(const [tool,pattern] of Object.entries({hatchet:['SS','SI'],pickaxe:['SS','I '],hoe:['SS','II'],shovel:['S','I'],club:['S ','SI']})){
  shape('stone_'+tool,pattern,{S:stone,I:stick},false,tool==='club'?mod+'stone_club':mc+'stone_'+(tool==='hatchet'?'axe':tool))
  shape('cobblestone_'+tool,pattern,{S:'#minecraft:stone_tool_materials',I:stick})
}
for(const tag of ['axes','pickaxes','shovels','hoes','spears']){
 const name=tag==='axes'?'hatchet':tag.slice(0,-1)
 save('data/minecraft/tags/item/'+tag,{replace:false,values:tag==='spears'?[mod+'flint_spear']:['stone_','cobblestone_'].map(p=>mod+p+name)})
}
shape('flint_knife',['F','I'],{F:flint,I:stick})
shape('flint_spear',['  F',' I ','I  '],{I:stick,F:flint})
save(recipes+'fire_starter',{type:mc+'crafting_shapeless',ingredients:[stone,flint],result:{id:mod+'fire_starter'}})
shape('hide_tent',['HIH','HIH','IHI'],{H:mod+'cow_hide',I:stick})
shape('campfire',[' I ','III','LLL'],{I:stick,L:'#minecraft:logs'},true)
shape('straw_bed',[' B ','GGG','GGG'],{B:blanket,G:mc+'tall_grass'},true)
for(const color of 'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split(' '))
  shape(color+'_bed',[' B ','WWW','PPP'],{B:blanket,W:mc+color+'_wool',P:'#minecraft:planks'},true)
for(const wood of 'oak dark_oak pale_oak spruce birch jungle mangrove acacia cherry poplar crimson warped bamboo'.split(' '))
  disable(wood+'_planks')
for(const tier of ['wooden','stone'])
  for(const tool of ['sword','spear','pickaxe','axe','hoe','shovel']) disable(tier+'_'+tool)
function disable(name){
  save(vanilla+name,{type:mod+'retired'})
}
save('data/minecraft/loot_table/blocks/campfire',{type:mc+'block',pools:[{rolls:1,entries:[{
 type:mc+'item',name:mc+'campfire',condition:{type:mc+'match_block',blocks:mc+'campfire',state:{lit:'false'}}
}]}]})
save('data/crafttheages/loot_table/blocks/charcoal_pile',{type:mc+'block',pools:[{rolls:1,entries:[{type:mc+'item',name:mc+'charcoal',modifier:[{type:mc+'set_count',count:3}]}]}]})
const names=['loose_stone','wool_blanket','cow_hide','pig_hide','hide_tent','flint_spear','fire_starter','flint_knife']
for(const prefix of ['stone_','cobblestone_']) for (const tool of ['hatchet','pickaxe','shovel','hoe','club']) names.push(prefix+tool)
for(const animal of ['cow','pig','chicken','rabbit','sheep']) names.push(animal+'_carcass','damaged_'+animal+'_carcass')
export const spriteNames=[]
for(const name of names){
 book['item.crafttheages.'+name]=name.split('_').map(w=>w[0].toUpperCase()+w.slice(1)).join(' ')
 const stoneTool=/^(?:cobble)?stone_(hatchet|pickaxe|hoe|shovel)$/.exec(name)
 const model=stoneTool?mc+'item/stone_'+(stoneTool[1]==='hatchet'?'axe':stoneTool[1]):mod+'item/'+name
 save('assets/crafttheages/items/'+name,{model:{type:mc+'model',model}})
 if(stoneTool)continue
 spriteNames.push(name)
 save('assets/crafttheages/models/item/'+name,{parent:mc+'item/'+(/hatchet|axe|club|hoe|shovel|knife|spear/.test(name)?'handheld':'generated'),textures:{layer0:mod+'item/'+name}})
}
save('assets/crafttheages/lang/en_us',book)
