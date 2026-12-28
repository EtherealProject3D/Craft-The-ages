package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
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
    private BlockPos previous,blocked;
    private int checkAt,retryAt,avoidUntil,waitUntil;

    static void closeDoors(ServerLevel w){
        var doors=lanes.get(w);
        if(doors==null)return;
        long now=w.getGameTime();
        doors.entrySet().removeIf(e->{
            var c=e.getValue();
            if(c.until>now)return false;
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
        if(walker.tickCount<waitUntil)return true;
        var nav=walker.getNavigation();
        if(nav.isDone()||(walker.tickCount+walker.getId())%3!=0)return false;
        var path=nav.getPath();
        if(path==null)return false;
        for(int n=path.getNextNodeIndex();n<Math.min(path.getNodeCount(),path.getNextNodeIndex()+2);n++){
            var pos=path.getNodePos(n);
            if(!w.hasChunkAt(pos)||walker.distanceToSqr(Vec3.atBottomCenterOf(pos))>3.3)continue;
            var state=w.getBlockState(pos);
            if(!(state.getBlock() instanceof DoorBlock door)||!DoorBlock.isWoodenDoor(state))continue;
            if(state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER){
                pos=pos.below();
                state=w.getBlockState(pos);
                if(state.getBlock()!=door)continue;
            }
            if(walker instanceof Visitor guest&&!guest.permitted(pos)){
                nav.stop();
                return true;
            }
            var lane=lanes.computeIfAbsent(w,k->new HashMap<>()).computeIfAbsent(pos,k->new Crossing());
            long now=w.getGameTime();
            if(lane.owner!=walker.getId()&&now<lane.until&&walker.distanceToSqr(Vec3.atBottomCenterOf(pos))>.65){
                nav.stop();
                waitUntil=walker.tickCount+6+walker.getId()%5;
                return true;
            }
            lane.owner=walker.getId();
            lane.until=now+10;
            if(!door.isOpen(state)&&!state.getValue(DoorBlock.POWERED)){
                door.setOpen(walker,w,state,pos,true);
                lane.opened=true;
            }
            return false;
        }
        return false;
    }

    boolean avoid(Resident r,BlockPos pos){return r.tickCount<avoidUntil&&pos.equals(blocked);}

    // A changed goal gets a fresh route. When stalled, temporarily block the
    // congested intermediate node and let the pathfinder try another street.
    void navigate(ServerLevel w,Resident r,BlockPos target,double speed){
        var nav=r.getNavigation();
        var path=nav.getPath();
        int now=r.tickCount;
        if(waitUntil>now||now<retryAt)return;
        if(now>=checkAt){
            checkAt=now+45;
            if(previous!=null&&previous.equals(r.blockPosition())&&path!=null&&!path.isDone()){
                var next=path.getNextNodePos();
                if(!next.equals(target)&&!next.equals(previous)&&w.hasChunkAt(next)
                        &&!(w.getBlockState(next).getBlock() instanceof DoorBlock)){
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
    static boolean open(ServerLevel w,BlockPos pos,Resident who){
        if(!w.hasChunkAt(pos)||!w.getBlockState(pos.below()).isSolidRender()||!w.getFluidState(pos).isEmpty())return false;
        var space=new AABB(pos).deflate(.14,0,.14).expandTowards(0,.83,0);
        return w.noCollision(who,space)&&w.getEntities(who,space,e->e instanceof LivingEntity&&!e.isSpectator()).isEmpty();
    }
}
