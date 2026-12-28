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
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide()&&!isVehicle())discard();
    }
}
