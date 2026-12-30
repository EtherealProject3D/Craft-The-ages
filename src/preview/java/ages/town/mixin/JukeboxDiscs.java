package ages.town.mixin;

import ages.town.DiscSound;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleSoundInstance.class)
abstract class JukeboxDiscs {
    @Inject(method="forJukeboxSong",at=@At("HEAD"),cancellable=true)
    private static void playTavernDisc(SoundEvent event,Vec3 pos,CallbackInfoReturnable<SimpleSoundInstance> ci){
        var disc=DiscSound.forDisc(event,pos);
        if(disc!=null)ci.setReturnValue(disc);
    }
}
