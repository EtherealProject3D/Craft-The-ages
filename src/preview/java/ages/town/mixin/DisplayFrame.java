package ages.town.mixin;

import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemFrame.class)
public interface DisplayFrame {
    @Accessor("fixed") void crafttheages$setFixed(boolean fixed);
}
