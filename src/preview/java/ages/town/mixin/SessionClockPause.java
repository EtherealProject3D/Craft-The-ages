package ages.town.mixin;

import ages.Ages;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Apply the session pause to ticking and time packets. Leave the saved vanilla pause
 * flag alone so quitting during a match never freezes the next session. */
@Mixin(ServerClockManager.ServerClockInstance.class)
abstract class SessionClockPause implements Ages.SessionClock {
    @Unique private boolean crafttheages$held;

    @Override public boolean crafttheages$setHeld(boolean held){
        if(crafttheages$held==held)return false;
        crafttheages$held=held;
        return true;
    }

    @ModifyExpressionValue(method={"tick","packNetworkState","isPaused"},require=3,
        at=@At(value="FIELD",target="Lnet/minecraft/world/clock/ServerClockManager$ServerClockInstance;paused:Z"))
    private boolean crafttheages$effectivePause(boolean paused){
        return paused||crafttheages$held;
    }
}
