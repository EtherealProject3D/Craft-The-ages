package ages.town.mixin;

import ages.town.Dining;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Do not broadcast a meal through a wall, even to listeners outside a town's survey. */
@Mixin(ServerLevel.class)
abstract class DiningBroadcast {
    @Inject(method="playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",at=@At("HEAD"),cancellable=true)
    private void mealAt(Entity except,double x,double y,double z,Holder<SoundEvent> sound,SoundSource source,
                        float volume,float pitch,long seed,CallbackInfo ci){
        if(Dining.mealSound(sound.value().location())&&Dining.quietSource((ServerLevel)(Object)this,x,y,z))ci.cancel();
    }
    @Inject(method="playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",at=@At("HEAD"),cancellable=true)
    private void mealBy(Entity except,Entity who,Holder<SoundEvent> sound,SoundSource source,
                        float volume,float pitch,long seed,CallbackInfo ci){
        mealAt(except,who.getX(),who.getY(),who.getZ(),sound,source,volume,pitch,seed,ci);
    }
}
