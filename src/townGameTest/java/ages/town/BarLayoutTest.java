package ages.town;

import ages.*;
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
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BarLayoutTest {
    private static void placeTray(GameTestHelper h,BlockPos base,boolean sneak){
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.CREATIVE);
        p.connection=new ServerGamePacketListenerImpl(h.getLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        var hand=InteractionHand.MAIN_HAND;
        p.snapTo(Vec3.atBottomCenterOf(base.south()),180,0);
        p.setShiftKeyDown(sneak);
        p.setItemInHand(hand,new ItemStack(Ages.item("serving_tray")));
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(base.above()),Direction.UP,base,false);
        h.assertTrue(p.getMainHandItem().useOn(new UseOnContext(p,hand,hit)).consumesAction(),"Tray placement refused");
    }
    @GameTest(padding=24) public void backBarCabinet(GameTestHelper h){
        var w=h.getLevel();
        var origin=h.absolutePos(BlockPos.ZERO).above(21);
        var lot=new Plan.Lot(0,20,0,1,5,8,origin.getY(),0,3,0);
        var t=new Town(new Plan(lot,1,Plan.CURRENT),origin.getX(),origin.getZ()-20);
        for(int u=0;u<=4;u++)for(int v=1;v<=4;v++)
            w.setBlockAndUpdate(t.at(lot,u,0,v),Blocks.OAK_PLANKS.defaultBlockState());
        var base=t.at(lot,3,1,3);
        w.setBlockAndUpdate(base,Decor.state("back_bar_cabinet",Direction.WEST));
        var layout=new BarLayout(w,t,lot);
        h.assertTrue(BarCounter.vessel(w.getBlockState(base))==null&&layout.basin(base)==null,
            "Dry cabinet supplied cups or acted as a sink");
        var top=base.above();
        w.setBlockAndUpdate(top,Decor.state("wine_cask",Direction.WEST));
        h.assertTrue(top.equals(layout.tap("wine"))&&base.west().equals(layout.approach(top)),
            "Staff could not reach the cask from the cabinet doors");
        w.removeBlock(top,false);
        placeTray(h,base,false);
        h.assertTrue(top.equals(layout.station()),"Tray on cabinet did not become a serving station");
        h.succeed();
    }
    @GameTest(padding=24) public void relocatedStations(GameTestHelper h){
        var w=h.getLevel();
        var center=w.getChunkAt(h.absolutePos(BlockPos.ZERO)).getPos().getMiddleBlockPosition(h.absolutePos(BlockPos.ZERO).getY()+21);
        var lot=new Plan.Lot(0,20,0,1,5,8,center.getY(),0,3,0);
        var t=new Town(new Plan(lot,1,Plan.CURRENT),center.getX(),center.getZ()-24);
        for(int u=-4;u<=4;u++)for(int v=1;v<=7;v++)
            w.setBlockAndUpdate(t.at(lot,u,0,v),Blocks.OAK_PLANKS.defaultBlockState());
        var original=Taproom.trayStation(t,lot);
        var moved=t.at(lot,-3,2,5);
        var decor=t.at(lot,-1,2,4);
        w.setBlockAndUpdate(original.below(),Decor.state("bar_counter",Direction.WEST));
        w.setBlockAndUpdate(moved.below(),Decor.state("glass_counter",Direction.EAST));
        w.setBlockAndUpdate(decor.below(),Blocks.SPRUCE_PLANKS.defaultBlockState());
        placeTray(h,decor.below(),false);
        new BarService(w,t,lot);
        h.assertTrue(BarLayout.station(w,t,lot)==null&&w.isEmptyBlock(original),"Regenerated old tray or borrowed decoration");
        placeTray(h,moved.below(),false);
        var layout=new BarLayout(w,t,lot);
        h.assertTrue(moved.equals(layout.station()),"Did not find the tray placed on the glass shelf");
        // The east-facing foot rail faces guests. Staff pick up on the open shelf side.
        h.assertTrue(new BarService(w,t,lot).pickup().equals(moved.below().west()),
            "Tray pickup should be behind the foot rail");
        w.removeBlock(moved,false);
        w.removeBlock(decor,false);
        placeTray(h,decor.below(),true);
        h.assertTrue(decor.equals(BarLayout.station(w,t,lot)),"Shift placement on a custom counter");
        var here=t.at(lot,-3,1,2);
        var other=t.at(lot,0,1,8);
        w.setBlockAndUpdate(other,Decor.state("mead_cask",Direction.NORTH));
        h.assertTrue(layout.tap("mead")==null,"Borrowed a tap from outside");
        for(var drink:Beverages.ALCOHOL){
            w.setBlockAndUpdate(here,Decor.state(Beverages.cask(drink),Direction.EAST));
            h.assertTrue(here.equals(BarLayout.tap(w,t,lot,drink)),"Missing relocated "+drink);
        }
        for(var drink:Beverages.GLASSES){
            w.setBlockAndUpdate(here,Decor.state(Beverages.cask(drink),Direction.EAST));
            h.assertTrue(here.equals(BarLayout.tap(w,t,lot,drink)),"Missing "+drink+" cask");
            w.setBlockAndUpdate(here,Blocks.SPRUCE_PLANKS.defaultBlockState());
            w.setBlockAndUpdate(here.above(),Decor.state(Beverages.dispenser(drink),Direction.EAST));
            h.assertTrue(here.above().equals(BarLayout.tap(w,t,lot,drink)),"Missing "+drink+" dispenser");
        }
        for(int v=1;v<8;v++)w.setBlockAndUpdate(t.at(lot,-2,1,v),Blocks.STONE.defaultBlockState());
        h.assertTrue(BarLayout.tap(w,t,lot,"lemonade")==null,"Routed to a sealed room");
        w.setBlockAndUpdate(t.at(lot,-2,1,6),Blocks.AIR.defaultBlockState());
        var path=new BarLayout(w,t,lot);
        h.assertTrue(path.approach(path.tap("lemonade"))!=null,"Failed to detect a new aisle");
        var shelf=moved.below();
        BarCounter.change(w,shelf,-1,true);
        BarCounter.change(w,original.below(),-1,false);
        h.assertTrue(BarService.leavePlate(w,shelf,shelf.south(),shelf.north()),"Could not leave an empty plate");
        var dishes=w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(moved).inflate(.6),
            d->d.getItemStack().is(Ages.item("empty_plate")));
        h.assertTrue(dishes.size()==1,"No plate display");
        var service=new BarService(w,t,lot);
        service.startCleanup(dishes.getFirst(),shelf.north(),true);
        service.finish();
        h.assertTrue(dishes.getFirst().isAlive()&&BarService.dirty(w,shelf.south()),
            "Interrupted cleanup lost a waiting plate");
        dishes.getFirst().discard();
        h.assertTrue(BarCounter.count(w.getBlockState(shelf),true)==3&&BarCounter.count(w.getBlockState(original.below()))==3,
            "Plate cleanup added a glass or tankard");
        h.succeed();
    }
}
