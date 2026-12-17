package ages;

import java.util.*;
import net.fabricmc.fabric.api.biome.v1.*;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.tags.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.equipment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;

public final class Metals {
    static final Map<String,Block> BLOCKS=new LinkedHashMap<>();
    static final List<String> TIERS=List.of("copper","bronze","iron","mild_steel","tool_steel","diamond");
    static final List<String> SHAPES=List.of("pickaxe","axe","shovel","hoe","sword","spear","knife","helmet","chestplate","leggings","boots");
    static final int[] COST={3,3,1,2,2,1,1,5,8,7,4};
    static final Map<Item,Integer> SCRAPS=new HashMap<>();
    static final Map<Item,Item> BOOKS=new HashMap<>();
    static final Set<Item> KNIVES=new HashSet<>();
    static final Map<Item,Item> REPAIR=new HashMap<>();

    static String path(Item item){return BuiltInRegistries.ITEM.getKey(item).getPath();}
    static Item lookup(String name) {
        if(Ages.ITEMS.containsKey(name))return Ages.item(name);
        return Objects.requireNonNull(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name)),name);
    }
    static Item metal(String tier){return lookup(tier.equals("diamond")?tier:tier+"_ingot");}
    static String component(String tier,int i) {
        return tier+"_"+SHAPES.get(i)+switch(i){
            case 4,6->"_blade";
            case 0,1,2,3,5->"_head";
            default->"";
        };
    }
    static Block block(String name,boolean kiln,boolean ore) {
        var key=ResourceKey.create(Registries.BLOCK,Ages.id(name));
        var props=BlockBehaviour.Properties.of().setId(key).strength(ore?3:2,6)
            .sound(ore?SoundType.STONE:SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE);
        if(ore)props.requiresCorrectToolForDrops();
        Block b=Registry.register(BuiltInRegistries.BLOCK,key,kiln?new KilnBlock(props):new Block(props));
        BLOCKS.put(name,b);
        var id=ResourceKey.create(Registries.ITEM,Ages.id(name));
        var bi=new BlockItem(b,new Item.Properties().setId(id).useBlockDescriptionPrefix());
        Ages.ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,id,bi));
        return b;
    }
    static void register(){
        for(String ore:List.of("tin","nickel")){
            block(ore+"_ore",false,true);
            block("deepslate_"+ore+"_ore",false,true);
            BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD),GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE,Ages.id(ore+"_ore")));
        }
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_OVERWORLD),GenerationStep.Decoration.UNDERGROUND_ORES,
            ResourceKey.create(Registries.PLACED_FEATURE,Ages.id("upper_nickel")));
        for(String name:List.of("raw_tin","tin_ingot","raw_nickel","nickel_ingot","bronze_ingot",
            "coal_dust","mild_steel_ingot","tool_steel_ingot","tool_steel_scrap")) Ages.add(name,p->p);
        Ages.add("mortar_and_pestle",p->p.durability(128));
        block("copper_anvil",false,false);
        block("unfired_clay_furnace",true,false);
        block("clay_furnace",true,false);
        block("brick_furnace",true,false);
        block("reinforced_furnace",true,false);
        Kiln.register();
        KNIVES.add(Ages.item("flint_knife"));
        for(String tier:TIERS) registerGear(tier);
        Ages.add("netherite_knife",p->p.durability(2031));
        KNIVES.add(Ages.item("netherite_knife"));
        REPAIR.put(Ages.item("netherite_knife"),Items.NETHERITE_INGOT);
        for(int i=0;i<10;i++) REPAIR.put(lookup("netherite_"+SHAPES.get(i)),Items.NETHERITE_INGOT);
        DefaultItemComponentEvents.MODIFY.register(context->{
            for(int i=0;i<6;i++){
                tuneTool(context,lookup("copper_"+SHAPES.get(i)),120,4.5f);
                if(i<4)tuneTool(context,BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("stone_"+SHAPES.get(i))),60,3f);
            }
        });
    }
    private static void tuneTool(DefaultItemComponentEvents.ModifyContext context,Item target,int durability,float rate){
            context.modify(target,(builder,provider,item)->{
                builder.set(DataComponents.MAX_DAMAGE,durability);
                Tool old=builder.build().get(DataComponents.TOOL);
                if(old!=null){
                    var rules=old.rules().stream().map(r->new Tool.Rule(r.blocks(),r.speed().map(speed->speed>1?rate:speed),r.correctForDrops())).toList();
                    builder.set(DataComponents.TOOL,new Tool(rules,old.defaultMiningSpeed(),old.damagePerBlock(),old.canDestroyBlocksInCreative()));
                }
            });
    }
    private static void registerGear(String tier) {
        boolean bronze=tier.equals("bronze"), refined=tier.equals("tool_steel");
        boolean custom=bronze||refined||tier.equals("mild_steel");
        int durability=switch(tier){case "copper"->120;case "bronze"->180;case "iron"->250;case "mild_steel"->650;case "tool_steel"->1000;default->1561;};
        if(custom){
            var repair=TagKey.create(Registries.ITEM,Ages.id("repairs_"+tier));
            ToolMaterial m=new ToolMaterial(bronze?BlockTags.INCORRECT_FOR_COPPER_TOOL:
                refined?BlockTags.INCORRECT_FOR_DIAMOND_TOOL:BlockTags.INCORRECT_FOR_IRON_TOOL,
                durability,bronze?5:refined?8:7,bronze?1.5f:refined?3:2.5f,14,repair);
            Ages.add(tier+"_pickaxe",p->p.pickaxe(m,1,-2.8f));
            Ages.add(tier+"_axe",p->p.axe(m,6,-3.1f));
            Ages.add(tier+"_shovel",p->p.shovel(m,1.5f,-3));
            Ages.add(tier+"_hoe",p->p.hoe(m,-m.attackDamageBonus(),-1));
            Ages.add(tier+"_sword",p->p.sword(m,3,-2.4f));
            Ages.add(tier+"_spear",p->p.spear(m,.85f,.82f,.65f,4f,12f,8.25f,5.1f,12.5f,4.6f));
            var defense=Map.of(ArmorType.HELMET,bronze?2:3,ArmorType.CHESTPLATE,bronze?5:refined?8:7,
                ArmorType.LEGGINGS,bronze?4:6,ArmorType.BOOTS,bronze?1:refined?3:2);
            ArmorMaterial armor=new ArmorMaterial(bronze?12:refined?26:21,defense,14,ArmorMaterials.IRON.equipSound(),
                bronze?0:refined?2:1,0,repair,ResourceKey.create(EquipmentAssets.ROOT_ID,Ages.id(tier)));
            defense.keySet().forEach(part->Ages.add(tier+"_"+part.getName(),p->p.humanoidArmor(armor,part)));
        }
        Ages.add(tier+"_knife",p->p.durability(durability));
        KNIVES.add(Ages.item(tier+"_knife"));
        for(int i=0;i<SHAPES.size();i++){
            if(i<7) Ages.add(component(tier,i),p->p);
            String name=tier+"_"+SHAPES.get(i);
            Item gear=lookup(name);
            if(refined){
                SCRAPS.put(gear,COST[i]);
                Ages.add("bound_"+name,p->p.stacksTo(1));
                BOOKS.put(gear,Ages.item("bound_"+name));
            } else REPAIR.put(gear,metal(tier));
        }
    }
    public static boolean managed(ItemStack s){return refined(s)||REPAIR.containsKey(s.getItem());}
    public static boolean refined(ItemStack stack){return SCRAPS.containsKey(stack.getItem());}
    static int rank(ItemStack hand){
        if(!hand.is(ItemTags.PICKAXES))return -1;
        String name=path(hand.getItem());
        if(name.startsWith("netherite_"))return 7;
        for(int i=0;i<TIERS.size();i++)if(name.equals(TIERS.get(i)+"_pickaxe"))return i+1;
        if(hand.is(Ages.item("stone_pickaxe"))||hand.is(Ages.item("cobblestone_pickaxe"))||hand.is(Items.STONE_PICKAXE))return 0;
        return -1;
    }
    static boolean permits(BlockState s,ItemStack hand) {
        int rank=rank(hand);
        if(s.is(BlockTags.COPPER_ORES))return rank>=0;
        if(s.is(BLOCKS.get("tin_ore"))||s.is(BLOCKS.get("deepslate_tin_ore")))return rank>=1;
        if(s.is(BlockTags.IRON_ORES)||s.is(Blocks.COAL_ORE)||s.is(Blocks.DEEPSLATE_COAL_ORE))return rank>=2;
        if(s.is(Blocks.DIAMOND_ORE)||s.is(Blocks.DEEPSLATE_DIAMOND_ORE))return rank>=4;
        if(s.is(Blocks.ANCIENT_DEBRIS))return rank>=6;
        if(s.is(Blocks.OBSIDIAN)||s.is(Blocks.CRYING_OBSIDIAN))return rank>=5;
        if(s.is(BlockTags.BASE_STONE_OVERWORLD))return rank>=2;
        if(s.is(BlockTags.ORES)||s.is(BLOCKS.get("nickel_ore"))||s.is(BLOCKS.get("deepslate_nickel_ore")))return rank>=3;
        return true;
    }
}
