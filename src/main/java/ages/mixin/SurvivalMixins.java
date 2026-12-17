package ages.mixin;
import ages.*;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.util.*;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Block.class)
abstract class GatherMixin {
    @Inject(method="playerDestroy",at=@At("HEAD"),cancellable=true)
    private void gather(ServerLevel w,ServerPlayer player,BlockPos pos,BlockState s,BlockEntity be,ItemStack hand,CallbackInfo ci){
        if(s.is(BlockTags.BASE_STONE_OVERWORLD)&&hand.is(Ages.item("bronze_pickaxe"))){
            Block.popResource(w,pos,new ItemStack(Ages.item("loose_stone"),1+w.getRandom().nextInt(3)));
            ci.cancel();
        } else if(s.is(Blocks.GRAVEL)&&hand.is(Items.STICK)){
            Block.popResource(w,pos,new ItemStack(Ages.item("loose_stone"),1+w.getRandom().nextInt(3)));
            ci.cancel();
        } else if(s.is(Blocks.GRAVEL)&&(hand.is(Items.STONE_SHOVEL)||hand.is(Ages.item("stone_shovel"))||hand.is(Ages.item("cobblestone_shovel")))){
            Block.popResource(w,pos,switch(w.getRandom().nextInt(4)){
                case 0 -> new ItemStack(Items.FLINT);
                case 1 -> new ItemStack(Items.GRAVEL);
                default -> new ItemStack(Ages.item("loose_stone"),1+w.getRandom().nextInt(3));
            });
            ci.cancel();
        } else if(s.is(BlockTags.LEAVES)&&(hand.isEmpty()&&w.getRandom().nextInt(4)==0
                ||Camping.flint(hand)&&w.getRandom().nextInt(4)<3)){
            Block.popResource(w,pos,new ItemStack(Items.STICK));
        }
    }
}

@Mixin(LivingEntity.class)
abstract class CarcassMixin {
    @Inject(method="dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V",at=@At("HEAD"),cancellable=true)
    private void replaceMeat(ServerLevel w,DamageSource source,boolean killedByPlayer,CallbackInfo ci){
        LivingEntity animal=(LivingEntity)(Object)this;
        EntityType<?> type=animal.getType();
        String name=type==EntityTypes.COW?"cow":type==EntityTypes.PIG?"pig":type==EntityTypes.SHEEP?"sheep":
            type==EntityTypes.CHICKEN?"chicken":type==EntityTypes.RABBIT?"rabbit":animal instanceof Ages.GameAnimal game?game.species():null;
        if(name==null||animal.isBaby()) return;
        ItemStack tool=source.getWeaponItem();
        boolean full=tool!=null&&(tool.is(ItemTags.SPEARS)||tool.is(ItemTags.SWORDS)||tool.is(ItemTags.AXES))
            &&!tool.is(Ages.item("stone_club"))&&!tool.is(Ages.item("cobblestone_club"))&&!Camping.basic(tool);
        animal.spawnAtLocation(w,Ages.item((full?"":"damaged_")+name+"_carcass"));
        ci.cancel();
    }
}

@Mixin(CampfireBlock.class)
abstract class FireMixin {
    @Inject(method="getStateForPlacement",at=@At("RETURN"),cancellable=true)
    private void unlit(BlockPlaceContext ctx,CallbackInfoReturnable<BlockState> cir){
        var state=cir.getReturnValue();
        if(state!=null&&state.is(Blocks.CAMPFIRE)) cir.setReturnValue(state.setValue(CampfireBlock.LIT,false));
    }
    @Inject(method="updateShape",at=@At("RETURN"),cancellable=true)
    private void cover(BlockState s,LevelReader w,ScheduledTickAccess ticks,BlockPos pos,Direction dir,
            BlockPos other,BlockState neighbor,RandomSource rng,CallbackInfoReturnable<BlockState> cir){
        if(dir==Direction.UP&&s.is(Blocks.CAMPFIRE)&&s.getValue(CampfireBlock.LIT)&&Charcoal.enclosed(w,pos))
            cir.setReturnValue(Ages.pit.defaultBlockState());
    }
}

@Mixin(StrawBedBlock.class)
abstract class StrawBedMixin {
    @Inject(method="destroyOnLeave",at=@At("HEAD"),cancellable=true)
    private void keepBed(Level level,BlockPos pos,CallbackInfo ci){ci.cancel();}
}

@Mixin(ServerPlayer.class)
abstract class BedMixin {
    @Inject(method="startSleepInBed",at=@At("HEAD"),cancellable=true)
    private void shelter(AbstractBedBlock bed,BlockState state,BedRule rule,BlockPos pos,
            CallbackInfoReturnable<Either<Player.BedSleepingProblem,Unit>> cir){
        if(bed==Blocks.STRAW_BED&&Ages.CONFIG.shelter()&&!Camping.comfortable(((ServerPlayer)(Object)this).level(),pos))
            cir.setReturnValue(Either.left(new Player.BedSleepingProblem(Component.translatable("message.crafttheages.shelter"))));
    }
}

@Mixin(NaturalSpawner.class)
abstract class SpawnMixin {
    @Inject(method="spawnCategoryForChunk",at=@At("HEAD"),cancellable=true)
    private static void quieter(MobCategory category,ServerLevel level,LevelChunk chunk,
            NaturalSpawner.SpawnPredicate predicate,NaturalSpawner.AfterSpawnCallback after,CallbackInfo ci){
        if(category==MobCategory.MONSTER&&level.dimension()==Level.OVERWORLD
            &&level.getRandom().nextInt(100)>=Ages.monsterRate.applyAsInt(level)) ci.cancel();
    }
}
