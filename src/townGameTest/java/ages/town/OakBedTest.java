package ages.town;

import ages.Ages;
import ages.Decor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class OakBedTest {
    private static final BlockPos FOOT=new BlockPos(3,1,3);

    private static ServerPlayer builder(GameTestHelper h){
        for(int x=1;x<=5;x++)for(int z=1;z<=5;z++)h.setBlock(new BlockPos(x,0,z),Blocks.OAK_PLANKS);
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.SURVIVAL);
        p.connection=new ServerGamePacketListenerImpl(h.getLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        return p;
    }

    private static boolean place(ServerPlayer p,BlockPos foot,Direction facing){
        p.snapTo(Vec3.atBottomCenterOf(foot.relative(facing.getOpposite())),facing.toYRot(),0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ages.item("oak_bed")));
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(foot),Direction.UP,foot.below(),false);
        return p.getMainHandItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,hit)).consumesAction();
    }

    @GameTest public void blockedHead(GameTestHelper h){
        var p=builder(h);
        var foot=h.absolutePos(FOOT);
        h.getLevel().setBlockAndUpdate(foot.east(),Blocks.STONE.defaultBlockState());
        h.assertTrue(!place(p,foot,Direction.EAST),"Blocked bed placement succeeded");
        h.assertTrue(h.getLevel().isEmptyBlock(foot)&&h.getLevel().getBlockState(foot.east()).is(Blocks.STONE),
            "Blocked placement changed the floor or obstruction");
        h.assertTrue(p.getMainHandItem().is(ItemTags.BEDS)&&p.getMainHandItem().getCount()==1,"Lost bed on failed placement");
        h.succeed();
    }

    @GameTest public void placementAndDrops(GameTestHelper h){
        var p=builder(h);
        var w=h.getLevel();
        var foot=h.absolutePos(FOOT);
        int drops=0;
        for(var facing:Direction.Plane.HORIZONTAL){
            var head=foot.relative(facing);
            h.assertTrue(place(p,foot,facing)&&p.getMainHandItem().isEmpty(),"Survival placement "+facing);
            for(var pos:new BlockPos[]{foot,head}){
                var state=w.getBlockState(pos);
                h.assertTrue(Decor.id(state).equals("oak_bed")&&state.is(BlockTags.BEDS)
                    &&state.getValue(AbstractBedBlock.FACING)==facing
                    &&state.getValue(AbstractBedBlock.PART)==(pos.equals(foot)?BedPart.FOOT:BedPart.HEAD),
                    "Wrong bed half at "+pos+" facing "+facing);
            }
            var target=drops%2==0?foot:head;
            h.assertTrue(p.gameMode.destroyBlock(target)&&w.isEmptyBlock(foot)&&w.isEmptyBlock(head),
                "Orphan after breaking "+target);
            h.assertItemEntityCountIs(Ages.item("oak_bed"),FOOT,2,++drops);
        }
        h.succeed();
    }

    private static void clock(GameTestHelper h,long ticks){
        h.setTime(ticks);
        h.getLevel().environmentAttributes().invalidateTickCache();
        h.getLevel().updateSkyBrightness();
    }

    @GameTest(skyAccess=true) public void sleepAndRespawn(GameTestHelper h){
        var p=builder(h);
        var w=h.getLevel();
        var foot=h.absolutePos(FOOT);
        var head=foot.north();
        h.assertTrue(place(p,foot,Direction.NORTH),"Bed placement");
        long previous=w.getDefaultClockTime();
        try{
            clock(h,18000);
            var hit=new BlockHitResult(Vec3.atCenterOf(foot),Direction.UP,foot,false);
            w.getBlockState(foot).useWithoutItem(w,p,hit);
            h.assertTrue(p.getSleepingPos().filter(head::equals).isPresent(),"Using the foot did not sleep at the head");
            h.assertTrue(w.getBlockState(head).getValue(AbstractBedBlock.OCCUPIED),"Pillow not occupied");
            h.assertTrue(p.getRespawnConfig()!=null&&p.getRespawnConfig().respawnData().pos().equals(head),
                "Respawn point not set to the pillow");
            p.stopSleepInBed(true,true);
            h.assertTrue(!w.getBlockState(head).getValue(AbstractBedBlock.OCCUPIED)&&!p.isSleeping(),"Bed stayed occupied");
            var spawn=p.findRespawnPositionAndUseSpawnBlock(false,TeleportTransition.DO_NOTHING);
            h.assertTrue(!spawn.missingRespawnBlock()&&spawn.position().distanceToSqr(Vec3.atCenterOf(head))<9,
                "No working respawn near the bed");
        }finally{
            clock(h,previous);
        }
        h.succeed();
    }
}
