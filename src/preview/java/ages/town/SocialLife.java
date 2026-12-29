package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import static ages.town.Resident.Trade.*;

// Resident-owned social plans are short-lived. A save or a missed rendezvous
// can cancel the outing without erasing the people the resident remembers.
final class SocialLife {
    enum Temper {
        WELCOMING("Welcoming","Come in, there's room for one more.",5),
        RESERVED("Reserved","A quiet minute? I can spare that.",1),
        PRACTICAL("Practical","Let's talk while my hands are free.",2),
        CURIOUS("Curious","Which road brought you here?",4),
        CHEERFUL("Cheerful","What a sight for sore eyes!",4),
        CAUTIOUS("Cautious","Best keep an eye on the road.",2);
        final String label,hello;
        final int tavernDays;
        Temper(String label,String hello,int tavernDays){this.label=label;this.hello=hello;this.tavernDays=tavernDays;}
    }
    private static final String[] SURNAMES={"Ash","Barlow","Briar","Cooper","Field","Finch","Ford","Hale","Hill","Moss","Reed","Thorn","White","Wood","Birch","Shaw"};
    private final Resident resident;
    private Temper nature;
    private BlockPos address,mealSpot;
    private String friend="",friendName="",kin="";
    private long visitDay=Long.MIN_VALUE,mealDay=Long.MIN_VALUE;
    private BlockPos meeting;
    private Resident partner;
    private boolean atTable;
    private int visitUntil,nextAttempt;
    private boolean lateHousehold,tavernHousehold;

    SocialLife(Resident r){resident=r;}
    Temper temper(){
        if(nature==null)nature=Temper.values()[Math.floorMod(resident.getUUID().hashCode(),Temper.values().length)];
        return nature;
    }
    private void address(Town town){
        if(address!=null)return;
        var home=resident.hometown();
        address=home;
        if(resident.trade()==TAVERN||resident.trade()==MUSICIAN){
            // Large taverns house a publican and a second server above the bar.
            // Their evening meal is after last orders, away from the patrons.
            for(var l:town.plan.taverns)if(home.equals(town.at(l,resident.trade()==TAVERN&&!resident.server()?1-l.span():-2,5,3))){
                address=town.at(l,0,1,0);
                mealSpot=home;
                tavernHousehold=true;
                return;
            }
        }
        for(var site:town.plan.district.sites){
            if(site.use()!=District.Use.TOWNHOUSE&&site.use()!=District.Use.MANOR)continue;
            var l=site.lot();
            boolean upstairs=home.equals(town.at(l,-1,5,4));
            if(!upstairs&&!home.equals(town.at(l,-2,1,l.depth()-3)))continue;
            // The two beds have different heights but share the same street door.
            address=town.at(l,0,1,0);
            mealSpot=town.at(l,upstairs?1:-1,1,3);
            if(town.plan.layout>=15&&town.plan.lots.size()>GROOM.ordinal()){
                var groom=town.plan.lots.get(GROOM.ordinal());
                lateHousehold=l.equals(Architecture.lodging(town.plan).get(groom));
            }
            break;
        }
    }
    // Commuters and their housemates agree to eat together. Different
    // addresses still have different hours, and the stable hand eats late.
    Hours.Day household(Town t,Hours.Day day,long date){
        address(t);
        if(mealSpot==null)return day;
        int meet=tavernHousehold?20400+Math.floorMod(address.asLong()+date*157,200)
            :(lateHousehold?15500:12400)+Math.floorMod(address.asLong()+date*157,400);
        return new Hours.Day(day.start(),day.end(),Math.max(day.rest(),meet+1450),day.rise(),
            meet,meet+1300,meet+800,day.tidy(),day.refill());
    }
    String family(Town t){
        address(t);
        return SURNAMES[Math.floorMod(Objects.hash(t.plan.seed,address.getX(),address.getZ()),SURNAMES.length)];
    }
    String friend(){return friendName;}
    String kin(){return kin;}
    boolean visiting(){
        return partner!=null&&!atTable&&friend.equals(partner.getStringUUID())&&resident.distanceToSqr(partner)<=6.25;
    }
    void save(ValueOutput out){
        out.putString("Disposition",temper().name());
        out.putString("Friend",friend);
        out.putString("FriendName",friendName);
        out.putString("Housemate",kin);
    }
    void read(ValueInput in){
        String saved=in.getStringOr("Disposition","");
        for(var v:Temper.values())if(v.name().equals(saved))nature=v;
        friend=in.getStringOr("Friend","");
        friendName=in.getStringOr("FriendName","");
        kin=in.getStringOr("Housemate","");
    }
    private static String name(Resident r){return r.getName().getString().split(" · ",2)[0];}
    void meet(Resident other){
        if(other.getType()!=TownPreview.RESIDENT||resident.getType()!=TownPreview.RESIDENT)return;
        if(friend.isEmpty()||partner==other&&!atTable){
            friend=other.getStringUUID();
            friendName=name(other);
        }
    }
    boolean meetsAtInn(long day){
        return Math.floorMod(day+resident.trade().ordinal(),5)<temper().tavernDays;
    }
    private boolean local(ServerLevel w,Resident other,Town t){
        if(other==resident||other.getType()!=TownPreview.RESIDENT||other.hometown()==null||
            !other.isAlive()||other.isSleeping()||other.isPassenger()||other.pursuing||other.life.partner!=null)return false;
        var day=other.schedule(w);
        if(day!=null&&(day.duty(Hours.time(w))||day.asleep(Hours.time(w))))return false;
        var home=Town.find(w,other.hometown());
        return home!=null&&home.id.equals(t.id);
    }
    private boolean canMeet(ServerLevel w,Resident who,BlockPos spot){
        if(!w.hasChunkAt(spot)||FootTraffic.approach(w,spot))return false;
        var floor=w.getBlockState(spot).getCollisionShape(w,spot);
        if(!floor.isEmpty()&&floor.max(net.minecraft.core.Direction.Axis.Y)>.25)return false;
        if(who.distanceToSqr(Vec3.atBottomCenterOf(spot))<.82)return true;
        var path=who.getNavigation().createPath(spot,0);
        return path!=null&&path.canReach();
    }
    private boolean arrange(ServerLevel w,Resident host,BlockPos here,BlockPos there,boolean dinner){
        if(here==null||there==null||!canMeet(w,resident,here)||!canMeet(w,host,there))return false;
        partner=host;
        host.life.partner=resident;
        meeting=here;
        host.life.meeting=there;
        atTable=host.life.atTable=dinner;
        if(dinner)mealDay=host.life.mealDay=Law.day(w);
        else{
            visitDay=host.life.visitDay=Law.day(w);
            visitUntil=host.life.visitUntil=Hours.time(w)+700;
        }
        return true;
    }
    private void plan(ServerLevel w,boolean dinner,long day){
        var t=Town.find(w,resident.hometown());
        if(t==null)return;
        address(t);
        if(dinner&&mealSpot==null){mealDay=day;return;}
        // A visitor may be behind the counter when work ends. A blocked
        // route at that instant shouldn't cancel every visit for the day.
        nextAttempt=resident.tickCount+60;
        var candidates=w.getEntitiesOfClass(Resident.class,resident.getBoundingBox().inflate(dinner?50:26),
            r->local(w,r,t)&&(!Law.officer(r)||dinner&&r.trade()==COURT)&&r.trade()!=INNKEEPER);
        candidates.sort(Comparator.comparingInt((Resident r)->r.getStringUUID().equals(friend)?0:1)
            .thenComparingDouble(r->resident.distanceToSqr(r)));
        for(var other:candidates){
            other.life.address(t);
            if(dinner){
                if(!address.equals(other.life.address)||other.life.mealSpot==null||mealSpot.equals(other.life.mealSpot))continue;
                if(arrange(w,other,mealSpot,other.life.mealSpot,true)){
                    kin=name(other);
                    other.life.kin=name(resident);
                    return;
                }
            }else{
                if(other.life.visitDay==day||address.equals(other.life.address))continue;
                var hours=other.schedule(w);
                if(hours!=null&&hours.social(Hours.time(w)))continue;
                // Stand together on the pavement beside the entrance. A visit
                // can last several hundred ticks, longer than a queue can wait.
                var street=other.street();
                if(street==null||street.distSqr(resident.blockPosition())>26*26||!w.hasChunkAt(street))continue;
                for(var direction:Direction.Plane.HORIZONTAL){
                    var beside=street.relative(direction);
                    if(!FootTraffic.open(w,beside,other))continue;
                    for(var step:Direction.Plane.HORIZONTAL){
                        var guest=beside.relative(step);
                        if(!guest.equals(street)&&FootTraffic.open(w,guest,resident)
                                &&arrange(w,other,guest,beside,false))return;
                    }
                }
            }
        }
    }
    private void cancel(){
        if(partner!=null&&partner.life.partner==resident){
            partner.life.partner=null;
            partner.life.meeting=null;
        }
        partner=null;
        meeting=null;
    }
    BlockPos destination(ServerLevel w,int time,boolean retreat){
        var routine=resident.schedule(w);
        boolean visit=routine==null?time>=10600&&time<11000:time>=Math.min(11400,routine.outing()-1300)&&time<routine.outing();
        boolean dinner=routine==null?time>=11000&&time<12500:routine.social(time);
        // An invitation uses a shared end time. A host's independently chosen
        // outing must not cancel the appointment on their next AI tick.
        if(routine!=null&&partner!=null&&!atTable&&time<visitUntil&&visitDay==Law.day(w)
                &&!(mealSpot!=null&&dinner)){
            visit=true;
            dinner=false;
        }
        if(retreat||!visit&&!dinner||resident.trade()==INNKEEPER||resident.trade()==GUARD||resident.trade()==BARRACKS
                ||routine!=null&&dinner&&mealSpot==null&&meetsAtInn(Law.day(w))){
            cancel();
            return null;
        }
        if(partner!=null&&(atTable!=dinner||!partner.isAlive()||partner.isRemoved()||partner.pursuing
            ||partner.isSleeping()||partner.isPassenger()||!w.hasChunkAt(meeting)))cancel();
        long day=Law.day(w);
        if(partner==null&&resident.tickCount>=nextAttempt&&(dinner?mealDay:visitDay)!=day)plan(w,dinner,day);
        return meeting;
    }
    void arrived(ServerLevel w){
        if(partner==null||partner.distanceToSqr(resident)>6.25||!resident.hasLineOfSight(partner))return;
        resident.getLookControl().setLookAt(partner,60,45);
        if(atTable){
            if(partner.life.meeting!=null&&partner.distanceToSqr(Vec3.atBottomCenterOf(partner.life.meeting))<.82)
                resident.supper(w);
        }else{
            meet(partner);
            partner.life.meet(resident);
            if(resident.tickCount%65==0)resident.wave();
        }
    }
}
