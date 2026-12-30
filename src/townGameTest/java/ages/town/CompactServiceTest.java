package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.*;

/** A5 has only one member of staff. Serve wine and cider at a games chair,
 * then return one of the mugs over the bar instead of at the games table. */
public final class CompactServiceTest {
    private static void drink(ServerPlayer p,String id){
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            var stack=inv.getItem(i);
            if(stack.is(Ages.item(id))){
                inv.setItem(i,stack.finishUsingItem(p.level(),p));
                return;
            }
        }
        throw new AssertionError("Missing "+id);
    }
    @GameTest(maxTicks=1600,padding=24) public void gardenDrinks(GameTestHelper h){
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
        var tray=Taproom.trayStation(t,lot);
        var p=h.makeMockServerPlayerInLevel();
        GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());
        p.getInventory().clearContent();
        p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,64));
        p.snapTo(Vec3.atBottomCenterOf(t.at(lot,-1,1,3)),0,0);
        h.assertTrue(p.hasInfiniteMaterials()&&Seat.sit(w,here,p,true)&&Dining.call(p)==1,"Seat or call failed");
        var empty=Ages.item("empty_tankard");
        var keepers=w.getEntitiesOfClass(Resident.class,new AABB(here).inflate(12),
            r->r.trade()==Resident.Trade.TAVERN&&!(r instanceof Visitor));
        h.assertTrue(keepers.size()==1,"Expected one keeper");
        var keeper=keepers.getFirst();
        var shelf=Tankards.shelf(w,t,lot);
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(p.getAttached(Dining.PANEL)!=null,"Waiting for menu"))
            .thenExecute(()->h.assertTrue(Council.run(p,"dine order "+p.getAttached(Dining.PANEL).getFirst()+" wine cider")==1,"Mixed order failed"))
            .thenWaitUntil(()->h.assertTrue(BarCounter.count(w.getBlockState(shelf))==2,"Keeper did not take both tankards"))
            .thenWaitUntil(()->h.assertTrue(keeper.blockPosition().distSqr(Taproom.cask(t,lot,"wine"))<=1,"Missing wine tap stop"))
            .thenWaitUntil(()->h.assertTrue(keeper.blockPosition().distSqr(Taproom.cask(t,lot,"cider"))<=1,"Missing cider tap stop"))
            .thenWaitUntil(()->h.assertTrue(ServingTray.away(w.getBlockState(tray))&&Dining.carrying(keeper),"No tray pickup"))
            .thenWaitUntil(()->h.assertTrue(p.getInventory().countItem(Ages.item("cider"))==1,"No cider delivery"))
            .thenExecute(()->{
                drink(p,"wine");
                h.assertTrue(p.getInventory().countItem(Ages.item("wine"))==0&&!w.getEntitiesOfClass(Display.ItemDisplay.class,
                    new AABB(table).inflate(1),d->d.getItemStack().is(empty)).isEmpty(),"No empty on games table");
                p.stopRiding();
                p.snapTo(Vec3.atBottomCenterOf(t.at(lot,0,1,3)),0,0);
                h.assertTrue(Seat.sit(w,t.at(lot,1,1,3),p,true),"Bar stool unavailable");
                drink(p,"cider");
                h.assertTrue(p.getInventory().countItem(Ages.item("cider"))==0&&!w.getEntitiesOfClass(Display.ItemDisplay.class,
                    new AABB(bar).inflate(1),d->d.getItemStack().is(empty)).isEmpty(),"No empty at bar");
            })
            .thenWaitUntil(()->h.assertTrue(BarCounter.count(w.getBlockState(shelf))==4&&
                !ServingTray.away(w.getBlockState(tray))&&!Dining.carrying(keeper),"Mugs or tray still out"))
            .thenExecute(()->{
                p.stopRiding();
                w.getServer().getPlayerList().remove(p);
                keeper.discard();
                chunk.setAllStarts(starts);
                chunk.setAllReferences(refs);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
                h.setTime(clock);
            }).thenSucceed();
    }
}
