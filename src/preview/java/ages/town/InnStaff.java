package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.phys.Vec3;
import static ages.town.Resident.Trade.*;

/** Permanent people, each with a bed, a shift and a workplace in one surveyed inn. */
final class InnStaff {
    private InnStaff(){}
    private static final int HOUSE=9, FRONT=-17;
    private record Post(Resident.Trade role,int u,int v,int counterU,int counterV){}
    record Shift(BlockPos house,BlockPos entrance,boolean late,Hours.Day hours){}

    static boolean cook(Resident r){return r.trade()==COOK;}
    static boolean server(Resident r){return r.trade()==INN_SERVER;}
    static boolean washer(Resident r){return r.trade()==DISHWASHER;}
    static boolean worker(Resident r){
        var role=r.trade();
        return role==COOK||role==INN_SERVER||role==DISHWASHER;
    }
    static boolean onDuty(ServerLevel w,Resident r){
        return r.innShift!=null&&r.innShift.hours.duty(Hours.time(w));
    }

    // Leave time for the last tray after the kitchen stops accepting orders.
    static boolean cleaningDuty(ServerLevel w,Resident r){
        return onDuty(w,r)||worker(r)&&r.innShift!=null&&r.innShift.late&&Hours.between(Hours.time(w),16000,17000);
    }

    // Both doors are stored in the resident's normal post. Vacancies inherit
    // these fields too, so a replacement keeps the original bed and shift.
    static Shift shift(Resident.Trade role,BlockPos house,BlockPos entrance){
        if(house==null||entrance==null||house.getZ()!=FRONT||!InnWorkshop.entrance(entrance)
                ||Math.abs(house.getX()-entrance.getX())!=HOUSE||house.getY()!=entrance.getY())return null;
        if(role!=INNKEEPER&&role!=TAVERN&&role!=COOK&&role!=INN_SERVER&&role!=DISHWASHER)return null;
        boolean late=house.getX()>entrance.getX();
        return new Shift(house,entrance,late,Hours.restaurant(role,late));
    }

    private static List<Post> roster(Plan.Lot l,boolean late){
        int w=l.span(),d=l.depth(),row=late?4:3;
        var posts=new ArrayList<Post>();
        posts.add(new Post(INNKEEPER,w-3,row,w-4,row));
        posts.add(new Post(COOK,-4,d-2,-4,d-1));
        posts.add(new Post(INN_SERVER,-2,d-7,-2,d-6));
        if(w>7)posts.add(new Post(INN_SERVER,2-w,d-9,1-w,d-9));
        if(w==11){
            posts.add(new Post(COOK,-7,d-2,-7,d-1));
            posts.add(new Post(DISHWASHER,-2,d-2,-2,d-1));
            if(late)posts.add(new Post(TAVERN,8,11,7,11));
        }
        return posts;
    }
    static int count(Town town){
        var l=town.plan.lots.getFirst();
        return roster(l,false).size()+roster(l,true).size();
    }

    static void build(ServerLevel w,Town t){
        var lot=t.plan.lots.getFirst();
        var entrance=t.at(lot,0,1,0);
        for(boolean late:new boolean[]{false,true}){
            var posts=roster(lot,late);
            var door=entrance.offset(late?HOUSE:-HOUSE,0,FRONT);
            var beds=StaffHouse.build(w,door,posts.size(),late);
            for(int i=0;i<posts.size();i++){
                var post=posts.get(i);
                var work=t.at(lot,post.u,1,post.v);
                var counter=t.at(lot,post.counterU,1,post.counterV);
                var bed=beds.get(i);
                var person=TownPreview.RESIDENT.create(w,EntitySpawnReason.STRUCTURE);
                if(person==null)continue;
                person.moveIn(post.role,t.plan.seed,bed.south(),bed,work,counter,entrance,door);
                if(onDuty(w,person))person.snapTo(Vec3.atBottomCenterOf(work).add(0,.08,0));
                w.addFreshEntity(person);
            }
        }
    }

    record Station(BlockPos stand,BlockPos look,boolean incoming,int until){}

    // A server checks trays and drinks in turn. Survey the actual fittings
    // periodically so a remodel cannot leave staff watching an empty floor.
    private static Station standby(ServerLevel w,Resident r,Town t,BlockPos work,boolean incoming){
        var old=r.innStandby;
        if(old!=null&&old.incoming==incoming&&old.until>r.tickCount)return old;
        var l=t.plan.lots.getFirst();
        var layout=new BarLayout(w,t,l);
        int row=Hours.v(t,l,work);
        boolean second=server(r)&&row<=l.depth()-9;
        int station=second?(l.span()==9?-5:-6):l.span()==11?-3:-2;
        var tray=t.at(l,station,2,l.depth()-6);
        var drinks=t.at(l,1-l.span(),2,l.depth()-(second?10:8));
        boolean change=old!=null&&old.incoming==incoming;
        boolean taps=change?ages.ServingTray.isStation(w.getBlockState(old.look)):second!=incoming;
        BlockPos look=null,stand=null;
        if(server(r)){
            if(taps){
                var keys=InnService.drinks(t.plan);
                var key=keys.get((second?keys.size()-1:0));
                look=layout.nearest(s->ages.Beverages.matches(key,ages.Decor.id(s)),drinks);
            }
            if(look==null)look=layout.nearest(ages.ServingTray::isStation,tray);
            stand=layout.approach(look);
        }else if(cook(r)){
            int u=Hours.u(t,l,work);
            boolean pantry=incoming||change&&ages.Decor.id(w.getBlockState(old.look)).equals("kitchen_prep_counter");
            if(pantry){
                look=layout.nearest(s->ages.KitchenBlocks.plates(s)>=0,t.at(l,u,1,l.depth()-6));
                if(look!=null)stand=layout.plateStand(look);
            }
            if(stand==null){
                look=layout.nearest(s->ages.Decor.id(s).equals("kitchen_prep_counter"),work.east());
                if(look!=null)stand=look.relative(w.getBlockState(look).getValue(
                    net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING));
            }
        }else if(washer(r)){
            look=incoming?layout.nearest(s->ages.Decor.id(s).equals("back_plate_counter"),work):layout.basin(work);
            stand=layout.approach(look);
        }
        int until=r.tickCount+120+r.getRandom().nextInt(100);
        return r.innStandby=stand!=null&&layout.reachable(stand)?new Station(stand,look,incoming,until)
            :new Station(work,work.south(),incoming,until);
    }

    static void tick(ServerLevel w,Resident r,Shift shift,BlockPos home,BlockPos bed,BlockPos work,BlockPos station){
        int time=Hours.time(w);
        boolean duty=shift.hours.duty(time);
        // The next team crosses early, spaced out by bunk. Do not assign
        // orders to the incoming shift until the hour actually changes.
        int lead=worker(r)?235+16*(home.getX()-shift.house.getX()):400;
        boolean incoming=Hours.between(time,shift.hours.start()-lead,shift.hours.start());
        if(r.isSleeping()){
            if(!incoming&&shift.hours.asleep(time))return;
            r.stopSleeping();
        }
        int z=r.blockPosition().getZ();
        if(worker(r)&&(InnCooking.busy(r)||duty&&z>shift.entrance.getZ())){
            var t=InnWorkshop.find(w,work);
            if(t!=null&&InnService.tick(w,r,t))return;
        }
        boolean going=duty||incoming||worker(r)&&cleaningDuty(w,r);
        BlockPos target;
        if(going){
            if(z<=FRONT)target=shift.house.south(2);
            else if(z<-4)target=shift.entrance.north(3);
            else if(z<=0)target=shift.entrance.south(2);
            else if(worker(r)){
                var t=InnWorkshop.find(w,work);
                if(t==null)return;
                var post=standby(w,r,t,work,incoming);
                target=post.stand;
                station=post.look;
            }else target=work;
        }else{
            if(z>=0)target=shift.entrance.north(3);
            else if(z>FRONT+3)target=shift.house.south(2);
            else if(z>=FRONT)target=shift.house.north(2);
            else target=home;
        }
        if(!w.hasChunkAt(target))return;
        if(r.distanceToSqr(Vec3.atBottomCenterOf(target))>.55){
            var path=r.getNavigation().getPath();
            if(path!=null&&!path.getTarget().equals(target))r.getNavigation().stop();
            r.traffic.navigate(w,r,target,1.05);
            return;
        }
        r.getNavigation().stop();
        if(!going&&shift.hours.asleep(time)){
            var state=w.getBlockState(bed);
            if(state.getBlock() instanceof AbstractBedBlock&&!state.getValue(AbstractBedBlock.OCCUPIED))
                r.startSleeping(bed);
        }else if(going){
            if(worker(r)&&r.tickCount%63==0)r.wave();
            var face=Vec3.atCenterOf(station);
            float yaw=(float)Math.toDegrees(Math.atan2(r.getX()-face.x,face.z-r.getZ()));
            r.setYRot(yaw);
            r.setYBodyRot(yaw);
            r.getLookControl().setLookAt(face.add(0,.6,0));
        }else if(r.tickCount%10==0)r.converse(w);
    }
}
