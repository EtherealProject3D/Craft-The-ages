package ages.forest;

import java.util.List;
import ages.town.Frontier;
import net.minecraft.client.color.block.*;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;

public final class ForestClient {
    private static volatile int season=-1;
    private record Deciduous(BlockTintSource base,boolean birch) implements BlockTintSource {
        public int color(BlockState state){return base.color(state);}
        public int colorInWorld(BlockState state,BlockAndTintGetter level,BlockPos pos){
            return switch(season){
                case 2->birch?0xffe3b944:0xffcb7535;
                case 3->birch?0xffaeaa89:0xff969776;
                default->base.colorInWorld(state,level,pos);
            };
        }
    }
    public static void register(){
        Forest.TINTS.forEach((block,source)->{
            boolean birch=source==Blocks.BIRCH_LEAVES;
            BlockTintSource tint=source==Blocks.SPRUCE_LEAVES?BlockTintSources.constant(0xff619961):
                new Deciduous(birch?BlockTintSources.constant(0xff80a755):BlockTintSources.foliage(),birch);
            BlockColorRegistry.register(List.of(tint),block);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.level==null||mc.player==null){season=-1;return;}
            int next=mc.player.getAttachedOrElse(Frontier.SEASON,-1);
            if(next<2)next=-1;
            if(next==season)return;
            season=next;
            mc.levelRenderer.invalidateCompiledGeometry(mc.level,mc.options,mc.gameRenderer.mainCamera(),mc.getBlockColors());
        });
    }
    private ForestClient(){}
}
