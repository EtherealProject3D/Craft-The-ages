package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.level.ServerPlayer;
import static ages.town.Resident.Trade.*;

final class DesignLifeTest {
    private static void require(boolean pass,String detail){
        if(!pass)throw new AssertionError("TOWN LIFE "+detail);
    }
    private static void homestead(Town t,ServerPlayer p,ServerPlayer owner){
        var w=p.level();
        var saved=w.getAttached(Commerce.BOOKS);
        var site=t.plan.district.sites.stream().filter(s->s.use()==District.Use.PLOT).findFirst().orElseThrow();
        var lot=site.lot();
        var plot=t.plots.getFirst();
        require(!plot.column(plot.gate())&&plot.gate().equals(t.at(lot,0,1,-1)),"public gate");
        var name=p.getGameProfile().name();
        String id=owner.getStringUUID(),visitor=p.getStringUUID();
        try{
            var current=Ledger.read(w,t);
            var b=current.copy(current.day());
            b.claims().put("plot.0",id);
            b.claims().put("name.plot.0","Visitor");
            b.save(w,t);
            var support=t.at(lot,1,2,0);
            require(!Commerce.denied(owner,plot.sign())&&!Commerce.denied(owner,support)
                &&!Commerce.denied(owner,support.below())&&!Commerce.denied(owner,t.at(lot,-1,1,0)),"clear sign, posts, fence");
            require(Commerce.denied(owner,plot.gate())&&Commerce.denied(p,support),"street and deed protected");
            for(String command:List.of("invite","helper","trust","invite","revoke")){
                b=b.copy(b.day());
                require(Council.act(owner,t,b,new Purse(owner),command,name)==null,"grant "+command);
                b.save(w,t);
                var access=HomeAccess.town(b,id,visitor);
                require(access.permits(HomeAccess.ENTER)!=command.equals("revoke"),"entry "+command);
                require(access.permits(HomeAccess.USE)==(command.equals("helper")||command.equals("trust")),"fixtures "+command);
                require(Commerce.denied(p,support)!=command.equals("trust"),"construction "+command);
            }
            b=b.copy(b.day());
            b.claims().put("owner",id);
            b.claims().put("guest."+visitor,name);
            require(HomeAccess.farm(b,visitor)==HomeAccess.BUILD,"old farm grants");
            HomeAccess.grant(b.claims(),null,visitor,name,"invite");
            require(HomeAccess.farm(b,visitor)==HomeAccess.ENTER,"farm grant downgrade");
        }finally{
            if(saved==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,saved);
        }
        System.out.println("TOWN LIFE removable signs and posts, entry, use, building, downgrade and revocation OK");
    }
    static void check(ClientGameTestContext c,Town t,ServerPlayer p){
        var w=p.level();
        var first=Hours.routine(INNKEEPER,705,3,false,false,false);
        var second=Hours.routine(INNKEEPER,654,3,true,false,false);
        var publican=Hours.routine(TAVERN,77,3,false,false,false);
        for(int i=0;i<24000;i++){
            require(first.duty(i)||second.duty(i),"reception gap");
            require(Hours.kitchen(i)==(i<16000),"kitchen hours");
            require(Hours.window(TAVERN).contains(i)==(i>=10000&&i<20000),"tavern hours");
            require(Hours.window(STORE).contains(i)==(i>=3000&&i<11000),"store hours");
            require(!Hours.window(TAVERN).contains(i)||publican.duty(i),"missing bar staff");
        }
        var starts=new HashSet<Integer>();
        for(int i=0;i<16;i++)starts.add(Hours.routine(BAKER,i,1,false,false,true).outing());
        require(starts.size()>8,"synchronized supper");
        require(Law.attack(BAKER,1).nights==1&&Law.attack(BAKER,7).nights==2&&Law.attack(GUARD,1).nights==3,"assault tiers");
        var guest=SocialTest.guest(w);
        var firstJail=Warrant.issue(p,t,Warrant.Crime.ASSAULT).sentence(w);
        var original=w.getAttached(Law.CASES);
        try{
            w.setAttached(Law.CASES,Map.of(firstJail.key(),firstJail));
            var next=Warrant.issue(guest,t,Warrant.Crime.THEFT).sentence(w);
            require(firstJail.cell().equals(Architecture.cell(t,0))&&next.cell().equals(Architecture.cell(t,1)),"separate cells");
            require(next.release()==Law.day(w)+1,"one night");
        }finally{
            if(original==null)w.removeAttached(Law.CASES);else w.setAttached(Law.CASES,original);
        }
        int taverns=0,inns=0;
        for(var s:t.premises){
            var l=s.lot();
            if(s.role()==TAVERN){
                taverns++;
                require(Hours.welcome(guest,t,s,false)==Hours.open(TAVERN,w),"public bar");
                require(!Hours.welcome(guest,t,s,true),"private residence");
                for(int v:t.plan.stools(l))require(Seat.intact(w,t.at(l,1,1,v)),"bar stool "+v);
            }else if(s.role()==INNKEEPER){
                require(t.innRoom(t.at(l,0,1,3))==2*inns,"room assignment");
                require(Hours.welcome(guest,t,s,false),"inn closed");
                inns++;
            }else if(s.role()==BAKER)require(Hours.welcome(guest,t,s,false)==Hours.open(BAKER,w),"baker lock");
        }
        require(taverns==3&&inns==2&&t.rooms.size()==4,"city establishments");
        var workers=new EnumMap<Resident.Trade,Integer>(Resident.Trade.class);
        for(var e:w.getAllEntities())if(e instanceof Resident r&&r.getType()==TownPreview.RESIDENT
            &&r.hometown()!=null&&Math.abs(r.hometown().getX()-t.x)<=t.plan.radius
            &&(r.trade()==MUSICIAN||r.trade()==TAVERN||r.trade()==INNKEEPER)){
            require(r.schedule(w)!=null,"resident schedule");
            workers.merge(r.trade(),1,Integer::sum);
        }
        require(workers.containsKey(TAVERN)&&!workers.containsKey(MUSICIAN)&&workers.containsKey(INNKEEPER),"missing staff "+workers);
        homestead(t,p,guest);
        System.out.println("TOWN LIFE 24-hour shift coverage, staggered routines, doors, stools, rooms, sentencing and custody OK "+workers);
    }
}
