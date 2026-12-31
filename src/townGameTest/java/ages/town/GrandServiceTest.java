package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.*;

/** C2 has separate workers but only one tray. */
public final class GrandServiceTest {
    @GameTest(maxTicks=2400,padding=24) public void concurrentOrders(GameTestHelper h){
        var w=h.getLevel();
        var anchor=h.absolutePos(new BlockPos(3,24,3));
        var chunk=w.getChunkAt(anchor);
        var cp=chunk.getPos();
        int y=anchor.getY();
        var lot=new Plan.Lot(0,20,0,1,6,14,y,1,3,0);
        var center=cp.getMiddleBlockPosition(y).offset(0,0,-27);
        var piece=new TownPiece(center,new Plan(lot,2,Plan.CURRENT),y,y+25);
        var t=piece.town();
        var structure=w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(TownPreview.ID);
        var starts=new HashMap<>(chunk.getAllStarts());
        var references=new HashMap<>(chunk.getAllReferences());
        var books=w.getAttached(Commerce.BOOKS);
        long clock=w.getOverworldClockTime();
        h.setTime(11000);
        chunk.setStartForStructure(structure,new StructureStart(structure,cp,0,new PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(structure,cp.pack());
        new Mason(w,BoundingBox.fromCorners(t.at(lot,-7,0,-2),t.at(lot,7,23,15)),t.x,t.z).build(t.plan);
        var staff=w.getEntitiesOfClass(Resident.class,new AABB(anchor).inflate(24),
            r->r.trade()==Resident.Trade.TAVERN&&!(r instanceof Visitor));
        h.assertTrue(staff.size()==2,"Expected two C2 workers");
        var keeper=staff.stream().filter(r->!r.server()).findFirst().orElseThrow();
        var server=staff.stream().filter(Resident::server).findFirst().orElseThrow();
        var layout=new BarLayout(w,t,lot);
        var tray=layout.station();
        var glass=Tankards.shelf(w,t,lot,Vessel.GLASS);
        var table=t.at(lot,-3,1,12);
        var bar=t.at(lot,2,1,3);
        var rail=t.at(lot,2,1,5);
        var stool=Dining.seats(w,t,lot).stream().filter(s->s.pos().equals(t.at(lot,1,1,5))).findFirst().orElseThrow();
        var diner=h.makeMockServerPlayerInLevel();
        var buyer=h.makeMockServerPlayerInLevel();
        for(var p:List.of(diner,buyer)){
            GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
            p.getInventory().clearContent();
            p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,60));
        }
        diner.snapTo(Vec3.atBottomCenterOf(t.at(lot,-2,1,11)),0,0);
        buyer.snapTo(Vec3.atBottomCenterOf(t.at(lot,0,1,3)),0,0);
        h.assertTrue(Seat.sit(w,t.at(lot,-3,1,11),diner,true)&&Dining.call(diner)==1,"Missing table service");
        h.assertTrue(Seat.sit(w,t.at(lot,1,1,3),buyer,true)&&Dining.call(buyer)==0,"Stool received a table menu");
        var visitor=new Visitor(TownPreview.VISITOR,w);
        visitor.uniform(Resident.Trade.TOWNHOUSE);
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(diner.hasAttached(Dining.PANEL),"Waiting for table menu"))
            .thenExecute(()->{
                h.assertTrue(server.entityTags().contains(Dining.STAFF)&&!keeper.entityTags().contains(Dining.STAFF),
                    "Keeper should remain at the bar while the server takes the order");
                h.assertTrue(Council.run(diner,"dine order "+diner.getAttached(Dining.PANEL).getFirst()+" bread")==1,
                    "Table order rejected");
            })
            .thenWaitUntil(()->h.assertTrue(Dining.carrying(server)&&ServingTray.away(w.getBlockState(tray)),
                "Server did not take the tray"))
            .thenExecute(()->{
                h.assertTrue(Commerce.visit(buyer,keeper)&&buyer.containerMenu instanceof TradeMenu
                    &&buyer.containerMenu.stillValid(buyer),"Keeper could not trade during table delivery");
                buyer.containerMenu.clicked(10,0,ContainerInput.PICKUP,buyer);
                buyer.closeContainer();
                h.assertTrue(buyer.getInventory().countItem(Ages.item("ale"))==1&&new Purse(buyer).balance()<60,
                    "Stool purchase did not go directly into inventory");
                // Leave only water above the patrons' stock reserve.
                var book=Ledger.read(w,t);
                var next=book.copy(book.day());
                for(var line:Market.menu(w,t,lot))if(line.buying())next.counts().put(line.good().key(),4);
                next.save(w,t);
                visitor.snapTo(Vec3.atBottomCenterOf(stool.approach()),0,0);
                h.assertTrue(w.addFreshEntity(visitor)&&stool.sit(w,visitor),"Visitor could not sit at the bar");
                Dining.request(w,visitor,stool);
            })
            .thenWaitUntil(()->h.assertTrue(keeper.entityTags().contains(Dining.STAFF)&&server.entityTags().contains(Dining.STAFF)
                &&ServingTray.away(w.getBlockState(tray)),"Workers never served the bar and table together"))
            .thenWaitUntil(()->h.assertTrue(BarServiceTest.onTable(buyer,rail,"water").stream().anyMatch(TableOrders::occupies)
                &&BarCounter.count(w.getBlockState(glass),Vessel.GLASS)==3,"No direct pour at the visitor's place"))
            .thenWaitUntil(()->h.assertTrue(TableOrders.waiting(diner,table)&&!Dining.ordering(visitor)
                &&!BarService.dirty(w,stool.pos())&&!keeper.entityTags().contains(Dining.STAFF)
                &&!server.entityTags().contains(Dining.STAFF),"Waiting for table delivery and bar cleanup"))
            .thenExecute(()->{
                // Four returns leave three pending when the keeper takes the first one.
                BarServiceTest.consume(h,buyer,"ale","empty_tankard",bar);
                for(int v:t.plan.stools(lot)){
                    var top=t.at(lot,2,1,v);
                    h.assertTrue(BarService.leavePlate(w,top,t.at(lot,1,1,v),layout.approach(top)),"Missing bar plate");
                }
            })
            .thenWaitUntil(()->h.assertTrue(keeper.entityTags().contains(Dining.STAFF)&&server.entityTags().contains(Dining.STAFF)
                &&Dining.carrying(server)&&ServingTray.away(w.getBlockState(tray)),"No server assistance at a busy bar"))
            .thenWaitUntil(()->h.assertTrue(!keeper.entityTags().contains(Dining.STAFF)&&!server.entityTags().contains(Dining.STAFF)
                &&!ServingTray.away(w.getBlockState(tray)),"Workers did not finish the returns"))
            .thenExecute(()->{
                for(int v:t.plan.stools(lot))h.assertTrue(!BarService.dirty(w,t.at(lot,1,1,v)),"Bar stool still dirty");
                BarServiceTest.onTable(diner,table,"plated_bread").forEach(d->d.discard());
                visitor.discard();
                for(var p:List.of(diner,buyer)){
                    p.stopRiding();
                    w.getServer().getPlayerList().remove(p);
                }
                staff.forEach(r->r.discard());
                chunk.setAllStarts(starts);
                chunk.setAllReferences(references);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
                h.setTime(clock);
            }).thenSucceed();
    }
}
