package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.*;

/** A5's single keeper serves a games chair. Return one vessel at the bar. */
public final class CompactServiceTest {
    @GameTest(maxTicks=2400,padding=24) public void gardenDrinks(GameTestHelper h){
        var w=h.getLevel();
        int y=h.absolutePos(BlockPos.ZERO).getY()+21;
        var cp=w.getChunkAt(h.absolutePos(new BlockPos(3,0,3))).getPos();
        var lot=new Plan.Lot(0,20,0,1,5,8,y,4,3,0);
        var center=cp.getMiddleBlockPosition(y).offset(0,0,-24);
        var piece=new TownPiece(center,new Plan(lot,5,Plan.CURRENT),y,y+25);
        var t=piece.town();
        var chunk=w.getChunkAt(cp.getMiddleBlockPosition(y));
        var starts=new HashMap<>(chunk.getAllStarts());
        var refs=new HashMap<>(chunk.getAllReferences());
        var structure=w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getValue(TownPreview.ID);
        chunk.setStartForStructure(structure,new net.minecraft.world.level.levelgen.structure.StructureStart(structure,cp,0,
            new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(structure,cp.pack());
        var clock=w.getOverworldClockTime();
        var books=w.getAttached(Commerce.BOOKS);
        h.setTime(11000);
        new Mason(w,BoundingBox.fromCorners(t.at(lot,-6,0,-2),t.at(lot,6,23,10)),t.x,t.z).build(t.plan);
        var here=t.at(lot,-2,1,3);
        var table=t.at(lot,-3,1,3);
        var bar=t.at(lot,2,1,3);
        var source=BarLayout.tap(w,t,lot,"water");
        var moved=t.at(lot,4,2,2);
        h.assertTrue(source!=null&&Decor.id(w.getBlockState(source)).equals("water_cistern"),"Missing generated cistern");
        w.setBlockAndUpdate(moved,w.getBlockState(source));
        w.setBlockAndUpdate(source,Blocks.AIR.defaultBlockState());
        var basin=t.at(lot,4,1,6);
        w.setBlockAndUpdate(basin,Decor.state("bar_basin",net.minecraft.core.Direction.WEST));
        w.setBlockAndUpdate(basin.above(),Blocks.AIR.defaultBlockState());
        var layout=new BarLayout(w,t,lot);
        var tray=layout.station();
        h.assertTrue(tray!=null&&layout.tap("wine")!=null&&moved.equals(layout.tap("water")),"Missing working A5 equipment");
        var wineStop=Vec3.atBottomCenterOf(layout.approach(layout.tap("wine")));
        var waterStop=Vec3.atBottomCenterOf(layout.approach(moved));
        var p=h.makeMockServerPlayerInLevel();
        GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());
        p.getInventory().clearContent();
        p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,64));
        p.snapTo(Vec3.atBottomCenterOf(t.at(lot,-1,1,3)),0,0);
        h.assertTrue(p.hasInfiniteMaterials()&&Seat.sit(w,here,p,true)&&Dining.call(p)==1,"Seat or call failed");
        var keepers=w.getEntitiesOfClass(Resident.class,new AABB(here).inflate(12),
            r->r.trade()==Resident.Trade.TAVERN&&!(r instanceof Visitor));
        h.assertTrue(keepers.size()==1,"Expected one keeper");
        var keeper=keepers.getFirst();
        var mugs=Tankards.shelf(w,t,lot);
        var shelf=Tankards.shelf(w,t,lot,Vessel.GOBLET);
        var glasses=Tankards.shelf(w,t,lot,Vessel.GLASS);
        h.assertTrue(mugs!=null&&shelf!=null&&glasses!=null,"Missing separate vessel stocks");
        h.assertTrue(basin.equals(layout.basin(shelf)),"Keeper could not find the basin");
        var sinkStop=Vec3.atBottomCenterOf(layout.approach(basin));
        var idleStops=new ArrayList<BlockPos>();
        int[] cost={0};
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(p.getAttached(Dining.PANEL)!=null,"Waiting for menu"))
            .thenExecute(()->{
                cost[0]=BarServiceTest.price(p,"wine");
                h.assertTrue(cost[0]>0&&BarServiceTest.price(p,"water")==0,"Water must be free");
                h.assertTrue(Council.run(p,"dine order "+p.getAttached(Dining.PANEL).getFirst()+" wine water")==1,"Mixed order failed");
            })
            .thenWaitUntil(()->h.assertTrue(BarCounter.count(w.getBlockState(shelf),Vessel.GOBLET)==3
                &&BarCounter.count(w.getBlockState(mugs))==4
                &&BarCounter.count(w.getBlockState(glasses),Vessel.GLASS)==3,"Keeper did not borrow a goblet and a glass"))
            .thenWaitUntil(()->h.assertTrue(keeper.distanceToSqr(wineStop)<.5,"Missing wine tap stop"))
            .thenWaitUntil(()->h.assertTrue(keeper.distanceToSqr(waterStop)<.5,"Missing relocated cistern stop"))
            .thenWaitUntil(()->h.assertTrue(ServingTray.away(w.getBlockState(tray))&&Dining.carrying(keeper),"No tray pickup"))
            .thenWaitUntil(()->h.assertTrue(TableOrders.waiting(p,table),"No games table delivery"))
            .thenExecute(()->{
                h.assertTrue(new Purse(p).balance()==64-cost[0],"Expected charge for wine only");
                BarServiceTest.pickup(h,p,table,"water");
                BarServiceTest.pickup(h,p,table,"wine");
                BarServiceTest.consume(h,p,"wine","empty_goblet",table);
                p.stopRiding();
                p.snapTo(Vec3.atBottomCenterOf(t.at(lot,0,1,3)),0,0);
                h.assertTrue(Seat.sit(w,t.at(lot,1,1,3),p,true),"Bar stool unavailable");
            })
            .thenWaitUntil(()->h.assertTrue(keeper.distanceToSqr(sinkStop)<.5
                &&!BarServiceTest.onTable(p,basin,"empty_goblet").isEmpty(),"Did not rinse used goblet in basin"))
            .thenWaitUntil(()->h.assertTrue(keeper.wipingVessel().equals("empty_goblet")&&keeper.wipeAge(0)>35
                &&keeper.distanceToSqr(sinkStop)<.5&&BarCounter.count(w.getBlockState(shelf),Vessel.GOBLET)==3,
                "Goblet was not towel dried before returning"))
            .thenWaitUntil(()->h.assertTrue(BarCounter.count(w.getBlockState(shelf),Vessel.GOBLET)==4,"Missing cleaned goblet"))
            .thenExecute(()->{
                w.setBlockAndUpdate(basin,Blocks.AIR.defaultBlockState());
                BarServiceTest.consume(h,p,"water","empty_glass",bar);
            })
            .thenWaitUntil(()->h.assertTrue(!Dining.idle(keeper)&&keeper.wipingVessel().equals("empty_glass")
                &&keeper.wipeAge(0)>35&&BarCounter.count(w.getBlockState(glasses),Vessel.GLASS)==3,"No towel fallback"))
            .thenWaitUntil(()->h.assertTrue(BarCounter.count(w.getBlockState(shelf),Vessel.GOBLET)==4
                &&BarCounter.count(w.getBlockState(mugs))==4
                &&BarCounter.count(w.getBlockState(glasses),Vessel.GLASS)==4&&BarServiceTest.onTable(p,table,"empty_goblet").isEmpty()
                &&BarServiceTest.onTable(p,bar,"empty_glass").isEmpty()&&!ServingTray.away(w.getBlockState(tray))
                &&!Dining.carrying(keeper),"Vessels or tray still out"))
            .thenExecute(()->{
                p.stopRiding();
                w.getServer().getPlayerList().remove(p);
            })
            .thenWaitUntil(()->h.assertTrue(Dining.idle(keeper)&&keeper.wipingGlassware(),"No first polish"))
            .thenExecute(()->{
                var pos=keeper.lastPolish;
                var kind=Vessel.forEmpty(keeper.wipingVessel());
                h.assertTrue(BarCounter.count(w.getBlockState(pos),kind)==3
                    &&keeper.distanceToSqr(Vec3.atBottomCenterOf(layout.approach(pos)))<.5,"Wrong shelf or cup");
                idleStops.add(pos);
            })
            .thenWaitUntil(()->h.assertTrue(!Dining.idle(keeper),"No end to polishing"))
            .thenWaitUntil(()->h.assertTrue(Dining.idle(keeper)&&keeper.wipingGlassware(),"No second polish"))
            .thenExecute(()->{
                var previous=w.getBlockState(idleStops.getFirst());
                h.assertTrue(!keeper.lastPolish.equals(idleStops.getFirst())
                    &&BarCounter.count(previous,BarCounter.vessel(previous))==4,"Did not restock and change counters");
                var pos=keeper.lastPolish;
                var kind=Vessel.forEmpty(keeper.wipingVessel());
                Dining.interruptPolish(keeper);
                h.assertTrue(BarCounter.count(w.getBlockState(pos),kind)==4&&!keeper.wipingGlassware(),"Lost interrupted cup");
                keeper.discard();
                chunk.setAllStarts(starts);
                chunk.setAllReferences(refs);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
                h.setTime(clock);
            }).thenSucceed();
    }
}
