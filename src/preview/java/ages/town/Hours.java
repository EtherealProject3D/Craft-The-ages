package ages.town;

import java.util.Random;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static ages.town.Resident.Trade.*;

// One clock for premises, signs, menus, and work routines. In Minecraft tick zero is 06:00.
final class Hours {
    private Hours(){}
    record Window(int from,int until){
        int start(){return (from-6)*1000;}
        int end(){return (until-6)*1000;}
        boolean contains(int time){return between(time,start(),end());}
        String label(){return from==until?"Open 24 hours":String.format(java.util.Locale.ROOT,"%02d:00 - %02d:00",from,until);}
    }
    private static final Window ALL=new Window(0,0), MARKET=new Window(7,18), STORE_HOURS=new Window(9,17),
        FORGE=new Window(8,17), EARLY=new Window(6,16), BUTCHERY=new Window(7,17),
        STABLE=new Window(6,21), NIGHT=new Window(16,2), KITCHEN=new Window(6,22);

    static Window window(Resident.Trade role){
        return switch(role){
            case INNKEEPER,GUARD,BARRACKS,SEXTON,TOWNHOUSE,MANOR -> ALL;
            case TAVERN,MUSICIAN -> NIGHT;
            case COOK,INN_SERVER,DISHWASHER -> KITCHEN;
            case BAKER,MILLER,WATERMILL,SAWMILL,FISHERY,FARMER,FARMSTEAD,COOP -> EARLY;
            case BUTCHER,HERDER -> BUTCHERY;
            case GROOM -> STABLE;
            case SMITH,CARPENTER,TANNERY,BREWERY,WAREHOUSE,GRANARY -> FORGE;
            case GROCER,FLORIST,WEAVER -> MARKET;
            default -> STORE_HOURS;
        };
    }
    static String label(Resident.Trade role){return window(role).label();}
    static boolean open(Resident.Trade role,ServerLevel w){return window(role).contains(time(w));}
    static boolean kitchen(int time){return KITCHEN.contains(time);}
    static boolean kitchen(ServerLevel w){return kitchen(time(w));}
    static String kitchenLabel(){return KITCHEN.label();}
    static boolean stalls(ServerLevel w){return MARKET.contains(time(w));}
    static int time(ServerLevel w){return Math.floorMod(w.getOverworldClockTime(),24000);}
    static boolean between(int time,int start,int end){
        int duration=Math.floorMod(end-start,24000);
        return duration==0||Math.floorMod(time-start,24000)<duration;
    }

    // These are individual routines, deliberately independent of the world's RNG and
    // stable through chunk reloads. Start work early enough to get to the counter.
    record Day(int start,int end,int rest,int rise,int outing,int leave,int supper,int tidy,int refill){
        boolean duty(int time){return between(time,start,end);}
        boolean asleep(int time){return !duty(time)&&between(time,rest,rise);}
        boolean social(int time){return !duty(time)&&!asleep(time)&&between(time,outing,leave);}
        boolean stocking(int time){return between(time,tidy,tidy+180)||between(time,refill,refill+220);}
    }
    static Day restaurant(Resident.Trade role,boolean late){
        Window shift=switch(role){
            case INNKEEPER -> late?new Window(18,6):new Window(6,18);
            case TAVERN -> NIGHT;
            default -> late?new Window(14,22):new Window(6,14);
        };
        // The early team sleeps overnight. Closing staff sleep after work.
        int rest=late?shift.end()+1500:15000;
        return new Day(shift.start(),shift.end(),rest,rest+8000,0,0,0,0,0);
    }
    static Day routine(Resident.Trade role,long identity,long day,boolean second,boolean single,boolean outgoing){
        var rng=new Random(identity+day*0x9e3779b97f4a7c15L);
        Window hours=window(role);
        if(role==INNKEEPER&&!single)hours=second?new Window(18,6):new Window(6,18);
        else if(role==GUARD)hours=new Window(6,18);
        else if(role==BARRACKS)hours=new Window(18,6);
        else if(role==SEXTON||role==TOWNHOUSE||role==MANOR)hours=STORE_HOURS;
        int start=hours.start(),end=hours.end();
        int arrive=start-420-rng.nextInt(280),depart=end+120+rng.nextInt(250);
        boolean night=role==TAVERN||role==MUSICIAN||role==BARRACKS||second;
        int rest=night?21100+rng.nextInt(1300):14000+rng.nextInt(2300);
        int rise=night?6600+rng.nextInt(1200):Math.min(23100+rng.nextInt(1400),24000+arrive-180);
        int outing=Math.max(12100,depart)+rng.nextInt(1500);
        if(outgoing&&!night&&rng.nextInt(3)==0){
            outing+=rng.nextInt(3200);
            rest=17700+rng.nextInt(2100);
        }
        int leave=Math.min(outing+1200+rng.nextInt(2300),rest-180);
        // The overnight clerk and publican sleep into the morning instead of
        // appearing at dinner during their shifts.
        if(role==INNKEEPER&&single)arrive=depart;
        return new Day(arrive,depart,rest,rise,outing,Math.max(outing+1,leave),
            outing+400+rng.nextInt(580),start+1800+rng.nextInt(900),start+5200+rng.nextInt(950));
    }

    static int u(Town t,Plan.Lot l,BlockPos pos){
        return (pos.getX()-t.x-l.x())*l.dz()-(pos.getZ()-t.z-l.z())*l.dx();
    }
    static int v(Town t,Plan.Lot l,BlockPos pos){
        return (pos.getX()-t.x-l.x())*l.dx()+(pos.getZ()-t.z-l.z())*l.dz();
    }
    record Site(Plan.Lot lot,Resident.Trade role,int front){
        boolean covers(Town t,BlockPos pos){
            int v=Hours.v(t,lot,pos);
            return Math.abs(u(t,lot,pos))<=lot.span()&&v>=front&&v<=lot.depth();
        }
        private boolean home(Town t,int u,int h,int v){
            // Only the original workshop has private bunks behind the rental rooms.
            if(t.plan.innWorkshop())return !t.plan.restaurant()&&h>=5&&h<=7&&Math.abs(u)>=4&&v>lot.depth()-4;
            return home(u,h,v);
        }
        boolean home(int u,int h,int v){
            if(role==TOWNHOUSE||role==MANOR)return true;
            if(role==INNKEEPER)return h>=5&&u*(lot.style()%2==0?1:-1)<0&&v<=2;
            if(Architecture.annex(role)&&u<0&&v>=lot.depth()-3&&h>=1&&h<=3)return true;
            if(!Architecture.residence(role))return false;
            return h>=5||lot.joined()&&u==lot.span()-1&&v>=lot.depth()-5;
        }
        BlockPos exit(Town t){return t.at(lot,0,1,front-1);}
    }
    private record Grace(String town,BlockPos door,long until){}
    private static AttachmentType<Grace> LEAVE;
    static void register(){
        LEAVE=AttachmentRegistry.<Grace>builder().buildAndRegister(Identifier.parse("crafttheages:closing_time"));
    }

    static boolean welcome(ServerPlayer p,Town t,Site site,boolean privateHome){
        if(!privateHome){
            if(open(site.role,p.level()))return true;
            return Enterprise.recipe(site.role)!=null&&new Enterprise(t,site.role,Ledger.read(p.level(),t)).manager(p.getStringUUID());
        }
        if(Law.local(p,t)!=null)return false;
        // Invitations are personal. Becoming friends with another merchant of
        // the same profession does not unlock an unrelated family's home.
        var box=new AABB(site.exit(t)).inflate(t.plan.radius*2,32,t.plan.radius*2);
        for(var r:p.level().getEntitiesOfClass(Resident.class,box,r->!(r instanceof Agent)
            &&r.hometown()!=null&&site.covers(t,r.hometown()))){
            if(Bonds.read(r,p,t).score()>=3)return true;
        }
        return false;
    }
    private static String closed(Site site,boolean home){
        String name=site.role==TAVERN?"Tavern":site.role.title;
        return home?"Private home. Visits are for friends of this household.":name+" closed · "+label(site.role);
    }
    static boolean locked(ServerPlayer p,Town t,BlockPos pos,BlockState state){
        if(t.plan.layout<15||!Law.eligible(p)||Law.held(p))return false;
        for(var s:t.premises){
            var l=s.lot;
            int h=pos.getY()-l.y();
            if(h<1||h>8||!s.covers(t,pos))continue;
            int u=u(t,l,pos),v=v(t,l,pos);
            boolean home=s.home(t,u,h,v);
            if(welcome(p,t,s,home))return false;
            // Always allow someone already inside to leave under their own power.
            if(state.getBlock() instanceof DoorBlock&&s.covers(t,p.blockPosition())){
                int a=u(t,l,p.blockPosition()),b=v(t,l,p.blockPosition());
                if(Math.abs(a)<l.span()&&b>s.front&&b<l.depth()
                    &&s.home(t,a,p.blockPosition().getY()-l.y(),b)==home)return false;
            }
            Commerce.message(p,closed(s,home));
            return true;
        }
        return false;
    }
    static void tick(ServerPlayer p,Town t){
        if(t==null||t.plan.layout<15||!Law.eligible(p)||Law.held(p)){
            if(p.hasAttached(LEAVE))p.removeAttached(LEAVE);
            return;
        }
        var pos=p.blockPosition();
        for(var s:t.premises){
            var l=s.lot;
            int h=pos.getY()-l.y();
            if(h<1||h>8)continue;
            int u=u(t,l,pos),v=v(t,l,pos);
            if(Math.abs(u)<=6&&v>=s.front-7&&v<=s.front+2&&h<=3&&!open(s.role,p.level())){
                // Close doors left open at the end of trading, once the threshold is clear.
                var door=t.at(l,0,1,s.front);
                var w=p.level();
                if(w.hasChunkAt(door)){
                    var state=w.getBlockState(door);
                    if(state.getBlock() instanceof DoorBlock d&&state.getValue(DoorBlock.OPEN)
                            &&w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(door).inflate(1)).isEmpty())
                        d.setOpen(null,w,state,door,false);
                }
            }
            if(Math.abs(u)>=l.span()||v<=s.front||v>=l.depth())continue;
            boolean home=s.home(t,u,h,v);
            if(welcome(p,t,s,home))break;
            var exit=s.exit(t);
            var grace=p.getAttached(LEAVE);
            long now=p.level().getGameTime();
            if(grace==null||!grace.town.equals(t.id)||!grace.door.equals(exit)){
                p.setAttached(LEAVE,new Grace(t.id,exit,now+(home?40:140)));
                Law.tell(p,closed(s,home)+" Please step outside.");
            }else if(now>=grace.until){
                if(p.isSleeping())p.stopSleepInBed(true,true);
                p.closeContainer();
                Households.warning(p,t,false);
                Law.move(p.level(),p,exit,false);
                p.removeAttached(LEAVE);
            }
            return;
        }
        if(p.hasAttached(LEAVE))p.removeAttached(LEAVE);
    }
}
