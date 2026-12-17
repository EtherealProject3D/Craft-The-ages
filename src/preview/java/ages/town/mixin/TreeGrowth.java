package ages.town.mixin;

import ages.forest.Forest;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(SaplingBlock.class)
abstract class TreeGrowth {
    @Inject(method="advanceTree",at=@At("HEAD"),cancellable=true)
    private void grow(ServerLevel level,BlockPos root,BlockState state,RandomSource random,CallbackInfo ci){
        if(Forest.sapling(level,root,state))ci.cancel();
    }
}

@Mixin(TreeFeature.class)
abstract class WildTrees {
    @Inject(method="place",at=@At("HEAD"),cancellable=true)
    private void tree(WorldGenLevel level,ChunkGenerator generator,RandomSource random,BlockPos root,
                      CallbackInfoReturnable<Boolean> ci){
        if(!(level instanceof WorldGenRegion))return;
        var feature=(TreeFeature)(Object)this;
        if(feature.rootPlacer().isPresent())return;
        var log=feature.trunkProvider().value().getState(level,RandomSource.create(root.asLong()),root);
        if(!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(log.getBlock()).getNamespace().equals("minecraft"))return;
        var species=Forest.species(log.getBlock());
        if(species==ages.forest.TreeForm.Species.OAK){
            var leaves=feature.foliageProvider().value().getState(level,RandomSource.create(root.asLong()),root);
            if(!leaves.is(net.minecraft.world.level.block.Blocks.OAK_LEAVES))return;
        }
        if(species!=null)ci.setReturnValue(Forest.wild(level,root,species,random,feature));
    }
}

@Pseudo
@Mixin(targets="raccoonman.reterraforged.world.worldgen.feature.template.TemplateFeature",remap=false)
abstract class TemplateTrees {
    @Inject(method="place(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z",
        at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tree(WorldGenLevel level,ChunkGenerator generator,RandomSource random,BlockPos root,
                      CallbackInfoReturnable<Boolean> ci){
        if(!(level instanceof WorldGenRegion))return;
        var species=ages.forest.Templates.species(this);
        if(species!=null)ci.setReturnValue(Forest.wild(level,root,species,random,null));
    }
}
