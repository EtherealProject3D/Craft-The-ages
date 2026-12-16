package ages;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

// Keep preview items and trade rules out of the survival-only build.
public final class CommerceAccess {
    public static void register(){
        for(String id:new String[]{"nickel_coin","gold_coin","flour"})Ages.add(id,p->p);
        Ages.add("wild_hide",p->p);
        Ages.add("raw_game",p->p.food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).build()));
        Ages.add("roast_game",p->p.food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).build()));
        for(String animal:new String[]{"deer","boar","bear"}){
            Ages.add(animal+"_carcass",p->p.stacksTo(16));
            Ages.add("damaged_"+animal+"_carcass",p->p.stacksTo(16));
            Processing.MEAT.put(animal,animal.equals("boar")?net.minecraft.world.item.Items.PORKCHOP:Ages.item("raw_game"));
        }
    }
    public static Item item(String id){return Metals.lookup(id);}
    public static boolean discovered(ServerPlayer player,int page){
        return page<0||(player.getAttachedOrElse(Journal.pages,0)&(1<<page))!=0;
    }
}
