package ages.forest;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;

/** A short-lived visual. The server has already reserved every landed section.
 * Send just the pieces still on the tree, never a world seed or a per-frame position. */
final class FallingTree extends Entity {
    static final int DURATION=28;
    private static final Identifier ID=Identifier.parse("crafttheages:falling_tree");
    static final EntityType<FallingTree> TYPE=EntityType.Builder.of(FallingTree::new,MobCategory.MISC)
        .sized(.25f,.25f).clientTrackingRange(8).noSummon().noSave().noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,ID));
    static final EntityDataAccessor<Direction> DIR=SynchedEntityData.defineId(FallingTree.class,EntityDataSerializers.DIRECTION);
    static final EntityDataAccessor<Float> TILT=SynchedEntityData.defineId(FallingTree.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<String> PIECES=SynchedEntityData.defineId(FallingTree.class,EntityDataSerializers.STRING);
    static void register(){Registry.register(BuiltInRegistries.ENTITY_TYPE,ID,TYPE);}
    FallingTree(EntityType<? extends FallingTree> type,Level level){
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
    }
    static void start(ServerLevel w,BlockPos root,Map<BlockPos,BlockState> blocks,Direction dir,double slope){
        var tree=new FallingTree(TYPE,w);
        tree.snapTo(root.getX()+.5,root.getY()+.5,root.getZ()+.5);
        var pieces=new StringBuilder();
        blocks.forEach((pos,s)->{
            if(!pos.equals(root))pieces.append(pos.getX()-root.getX()).append(',')
                .append(pos.getY()-root.getY()).append(',').append(pos.getZ()-root.getZ()).append(',')
                .append(Block.getId(s)).append(';');
        });
        tree.entityData.set(DIR,dir);
        tree.entityData.set(TILT,(float)(Math.PI/2-Math.atan(slope)));
        tree.entityData.set(PIECES,pieces.toString());
        w.addFreshEntity(tree);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        builder.define(DIR,Direction.NORTH).define(TILT,0f).define(PIECES,"");
    }
    @Override protected void readAdditionalSaveData(ValueInput in){}
    @Override protected void addAdditionalSaveData(ValueOutput out){}
    @Override public boolean hurtServer(ServerLevel level,DamageSource source,float damage){return false;}
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide()&&tickCount>=DURATION)discard();
    }
}
