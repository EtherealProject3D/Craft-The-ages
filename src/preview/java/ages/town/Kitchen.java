package ages.town;

import ages.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import static ages.Ages.item;

final class Kitchen {
    record Dish(String station,String input,int count,String side,String result,int amount){
        Item lookup(String key){return CommerceAccess.item(key);}
        String hint(){return count+" "+input+(side.isEmpty()?"":" + "+side)+" → "+amount+" "+result;}
    }
    static final List<Dish> menu=new ArrayList<>();
    static void register(){
        for(String grain:List.of("barley","oats","rye","wheat"))menu.add(new Dish("hand_mill",grain,2,"","flour",2));
        for(String flesh:List.of("beef","porkchop","raw_game")){
            menu.add(new Dish("drying_rack",flesh,2,"","jerky",2));
            menu.add(new Dish("smokehouse",flesh,2,"charcoal","smoked_meat",2));
        }
        for(String fish:List.of("cod","salmon"))menu.add(new Dish("drying_rack",fish,2,"","dried_fish",2));
        menu.addAll(List.of(
            new Dish("butter_churn","milk_bucket",1,"","butter",2),
            new Dish("cheese_press","milk_bucket",1,"","cheese",2),
            new Dish("fruit_press","apple",3,"","apple_juice",1),
            new Dish("fruit_press","grapes",3,"","grape_juice",1),
            new Dish("brewing_barrel","apple_juice",1,"","cider",1),
            new Dish("brewing_barrel","grape_juice",1,"","wine",1),
            new Dish("brewing_barrel","barley",2,"hops","ale",1),
            new Dish("cooking_pot","oats",2,"","porridge",1),
            new Dish("cooking_pot","cabbage",1,"onion","vegetable_stew",1),
            new Dish("bread_oven","flour",3,"charcoal","bread",5)));
    }
    static boolean cook(ServerPlayer p,Dish d){
        var purse=new Purse(p);
        if(!purse.take(d.lookup(d.input),d.count))return false;
        if(!d.side.isEmpty()&&!purse.take(d.lookup(d.side),1))return false;
        if(d.input.equals("milk_bucket")&&!purse.give(Items.BUCKET,1))return false;
        if(!purse.give(d.lookup(d.result),d.amount))return false;
        purse.commit();
        return true;
    }
    static void use(ServerPlayer p,BlockPos pos,String station){
        if(station.endsWith("_trough")||station.equals("nesting_box")){
            Husbandry.supply(p,pos,station);return;
        }
        var stack=p.getMainHandItem();
        for(var d:menu)if(d.station.equals(station)&&stack.is(d.lookup(d.input))){
            Commerce.message(p,cook(p,d)?"Made "+d.amount+" "+d.result:"Check supplies and space · "+d.hint());
            return;
        }
        for(var d:menu)if(d.station.equals(station))Law.tell(p,d.hint().replace('_',' '));
    }
}
