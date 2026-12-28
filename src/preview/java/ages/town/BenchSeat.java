package ages.town;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;

// Save the mount with its passenger so unloading a seated resident cannot erase them.
// Used by stairs, street benches and stools. Macaw's chairs supply their own mount.
final class BenchSeat extends Entity {
    BenchSeat(EntityType<? extends BenchSeat> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
    @Override protected void readAdditionalSaveData(ValueInput in){}
    @Override protected void addAdditionalSaveData(ValueOutput out){}
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float damage){return false;}
    @Override protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(Entity rider,EntityDimensions dim,float scale){
        var at=super.getPassengerAttachmentPoint(rider,dim,scale);
        return rider instanceof net.minecraft.world.entity.player.Player?
            at.add(0,rider.getVehicleAttachmentPoint(this).y-.84,0):at;
    }
    @Override public net.minecraft.world.phys.Vec3 getDismountLocationForPassenger(LivingEntity rider){
        var front=net.minecraft.core.Direction.fromYRot(getYRot());
        for(var dir:java.util.List.of(front,front.getClockWise(),front.getCounterClockWise(),front.getOpposite())){
            var pos=blockPosition().relative(dir);
            var safe=net.minecraft.world.entity.vehicle.DismountHelper.findSafeDismountLocation(rider.getType(),level(),pos,true);
            if(safe!=null&&safe.y<=pos.getY()+.15&&level().noCollision(rider,rider.getDimensions(Pose.STANDING).makeBoundingBox(safe)))return safe;
        }
        return super.getDismountLocationForPassenger(rider);
    }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel w){
            if(isVehicle()&&tickCount%5==0&&(!Seat.intact(w,blockPosition())||
                entityTags().contains("crafttheages_furniture")&&!Seat.customSeat(w.getBlockState(blockPosition()))))ejectPassengers();
            if(!isVehicle())discard();
        }
    }
}
