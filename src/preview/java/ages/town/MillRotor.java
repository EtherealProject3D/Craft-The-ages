package ages.town;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.*;

// One static anchor per mill. Rotation is entirely client-side, so no moving
// collision blocks, block updates or per-frame packets are required.
final class MillRotor extends Entity {
    static final Identifier ID=Identifier.parse("crafttheages:mill_rotor");
    static final EntityType<MillRotor> TYPE=EntityType.Builder.of(MillRotor::new,MobCategory.MISC)
        .sized(.5f,.5f).clientTrackingRange(10).noSummon().noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,ID));
    static final EntityDataAccessor<Boolean> WATER=SynchedEntityData.defineId(MillRotor.class,EntityDataSerializers.BOOLEAN);
    static void register(){Registry.register(BuiltInRegistries.ENTITY_TYPE,ID,TYPE);}
    MillRotor(EntityType<? extends MillRotor> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(WATER,false);}
    @Override protected void readAdditionalSaveData(ValueInput in){getEntityData().set(WATER,in.getBooleanOr("Water",false));}
    @Override protected void addAdditionalSaveData(ValueOutput out){out.putBoolean("Water",getEntityData().get(WATER));}
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float damage){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<160*160;}
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide()&&tickCount%40==0&&!level().getBlockState(blockPosition()).is(Blocks.CHISELED_STONE_BRICKS))discard();
    }
}
