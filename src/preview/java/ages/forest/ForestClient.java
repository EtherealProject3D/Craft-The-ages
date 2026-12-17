package ages.forest;

import java.util.List;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.world.level.block.Blocks;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;

public final class ForestClient {
    public static void register(){
        Forest.TINTS.forEach((block,source)->BlockColorRegistry.register(List.of(
            source==Blocks.BIRCH_LEAVES?BlockTintSources.constant(0xff80a755):
            source==Blocks.SPRUCE_LEAVES?BlockTintSources.constant(0xff619961):
            BlockTintSources.foliage()),block));
    }
    private ForestClient(){}
}
