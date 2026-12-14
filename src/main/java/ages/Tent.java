package ages;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

// Each panel remembers its offset. Adjacent tents can never dismantle one another.
final class Tent extends Block {
    static final List<BlockPos> PANELS=new ArrayList<>();
    static final IntegerProperty PART;
    static {
        for(int z=0;z<7;z++) for(int x=-2;x<=2;x++){
            if(z==3&&x==0) continue; // Smoke opening above the center hearth space.
            int top=3-Math.abs(x);
            for(int y=0;y<=top;y++)
                if(y==top||Math.abs(x)==2||z==6||(z==0&&x!=0))
                    PANELS.add(new BlockPos(x,y,z));
        }
        PART=IntegerProperty.create("panel",0,PANELS.size()*4-1);
    }
    Tent(Properties props){super(props);}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(PART);}
    static BlockPos offset(BlockPos delta,int rotation){
        return delta.rotate(net.minecraft.world.level.block.Rotation.values()[rotation]);
    }
    static boolean place(ServerLevel w,Player player,BlockPos origin) {
        int rot=player.getDirection().get2DDataValue();
        if(!player.mayBuild()) return false;
        for(int z=0;z<7;z++) for(int x=-2;x<=2;x++){
            BlockPos p=origin.offset(offset(new BlockPos(x,0,z),rot));
            if(!w.hasChunkAt(p)||!w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)) return false;
            for(int y=0;y<=3;y++){
                BlockPos cell=p.above(y);
                if(!w.isInWorldBounds(cell)||!w.getWorldBorder().isWithinBounds(cell)||!w.mayInteract(player,cell)
                    ||!w.getBlockState(cell).isAir()) return false;
            }
        }
        for(BlockPos panel:PANELS) {
            var cell=origin.offset(offset(panel,rot));
            if(!w.isUnobstructed(Ages.tent.defaultBlockState(),cell,net.minecraft.world.phys.shapes.CollisionContext.empty())) return false;
        }
        for(int i=0;i<PANELS.size();i++)
            w.setBlockAndUpdate(origin.offset(offset(PANELS.get(i),rot)),Ages.tent.defaultBlockState().setValue(PART,rot*PANELS.size()+i));
        return true;
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState s,ServerLevel w,BlockPos pos,boolean moved){
        if(w.getBlockState(pos).is(this)) return;
        int part=s.getValue(PART), rot=part/PANELS.size();
        BlockPos origin=pos.subtract(offset(PANELS.get(part%PANELS.size()),rot));
        // Suppress recursive removal callbacks on sibling panels.
        for(int i=0;i<PANELS.size();i++){
            BlockPos p=origin.offset(offset(PANELS.get(i),rot));
            BlockState other=w.getBlockState(p);
            if(other.is(this)&&other.getValue(PART)==rot*PANELS.size()+i)
                w.setBlock(p,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL|Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
        }
    }
    @Override public void playerDestroy(ServerLevel w,net.minecraft.server.level.ServerPlayer player,BlockPos pos,
            BlockState state,net.minecraft.world.level.block.entity.BlockEntity be,ItemStack stack){
        popResource(w,pos,new ItemStack(Ages.item("hide_tent")));
    }
}
