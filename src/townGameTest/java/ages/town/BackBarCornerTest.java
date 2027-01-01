package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.Decor;
import ages.ServingTray;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BackBarCornerTest {
    private static void place(GameTestHelper h,ServerPlayer p,BlockPos pos,String id){
        var hand=InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,new ItemStack(Ages.item(id)));
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
        h.assertTrue(p.getMainHandItem().useOn(new UseOnContext(p,hand,hit)).consumesAction(),"Could not place "+id);
    }

    @GameTest(padding=24) public void insideCorner(GameTestHelper h){
        var w=h.getLevel();
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.CREATIVE);
        p.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        var base=h.absolutePos(BlockPos.ZERO).above(21);
        var lot=new Plan.Lot(0,20,0,1,5,8,base.getY()-1,0,3,0);
        var town=new Town(new Plan(lot,1,Plan.CURRENT),base.getX(),base.getZ()-24);
        for(int u=-4;u<=4;u++)for(int v=1;v<=7;v++)
            w.setBlockAndUpdate(town.at(lot,u,0,v),Blocks.OAK_PLANKS.defaultBlockState());
        for(var front:Direction.Plane.HORIZONTAL){
            var side=front.getCounterClockWise();
            var a=base.relative(front);
            var b=base.relative(side);
            var stand=a.relative(side);
            for(var dir:Direction.Plane.HORIZONTAL)w.setBlockAndUpdate(base.relative(dir),Blocks.STONE.defaultBlockState());
            w.setBlockAndUpdate(a,Decor.state("back_glass_counter",side));
            w.setBlockAndUpdate(b,Decor.state("bar_basin",front));
            // Look the wrong way. The fitted ends should choose the rotation.
            p.snapTo(Vec3.atBottomCenterOf(stand),front.toYRot(),0);
            place(h,p,base,"back_bar_corner");
            var state=w.getBlockState(base);
            h.assertTrue(state==Decor.state("back_bar_corner",front)&&ServingTray.counter(state)
                &&BarCounter.vessel(state)==null,"Wrong corner or phantom cups at "+front);
            var top=base.above();
            var layout=new BarLayout(w,town,lot);
            place(h,p,top,"serving_tray");
            h.assertTrue(top.equals(layout.station())&&stand.equals(layout.approach(top))
                &&base.equals(layout.cabinet(base)),"No working corner at "+front);
            w.setBlockAndUpdate(top,Decor.state("wine_cask",front));
            h.assertTrue(top.equals(layout.tap("wine")),"Corner tap unreachable at "+front);
            w.setBlockAndUpdate(a.above(),Blocks.STONE.defaultBlockState());
            w.setBlockAndUpdate(b.above(),Blocks.STONE.defaultBlockState());
            h.assertTrue(layout.tap("wine")==null,"Reached a cask through solid walls");
            for(var pos:new BlockPos[]{a.above(),b.above(),top,base})w.removeBlock(pos,false);
        }
        h.succeed();
    }
}
