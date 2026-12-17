package ages.town.mixin;

import ages.town.Commerce;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Check the actual destination, even when clicking a replaceable block or from outside town.
@Mixin(BlockItem.class)
abstract class ProtectedPlacement {
    @Inject(method="canPlace",at=@At("HEAD"),cancellable=true)
    private void check(BlockPlaceContext c,BlockState state,CallbackInfoReturnable<Boolean> result){
        if(!(c.getPlayer() instanceof ServerPlayer p))return;
        var pos=c.getClickedPos();
        if(Commerce.denied(p,pos)||state.getBlock() instanceof AbstractBedBlock
                &&Commerce.denied(p,pos.relative(state.getValue(AbstractBedBlock.FACING)))
                ||c.getItemInHand().getItem() instanceof DoubleHighBlockItem&&Commerce.denied(p,pos.above()))
            result.setReturnValue(false);
    }
}

@Mixin(BucketItem.class)
abstract class ProtectedBucket {
    @Inject(method="emptyContents",at=@At("HEAD"),cancellable=true)
    private void check(LivingEntity user,Level level,BlockPos pos,BlockHitResult hit,CallbackInfoReturnable<Boolean> result){
        if(user instanceof ServerPlayer p&&Commerce.denied(p,pos))result.setReturnValue(false);
    }
}
