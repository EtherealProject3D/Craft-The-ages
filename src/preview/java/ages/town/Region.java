package ages.town;

import java.util.*;
import net.minecraft.server.level.ServerLevel;

// A town can ship while unloaded. Both balances live in the same world save.
// Reading the other end must never advance its day or recurse into a new trip.
final class Region {
    enum Industry {
        FARM("wheat","carrot"), QUARRY("coal","flint"), FISHING("cod","salmon"), TIMBER("oak_log","spruce_log");
        final String export,secondary;
        Industry(String main,String extra){export=main;secondary=extra;}
    }
    static void register(Town t,Ledger b){
        var sector=t.has(Resident.Trade.FISHERY)&&t.plan.seed%2==0?Industry.FISHING:
            Industry.values()[Math.floorMod(Long.hashCode(t.plan.seed),4)];
        b.claims().put("region",sector.name());
        b.claims().put("place",t.name);
        b.counts().put("x",t.x);
        b.counts().put("z",t.z);
    }
    static Industry industry(Ledger b){return Industry.valueOf(b.claims().getOrDefault("region","FARM"));}
    static int adjust(Market.Good g,Ledger b){
        var s=industry(b);
        return (s.export.equals(g.key())||s.secondary.equals(g.key())?-12:0)
            +(b.stock(g)*5<g.capacity()?12:0);
    }
    static void morning(Town t,Ledger b){
        var s=industry(b);
        b.change(Market.goods.get(s.export),6);
        b.change(Market.goods.get(s.secondary),3);
        var c=b.counts();
        if(c.containsKey("built.granary"))b.change(Market.goods.get("bread"),4);
        if(c.containsKey("built.foundry"))b.change(Market.goods.get("iron_ingot"),2);
        int food=b.stock(Market.goods.get("bread"))+b.stock(Market.goods.get("cooked_cod"));
        int prosperity=Math.clamp(c.getOrDefault("prosperity",0)+(food<10?-3:1)+c.getOrDefault("works",0),0,100);
        c.put("prosperity",prosperity);
        c.put("settlers",Math.min(c.getOrDefault("settlers",0)+1,
            Math.min(prosperity/4,c.getOrDefault("works",0)*2)));
        Council.production(b);
    }
    static void caravan(ServerLevel w,Town town,Ledger dest){
        var books=w.getAttachedOrElse(Commerce.BOOKS,Map.of());
        dest.claims().remove("cargo");
        String source=null;
        double best=Double.MAX_VALUE;
        for(var entry:books.entrySet()){
            var b=entry.getValue();
            if(!b.claims().containsKey("place")||entry.getKey().equals(town.id))continue;
            var g=Market.goods.get(industry(b).export);
            if(b.stock(g)<=g.capacity()/3||dest.stock(g)>=g.capacity()*3/4)continue;
            double distance=Math.hypot(town.x-b.counts().get("x"),town.z-b.counts().get("z"));
            double score=distance*(industry(b)==industry(dest)?3:1)*(dest.stock(g)+1);
            if(score<best){best=score;source=entry.getKey();}
        }
        if(source==null)return;
        var book=books.get(source);
        var src=book.copy(book.day());
        var g=Market.goods.get(industry(src).export);
        int qty=Math.min(dest.counts().containsKey("built.wharf")?6:4,src.stock(g)-g.capacity()/3);
        src.change(g,-qty);
        dest.change(g,qty);
        dest.claims().put("cargo",g.key());
        dest.claims().put("caravan",qty+" "+g.title()+" from "+src.claims().get("place"));
        dest.counts().merge("arrivals",1,Integer::sum);
        var next=new HashMap<>(books);
        next.put(source,src);
        next.put(town.id,dest);
        w.setAttached(Commerce.BOOKS,Map.copyOf(next));
    }
    static String bearing(int dx,int dz){
        return List.of("E","SE","S","SW","W","NW","N","NE").get(Math.floorMod(Math.round(Math.atan2(dz,dx)*4/Math.PI),8));
    }
    static String directions(Ledger b,int x,int z){
        int dx=b.counts().get("x")-x,dz=b.counts().get("z")-z;
        return b.claims().get("place")+" · "+bearing(dx,dz)+" "+Math.round(Math.hypot(dx,dz))+" m · "+industry(b);
    }
}
