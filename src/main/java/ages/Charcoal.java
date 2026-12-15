package ages;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.*;

public final class Charcoal extends Block {
    final boolean burning;
    Charcoal(Properties props,boolean burning){super(props);this.burning=burning;}
    public static boolean sand(BlockState s){return s.is(Blocks.SAND)||s.is(Blocks.RED_SAND);}
    public static boolean enclosed(BlockGetter w,BlockPos pos) {
        for(Direction d:Direction.values()) if(!sand(w.getBlockState(pos.relative(d)))) return false;
        return true;
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
        return burning?Block.box(0,0,0,16,16,16):Block.box(1,0,1,15,8,15);
    }
    @Override protected void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moved){
        if(!burning || !(w instanceof ServerLevel server) || old.is(this)) return;
        // Minecraft deduplicates scheduled ticks by block and position. A previous
        // pit at this cell may still have a pending completion after being opened.
        var ticks=server.getBlockTicks();
        if(ticks.hasScheduledTick(p,this)||ticks.willTickThisTick(p,this))
            ticks.clearArea(new BoundingBox(p));
        server.scheduleTick(p,this,Ages.CONFIG.pitSeconds()*20);
    }
    @Override protected BlockState updateShape(BlockState s,LevelReader w,ScheduledTickAccess ticks,BlockPos p,
            Direction d,BlockPos other,BlockState neighbor,RandomSource rng){
        if(burning&&!enclosed(w,p)) return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,false);
        return s;
    }
    @Override protected void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource rng){
        if(burning&&enclosed(w,p)) w.setBlockAndUpdate(p,Ages.pile.defaultBlockState());
    }
    @Override public void animateTick(BlockState s,Level w,BlockPos p,RandomSource rng){
        if(burning) w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,p.getX()+.5,p.getY()+2.05,p.getZ()+.5,0,.08,0);
    }
}
