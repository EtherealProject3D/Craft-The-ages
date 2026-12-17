package ages.town;

import net.minecraft.server.level.ServerPlayer;
import java.util.Locale;

final class Conversation {
    static String welcome(ServerPlayer p,Resident r,Town t){
        var m=Bonds.greet(r,p,t);
        if(Law.local(p,t)!=null)return "The watch is looking for you. You can surrender at the market board.";
        if(!Bonds.clear(p,t))return "You were banished from "+t.name+". The watch will come if they see you.";
        if(m.score()<0)return memory(p,r,t);
        String player=p.getGameProfile().name();
        if(m.score()>=5)return player+"! Come sit with me a while. Ask me about work if you need a lead.";
        if(m.score()>=3)return "Good to see you again, "+player+". "+r.temper().hello;
        return r.temper().hello+" "+weather(p,r);
    }
    private static String memory(ServerPlayer p,Resident r,Town t){
        var m=Bonds.read(r,p,t);
        if(m.score()<0){
            return m.incident().isEmpty()?"I haven't forgotten the trouble you caused here.":
                "I saw what you did. "+m.incident()+" leaves a mark, even after the watch closes the case.";
        }
        if(!m.incident().isEmpty())return "We made our peace over the "+m.incident().toLowerCase(Locale.ROOT)+". Let's leave it there.";
        if(m.dealt()!=Long.MIN_VALUE)return "I remember doing business with you. A fair deal goes a long way.";
        return "Come and see me again tomorrow. It's easier to trust a familiar face.";
    }
    private static String weather(ServerPlayer p,Resident r){
        var w=p.level();
        if(w.isThundering())return "Hear that thunder? I'll be heading home as soon as I can.";
        if(w.isRaining())return switch(r.trade()){
            case FARMER,FARMSTEAD,FLORIST->"Good weather for the roots. Less so for the washing.";
            case MILLER,SAWMILL,WATERMILL->"With this rain, keep an eye on the mill stream.";
            default->"The road will be muddy. Give your boots a chance to dry at the inn.";
        };
        int time=Math.floorMod(w.getOverworldClockTime(),24000);
        if(time>=12500&&time<23000)return "Late to be out. Have you found a place to sleep?";
        if(time>=11000&&time<12500)return "It's nearly supper time. See who's gathered at the inn.";
        if(time>=10000&&time<11000)return "The day's work is done. I might call on a neighbor.";
        return time<3000?"The market is waking up. The best time to find fresh stock.":"Clear roads today. Have you come far?";
    }
    static String answer(int slot,ServerPlayer p,Resident r,Town t,Ledger book){
        return switch(slot){
            case 10->work(p,r,t,book);
            case 11->news(t,book);
            case 12->weather(p,r);
            case 13->home(r,t);
            case 14->memory(p,r,t);
            case 15->Bonds.apologize(r,p,t);
            default->"What would you like to know?";
        };
    }
    private static String work(ServerPlayer p,Resident r,Town t,Ledger book){
        String line=r.serving()?r.trade().greeting:"I'm the "+r.trade().title.toLowerCase(Locale.ROOT)+". "+r.trade().greeting;
        if(Bonds.read(r,p,t).score()>=5&&Bonds.clear(p,t)){
            for(int i=0;i<3;i++)if(!book.claims().containsKey("order."+i)){
                var job=Market.order(t,book.day(),i);
                return "Between us, the board still needs "+job.count()+" "+job.good().title().toLowerCase(Locale.ROOT)+
                    ". Bring them before dawn for "+(job.reward()+(book.deliveries(p.getStringUUID())>=10?2:0))+" nickel.";
            }
            return "All the orders are filled. New ones go up at dawn.";
        }
        if(Enterprise.recipe(r.trade())!=null){
            var shop=new Enterprise(t,r.trade(),book);
            if(shop.active()){
                if(shop.days()<0)return "I handed the business over to "+shop.get("name")+". I still keep the counter here.";
                return shop.get("name")+" leases this counter. There are "+shop.days()+" days left on the lease.";
            }
            return line+" Bring "+shop.recipe.ingredients()+" for a shift worth "+shop.pay(p.getStringUUID())+" nickel.";
        }
        return line;
    }
    private static String news(Town t,Ledger book){
        String shipment=book.claims().get("caravan");
        int works=book.counts().getOrDefault("works",0);
        if(shipment!=null)return "The last shipment brought "+shipment+"."+(works>0?" We've been busy with public works, too.":"");
        if(works>0)return "The council has funded "+works+" public works contributions here. The land register is worth a look.";
        int available=0;
        for(int i=0;i<t.openPlots(book);i++)if(!book.claims().containsKey("plot."+i))available++;
        return available==0?"Every open plot in "+t.name+" has a keeper. Ask the council about expansion.":
            "Looking for a home in "+t.name+"? The register shows "+available+" open "+(available==1?"plot.":"plots.")+" Try the board by the well.";
    }
    private static String home(Resident r,Town t){
        String line="I'm from the "+r.family(t)+" household.";
        if(!r.life.kin().isEmpty())line+=" I share a roof with "+r.life.kin()+". We try to eat together.";
        if(!r.life.friend().isEmpty())line+=" I often see "+r.life.friend()+" after work.";
        return line;
    }
    private Conversation(){}
}
