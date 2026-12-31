package ages.town;

import ages.ServingTray;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.*;

/** C1's keeper can serve a waiting diner while the server washes a full tray. */
public final class ReliefServiceTest {
    @GameTest(maxTicks=2400,padding=24) public void keeperRelievesServer(GameTestHelper h){
        var w=h.getLevel();
        var anchor=h.absolutePos(new BlockPos(3,24,3));
        var chunk=w.getChunkAt(anchor);
        var cp=chunk.getPos();
        int y=anchor.getY();
        var lot=new Plan.Lot(0,20,0,1,6,14,y,0,3,0);
        var center=cp.getMiddleBlockPosition(y).offset(0,0,-27);
        var piece=new TownPiece(center,new Plan(lot,1,Plan.CURRENT),y,y+25);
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
        h.assertTrue(staff.size()==2,"Expected two C1 workers");
        var keeper=staff.stream().filter(r->!r.server()).findFirst().orElseThrow();
        var server=staff.stream().filter(Resident::server).findFirst().orElseThrow();
        var layout=new BarLayout(w,t,lot);
        var tray=layout.station();
        var chair=t.at(lot,-3,1,11);
        var table=Seat.facing(w,chair);
        var seats=Dining.seats(w,t,lot);
        // Use both plate positions at one setting, leaving the aisle seat clean.
        for(var pos:List.of(t.at(lot,-4,1,11),t.at(lot,-4,1,11),t.at(lot,-4,1,13),t.at(lot,-3,1,13))){
            var seat=seats.stream().filter(s->s.pos().equals(pos)).findFirst().orElseThrow();
            h.assertTrue(BarService.leavePlate(w,Seat.facing(w,pos),pos,seat.approach()),"Missing plate at "+pos);
        }
        var diner=h.makeMockServerPlayerInLevel();
        GameType.SURVIVAL.updatePlayerAbilities(diner.getAbilities());
        diner.getInventory().clearContent();
        diner.getInventory().setItem(8,new ItemStack(Purse.NICKEL,60));
        diner.snapTo(Vec3.atBottomCenterOf(t.at(lot,-2,1,11)),0,0);
        var bread=Market.goods.get("bread");
        int stock=Ledger.read(w,t).stock(bread);
        int[] price={0};
        long[] called={0};
        boolean[] washingTogether={false};
        var room=new AABB(tray).inflate(24);
        var loan=ServingTray.loanTag(tray);
        h.onEachTick(()->{
            int loans=w.getEntitiesOfClass(Display.ItemDisplay.class,room,d->d.isAlive()&&d.entityTags().contains(loan)).size();
            h.assertTrue(loans==(ServingTray.away(w.getBlockState(tray))?1:0),"Tray loan and station disagree");
            if(keeper.entityTags().contains(Dining.STAFF)&&server.wipingVessel().equals("empty_plate"))
                washingTogether[0]=true;
        });
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(Dining.carrying(server)&&ServingTray.away(w.getBlockState(tray)),
                "Waiting for the server to collect plates with the tray"))
            .thenExecute(()->{
                h.assertTrue(Seat.sit(w,chair,diner,true)&&Dining.call(diner)==1,"Missing table service");
                called[0]=w.getGameTime();
            })
            .thenWaitUntil(()->h.assertTrue(keeper.entityTags().contains(Dining.STAFF),"Keeper never relieved the server"))
            .thenExecute(()->{
                h.assertTrue(w.getGameTime()-called[0]>=100,"Keeper took over before the wait threshold");
                h.assertTrue(!ServingTray.away(w.getBlockState(tray))&&server.entityTags().contains(Dining.STAFF),
                    "Keeper must start after tray return and before washing finishes");
            })
            .thenWaitUntil(()->h.assertTrue(diner.hasAttached(Dining.PANEL),"Waiting for the keeper's menu"))
            .thenExecute(()->{
                h.assertTrue(keeper.entityTags().contains(Dining.STAFF)&&keeper.distanceToSqr(diner)<9,
                    "Keeper did not take the order at the table");
                price[0]=BarServiceTest.price(diner,"bread");
                h.assertTrue(Council.run(diner,"dine order "+diner.getAttached(Dining.PANEL).getFirst()+" bread")==1,
                    "Keeper rejected the bread order");
            })
            .thenWaitUntil(()->h.assertTrue(Dining.carrying(keeper)&&ServingTray.away(w.getBlockState(tray)),
                "Keeper never took the returned tray"))
            .thenExecute(()->h.assertTrue(new Purse(diner).balance()==60&&Ledger.read(w,t).stock(bread)==stock,
                "Charged before delivery"))
            .thenWaitUntil(()->h.assertTrue(TableOrders.waiting(diner,table),"Waiting for bread at the table"))
            .thenWaitUntil(()->h.assertTrue(!keeper.entityTags().contains(Dining.STAFF)&&!server.entityTags().contains(Dining.STAFF)
                &&!ServingTray.away(w.getBlockState(tray)),"Staff did not finish service"))
            .thenExecute(()->{
                h.assertTrue(washingTogether[0],"Keeper never served during plate washing");
                h.assertTrue(new Purse(diner).balance()==60-price[0]&&Ledger.read(w,t).stock(bread)==stock-1,
                    "Expected one charge and one bread removed from stock");
                var order=BarServiceTest.onTable(diner,table,"plated_bread");
                h.assertTrue(order.size()==1,"Expected one serving of bread");
                order.getFirst().discard();
                diner.stopRiding();
                w.getServer().getPlayerList().remove(diner);
                staff.forEach(r->r.discard());
                chunk.setAllStarts(starts);
                chunk.setAllReferences(references);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
                h.setTime(clock);
            }).thenSucceed();
    }
}
