package ages.town;

import ages.Ages;
import ages.Decor;
import ages.ServingTray;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class TableOrdersTest {
    @GameTest public void borrowedTrayTimeout(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(2,1,2));
        var away=ServingTray.station(Decor.state("serving_tray",Direction.NORTH),true);
        w.setBlockAndUpdate(pos.below(),Decor.state("bar_counter",Direction.NORTH));
        w.setBlockAndUpdate(pos,away);
        var tray=new Display.ItemDisplay(net.minecraft.world.entity.EntityTypes.ITEM_DISPLAY,w);
        tray.addTag(ServingTray.loanTag(pos));
        tray.snapTo(Vec3.atCenterOf(pos.east()));
        w.addFreshEntity(tray);
        away.tick(w,pos,w.getRandom());
        h.assertTrue(ServingTray.away(w.getBlockState(pos)),"A long return trip cloned the tray");
        tray.discard();
        away.tick(w,pos,w.getRandom());
        h.assertTrue(w.getBlockState(pos).equals(ServingTray.station(away,false)),"Orphan tray did not return");
        h.succeed();
    }
    @GameTest public void returnTrayCapacity(GameTestHelper h){
        for(int cups=0;cups<=3;cups++)for(int plates=0;plates<=7;plates++){
            boolean fits=switch(cups){
                case 0 -> plates<=6;
                case 1 -> plates<=3;
                case 2 -> plates==0;
                default -> false;
            };
            h.assertTrue(DishRun.fits(plates,cups)==fits,"Bad tray capacity for "+cups+" cups and "+plates+" plates");
        }
        h.succeed();
    }
    @GameTest public void sharedTablePickup(GameTestHelper h){
        var w=h.getLevel();
        var table=h.absolutePos(new BlockPos(3,1,3));
        for(int x=2;x<=4;x++)h.setBlock(new BlockPos(x,0,3),Blocks.OAK_PLANKS);
        w.setBlockAndUpdate(table,Decor.state("games_table",Direction.NORTH));
        var host=h.makeMockServerPlayerInLevel();
        var guest=h.makeMockServerPlayerInLevel();
        var staged=new ArrayList<Display.ItemDisplay>();
        try{
            GameType.SURVIVAL.updatePlayerAbilities(host.getAbilities());
            host.snapTo(Vec3.atBottomCenterOf(table.west()),0,0);
            guest.snapTo(Vec3.atBottomCenterOf(table.east()),0,0);
            var inv=host.getInventory();
            inv.clearContent();
            guest.getInventory().clearContent();
            var plate=Ages.item("plated_bread");
            var water=Ages.item("water");
            var ale=Ages.item("ale");
            h.assertTrue(TableOrders.place(host,table,table.west(),table.north(),
                List.of(Market.goods.get("water"),Market.goods.get("bread")),staged),"Host order placement failed");
            var glass=staged.getFirst();
            var bread=staged.getLast();
            h.assertTrue(!BarService.dirty(w,table.west()),"Unclaimed food is not an empty plate");
            h.assertTrue(!TableOrders.pickup(guest,table,bread.position())&&bread.isAlive()
                &&guest.getInventory().countItem(plate)==0,"Guest took the host's plate");
            h.assertTrue(TableOrders.place(guest,table,table.east(),null,List.of(Market.goods.get("ale")),staged),
                "Guest order placement failed");
            h.assertTrue(TableOrders.pickup(guest,table,glass.position())&&guest.getInventory().countItem(ale)==1
                &&guest.getInventory().countItem(water)==0&&glass.isAlive()&&!TableOrders.waiting(guest,table),
                "Clicking across the table must take only the guest's order");
            h.assertTrue(!TableOrders.pickup(guest,table,glass.position())&&guest.getInventory().countItem(ale)==1,
                "Repeated click duplicated the guest's drink");

            for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.STONE,64));
            h.assertTrue(TableOrders.pickup(host,table,bread.position())&&bread.isAlive()&&glass.isAlive()
                &&inv.countItem(Items.STONE)==36*64&&inv.countItem(plate)==0,"Full bag lost an item or a serving");
            inv.setItem(0,ItemStack.EMPTY);
            h.assertTrue(TableOrders.pickup(host,table,bread.position())&&bread.isAlive()&&inv.getItem(0).is(Items.BREAD)
                &&!TableOrders.occupies(bread)&&bread.getItemStack().is(Ages.item("empty_plate"))
                &&TableOrders.waiting(host,table),"Pick up just the bread and leave the plate beside the glass");
            h.assertTrue(inv.getItem(0).finishUsingItem(w,host).isEmpty(),"Eating bread returned a second plate");
            h.assertTrue(BarService.dirty(w,table.west())&&!BarService.dirty(w,table.east()),
                "An empty plate should block only its own seat");
            inv.setItem(0,ItemStack.EMPTY);
            var plates=w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table.above()),
                d->d.isAlive()&&d.getItemStack().is(Ages.item("empty_plate")));
            h.assertTrue(plates.size()==1&&plates.getFirst().position().subtract(glass.position()).horizontalDistanceSqr()>.09,
                "The empty plate overlaps the unclaimed drink");
            h.assertTrue(TableOrders.pickup(host,table,glass.position())&&!TableOrders.waiting(host,table)
                &&!TableOrders.pickup(host,table,glass.position())&&inv.countItem(water)==1,
                "The host's last drink was lost or duplicated");

            var patron=new Visitor(TownPreview.VISITOR,w);
            h.assertTrue(TableOrders.place(patron,table,table.south(),table.north(),
                List.of(Market.goods.get("cheese")),staged),"Could not set down NPC meal");
            var cheese=staged.getLast();
            h.assertTrue(!cheese.shouldBeSaved()&&!TableOrders.pickup(host,table,cheese.position())
                &&!TableOrders.pickup(guest,table,cheese.position()),"NPC meal persisted or was taken by a player");
            var spot=cheese.position();
            TableOrders.taken(w,cheese);
            h.assertTrue(BarService.dirty(w,table.south())&&cheese.shouldBeSaved(),
                "The NPC's empty plate should stay until collected");
            h.assertTrue(!TableOrders.occupies(cheese)&&cheese.getItemStack().is(Ages.item("empty_plate"))
                &&cheese.position().equals(spot),"NPC should leave its plate at the same place setting");
        }finally{
            for(var d:w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table.above())))d.discard();
            w.getServer().getPlayerList().remove(host);
            w.getServer().getPlayerList().remove(guest);
        }
        h.succeed();
    }
}
