package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.*;

// Short-lived rights of way. The door itself remains a real working wooden
// door, with the last pedestrian closing it once the threshold is clear.
final class FootTraffic {
    private static final class Crossing {
        int owner;
        long until;
        boolean opened;
    }
    private static final Map<ServerLevel,Map<BlockPos,Crossing>> lanes=new WeakHashMap<>();
    private BlockPos previous,blocked,doorway;
    private Direction through;
    private Vec3 waitingSpot;
    private int checkAt,retryAt,avoidUntil,waitUntil;

    static void closeDoors(ServerLevel w){
        var doors=lanes.get(w);
        if(doors==null)return;
        long now=w.getGameTime();
        doors.entrySet().removeIf(e->{
            var c=e.getValue();
            if(c.until>now)return false;
            c.owner=0;
            var pos=e.getKey();
            if(!c.opened||!w.hasChunkAt(pos))return true;
            var state=w.getBlockState(pos);
            if(!(state.getBlock() instanceof DoorBlock door)||!door.isOpen(state)||state.getValue(DoorBlock.POWERED))return true;
            if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(pos).inflate(.15,.4,.15),a->!a.isSpectator()).isEmpty()){
                c.until=now+8;
                return false;
            }
            door.setOpen(null,w,state,pos,false);
            return true;
        });
    }

    boolean yieldDoor(ServerLevel w,Resident walker){
        if(walker.tickCount<waitUntil){
            steer(walker,waitingSpot,.65);
            return true;
        }
        if(doorway!=null)return cross(w,walker);
        var nav=walker.getNavigation();
        if(nav.isDone())return false;
        var path=nav.getPath();
        if(path==null)return false;
        for(int n=path.getNextNodeIndex();n<Math.min(path.getNodeCount(),path.getNextNodeIndex()+2);n++){
            var pos=path.getNodePos(n);
            if(walker.distanceToSqr(Vec3.atBottomCenterOf(pos))>3.3||!w.hasChunkAt(pos))continue;
            var state=w.getBlockState(pos);
            if(!(state.getBlock() instanceof DoorBlock door)||!DoorBlock.isWoodenDoor(state))continue;
            if(state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER){
                pos=pos.below();
                state=w.getBlockState(pos);
                if(state.getBlock()!=door)continue;
            }
            var forward=state.getValue(DoorBlock.FACING);
            var center=Vec3.atBottomCenterOf(pos);
            double side=along(walker.position().subtract(center),forward);
            // Use the exit node even when a new path starts inside the door.
            double exit=n+1<path.getNodeCount()?along(Vec3.atBottomCenterOf(path.getNodePos(n+1)).subtract(center),forward):0;
            if(side*exit>0&&Math.abs(side)>.8)continue;
            through=(exit==0?side>0:exit<0)?forward.getOpposite():forward;
            nav.stop();
            if(walker instanceof Visitor guest&&!guest.permitted(pos)
                    ||!door.isOpen(state)&&state.getValue(DoorBlock.POWERED)){
                waitAt(walker,walker.position());
                return true;
            }
            var lane=lanes.computeIfAbsent(w,k->new HashMap<>()).computeIfAbsent(pos,k->new Crossing());
            long now=w.getGameTime();
            if(lane.owner!=0&&lane.owner!=walker.getId()&&now<lane.until){
                waitAt(walker,pullAside(w,walker,pos,through));
                return true;
            }
            doorway=pos.immutable();
            lane.owner=walker.getId();
            lane.until=now+45;
            if(!door.isOpen(state)){
                door.setOpen(walker,w,state,pos,true);
                lane.opened=true;
            }
            return cross(w,walker);
        }
        return false;
    }

    private static double along(Vec3 delta,Direction dir){
        return delta.x*dir.getStepX()+delta.z*dir.getStepZ();
    }
    private static void steer(Resident r,Vec3 goal,double speed){
        double distance=goal.subtract(r.position()).horizontalDistance();
        r.getMoveControl().setWantedPosition(goal.x,r.getY(),goal.z,Math.min(speed,distance*2));
    }
    private void waitAt(Resident r,Vec3 spot){
        waitingSpot=spot;
        waitUntil=r.tickCount+13+Math.floorMod(r.getId(),5);
        steer(r,spot,.65);
    }
    private static Vec3 pullAside(ServerLevel w,Resident r,BlockPos pos,Direction dir){
        var near=pos.relative(dir.getOpposite());
        for(var side:List.of(dir.getClockWise(),dir.getCounterClockWise(),dir.getOpposite())){
            var bay=near.relative(side);
            // A runner is low enough to walk over, but not to spawn inside.
            if(!clear(w,bay,r,.08))continue;
            var goal=Vec3.atBottomCenterOf(bay);
            var step=goal.subtract(r.position());
            if(w.noCollision(r,r.getBoundingBox().move(0,.08,0).expandTowards(step.x,0,step.z)))return goal;
        }
        return r.position();
    }

    // Path navigation can consume the door node while the walker's shoulders
    // are still in the frame. Keep steering until the whole body has passed.
    private boolean cross(ServerLevel w,Resident r){
        var lane=lanes.getOrDefault(w,Map.of()).get(doorway);
        long now=w.getGameTime();
        boolean own=lane!=null&&lane.owner==r.getId();
        var center=Vec3.atBottomCenterOf(doorway);
        var offset=r.position().subtract(center);
        double progress=along(offset,through);
        if(own&&now<lane.until&&progress<.88&&offset.lengthSqr()<6&&w.hasChunkAt(doorway)){
            var state=w.getBlockState(doorway);
            if(DoorBlock.isWoodenDoor(state)&&state.getValue(DoorBlock.OPEN)
                    &&(!(r instanceof Visitor v)||progress>=0||v.permitted(doorway))){
                // The open leaf occupies one edge. Aim halfway between it and
                // the opposite jamb, lining up before turning into the opening.
                var shape=state.getCollisionShape(w,doorway);
                var line=center;
                if(!shape.isEmpty()){
                    var leaf=shape.bounds();
                    line=center.add(clearCenter(leaf.minX,leaf.maxX),0,clearCenter(leaf.minZ,leaf.maxZ));
                }
                double lateral=along(line.subtract(r.position()),through.getClockWise());
                double ahead=progress<-.74&&Math.abs(lateral)>.075?-1:1.16;
                steer(r,line.add(ahead*through.getStepX(),0,ahead*through.getStepZ()),.86);
                return true;
            }
        }
        if(own){
            lane.owner=0;
            lane.until=now+6;
        }
        doorway=previous=blocked=null;
        retryAt=checkAt=0;
        return false;
    }
    private static double clearCenter(double min,double max){
        if(min==0&&max==1)return 0;
        return min==0?max/2:(min-1)/2;
    }

    boolean avoid(Resident r,BlockPos pos){return r.tickCount<avoidUntil&&pos.equals(blocked);}

    // A changed goal gets a fresh route. When stalled, temporarily block the
    // congested intermediate node and let the pathfinder try another street.
    void navigate(ServerLevel w,Resident r,BlockPos target,double speed){
        var nav=r.getNavigation();
        var path=nav.getPath();
        int now=r.tickCount;
        if(doorway!=null||waitUntil>now||now<retryAt)return;
        if(now>=checkAt){
            checkAt=now+45;
            if(previous!=null&&previous.equals(r.blockPosition())&&path!=null&&!path.isDone()){
                var next=path.getNextNodePos();
                if(!next.equals(target)&&!next.equals(previous)&&w.hasChunkAt(next)
                        &&!approach(w,next)){
                    blocked=next;
                    avoidUntil=now+30;
                }
                nav.stop();
            }
            previous=r.blockPosition();
        }
        if(nav.isDone()||now%80==0){
            if(!nav.moveTo(target.getX()+.5,target.getY(),target.getZ()+.5,0,speed))
                retryAt=now+10+Math.floorMod(r.getId(),10);
        }
    }

    static boolean onWell(Town t,BlockPos pos){
        return Math.abs(pos.getX()-t.x)<=1&&Math.abs(pos.getZ()-t.z)<=1
            &&pos.getY()>=t.plan.base+1&&pos.getY()<=t.plan.base+3;
    }
    // The door and the landing on each side are for through traffic only.
    static boolean approach(ServerLevel w,BlockPos pos){
        if(w.getBlockState(pos).getBlock() instanceof DoorBlock)return true;
        for(var d:Direction.Plane.HORIZONTAL){
            var near=pos.relative(d);
            if(!w.hasChunkAt(near))continue;
            var state=w.getBlockState(near);
            if(state.getBlock() instanceof DoorBlock&&state.getValue(DoorBlock.FACING).getAxis()==d.getAxis())return true;
        }
        return false;
    }
    static boolean open(ServerLevel w,BlockPos pos,Resident who){
        return clear(w,pos,who,0);
    }
    private static boolean clear(ServerLevel w,BlockPos pos,Resident who,double lift){
        if(!w.hasChunkAt(pos)||!w.getBlockState(pos.below()).isSolidRender()||!w.getFluidState(pos).isEmpty()||approach(w,pos))return false;
        var space=new AABB(pos).deflate(.14,0,.14).expandTowards(0,.83,0).move(0,lift,0);
        return w.noCollision(who,space)&&w.getEntities(who,space,e->e instanceof LivingEntity&&!e.isSpectator()).isEmpty();
    }
}
