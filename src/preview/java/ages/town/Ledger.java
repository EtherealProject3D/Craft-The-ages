package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;
import static ages.town.Resident.Trade.*;

// One ledger per settlement in the overworld attachment. Never mutate the
// committed maps. A menu commits a private copy after validating its quote.
record Ledger(long day,Map<String,Integer> counts,Map<String,String> claims){
    static final Codec<Ledger> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.LONG.fieldOf("day").forGetter(Ledger::day),
        Codec.unboundedMap(Codec.STRING,Codec.INT).fieldOf("counts").forGetter(Ledger::counts),
        Codec.unboundedMap(Codec.STRING,Codec.STRING).fieldOf("claims").forGetter(Ledger::claims)
    ).apply(i,Ledger::new));
    static Ledger read(ServerLevel w,Town t){
        var previous=w.getAttachedOrElse(Commerce.BOOKS,Map.of()).get(t.id);
        long now=Math.floorDiv(w.getOverworldClockTime(),24000);
        if(previous!=null&&previous.day>=now){
            if(previous.claims.containsKey("region"))return previous;
            var migrated=previous.copy(previous.day);
            Region.register(t,migrated);
            migrated.save(w,t);
            return migrated;
        }
        var next=previous==null?new Ledger(now,new HashMap<>(),new HashMap<>()):previous.copy(now);
        if(previous==null||!next.claims.containsKey("region"))Region.register(t,next);
        if(previous!=null&&now>previous.day){
            // Simulate at most a week, but expire leases using the actual date.
            for(long day=Math.max(previous.day+1,now-6);day<=now;day++)
                new Ledger(day,next.counts,next.claims).dawn(t);
            Region.caravan(w,t,next);
        }
        next.save(w,t);
        return next;
    }
    Ledger copy(long stamp){return new Ledger(stamp,new HashMap<>(counts),new HashMap<>(claims));}
    void save(ServerLevel w,Town t){
        var all=new HashMap<>(w.getAttachedOrElse(Commerce.BOOKS,Map.of()));
        all.put(t.id,this);
        w.setAttached(Commerce.BOOKS,Map.copyOf(all));
    }
    int stock(Market.Good g){return counts.getOrDefault(g.key(),g.capacity()/2);}
    private static int allocation(Town t){return 40+20*t.rank();}
    int till(Town t,Resident.Trade trade){return counts.getOrDefault("till."+trade,allocation(t));}
    // Daily buying allowance is independent of revenue from retail sales.
    int budget(Town t,Resident.Trade trade){
        int remaining=allocation(t)-counts.getOrDefault("spent."+trade,0);
        return Math.max(0,Math.min(remaining,till(t,trade)));
    }
    void spend(Town t,Resident.Trade trade,int amount){
        counts.put("till."+trade,till(t,trade)-amount);
        counts.merge("spent."+trade,amount,Integer::sum);
    }
    void change(Market.Good g,int amount){counts.put(g.key(),Math.clamp(stock(g)+amount,0,g.capacity()));}
    void process(Town t,Resident.Trade role,String input,int need,String output,int made){
        if(!t.has(role))return;
        var from=Market.goods.get(input);
        var to=Market.goods.get(output);
        if(stock(from)<need||stock(to)+made>to.capacity())return;
        change(from,-need);change(to,made);
    }
    static net.minecraft.world.item.Item serve(ServerLevel w,Town t,int guest,boolean tavern){
        var book=read(w,t);
        var menu=tavern?List.of("bread","cheese","ale","smoked_meat","cider","wine")
            :List.of("bread","cooked_beef","cider","baked_potato","cooked_cod");
        for(int i=0;i<menu.size();i++){
            var dish=Market.goods.get(menu.get(Math.floorMod(guest+book.day+i,menu.size())));
            if(book.stock(dish)<1)continue;
            var next=book.copy(book.day);
            next.change(dish,-1);
            next.save(w,t);
            return dish.item();
        }
        return null;
    }
    String job(String id){return claims.getOrDefault("job."+id,"open");}
    int deliveries(String id){return counts.getOrDefault("delivered."+id,0);}
    String standing(String id){
        int n=deliveries(id);
        return n>=10?"Supplier":n>=3?"Neighbor":"Visitor";
    }
    // Unsold goods are offered to local businesses before their morning
    // production. Nobody buys above their bid or when there is no demand.
    private void supplyStalls(Town t){
        for(int i=0;i<4;i++){
            String key="stall."+i;
            var g=Market.goods.get(claims.get(key+".item"));
            if(g==null||stock(g)>=g.capacity()*3/4)continue;
            int unit=counts.get(key+".price"),left=counts.get(key+".left"),cash=counts.getOrDefault(key+".cash",0);
            for(var role:t.shops.keySet()){
                var bid=Market.offers(t,role).stream().filter(l->!l.buying()&&l.good()==g).findFirst();
                if(bid.isEmpty()||unit>bid.get().price(t,this))continue;
                int n=Math.min(Math.min(4,left),Math.min((50000-cash)/unit,budget(t,role)/unit));
                if(n<=0)continue;
                spend(t,role,unit*n);
                counts.put(key+".left",left-n);
                counts.put(key+".cash",cash+n*unit);
                if(n==left)claims.remove(key+".item");
                change(g,n);
                break;
            }
        }
    }
    private void dawn(Town t){
        claims.keySet().removeIf(k->k.startsWith("today.")||k.startsWith("order.")||k.startsWith("room.")||k.startsWith("job.")||k.startsWith("bounty.")||k.startsWith("visitor."));
        counts.keySet().removeIf(k->k.startsWith("till.")||k.startsWith("spent."));
        supplyStalls(t);
        // Local consumption and normal deliveries tend slowly toward half stock.
        for(var g:Market.goods.values()){
            int stock=stock(g),target=g.capacity()/2;
            // Local finished goods need production or deliveries to recover from a shortage.
            if(stock<target&&Enterprise.RECIPES.stream().anyMatch(r->r.product().good()==g&&t.has(r.role())))continue;
            if(stock!=target)change(g,Math.clamp(target-stock,-3,3));
        }
        for(String staple:List.of("bread","cooked_beef","cooked_cod","honey_bottle"))change(Market.goods.get(staple),-3);
        if(t.has(HERDER))process(t,HERDER,"wheat",2,"cow_carcass",1);
        if(t.has(HERDER))change(Market.goods.get("cow_hide"),2);
        if(t.has(FISHERY))change(Market.goods.get("cod"),3);
        process(t,MILLER,"rye",2,"flour",2);
        process(t,WEAVER,"flax",3,"linen",1);
        process(t,BREWERY,"grapes",3,"wine",1);
        Enterprise.dawn(t,this);
        process(t,INNKEEPER,"cod",2,"cooked_cod",2);
        process(t,WEAVER,"string",4,"wool_blanket",1);
        Region.morning(t,this);
        process(t,BOOKSHOP,"sugar_cane",3,"paper",3);
    }
}
