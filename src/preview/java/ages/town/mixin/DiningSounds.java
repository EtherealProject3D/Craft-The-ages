package ages.town.mixin;

import ages.town.Dining;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Resolve at playback, including locally predicted food use and distant multiplayer sounds.
@Mixin(SoundEngine.class)
abstract class DiningSounds {
    @Inject(method="play",at=@At("HEAD"),cancellable=true)
    private void quietDining(SoundInstance sound,CallbackInfoReturnable<SoundEngine.PlayResult> ci){
        if(Dining.mealSound(sound.getIdentifier())&&Dining.muted(Minecraft.getInstance().player,sound.getX(),sound.getY(),sound.getZ()))
            ci.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
    }
}
