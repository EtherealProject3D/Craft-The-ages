package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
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

    SocialLife(Resident r){resident=r;}
    Temper temper(){
        if(nature==null)nature=Temper.values()[Math.floorMod(resident.getUUID().hashCode(),Temper.values().length)];
        return nature;
    }
    private void address(Town town){
        if(address!=null)return;
        var home=resident.hometown();
        address=home;
        for(var site:town.plan.district.sites){
            if(site.use()!=District.Use.TOWNHOUSE&&site.use()!=District.Use.MANOR)continue;
            var l=site.lot();
            boolean upstairs=home.equals(town.at(l,-1,5,4));
            if(!upstairs&&!home.equals(town.at(l,-2,1,l.depth()-3)))continue;
            // The two beds have different heights but share the same street door.
            address=town.at(l,0,1,0);
            mealSpot=town.at(l,upstairs?1:-1,1,3);
            break;
        }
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
        var home=Town.find(w,other.hometown());
        return home!=null&&home.id.equals(t.id);
    }
    private boolean canMeet(ServerLevel w,Resident who,BlockPos spot){
        if(!w.hasChunkAt(spot)||!w.getBlockState(spot).getCollisionShape(w,spot).isEmpty())return false;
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
        else visitDay=host.life.visitDay=Law.day(w);
        return true;
    }
    private void plan(ServerLevel w,boolean dinner,long day){
        var t=Town.find(w,resident.hometown());
        if(t==null)return;
        address(t);
        if(dinner){
            mealDay=day;
            if(mealSpot==null)return;
        }else visitDay=day;
        var candidates=w.getEntitiesOfClass(Resident.class,resident.getBoundingBox().inflate(dinner?50:26),
            r->local(w,r,t)&&!Law.officer(r)&&r.trade()!=INNKEEPER);
        candidates.sort(Comparator.comparingInt((Resident r)->r.getStringUUID().equals(friend)?0:1)
            .thenComparingDouble(r->resident.distanceToSqr(r)));
        for(var other:candidates){
            other.life.address(t);
            if(dinner){
                if(!address.equals(other.life.address)||other.life.mealSpot==null||mealSpot.equals(other.life.mealSpot))continue;
                kin=name(other);
                other.life.kin=name(resident);
                if(arrange(w,other,mealSpot,other.life.mealSpot,true))return;
            }else{
                if(other.life.visitDay==day||address.equals(other.life.address))continue;
                // Meet at the host's threshold. Never path into a private player plot.
                var door=other.street();
                if(door==null||door.distSqr(resident.blockPosition())>26*26)continue;
                if(arrange(w,other,door.east(),door,false)||arrange(w,other,door.south(),door,false))return;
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
        boolean visit=time>=10600&&time<11000;
        boolean dinner=time>=11000&&time<12500;
        if(retreat||!visit&&!dinner||resident.trade()==INNKEEPER||Law.officer(resident)){
            cancel();
            return null;
        }
        if(partner!=null&&(atTable!=dinner||!partner.isAlive()||partner.isRemoved()||partner.pursuing
            ||partner.isSleeping()||partner.isPassenger()||!w.hasChunkAt(meeting)))cancel();
        long day=Law.day(w);
        if(partner==null&&(dinner?mealDay:visitDay)!=day)plan(w,dinner,day);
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
            if(resident.tickCount%65==0)resident.wave();
        }
    }
}
