package ages.town;

import ages.Ages;
import ages.BarCounter;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The visible fill level, survival drops and service stock all read the same state. */
public final class GlassCounterTest {
    private static final BlockPos COUNTER=new BlockPos(3,1,3);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static ServerPlayer player(GameTestHelper h,GameType mode){
        var p=(ServerPlayer)h.makeMockServerPlayer(mode);
        p.connection=new ServerGamePacketListenerImpl(h.getLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        return p;
    }
    private static void place(GameTestHelper h,ServerPlayer p,String id,Direction facing){
        var pos=h.absolutePos(COUNTER);
        h.setBlock(COUNTER.below(),Blocks.OAK_PLANKS);
        h.setBlock(COUNTER,Blocks.AIR);
        p.snapTo(Vec3.atBottomCenterOf(pos.relative(facing)),facing.getOpposite().toYRot(),0);
        p.setItemInHand(HAND,new ItemStack(Ages.item(id)));
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
        h.assertTrue(p.getMainHandItem().useOn(new UseOnContext(p,HAND,hit)).consumesAction()
            &&h.getLevel().getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING)==facing,
            "Placement or orientation failed for "+id+" facing "+facing);
    }
    @GameTest public void creativeShelvesAndCorner(GameTestHelper h){
        var w=h.getLevel();
        var p=player(h,GameType.CREATIVE);
        var pos=h.absolutePos(COUNTER);
        for(boolean glass:new boolean[]{true,false}){
            place(h,p,glass?"glass_counter":"bar_counter",Direction.SOUTH);
            h.assertTrue(BarCounter.count(w.getBlockState(pos),glass)==4,"Creative shelf is empty");
            h.assertTrue(!BarCounter.change(w,pos,-1,!glass),"Removed wrong vessel");
            h.assertTrue(BarCounter.change(w,pos,-2,glass),"Could not remove stock");
            p.setItemInHand(HAND,new ItemStack(Ages.item(glass?"empty_glass":"empty_tankard")));
            var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),HAND,hit);
            h.assertTrue(BarCounter.count(w.getBlockState(pos),glass)==3,"Creative stock must adjust one vessel at a time");
        }
        for(var side:Direction.Plane.HORIZONTAL){
            place(h,p,"bar_outside_corner",side);
            h.assertTrue(BarCounter.count(w.getBlockState(pos),true)<0&&BarCounter.count(w.getBlockState(pos))<0,
                "Solid corner was treated as storage");
        }
        h.succeed();
    }
    @GameTest public void glassStockAndDrops(GameTestHelper h){
        var w=h.getLevel();
        var p=player(h,GameType.SURVIVAL);
        var pos=h.absolutePos(COUNTER);
        var glass=Ages.item("empty_glass");
        var mug=Ages.item("empty_tankard");
        place(h,p,"glass_counter",Direction.SOUTH);
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);
        p.setItemInHand(HAND,new ItemStack(mug));
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),HAND,hit);
        h.assertTrue(p.getMainHandItem().is(mug)&&BarCounter.count(w.getBlockState(pos),true)==0
            &&BarCounter.count(w.getBlockState(pos))<0,"Survival shelf started full or took a tankard");
        p.setItemInHand(HAND,new ItemStack(glass,4));
        for(int i=1;i<=4;i++){
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),HAND,hit);
            h.assertTrue(BarCounter.count(w.getBlockState(pos),true)==i&&p.getMainHandItem().getCount()==4-i,
                "Stored stock differs from the inventory at "+i);
        }
        p.setShiftKeyDown(true);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),HAND,hit);
        h.assertTrue(BarCounter.count(w.getBlockState(pos),true)==3&&p.getInventory().countItem(glass)==1,
            "Sneak-use failed to retrieve one glass");
        h.assertTrue(p.gameMode.destroyBlock(pos),"Could not break shelf");
        h.assertItemEntityCountIs(Ages.item("glass_counter"),COUNTER,1,1);
        h.assertItemEntityCountIs(glass,COUNTER,1,3);
        h.assertItemEntityNotPresent(mug,COUNTER,1);
        h.succeed();
    }
}
