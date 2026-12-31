package ages;

import java.util.*;
import ages.town.Farm;
import ages.town.Tankards;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

public final class FarmGoods {
    public static final List<String> CROPS=List.of("barley","oats","rye","flax","cabbage","onion","grapes","hops");
    public static final List<String> DRINKS=java.util.stream.Stream.concat(Beverages.ALCOHOL.stream(),Beverages.GLASSES.stream()).toList();
    public static final Map<Block,String> STATIONS=new IdentityHashMap<>();
    public static final Map<String,Plant> FIELDS=new LinkedHashMap<>();
    public static final Set<Item> FRESH=new HashSet<>();
    public static final class Plant extends CropBlock {
        public final String species;
        Plant(Properties p,String name){super(p);species=name;}
        @Override protected ItemLike getBaseSeedId(){return Ages.item(species+"_seeds");}
        @Override protected void randomTick(BlockState state,ServerLevel w,BlockPos pos,RandomSource rng){
            if(isMaxAge(state)||w.getRawBrightness(pos,0)<9)return;
            int chance=Farm.growth(w,pos,species);
            if(chance>0&&rng.nextInt(chance)==0)w.setBlock(pos,getStateForAge(getAge(state)+1),2);
        }
    }
    private static void bind(String name,Block block){
        var key=ResourceKey.create(Registries.ITEM,Ages.id(name));
        Ages.ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,key,new BlockItem(block,new Item.Properties().setId(key))));
    }
    private static FoodProperties nutrition(int calories){
        return new FoodProperties.Builder().nutrition(calories).saturationModifier(.55f).build();
    }
    private static void food(String name,int calories,boolean fresh){
        Ages.add(name,p->p.food(nutrition(calories)));
        if(fresh)FRESH.add(Ages.item(name));
    }
    public static void register(){
        for(String name:CROPS){
            var block=(Plant)Ages.block(name+"_crop",p->new Plant(p.instabreak().noCollision().randomTicks().sound(SoundType.CROP),name));
            FIELDS.put(name,block);
            bind(name+"_seeds",block);
            if(List.of("cabbage","onion","grapes").contains(name))food(name,2,false);
            else Ages.add(name,p->p);
        }
        for(String name:"hand_mill butter_churn cheese_press drying_rack smokehouse brewing_barrel fruit_press cooking_pot bread_oven feed_trough water_trough nesting_box".split(" ")){
            var b=Ages.block(name,p->new Block(p.strength(1.4f).sound(SoundType.WOOD)));
            bind(name,b);
            STATIONS.put(b,name);
        }
        for(String s:"watering_can filled_watering_can manure compost linen wagon_kit field_guide".split(" "))
            Ages.add(s,p->p.stacksTo(s.endsWith("can")||s.endsWith("guide")?1:64));
        for(String s:"cheese butter porridge vegetable_stew".split(" "))
            food(s,s.endsWith("stew")?9:s.equals("porridge")?6:4,true);
        for(String s:"jerky smoked_meat dried_fish".split(" "))
            food(s,s.contains("meat")?8:s.equals("jerky")?6:4,false);
        Ages.add("empty_tankard",p->p);
        Ages.add("empty_glass",p->p);
        Ages.add("empty_goblet",p->p);
        Ages.add("empty_plate",p->p);
        // Keep existing fruit press and brewery IDs. Only marked servings borrow a vessel.
        for(String name:DRINKS){
            var key=ResourceKey.create(Registries.ITEM,Ages.id(name));
            var food=new net.minecraft.world.food.FoodProperties.Builder()
                .nutrition(name.equals("water")?0:4).saturationModifier(.55f).alwaysEdible().build();
            var item=new Tankards.Drink(new Item.Properties().setId(key).food(food,Consumables.DEFAULT_DRINK),Vessel.forDrink(name));
            Ages.ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,key,item));
            if(name.equals("apple_juice")||name.equals("grape_juice"))FRESH.add(item);
        }
        // Item components are not bound until after registry bootstrap.
        plate("bread",Foods.BREAD);
        plate("cheese",nutrition(4));
        plate("smoked_meat",nutrition(8));
        plate("cooked_beef",Foods.COOKED_BEEF);
        plate("cooked_porkchop",Foods.COOKED_PORKCHOP);
        plate("baked_potato",Foods.BAKED_POTATO);
        plate("cooked_cod",Foods.COOKED_COD);
    }
    private static void plate(String dish,FoodProperties food){
        var name="plated_"+dish;
        var key=ResourceKey.create(Registries.ITEM,Ages.id(name));
        var item=new Tankards.Meal(new Item.Properties().setId(key).food(food));
        Ages.ITEMS.put(name,Registry.register(BuiltInRegistries.ITEM,key,item));
    }
    private FarmGoods(){}
}
