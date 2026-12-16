package ages.town.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
abstract class SurfaceSpawns {
    @Inject(method="isValidPositionForMob",at=@At("HEAD"),cancellable=true)
    private static void quietSkies(ServerLevel w,Mob mob,double distance,CallbackInfoReturnable<Boolean> result){
        if(w.dimension()==Level.OVERWORLD&&mob.getType().getCategory()==MobCategory.MONSTER
            &&BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")
            &&w.canSeeSky(mob.blockPosition())&&w.getRandom().nextInt(4)!=0)result.setReturnValue(false);
    }
}
