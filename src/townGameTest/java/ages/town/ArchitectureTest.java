package ages.town;

import ages.Decor;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import static ages.town.Resident.Trade.*;

// Inspect actual generated blocks rather than the survey's intended contents.
final class ArchitectureTest {
    private ArchitectureTest(){}
    private static void require(boolean pass,BlockPos at,String why){
        if(!pass)throw new AssertionError("ARCHITECTURE "+why+" at "+at);
    }
    static void bed(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.getBlock() instanceof AbstractBedBlock&&s.getValue(AbstractBedBlock.PART)==BedPart.FOOT,at,"bed foot");
        var end=at.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING));
        var head=w.getBlockState(end);
        require(head.is(s.getBlock())&&head.getValue(AbstractBedBlock.PART)==BedPart.HEAD,end,"bed head");
    }
    static void door(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.getBlock() instanceof DoorBlock&&w.getBlockState(at.above()).is(s.getBlock()),at,"two-block door");
    }
    static void prop(ServerLevel w,BlockPos at,String id){
        var s=w.getBlockState(at);
        require(Decor.id(s).equals(id),at,id+" found "+s);
    }
    static void tread(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.is(Blocks.OAK_STAIRS)||s.is(Blocks.SPRUCE_STAIRS)||s.is(Blocks.STONE_BRICK_STAIRS),at,"stair tread");
        for(int i=1;i<=3;i++){
            var q=at.above(i);
            require(w.getBlockState(q).getCollisionShape(w,q).isEmpty(),q,"headroom");
        }
    }

    // A simple floor flood catches misplaced counters, blocking stock and
    // isolated staff even if the owning resident is currently off duty.
    static void reachable(ServerLevel w,Town t,Plan.Lot lot,BlockPos target){
        reachable(w,t,lot,t.at(lot,0,1,1),target);
    }
    static void reachable(ServerLevel w,Town t,Plan.Lot lot,BlockPos start,BlockPos target){
        boolean upstairs=start.getY()>lot.y()+1;
        Set<BlockPos> seen=new HashSet<>();
        var pending=new ArrayDeque<BlockPos>();
        pending.add(start);
        while(!pending.isEmpty()){
            var q=pending.removeFirst();
            if(!seen.add(q)||Math.abs(Hours.u(t,lot,q))>=lot.span()||
                Hours.v(t,lot,q)<(upstairs?0:1)||Hours.v(t,lot,q)>=lot.depth())continue;
            // Never cross the open air above a taproom while checking the loft.
            if(upstairs&&!w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP))continue;
            var shape=w.getBlockState(q).getCollisionShape(w,q);
            if(!shape.isEmpty()&&shape.max(Direction.Axis.Y)>.25)continue;
            if(!w.getBlockState(q.above()).getCollisionShape(w,q.above()).isEmpty())continue;
            if(q.equals(target))return;
            for(var face:Direction.Plane.HORIZONTAL)pending.add(q.relative(face));
        }
        throw new AssertionError("ARCHITECTURE no route from "+start+" to "+target+" "+lot);
    }

    static void check(ServerLevel w,Town t){
        var center=new BlockPos(t.x,t.plan.base+1,t.z);
        require(w.getBlockState(center).is(Blocks.WATER_CAULDRON),center,"well survey marker");
        for(var q:t.stalls)require(w.getBlockEntity(q) instanceof Signboard,q,"rental sign");
        for(var plot:t.plots){
            var q=plot.sign();
            require(w.getBlockEntity(q) instanceof Signboard board&&board.first.equals("Homestead"),q,"homestead sign");
        }
        var names=new HashSet<String>();
        var themes=new HashSet<Integer>();
        for(var q:t.gates.values()){
            var site=t.plan.district.gates.stream().filter(g->q.getX()==t.x+g.dx()*t.plan.wall()+g.dz()*g.shift()
                &&q.getZ()==t.z+g.dz()*t.plan.wall()-g.dx()*g.shift()).findFirst().orElseThrow();
            var sign=q.offset(4*site.dz()+2*site.dx(),0,-4*site.dx()+2*site.dz());
            require(w.getBlockEntity(sign) instanceof Signboard board&&board.first.equals(t.name),sign,"city marker");
        }
        for(var feature:t.plan.extras)if(feature.kind()==Commons.Kind.BENCH)
            prop(w,t.at(feature.plot(),0,1,1),"street_bench");
        int count=0,quarters=0;
        var lodging=Architecture.lodging(t.plan);
        require(new HashSet<>(lodging.values()).size()==lodging.size(),center,"one commuter per loft");
        for(var site:t.premises){
            var role=site.role();
            if(role==TOWNHOUSE||role==MANOR){
                var address=t.at(site.lot(),-1,2,-1);
                require(w.getBlockEntity(address) instanceof Signboard,address,"residential door plaque");
            }
            if(Architecture.annex(role)){
                var l=site.lot();
                int d=l.depth();
                boolean civic=role==COURT||role==LIBRARY;
                int start=switch(role){
                    case FARMER,GROOM,HERDER,SAWMILL,TANNERY -> 2;
                    case FARMSTEAD,COOP,FISHERY -> 3;
                    default -> 0;
                };
                var hanging=t.at(l,civic?l.span()-1:role==MILLER?l.span():1,
                    civic?5:role==MILLER?2:3,civic?-2:start-1);
                require(w.getBlockEntity(hanging) instanceof Signboard board&&board.first.equals(
                    Establishments.name(t.plan,l,role)),hanging,"named annex "+role);
                if(role!=MILLER){
                    var plaque=t.at(l,-1,2,start-1);
                    require(w.getBlockEntity(plaque) instanceof Signboard board&&board.second.equals(
                        Hours.label(role)),plaque,"annex hours "+role);
                }
                door(w,t.at(l,-1,1,d-3));
                var tile=t.at(l,-2,1,d-1);
                var host=lodging.get(l);
                if(host==null)bed(w,tile);
                else{
                    require(!(w.getBlockState(tile).getBlock() instanceof AbstractBedBlock),tile,"second bed at work");
                    bed(w,t.at(host,-2,5,3));
                }
                quarters++;
                continue;
            }
            if(role!=INNKEEPER&&!Architecture.residence(role))continue;
            count++;
            var l=site.lot();
            int d=l.depth(),u=l.span(),side=Architecture.stairSide(l);
            var pos=t.at(l,0,1,0);
            door(w,pos);
            var hours=t.at(l,-1,2,-1);
            require(w.getBlockEntity(hours) instanceof Signboard,hours,"shop hours "+role);
            var sign=t.at(l,l.joined()?1-u:-u,4,-2);
            String name=Establishments.name(t.plan,l,role);
            require(w.getBlockEntity(sign) instanceof Signboard board&&board.first.equals(name)
                &&board.second.equals(Establishments.kind(role)),sign,"named "+role+" sign "+name);
            if(role==TAVERN||role==INNKEEPER)require(names.add(name),sign,"duplicate name "+name);
            boolean watch=role==GUARD||role==BARRACKS;
            if(!watch)for(int i=1-u;i<u;i++)for(int v=1;v<d;v++){
                var tile=t.at(l,i,1,v);
                require(!(w.getBlockState(tile).getBlock() instanceof AbstractBedBlock),tile,"showroom bed");
            }
            if(role==INNKEEPER){
                side=l.style()%2==0?1:-1;
                boolean large=u>=4&&d>=9;
                bed(w,t.at(l,-side*2,5,1));
                door(w,t.at(l,-side,5,2));
                int counter=side*Math.max(1,u-3);
                prop(w,t.at(l,counter,1,3),"reception_desk");
                reachable(w,t,l,t.at(l,counter+side,1,3));
                if(large){
                    bed(w,t.at(l,-side*3,5,1));
                    reachable(w,t,l,t.at(l,counter+side,1,4));
                    for(int h=1;h<=4;h++)tread(w,t.at(l,-side*(u-1),h,Architecture.innStair(t.plan,l)-h));
                }else door(w,t.at(l,-side*u,5,5));
                continue;
            }
            bed(w,t.at(l,1-u,5,1));
            if(l.joined()){
                door(w,t.at(l,u-1,1,d));
                for(int h=1;h<=4;h++)tread(w,t.at(l,u-1,h,d-1-h));
            }else{
                door(w,t.at(l,side*u,5,5));
                var inside=t.at(l,side*(u-1),5,5);
                require(w.getBlockState(inside).getCollisionShape(w,inside).isEmpty(),inside,"residential landing");
                for(int h=1;h<=4;h++)tread(w,t.at(l,side*(u+1),h,h));
            }
            if(role==TAVERN){
                require(themes.add(t.plan.pub(l)),pos,"duplicate tavern layout");
                boolean workshop=t.plan.layout>=Plan.WORKSHOP_REVISION;
                boolean alehouse=t.plan.refittedAlehouse(l);
                if(u==6){
                    bed(w,t.at(l,-2,5,1));
                    reachable(w,t,l,t.at(l,3,1,7));
                    for(int i=0;i<=3;i++){
                        var tile=t.at(l,i,1,9);
                        if(alehouse&&i==1)prop(w,tile,"bar_stool");
                        else if((alehouse||workshop&&t.plan.pub(l)==4)&&i==2)prop(w,tile,"bar_counter");
                        else reachable(w,t,l,tile);
                    }
                    for(int s:new int[]{-1,1}){
                        if(alehouse&&s>0){
                            prop(w,t.at(l,2,2,12),"serving_tray");
                            for(int a=3;a<=5;a++){
                                prop(w,t.at(l,a,1,13),"back_glass_counter");
                                reachable(w,t,l,t.at(l,a,1,12));
                            }
                            continue;
                        }
                        boolean rotated=s<0&&t.plan.grandStone(l);
                        if(rotated&&workshop){
                            for(int a=-5;a<=-2;a++){
                                int row=a==-5||a==-2?13:12;
                                var seat=t.at(l,a,1,row);
                                require(Seat.intact(w,seat),seat,"hearth table seat");
                                reachable(w,t,l,t.at(l,a,1,row-1));
                            }
                            continue;
                        }
                        for(int v:new int[]{rotated?12:11,13}){
                            var chair=t.at(l,rotated?-2:s*3,1,v);
                            require(Seat.intact(w,chair),chair,"supper seat");
                            reachable(w,t,l,t.at(l,rotated?-1:s*2,1,v));
                        }
                    }
                }
                for(int i=1-u;i<u;i++)for(int v=1;v<d;v++){
                    var tile=t.at(l,i,2,v);
                    require(!Decor.id(w.getBlockState(tile)).equals("lute_stand"),tile,"old dais");
                }
                prop(w,t.at(l,2,1,3),alehouse&&d==11?"glass_counter":"bar_counter");
                for(int v:t.plan.boards(l)){
                    prop(w,t.at(l,t.plan.board(l,v),1,v),"games_table");
                    reachable(w,t,l,t.at(l,-1,1,v));
                }
                for(int v:t.plan.stools(l)){
                    prop(w,t.at(l,1,1,v),"bar_stool");
                    reachable(w,t,l,t.at(l,0,1,v));
                }
                reachable(w,t,l,t.at(l,3,1,3));
                if(t.plan.longTrestle(l)){
                    // The long table now occupies the old aisle. Check both ends.
                    for(int v:new int[]{6,9})reachable(w,t,l,t.at(l,-3,1,v));
                }else if(d>8&&Arrays.binarySearch(t.plan.boards(l),7)<0){
                    // C2 joins its last two boards, with walkway along the side.
                    boolean joined=t.plan.layout>=Plan.TAPROOM_REVISION&&d==14&&t.plan.pub(l)==1;
                    reachable(w,t,l,t.at(l,joined?-4:-3,1,7));
                }
            }else if(watch)reachable(w,t,l,t.at(l,-1,1,2));
            else{
                prop(w,t.at(l,-1,1,d-3),"sales_counter");
                reachable(w,t,l,t.at(l,-1,1,d-2));
            }
        }
        for(var q:t.rooms)bed(w,q);
        for(var q:t.doors)door(w,q);
        Set<BlockPos> cells=new HashSet<>();
        for(int i=0;i<12;i++){
            var cell=Architecture.cell(t,i);
            if(cell==null)break;
            require(cells.add(cell),cell,"distinct cell");
            bed(w,cell);
        }
        require(count>0,center,"shop survey");
        System.out.println("ARCHITECTURE "+t.plan.size+" "+count+" premises, "+t.rooms.size()+
            " guest rooms, "+cells.size()+" cells, "+quarters+" staff rooms, "+lodging.size()+" commuters OK");
    }
}
