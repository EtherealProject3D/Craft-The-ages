package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.Beverages;
import ages.Decor;
import ages.ServingTray;
import ages.Vessel;
import java.util.Arrays;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BarCounterTest {
    private static final BlockPos COUNTER=new BlockPos(3,1,3);

    @GameTest public void stockAndDrops(GameTestHelper h){
        var w=h.getLevel();
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.SURVIVAL);
        p.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        var pos=h.absolutePos(COUNTER);
        var hand=InteractionHand.MAIN_HAND;
        var mug=Ages.item("empty_tankard");
        var counter=Ages.item("bar_counter");
        h.setBlock(COUNTER.below(),Blocks.OAK_PLANKS);
        p.snapTo(Vec3.atBottomCenterOf(pos.south()),Direction.NORTH.toYRot(),0);
        p.setItemInHand(hand,new ItemStack(counter));
        var floorHit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
        h.assertTrue(p.getMainHandItem().useOn(new UseOnContext(p,hand,floorHit)).consumesAction()
            &&p.getMainHandItem().isEmpty()&&BarCounter.count(w.getBlockState(pos))==0,"Placed counter created mugs");
        h.assertTrue(!BarCounter.change(w,pos,-1)&&!BarCounter.change(w,pos.below(),1),"Invalid stock accepted");
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);
        p.setItemInHand(hand,new ItemStack(mug,4));
        for(int stock=1;stock<=4;stock++){
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),hand,hit);
            h.assertTrue(BarCounter.count(w.getBlockState(pos))==stock&&p.getMainHandItem().getCount()==4-stock,
                "Counter and hand disagreed after mug "+stock);
        }
        h.assertTrue(!BarCounter.change(w,pos,1),"Overfilled counter");
        p.setShiftKeyDown(true);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),hand,hit);
        h.assertTrue(BarCounter.count(w.getBlockState(pos))==3&&p.getInventory().countItem(mug)==1,
            "Shift-use did not retrieve one mug");
        h.assertItemEntityNotPresent(mug,COUNTER,1);
        h.assertTrue(p.gameMode.destroyBlock(pos),"Could not break stocked counter");
        h.assertItemEntityCountIs(counter,COUNTER,1,1);
        h.assertItemEntityCountIs(mug,COUNTER,1,3);
        h.succeed();
    }

    @GameTest public void gobletStockAndDrops(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(COUNTER);
        var hand=InteractionHand.MAIN_HAND;
        var goblet=Ages.item("empty_goblet");
        var counter=Ages.item("goblet_counter");
        h.setBlock(COUNTER.below(),Blocks.OAK_PLANKS);
        var floorHit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
        // GameTest's mock player reports the mode supplied at construction.
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.SURVIVAL);
        for(var user:new ServerPlayer[]{(ServerPlayer)h.makeMockServerPlayer(GameType.CREATIVE),p}){
            h.setBlock(COUNTER,Blocks.AIR);
            user.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
                user,CommonListenerCookie.createInitial(user.getGameProfile(),false));
            user.snapTo(Vec3.atBottomCenterOf(pos.south()),Direction.NORTH.toYRot(),0);
            user.setItemInHand(hand,new ItemStack(counter));
            h.assertTrue(user.getMainHandItem().useOn(new UseOnContext(user,hand,floorHit)).consumesAction()
                &&BarCounter.count(w.getBlockState(pos),Vessel.GOBLET)==(user==p?0:4),
                "Wrong goblet stock on placement in "+(user==p?"Survival":"Creative"));
        }
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);
        for(var wrong:new Vessel[]{Vessel.TANKARD,Vessel.GLASS}){
            p.setItemInHand(hand,new ItemStack(Ages.item(wrong.emptyId)));
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),hand,hit);
            h.assertTrue(p.getMainHandItem().is(Ages.item(wrong.emptyId))&&BarCounter.count(w.getBlockState(pos),wrong)<0
                &&!BarCounter.change(w,pos,1,wrong)&&BarCounter.count(w.getBlockState(pos),Vessel.GOBLET)==0,
                "Goblet shelf accepted "+wrong);
        }
        p.setItemInHand(hand,new ItemStack(goblet,4));
        for(int i=1;i<=4;i++){
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),hand,hit);
            h.assertTrue(BarCounter.count(w.getBlockState(pos),Vessel.GOBLET)==i&&p.getMainHandItem().getCount()==4-i,
                "Counter and hand disagreed after goblet "+i);
        }
        h.assertTrue(!BarCounter.change(w,pos,1,Vessel.GOBLET),"Overfilled goblet shelf");
        p.setShiftKeyDown(true);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),hand,hit);
        h.assertTrue(BarCounter.count(w.getBlockState(pos),Vessel.GOBLET)==3&&p.getInventory().countItem(goblet)==1,
            "Shift-use did not retrieve one goblet");
        h.assertTrue(p.gameMode.destroyBlock(pos),"Could not break goblet shelf");
        h.assertItemEntityCountIs(counter,COUNTER,1,1);
        h.assertItemEntityCountIs(goblet,COUNTER,1,3);
        h.assertItemEntityNotPresent(Ages.item("empty_tankard"),COUNTER,1);
        h.assertItemEntityNotPresent(Ages.item("empty_glass"),COUNTER,1);
        h.succeed();
    }

    @GameTest public void backCounters(GameTestHelper h){
        var w=h.getLevel();
        var p=(ServerPlayer)h.makeMockServerPlayer(GameType.SURVIVAL);
        p.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        var pos=h.absolutePos(COUNTER);
        var hand=InteractionHand.MAIN_HAND;
        h.setBlock(COUNTER.below(),Blocks.OAK_PLANKS);
        p.snapTo(Vec3.atBottomCenterOf(pos.south()),Direction.NORTH.toYRot(),0);
        var floorHit=new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false);
        var basin=Decor.state("bar_basin",Direction.SOUTH);
        h.assertTrue(basin!=null&&BarCounter.vessel(basin)==null,"Wash basin missing or treated as vessel storage");
        for(var vessel:Vessel.values()){
            var id=switch(vessel){
                case TANKARD->"back_bar_counter";
                case GLASS->"back_glass_counter";
                case GOBLET->"back_goblet_counter";
            };
            var counter=Ages.item(id);
            h.assertTrue(BarCounter.count(Decor.state(id,Direction.SOUTH),vessel)==4,"Wrong default stock for "+id);
            p.setItemInHand(hand,new ItemStack(counter));
            h.assertTrue(p.getMainHandItem().useOn(new UseOnContext(p,hand,floorHit)).consumesAction()
                &&p.getMainHandItem().isEmpty()&&BarCounter.vessel(w.getBlockState(pos))==vessel
                &&BarCounter.count(w.getBlockState(pos),vessel)==0,"Wrong Survival shelf for "+id);
            for(var other:Vessel.values())if(other!=vessel)
                h.assertTrue(!BarCounter.change(w,pos,1,other),id+" accepted "+other);
            h.assertTrue(BarCounter.change(w,pos,3,vessel)&&BarCounter.change(w,pos,-1,vessel)
                &&p.gameMode.destroyBlock(pos),"Failed to stock, use or break "+id);
            h.assertItemEntityCountIs(counter,COUNTER,1,1);
            h.assertItemEntityCountIs(Ages.item(vessel.emptyId),COUNTER,1,2);
        }
        h.succeed();
    }

    @GameTest public void generatedStations(GameTestHelper h){
        var w=h.getLevel();
        var counter=h.absolutePos(COUNTER);
        int y=counter.getY()-1;
        int[] ground=new int[Plan.SIZE*Plan.SIZE];
        Arrays.fill(ground,y);
        var plan=new Plan(ground,2,y-3,Plan.CURRENT,District.Size.HAMLET);
        plan.taverns.clear();
        for(int d:new int[]{8,11,14})for(int i=0;i<5;i++)
            plan.taverns.add(new Plan.Lot(100+36*i,100+12*d,0,1,d==14?6:5,d,y,(1+2*i)%5,3,0));
        var town=new Town(plan,0,0);
        // Generate only the tray column, vessel shelves and taps inside the test cell.
        for(var lot:plan.taverns){
            var tray=Taproom.trayStation(town,lot);
            h.assertTrue(tray!=null,"Missing station for "+lot);
            var shift=counter.above().subtract(tray);
            w.setBlockAndUpdate(counter,Blocks.AIR.defaultBlockState());
            w.setBlockAndUpdate(counter.above(),Blocks.AIR.defaultBlockState());
            new Mason(w,BoundingBox.fromCorners(counter,counter.above()),shift.getX(),shift.getZ()).build(plan);
            var state=w.getBlockState(counter.above());
            var vessel=plan.refittedAlehouse(lot)&&lot.depth()>8?Vessel.GLASS:Vessel.TANKARD;
            h.assertTrue(BarCounter.count(w.getBlockState(counter),vessel)==4&&ServingTray.isStation(state)
                &&!ServingTray.away(state)&&state.equals(Taproom.trayState(town,lot)),"Unsupported or loaded station "+lot);
            // BarServiceTest checks the refitted alehouses' longer cask walls and rear counters.
            if(plan.refittedAlehouse(lot))continue;
            var first=h.absolutePos(new BlockPos(5,1,0));
            shift=first.subtract(town.at(lot,4,1,2));
            var row=BoundingBox.fromCorners(first,first.south(6).west(2).above());
            for(var pos:BlockPos.betweenClosed(first,first.south(6).west(2).above()))
                w.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
            new Mason(w,row,shift.getX(),shift.getZ()).build(plan);
            var drinks=Beverages.drinks(plan.pub(lot));
            var glasses=town.at(lot,2,1,4).offset(shift);
            h.assertTrue(BarCounter.count(w.getBlockState(glasses),true)==4&&BarCounter.count(w.getBlockState(glasses))==-1
                &&Decor.id(w.getBlockState(glasses.above())).equals("water_cistern"),"Glass shelf or water missing "+lot);
            var shelf=w.getBlockState(town.at(lot,2,1,5).offset(shift));
            var expected=drinks.contains("wine")?Vessel.GOBLET:Vessel.TANKARD;
            h.assertTrue(BarCounter.count(shelf,expected)==4,"Expected a full "+expected+" shelf at row 5 "+lot);
            int softRow=3;
            for(String drink:drinks){
                if(drink.equals("water"))continue;
                var pos=(Beverages.glass(drink)?town.at(lot,4,2,softRow++):Taproom.cask(town,lot,drink)).offset(shift);
                var tap=w.getBlockState(pos);
                var id=Beverages.glass(drink)?Beverages.dispenser(drink):Beverages.cask(drink);
                h.assertTrue(row.isInside(pos)&&Decor.id(tap).equals(id)
                    &&tap.getValue(BlockStateProperties.HORIZONTAL_FACING)==Direction.WEST,"Inaccessible "+drink+" "+lot);
            }
            for(int v=0;v<=6;v++){
                String id=Decor.id(w.getBlockState(first.south(v)));
                for(String drink:Beverages.ALCOHOL)
                    h.assertTrue(!Beverages.cask(drink).equals(id)||drinks.contains(drink),"Unexpected "+drink+" "+lot);
            }
        }
        h.succeed();
    }

    @GameTest(maxTicks=660) public void trayReturn(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(COUNTER).above();
        var loaded=Decor.state("serving_tray",Direction.EAST);
        var ready=ServingTray.station(loaded,false);
        var away=ServingTray.station(ready,true);
        h.assertTrue(!ServingTray.isStation(loaded),"Decorative tray is a service station");
        w.setBlockAndUpdate(pos.below(),Decor.state("bar_counter",Direction.EAST));
        w.setBlockAndUpdate(pos,ready);
        w.setBlockAndUpdate(pos,away);
        h.assertTrue(w.getBlockTicks().hasScheduledTick(pos,away.getBlock())&&away.getShape(w,pos).isEmpty(),
            "Carried tray still selectable or missing return tick");
        h.runAfterDelay(20,()->{
            w.setBlockAndUpdate(pos,ready);
            w.setBlockAndUpdate(pos,away);
        });
        h.runAfterDelay(605,()->h.assertTrue(ServingTray.away(w.getBlockState(pos)),"Old timer returned the next server's tray"));
        h.runAfterDelay(625,()->{
            h.assertTrue(w.getBlockState(pos).equals(ready),"Tray did not return to its empty, oriented station");
            h.assertItemEntityNotPresent(Ages.item("serving_tray"),COUNTER,2);
            h.succeed();
        });
    }
}
