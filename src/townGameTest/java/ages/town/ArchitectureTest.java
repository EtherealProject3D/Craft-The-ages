package ages.town;

import ages.Decor;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.*;
import static ages.town.Resident.Trade.*;

// Inspect actual generated blocks rather than the survey's intended contents.
final class ArchitectureTest {
    private ArchitectureTest(){}
    private static void require(boolean pass,BlockPos at,String why){
        if(!pass)throw new AssertionError("ARCHITECTURE "+why+" at "+at);
    }
    private static void bed(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.getBlock() instanceof AbstractBedBlock&&s.getValue(AbstractBedBlock.PART)==BedPart.FOOT,at,"bed foot");
        var end=at.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING));
        var head=w.getBlockState(end);
        require(head.is(s.getBlock())&&head.getValue(AbstractBedBlock.PART)==BedPart.HEAD,end,"bed head");
    }
    private static void door(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.getBlock() instanceof DoorBlock&&w.getBlockState(at.above()).is(s.getBlock()),at,"two-block door");
    }
    private static void prop(ServerLevel w,BlockPos at,String id){
        var s=w.getBlockState(at);
        require(Decor.id(s).equals(id),at,id+" found "+s);
    }
    private static void tread(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        require(s.is(Blocks.OAK_STAIRS)||s.is(Blocks.SPRUCE_STAIRS)||s.is(Blocks.STONE_BRICK_STAIRS),at,"stair tread");
        for(int i=1;i<=3;i++){
            var q=at.above(i);
            require(w.getBlockState(q).getCollisionShape(w,q).isEmpty(),q,"headroom");
        }
    }

    // A simple floor flood catches misplaced counters, blocking stock and
    // isolated staff even if the owning resident is currently off duty.
    private static void reachable(ServerLevel w,Town t,Plan.Lot lot,BlockPos target){
        Set<BlockPos> seen=new HashSet<>();
        var pending=new ArrayDeque<BlockPos>();
        pending.add(t.at(lot,0,1,1));
        while(!pending.isEmpty()){
            var q=pending.removeFirst();
            if(!seen.add(q)||Math.abs(Hours.u(t,lot,q))>=lot.span()||
                Hours.v(t,lot,q)<1||Hours.v(t,lot,q)>=lot.depth())continue;
            var shape=w.getBlockState(q).getCollisionShape(w,q);
            if(!shape.isEmpty()&&shape.max(Direction.Axis.Y)>.25)continue;
            if(!w.getBlockState(q.above()).getCollisionShape(w,q.above()).isEmpty())continue;
            if(q.equals(target))return;
            for(var face:Direction.Plane.HORIZONTAL)pending.add(q.relative(face));
        }
        throw new AssertionError("ARCHITECTURE counter inaccessible at "+target+" "+lot);
    }

    static void check(ServerLevel w,Town t){
        var center=new BlockPos(t.x,t.plan.base+1,t.z);
        require(w.getBlockState(center).is(Blocks.WATER_CAULDRON),center,"well survey marker");
        for(var q:t.stalls)require(w.getBlockEntity(q) instanceof SignBlockEntity,q,"rental sign");
        int count=0,quarters=0;
        var lodging=Architecture.lodging(t.plan);
        require(new HashSet<>(lodging.values()).size()==lodging.size(),center,"one commuter per loft");
        for(var site:t.premises){
            var role=site.role();
            if(Architecture.annex(role)){
                var l=site.lot();
                int d=l.depth();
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
            require(w.getBlockEntity(hours) instanceof SignBlockEntity,hours,"shop hours "+role);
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
                    for(int h=1;h<=4;h++)tread(w,t.at(l,-side*(u-1),h,d-1-h));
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
                bed(w,t.at(l,-2,5,1));
                prop(w,t.at(l,-4,2,9),"lute_stand");
                prop(w,t.at(l,2,1,3),"bar_counter");
                for(int v:new int[]{3,6})prop(w,t.at(l,-3,1,v),"games_table");
                for(int v:new int[]{3,5,7})prop(w,t.at(l,1,1,v),"bar_stool");
                reachable(w,t,l,t.at(l,3,1,3));
                reachable(w,t,l,t.at(l,-3,1,7));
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
