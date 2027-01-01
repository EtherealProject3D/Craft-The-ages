package ages.town;

import ages.Beverages;
import ages.Decor;
import ages.ServingTray;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** A short-lived survey of one tavern. Never load chunks or edit the room to find equipment. */
final class BarLayout {
    private final ServerLevel w;
    private final Town t;
    private final Plan.Lot lot;
    private final Set<BlockPos> floor=new HashSet<>();

    BarLayout(ServerLevel w,Town t,Plan.Lot lot){
        this.w=w;this.t=t;this.lot=lot;
        // Only consider the connected service floor. Ignore temporary crowds,
        // but never send a server to the other side of a wall or a closed booth.
        var queue=new ArrayDeque<BlockPos>();
        var seen=new HashSet<BlockPos>();
        queue.add(t.at(lot,0,1,1));
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            int v=Hours.v(t,lot,pos);
            if(!seen.add(pos)||v<1||v>=lot.depth()||Math.abs(Hours.u(t,lot,pos))>=lot.span()
                    ||!w.hasChunkAt(pos)||!walkable(pos))continue;
            floor.add(pos);
            for(var side:Direction.Plane.HORIZONTAL)queue.add(pos.relative(side));
        }
    }
    private boolean walkable(BlockPos pos){
        var ground=pos.below();
        var feet=w.getBlockState(pos);
        if(!w.getBlockState(ground).isFaceSturdy(w,ground,Direction.UP)||!feet.getFluidState().isEmpty())return false;
        var shape=feet.getCollisionShape(w,pos);
        if(!shape.isEmpty()&&shape.max(Direction.Axis.Y)>.125)return false;
        var head=pos.above();
        return w.getBlockState(head).getCollisionShape(w,head).isEmpty();
    }
    /** Keep the original staff aisle when free. A relocated counter can be served from any open side. */
    BlockPos approach(BlockPos pos){
        if(pos==null)return null;
        var base=pos.atY(lot.y()+1);
        var state=w.getBlockState(base);
        var id=Decor.id(state);
        if(state.getBlock() instanceof ages.BarCounter||id.equals("bar_basin")||id.equals("plate_counter")||Decor.backCabinet(state)){
            var front=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if(id.equals("back_bar_corner")||id.equals("back_plate_corner")){
                // Two fitted runs close both adjacent squares. Staff can reach
                // over a clear worktop from the aisle just inside the bend.
                var a=base.relative(front);
                var b=base.relative(front.getCounterClockWise());
                var bend=b.relative(front);
                if(floor.contains(bend)&&inside(a)&&inside(b)&&Decor.joinsBackBar(w,base,front)
                        &&(clearWindow(a)||clearWindow(b)))return bend;
            }
            boolean rail=id.equals("plate_counter")||state.getBlock() instanceof ages.BarCounter&&!id.startsWith("back_");
            var open=base.relative(rail?front.getOpposite():front);
            if(floor.contains(open))return open;
        }
        var aisle=t.at(lot,3,1,Hours.v(t,lot,base));
        BlockPos best=null;
        for(var side:Direction.Plane.HORIZONTAL){
            var candidate=base.relative(side);
            if(floor.contains(candidate)&&(best==null||candidate.distSqr(aisle)<best.distSqr(aisle)))best=candidate;
        }
        return best;
    }
    // Plates come out of the open face. A fitted inside corner is reached
    // diagonally from the bend in the staff aisle.
    BlockPos plateStand(BlockPos pos){
        if(!inside(pos))return null;
        var state=w.getBlockState(pos);
        if(ages.KitchenBlocks.plates(state)<0)return null;
        if(Decor.id(state).endsWith("_corner"))return approach(pos);
        var face=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var stand=pos.relative(Decor.id(state).equals("plate_counter")?face.getOpposite():face);
        return floor.contains(stand)?stand:null;
    }
    boolean reachable(BlockPos pos){return floor.contains(pos);}
    boolean inside(BlockPos pos){
        int v=Hours.v(t,lot,pos);
        return pos.getY()==lot.y()+1&&v>0&&v<lot.depth()
            &&Math.abs(Hours.u(t,lot,pos))<lot.span()&&w.hasChunkAt(pos);
    }
    // The middle of a long bench can be boxed in by the next row. Serve
    // from the end of the table or bench, never through a solid partition.
    BlockPos seatApproach(BlockPos chair,BlockPos table){
        var aisle=approach(chair);
        if(aisle!=null)return aisle;
        aisle=approach(table);
        if(aisle!=null)return aisle;
        for(var dir:Direction.Plane.HORIZONTAL){
            var next=chair.relative(dir);
            if(!inside(next)||!Seat.furniture(w,next))continue;
            var end=next.relative(dir);
            if(floor.contains(end))return end;
        }
        return null;
    }
    // A booth against a divider can have only one open end. Allow a patron
    // to slide in from that end, but never mount through a wall or partition.
    BlockPos gameApproach(BlockPos chair,BlockPos board){
        var aisle=approach(chair);
        if(aisle!=null)return aisle;
        var target=Vec3.atBottomCenterOf(chair).add(0,1.35,0);
        BlockPos best=null;
        for(var pos:floor){
            if(pos.distSqr(board)>2||pos.distSqr(chair)>5)continue;
            if(best!=null&&(best.distSqr(chair)<pos.distSqr(chair)
                    ||best.distSqr(chair)==pos.distSqr(chair)&&best.compareTo(pos)<=0))continue;
            var from=Vec3.atBottomCenterOf(pos).add(0,1.5,0);
            if(w.clip(new ClipContext(from,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
                    CollisionContext.empty())).getType()==HitResult.Type.MISS)best=pos;
        }
        return best;
    }
    BlockPos station(){
        return nearest(s->ServingTray.isStation(s)&&!ServingTray.away(s),Taproom.trayStation(t,lot));
    }
    BlockPos cabinet(BlockPos from){
        return nearest(Decor::backCabinet,from);
    }
    BlockPos basin(BlockPos from){
        BlockPos best=null;
        for(var stand:floor)for(var dir:Direction.Plane.HORIZONTAL){
            var pos=stand.relative(dir);
            if(!inside(pos)||InnService.bar(t,lot,pos)||!Decor.id(w.getBlockState(pos)).equals("bar_basin")
                    ||!w.getBlockState(pos.above()).isAir())continue;
            if(best==null||pos.distSqr(from)<best.distSqr(from))best=pos;
        }
        return best;
    }
    boolean clearWindow(BlockPos rail){
        if(!inside(rail)||Decor.id(w.getBlockState(rail)).equals("stone_plinth"))return false;
        var above=rail.above();
        var shape=w.getBlockState(above).getShape(w,above);
        return shape.isEmpty()||shape.max(Direction.Axis.Y)<=.4;
    }
    // Use the open side of a stocked shelf. Prefer a new standing spot as
    // well as a new shelf, since two shelves can share the same aisle tile.
    BlockPos polishShelf(Resident r,BlockPos last,Set<BlockPos> busy){
        var choices=new ArrayList<BlockPos>();
        for(var stand:floor){
            if(busy.contains(stand))continue;
            int row=Hours.v(t,lot,stand);
            var rail=t.at(lot,2,1,row);
            // The glass shelves in a grand house can be at the far end
            // of the staff aisle. Keep the short radius on the public floor.
            if(Hours.u(t,lot,stand)>2?!clearWindow(rail):stand.distSqr(r.workplace())>49)continue;
            for(var dir:Direction.Plane.HORIZONTAL){
                var pos=stand.relative(dir);
                if(!inside(pos))continue;
                var state=w.getBlockState(pos);
                if(ages.BarCounter.count(state,ages.BarCounter.vessel(state))<=0
                        ||Decor.id(w.getBlockState(pos.above())).equals("dice_tray"))continue;
                var front=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                if(dir!=(Decor.id(state).startsWith("back_")?front.getOpposite():front))continue;
                if(stand.equals(approach(pos)))choices.add(pos);
            }
        }
        if(choices.isEmpty())return null;
        if(choices.size()>1)choices.remove(last);
        var previous=approach(last);
        if(choices.stream().anyMatch(pos->!approach(pos).equals(previous)))
            choices.removeIf(pos->approach(pos).equals(previous));
        return choices.get(r.getRandom().nextInt(choices.size()));
    }
    BlockPos tap(String drink){
        return nearest(s->Beverages.matches(drink,Decor.id(s)),Taproom.cask(t,lot,drink));
    }
    static BlockPos station(ServerLevel w,Town t,Plan.Lot lot){return new BarLayout(w,t,lot).station();}
    static BlockPos tap(ServerLevel w,Town t,Plan.Lot lot,String drink){return new BarLayout(w,t,lot).tap(drink);}
    BlockPos nearest(Predicate<BlockState> matches,BlockPos preferred){
        return nearest((pos,state)->matches.test(state),preferred);
    }
    BlockPos nearest(java.util.function.BiPredicate<BlockPos,BlockState> matches,BlockPos preferred){
        if(preferred==null)preferred=t.at(lot,3,1,3);
        BlockPos best=null;
        for(int u=1-lot.span();u<lot.span();u++)for(int v=1;v<lot.depth();v++){
            var base=t.at(lot,u,1,v);
            if(!w.hasChunkAt(base)||InnService.bar(t,lot,base))continue;
            for(int h=0;h<2;h++){
                var pos=base.above(h);
                if(!matches.test(pos,w.getBlockState(pos))||approach(pos)==null)continue;
                if(pos.equals(preferred))return pos;
                if(best==null||pos.distSqr(preferred)<best.distSqr(preferred))best=pos;
            }
        }
        return best;
    }
}
