package ages.town;

import java.util.*;
import net.minecraft.world.item.Item;
import net.minecraft.server.level.ServerPlayer;
import ages.CommerceAccess;
import static ages.town.Resident.Trade.*;

final class Market {
    // All prices and budgets use the nickel as the unit of account.
    record Good(String key,Item item,int value,int capacity,int tier){
        boolean unlocked(ServerPlayer p){
            return CommerceAccess.discovered(p,switch(tier){
                case 3->14;case 4->18;case 5->19;case 6->22;default->-1;
            });
        }
        String requires(){return switch(tier){
            case 3->"Smelt iron";case 4->"Make mild steel";case 5->"Make tool steel";case 6->"Discover diamond";default->"";
        };}
        String title(){return Character.toUpperCase(key.charAt(0))+key.substring(1).replace('_',' ');}
        int price(Town town,Ledger ledger){
            if(key.equals("water"))return 0;
            int local=Math.floorMod(Long.hashCode(town.plan.seed)^key.hashCode(),5)-2;
            int percent=100+Region.adjust(this,ledger)+local*6+20-40*ledger.stock(this)/capacity;
            return Math.max(2,(value*percent+50)/100);
        }
    }
    record Line(Good good,boolean buying){
        int price(Town town,Ledger ledger){
            int ask=good.price(town,ledger);
            return buying?ask:Math.max(1,ask*3/5);
        }
    }
    static final Map<String,Good> goods=new LinkedHashMap<>();
    static final Map<Resident.Trade,List<Line>> counters=new EnumMap<>(Resident.Trade.class);
    private static void add(String key,int value,int capacity,int tier){
        Item item=CommerceAccess.item(key);
        if(item==net.minecraft.world.item.Items.AIR)throw new IllegalStateException("Missing goods "+key);
        goods.put(key,new Good(key,item,value,capacity,tier));
    }
    private static void shop(Resident.Trade trade,String sell,String buy){
        var lines=new ArrayList<Line>();
        for(String name:sell.split(" "))if(!name.isEmpty())lines.add(new Line(Objects.requireNonNull(goods.get(name),name),true));
        for(String name:buy.split(" "))if(!name.isEmpty())lines.add(new Line(Objects.requireNonNull(goods.get(name),name),false));
        counters.put(trade,lines);
    }
    static {
        for(String s:List.of("wheat 2","wheat_seeds 2","carrot 3","potato 3","apple 4","beetroot 3","sweet_berries 3",
            "raw_game 6","wild_hide 6","beef 5","porkchop 5","chicken 4","egg 3","cod 4","salmon 5","cow_hide 5","pig_hide 4","leather 7",
            "feather 3","string 3","wool_blanket 13","oak_log 4","spruce_log 4","birch_log 4","oak_planks 2","spruce_planks 2",
            "stick 2","charcoal 4","coal 5","copper_ingot 5","tin_ingot 7","bronze_ingot 10","iron_ingot 12",
            "paper 3","book 12","ink_sac 5","sugar_cane 3","poppy 3","dandelion 3","cornflower 3","red_dye 4",
            "flour 5","bread 7","baked_potato 5","cooked_beef 10","cooked_porkchop 10","cooked_cod 8","honey_bottle 9",
            "glass_bottle 3","torch 3","lantern 14","chest 12","barrel 12","ladder 4","flint 3","clay_ball 2",
            "brick 4","gold_ingot 18","emerald 30","compass 30","clock 40","rabbit_hide 3","cow_carcass 12")){
            var pair=s.split(" ");
            add(pair[0],Integer.parseInt(pair[1]),pair[0].equals("iron_ingot")?16:48,pair[0].equals("iron_ingot")?3:0);
        }
        for(var crop:ages.FarmGoods.CROPS)add(crop,4,48,0);
        for(String product:List.of("linen","jerky","smoked_meat","dried_fish","cheese","butter","ale","cider","wine"))add(product,8,32,0);
        add("mead",8,32,0);
        for(String drink:ages.Beverages.GLASSES)add(drink,drink.equals("water")?0:4,32,0);
        shop(INNKEEPER,"bread cooked_beef cooked_porkchop baked_potato ale cooked_cod cider wine water milk apple_juice","bread apple beef cod glass_bottle ale cider wine cheese butter smoked_meat");
        shop(TAVERN,"ale cider wine mead water milk apple_juice grape_juice berry_juice lemonade bread cheese smoked_meat","barley hops grapes glass_bottle honey_bottle");
        shop(BAKER,"bread baked_potato","wheat flour egg potato charcoal honey_bottle butter");
        shop(GROCER,"carrot potato beetroot apple sweet_berries","wheat carrot potato apple sweet_berries cabbage onion grapes");
        shop(FLORIST,"poppy cornflower dandelion red_dye","poppy cornflower dandelion");
        shop(WEAVER,"wool_blanket string","string wool_blanket red_dye flax linen");
        shop(FARMER,"wheat wheat_seeds carrot potato","wheat_seeds");
        shop(MILLER,"flour","wheat oats barley rye");
        shop(WATERMILL,"flour oak_planks","wheat oak_log");
        shop(BUTCHER,"beef porkchop chicken cooked_beef cooked_porkchop","beef porkchop chicken cow_hide pig_hide raw_game cow_carcass jerky");
        shop(HERDER,"cow_hide pig_hide wool_blanket","wheat carrot");
        shop(GROOM,"leather","wheat apple carrot");
        shop(GRANARY,"wheat wheat_seeds","wheat potato beetroot");
        shop(COOP,"egg chicken feather","wheat_seeds");
        shop(FISHERY,"cod salmon cooked_cod","cod salmon ink_sac dried_fish");
        shop(BREWERY,"ale cider wine honey_bottle glass_bottle","glass_bottle honey_bottle sweet_berries barley hops grapes apple");
        shop(CARPENTER,"chest barrel ladder oak_planks spruce_planks","oak_log spruce_log birch_log");
        shop(SAWMILL,"oak_planks spruce_planks stick","oak_log spruce_log birch_log");
        shop(TANNERY,"leather","cow_hide pig_hide rabbit_hide wild_hide");
        shop(TAILOR,"wool_blanket leather","leather string red_dye linen wool_blanket");
        shop(BOOKSHOP,"book paper","paper leather ink_sac sugar_cane");
        shop(LIBRARY,"book paper","book paper");
        shop(APOTHECARY,"honey_bottle glass_bottle","poppy dandelion honey_bottle");
        shop(JEWELER,"compass clock emerald","gold_ingot emerald");
        shop(STORE,"torch lantern flint charcoal bread barrel","stick flint clay_ball brick");
        shop(WAREHOUSE,"brick coal oak_log spruce_log","coal clay_ball oak_log spruce_log brick birch_log oak_planks spruce_planks charcoal paper string leather flint wheat barley linen feather tin_ingot copper_ingot");
        shop(FARMSTEAD,"wheat egg apple","wheat_seeds carrot");
        shop(SMITH,"copper_ingot bronze_ingot iron_ingot","coal charcoal copper_ingot tin_ingot iron_ingot");
        int tier=0;
        for(String metal:List.of("copper","bronze","iron","mild_steel","tool_steel","diamond")){
            int base=new int[]{6,10,14,22,32,48}[tier++];
            for(String shape:List.of("pickaxe","axe","shovel","hoe","sword","spear","helmet","chestplate","leggings","boots")){
                int cost=switch(shape){case "shovel"->1;case "hoe","sword"->2;case "helmet"->5;case "chestplate"->8;case "leggings"->7;case "boots"->4;default->3;};
                var id=metal+"_"+shape;
                add(id,base*(cost+1),4,tier);
                counters.get(SMITH).add(new Line(goods.get(id),true));
            }
        }
    }
    static List<Line> offers(Town town,Resident.Trade trade){
        return offers(town,trade,0);
    }
    // The inn and tavern procure supplies through stalls and posted contracts.
    // Keep those bids out of the public counter, even when the owner is there.
    static boolean buysAtCounter(Resident.Trade role){
        return role!=INNKEEPER&&role!=TAVERN;
    }
    static List<Line> offers(Town town,Resident.Trade trade,int bonus){
        int max=switch(town.plan.size){
            case HAMLET->1;case VILLAGE->2;case MARKET->3;case BOROUGH->5;case CITY->6;default->0;
        };
        return counters.getOrDefault(trade,List.of()).stream().filter(l->l.good.tier<=max+bonus).toList();
    }
    // The player's actual bar can change in the workshop. Never offer a pour from an absent tap.
    static List<Line> menu(net.minecraft.server.level.ServerLevel w,Town t,Plan.Lot lot){
        if(lot==null)return List.of();
        var layout=new BarLayout(w,t,lot);
        var drinks=ages.Beverages.drinks(t.plan.pub(lot));
        return offers(t,TAVERN).stream().filter(line->{
            var g=line.good();
            if(!(g.item() instanceof Tankards.Drink))return true;
            return (ages.Beverages.glass(g.key())||drinks.contains(g.key()))&&layout.tap(g.key())!=null;
        }).toList();
    }
    record Job(Resident.Trade client,Good good,int count,int pay){}
    static Job job(Town town,long day){
        return switch(Math.floorMod(town.plan.seed+day,5)){
            case 0->new Job(BAKER,goods.get("wheat"),12,36);
            case 1->new Job(SMITH,goods.get("charcoal"),8,42);
            case 2->new Job(FLORIST,goods.get("dandelion"),6,23);
            case 3->new Job(INNKEEPER,goods.get("apple"),5,32);
            default->new Job(WEAVER,goods.get("string"),6,29);
        };
    }
    record Order(Good good,int count,int reward){}
    static Order order(Town town,long day,int slot){
        var list=switch(slot){
            case 0->List.of("wheat","potato","carrot","apple","egg");
            case 1->List.of("oak_log","spruce_log","charcoal","clay_ball","birch_log");
            default->List.of("leather","paper","string","copper_ingot","bread");
        };
        var good=goods.get(list.get(Math.floorMod(town.plan.seed+day+slot*7,list.size())));
        int qty=8-slot*2;
        return new Order(good,qty,good.value*qty+4);
    }
}
