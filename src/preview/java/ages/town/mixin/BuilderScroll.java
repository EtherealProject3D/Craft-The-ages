package ages.town.mixin;

import ages.town.BuilderBar;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

/** Keep vanilla direction, fractional wheel handling, screen scrolling and spectator controls. */
@Mixin(MouseHandler.class)
abstract class BuilderScroll {
    @ModifyExpressionValue(method="onScroll",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
    private int crafttheages$builderWheel(int slot){
        return BuilderBar.enabled()?BuilderBar.scroll(slot):slot;
    }
}
