package ages.town.mixin;

import ages.update.PackSelection;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class SharedPackOptions {
    @Inject(method="loadSelectedResourcePacks",at=@At("HEAD"))
    private void loadSharedPack(PackRepository packs,CallbackInfo ci){
        PackSelection.onLoad((Options)(Object)this,packs);
    }
}
