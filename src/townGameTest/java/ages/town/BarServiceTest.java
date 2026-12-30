package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.ServingTray;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A generated B1 has a single keeper, two long benches and no dedicated waiter. */
public final class BarServiceTest {
    private static Plan village(int y){
        int[] survey=new int[Plan.SIZE*Plan.SIZE];
        Arrays.fill(survey,y);
        for(int seed=0;seed<100;seed+=10){
            var plan=new Plan(survey,seed,y-3,Plan.CURRENT,District.Size.VILLAGE);
            if(!plan.taverns.isEmpty()&&plan.longTrestle(plan.taverns.getFirst()))return plan;
        }
        throw new AssertionError("Missing B1 village lot");
    }

    private static int stock(ServerLevel w,Town town,Plan.Lot lot){
        int total=0;
        for(int u=1;u<lot.span();u++)for(int v=1;v<lot.depth();v++)
            total+=Math.max(0,BarCounter.count(w.getBlockState(town.at(lot,u,1,v))));
        return total;
    }

    private static int order(GameTestHelper h,ServerPlayer p){
        var menu=p.getAttached(Dining.PANEL);
        var ale=menu.stream().filter(line->line.startsWith("ale ")).findFirst().orElseThrow();
        h.assertTrue(Council.run(p,"dine order "+menu.getFirst()+" ale")==1,"Keeper rejected quoted ale");
        return Integer.parseInt(ale.split(" ")[1]);
    }

    @GameTest(maxTicks=2600,padding=24) public void keeperRoundTrip(GameTestHelper h){
        var w=h.getLevel();
        // Place the building above the empty test enclosure, in its ticking chunk.
        var anchor=h.absolutePos(new BlockPos(3,24,3));
        var chunk=w.getChunkAt(anchor);
        var cp=chunk.getPos();
        int y=anchor.getY();
        var plan=village(y);
        var lot=plan.taverns.getFirst();
        var center=cp.getMiddleBlockPosition(y).offset(-lot.X(0,5),0,-lot.Z(0,5));
        var piece=new TownPiece(center,plan,y,y+22);
        var town=piece.town();
        var structure=w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(TownPreview.ID);
        var starts=new HashMap<>(chunk.getAllStarts());
        var references=new HashMap<>(chunk.getAllReferences());
        var books=w.getAttached(Commerce.BOOKS);
        long clock=w.getOverworldClockTime();
        h.setTime(11000);
        // Supply the normal structure lookup for this chunk only, clipping generation to the tavern.
        chunk.setStartForStructure(structure,new StructureStart(structure,cp,0,new PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(structure,cp.pack());
        var bounds=BoundingBox.fromCorners(town.at(lot,-6,0,-2),town.at(lot,6,22,12));
        new Mason(w,bounds,town.x,town.z).build(plan);
        var chair=town.at(lot,-2,1,7);
        var table=town.at(lot,-3,1,7);
        var station=Taproom.trayStation(town,lot);
        var outside=town.at(lot,0,1,-2);
        if(w.isEmptyBlock(outside.below()))w.setBlockAndUpdate(outside.below(),Blocks.STONE.defaultBlockState());
        var keepers=w.getEntitiesOfClass(Resident.class,new AABB(chair).inflate(15),
            r->r.trade()==Resident.Trade.TAVERN&&town.at(lot,3,1,3).equals(r.workplace()));
        h.assertTrue(Town.find(w,chair)==town&&keepers.size()==1,"Expected one real B1 keeper and a registered lot");
        var keeper=keepers.getFirst();
        int full=stock(w,town,lot);
        h.assertTrue(full>0&&ServingTray.isStation(w.getBlockState(station))&&!ServingTray.away(w.getBlockState(station)),
            "Starting tray or shelf stock missing");
        var p=h.makeMockServerPlayerInLevel();
        // The connected GameTest player reports Creative even when the server default is Survival.
        GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
        p.getInventory().clearContent();
        p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,60));
        p.snapTo(Vec3.atBottomCenterOf(town.at(lot,-1,1,7)),0,0);
        h.assertTrue(Seat.sit(w,chair,p,true)&&Dining.call(p)==1,"Planned bench must allow table service");
        var ale=Ages.item("ale");
        var empty=Ages.item("empty_tankard");
        int[] cost={0};
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(p.getAttached(Dining.PANEL)!=null,"Waiting for keeper to take the order"))
            .thenExecute(()->{
                h.assertTrue(keeper.entityTags().contains(Dining.STAFF)&&keeper.distanceToSqr(p)<9,
                    "The keeper should take the order at the table");
                cost[0]=order(h,p);
                h.assertTrue(new Purse(p).balance()==60,"Charged before delivery");
            })
            .thenWaitUntil(()->h.assertTrue(ServingTray.away(w.getBlockState(station))
                &&stock(w,town,lot)==full-1,"Expected the tray and one mug to leave the counter"))
            .thenWaitUntil(()->h.assertTrue(p.getInventory().countItem(ale)==1,"Waiting for ale delivery"))
            .thenExecute(()->{
                h.assertTrue(new Purse(p).balance()==60-cost[0]&&stock(w,town,lot)==full-1,"Incorrect payment or stock");
                var inv=p.getInventory();
                for(int slot=0;slot<inv.getContainerSize();slot++)if(inv.getItem(slot).is(ale)){
                    inv.setItem(slot,inv.getItem(slot).finishUsingItem(w,p));
                    break;
                }
                h.assertTrue(inv.countItem(ale)==0&&inv.countItem(empty)==0,"Drink or duplicate mug still in inventory");
            })
            .thenWaitUntil(()->h.assertTrue(w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table).inflate(1),
                d->d.getItemStack().is(empty)).size()==1,"One empty tankard should remain on the table"))
            .thenWaitUntil(()->h.assertTrue(w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table).inflate(1),
                d->d.getItemStack().is(empty)).isEmpty()&&stock(w,town,lot)==full
                &&!ServingTray.away(w.getBlockState(station)),"Waiting for mug collection and return to shelf"))
            // Leave during a second delivery, after the mug has physically left the shelf.
            .thenExecute(()->h.assertTrue(Dining.call(p)==1,"Could not request a second order"))
            .thenWaitUntil(()->h.assertTrue(p.getAttached(Dining.PANEL)!=null,"Waiting for second menu"))
            .thenExecute(()->order(h,p))
            .thenWaitUntil(()->h.assertTrue(stock(w,town,lot)==full-1&&ServingTray.away(w.getBlockState(station)),
                "Waiting for second pickup"))
            .thenExecute(()->{
                p.stopRiding();
                p.snapTo(Vec3.atBottomCenterOf(outside),0,0);
            })
            .thenWaitUntil(()->h.assertTrue(!Dining.quiet(p)&&stock(w,town,lot)==full
                &&!ServingTray.away(w.getBlockState(station)),"Cancelled order did not return its mug and tray"))
            .thenExecute(()->{
                h.assertTrue(new Purse(p).balance()==60-cost[0]&&p.getInventory().countItem(ale)==0,
                    "Cancelled order charged or delivered");
                h.assertTrue(Dining.muted(p,table.getX()+.5,table.getY()+1,table.getZ()+.5)
                    &&!Dining.muted(p,p.getX(),p.getY(),p.getZ()),"Meal sound bounds outside the tavern");
                w.getServer().getPlayerList().remove(p);
                keeper.discard();
                chunk.setAllStarts(starts);
                chunk.setAllReferences(references);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
                h.setTime(clock);
            })
            .thenSucceed();
    }
}
