package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.Decor;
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
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class TankardsTest {
    private static Town tavern(GameTestHelper h){
        var door=h.absolutePos(new BlockPos(3,0,0));
        // The keeper needs a connected floor from the entrance to each fixture.
        for(int x=0;x<=6;x++)for(int z=0;z<=6;z++)h.setBlock(new BlockPos(x,0,z),Blocks.OAK_PLANKS);
        var ground=new int[Plan.SIZE*Plan.SIZE];
        Arrays.fill(ground,door.getY());
        var plan=new Plan(ground,2,door.getY()-3,Plan.CURRENT,District.Size.HAMLET);
        plan.taverns.clear();
        plan.taverns.add(new Plan.Lot(0,0,0,1,5,8,door.getY(),1,3,0));
        return new Town(plan,door.getX(),door.getZ());
    }
    private static ServerPlayer player(GameTestHelper h,GameType mode){
        var p=(ServerPlayer)h.makeMockServerPlayer(mode);
        p.connection=new ServerGamePacketListenerImpl(h.getLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        p.snapTo(h.absolutePos(new BlockPos(3,1,3)),0,0);
        return p;
    }

    @GameTest public void counterStock(GameTestHelper h){
        var w=h.getLevel();
        var t=tavern(h);
        var l=t.plan.taverns.getFirst();
        // This fixture is A2. Its rear tray is nearest the higher row.
        var first=t.at(l,2,1,3);
        var second=t.at(l,2,1,2);
        var end=t.at(l,1,1,2);
        var window=t.at(l,-2,1,3);
        for(var pos:new BlockPos[]{first,second,end,window})w.setBlockAndUpdate(pos,Decor.state("bar_counter",Direction.WEST));
        w.setBlockAndUpdate(window.above(),Decor.state("dice_tray",Direction.NORTH));
        h.assertTrue(BarCounter.change(w,first,-2)&&first.equals(Tankards.shelf(w,t,l)),"Wrong pickup station");
        h.assertTrue(!Tankards.take(w,t,l,11)&&BarCounter.count(w.getBlockState(first))==2
            &&BarCounter.count(w.getBlockState(second))==4&&BarCounter.count(w.getBlockState(end))==4,
            "Insufficient stock partially depleted the bar");
        h.assertTrue(Tankards.take(w,t,l,5)&&BarCounter.count(w.getBlockState(first))==0
            &&BarCounter.count(w.getBlockState(second))==1&&BarCounter.count(w.getBlockState(end))==4
            &&second.equals(Tankards.shelf(w,t,l)),"Round did not use main bar shelves in order");
        h.assertTrue(Tankards.take(w,t,l,5)&&Tankards.shelf(w,t,l)==null
            &&BarCounter.count(w.getBlockState(window))==4,"Window decorations counted as bar stock");
        Tankards.put(w,t,l,13);
        for(var pos:new BlockPos[]{first,second,end})h.assertTrue(BarCounter.count(w.getBlockState(pos))==4,
            "Returned mugs failed to refill "+pos);
        h.assertItemEntityCountIs(Ages.item("empty_tankard"),new BlockPos(6,1,3),2,1);
        h.succeed();
    }

    @GameTest public void barOrders(GameTestHelper h){
        var w=h.getLevel();
        var t=tavern(h);
        var l=t.plan.taverns.getFirst();
        var counter=t.at(l,2,1,3);
        var work=t.at(l,3,1,3);
        w.setBlockAndUpdate(counter,Decor.state("bar_counter",Direction.WEST));
        w.setBlockAndUpdate(t.at(l,-2,1,4),Decor.state("tapped_cask",Direction.EAST));
        var p=player(h,GameType.SURVIVAL);
        var inventory=p.getInventory();
        var keeper=new Resident(TownPreview.RESIDENT,w);
        keeper.moveIn(Resident.Trade.TAVERN,2,work,work,work,counter,work,null);
        var ale=Ages.item("ale");
        keeper.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ale));
        long clock=w.getOverworldClockTime();
        var original=w.getAttached(Commerce.BOOKS);
        try{
            // The isolated fixture uses the keeper's normal unsurveyed work shift.
            h.setTime(6000);
            TradeMenu.open(p,t,keeper,null,-1);
            var menu=p.containerMenu;
            h.assertTrue(menu instanceof TradeMenu&&menu.stillValid(p)&&menu.getSlot(10).getItem().is(ale),"No ale offer");
            menu.clicked(10,0,ContainerInput.PICKUP,p);
            h.assertTrue(BarCounter.count(w.getBlockState(counter))==4,"Unfunded order took a mug");
            inventory.setItem(0,new ItemStack(Purse.NICKEL,64));
            menu.clicked(5,0,ContainerInput.PICKUP,p);
            menu.clicked(10,0,ContainerInput.PICKUP,p);
            h.assertTrue(BarCounter.count(w.getBlockState(counter))==4&&new Purse(p).balance()==64,
                "Five drinks on a four-mug shelf charged the guest");
            menu.clicked(5,0,ContainerInput.PICKUP,p);
            for(int i=1;i<36;i++)inventory.setItem(i,new ItemStack(Items.STONE,64));
            menu.clicked(10,0,ContainerInput.PICKUP,p);
            h.assertTrue(BarCounter.count(w.getBlockState(counter))==4&&new Purse(p).balance()==64,
                "Full inventory charged the guest or took a mug");
            inventory.setItem(1,ItemStack.EMPTY);
            menu.clicked(10,0,ContainerInput.PICKUP,p);
            h.assertTrue(BarCounter.count(w.getBlockState(counter))==3&&new Purse(p).balance()<64
                &&ItemStack.isSameItemSameComponents(inventory.getItem(1),Tankards.serving(ale)),
                "Sale must exchange one shelf mug for a marked serving");
        }finally{
            p.closeContainer();
            h.setTime(clock);
            if(original==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,original);
        }
        h.succeed();
    }

    @GameTest public void drinkReturns(GameTestHelper h){
        var w=h.getLevel();
        var p=player(h,GameType.SURVIVAL);
        var inventory=p.getInventory();
        var ale=Ages.item("ale");
        var empty=Ages.item("empty_tankard");
        inventory.setItem(0,new ItemStack(ale));
        var bag=new Purse(p);
        h.assertTrue(bag.give(Tankards.serving(ale),2),"Serving did not fit");
        bag.commit();
        h.assertTrue(inventory.getItem(0).getCount()==1&&inventory.getItem(1).getCount()==2,
            "Tavern servings merged with a home brew");
        var pair=inventory.getItem(1);
        var rest=pair.finishUsingItem(w,p);
        h.assertTrue(rest.getCount()==1&&inventory.countItem(empty)==1,"First sip lost the serving or empty mug");
        inventory.setItem(1,rest.finishUsingItem(w,p));
        h.assertTrue(inventory.getItem(1).is(empty)&&inventory.countItem(empty)==2,"Last serving did not return its mug");
        inventory.setItem(0,inventory.getItem(0).finishUsingItem(w,p));
        h.assertTrue(inventory.getItem(0).isEmpty()&&inventory.countItem(empty)==2,"Unmarked drink granted a mug");

        var creative=player(h,GameType.CREATIVE);
        var cider=Tankards.serving(Ages.item("cider"));
        h.assertTrue(cider.finishUsingItem(w,creative)==cider&&cider.getCount()==1
            &&creative.getInventory().countItem(empty)==0,"Creative drinking duplicated a mug");
        h.succeed();
    }
}
