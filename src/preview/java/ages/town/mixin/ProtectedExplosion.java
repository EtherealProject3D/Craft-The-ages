package ages.town.mixin;

import java.util.ArrayList;
import java.util.List;
import ages.town.Commerce;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerExplosion.class)
abstract class ProtectedExplosion {
    @Inject(method="calculateExplodedPositions",at=@At("RETURN"),cancellable=true)
    private void preserveTown(CallbackInfoReturnable<List<BlockPos>> result){
        var level=((ServerExplosion)(Object)this).level();
        var affected=new ArrayList<>(result.getReturnValue());
        if(affected.removeIf(pos->Commerce.blastProtected(level,pos)))result.setReturnValue(affected);
    }
}
