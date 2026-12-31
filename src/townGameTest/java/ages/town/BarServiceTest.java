package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.Beverages;
import ages.Decor;
import ages.ServingTray;
import ages.Vessel;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BarServiceTest {
    @GameTest(padding=24) public void generatedAlehouses(GameTestHelper h){
        var w=h.getLevel();
        var anchor=h.absolutePos(new BlockPos(3,24,3));
        int y=anchor.getY();
        var center=w.getChunkAt(anchor).getPos().getMiddleBlockPosition(y);
        // Rebuild only the ground floor inside the same ticking chunk for each orientation.
        for(int d:new int[]{8,11,14})for(var back:Direction.Plane.HORIZONTAL){
            int width=d==14?6:5;
            var lot=new Plan.Lot(0,40,back.getStepX(),back.getStepZ(),width,d,y,0,3,0);
            var town=new Town(new Plan(lot,1,Plan.CURRENT),center.getX()-lot.X(0,d/2),center.getZ()-lot.Z(0,d/2));
            var bounds=BoundingBox.fromCorners(town.at(lot,1-width,0,1),town.at(lot,width-1,2,d-1));
            new Mason(w,bounds,town.x,town.z).build(town.plan);
            for(var worker:w.getEntitiesOfClass(Resident.class,new AABB(center).inflate(8)))worker.discard();
            var layout=new BarLayout(w,town,lot);
            int row=d==8?5:d==11?7:12;
            var tray=town.at(lot,2,2,row);
            h.assertTrue(tray.equals(layout.station())&&town.at(lot,3,1,row).equals(layout.approach(tray))
                &&BarCounter.count(w.getBlockState(tray.below()),d==8?Vessel.TANKARD:Vessel.GLASS)==4,
                "Missing or inaccessible alehouse tray "+lot);
            var basin=town.at(lot,d==8?4:d==11?2:5,1,d==8?5:10);
            h.assertTrue(basin.equals(layout.basin(tray))
                &&town.at(lot,d==14?4:3,1,d==8?5:10).equals(layout.approach(basin)),
                "Missing or inaccessible wash basin "+lot);
            int cabinets=0;
            for(int v=1;v<d;v++){
                var pos=town.at(lot,width-1,1,v);
                if(!Decor.id(w.getBlockState(pos)).equals("back_bar_cabinet"))continue;
                cabinets++;
                h.assertTrue(town.at(lot,width-2,1,v).equals(layout.approach(pos)),"Blocked cabinet "+pos);
            }
            h.assertTrue(cabinets==(d==8?3:d==11?10:5)&&layout.cabinet(tray)!=null,"Missing cabinets "+lot);
            for(var drink:Beverages.drinks(0)){
                var tap=layout.tap(drink);
                h.assertTrue(tap!=null&&tap.equals(Taproom.cask(town,lot,drink))
                    &&w.getBlockState(tap).equals(Decor.state(Beverages.cask(drink),
                        Hours.v(town,lot,tap)==13?back.getOpposite():back.getClockWise())),"Unusable "+drink+" "+lot);
            }
            for(var kind:new Vessel[]{Vessel.GLASS,Vessel.TANKARD})
                h.assertTrue(Tankards.shelf(w,town,lot,kind)!=null,"Missing "+kind+" shelf "+lot);
            for(int v:town.plan.stools(lot))
                h.assertTrue(Seat.intact(w,town.at(lot,1,1,v))&&w.isEmptyBlock(town.at(lot,2,2,v)),"Blocked stool "+v+" "+lot);
            for(var seat:town.seats())h.assertTrue(Seat.intact(w,seat.pos()),"Missing surveyed seat "+seat);
        }
        h.succeed();
    }

    // A generated B1 has a single keeper, two long benches and no dedicated waiter.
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

    static int price(ServerPlayer p,String key){
        return p.getAttached(Dining.PANEL).stream().filter(line->line.startsWith(key+" "))
            .mapToInt(line->Integer.parseInt(line.split(" ")[1])).findFirst().orElseThrow();
    }

    private static int order(GameTestHelper h,ServerPlayer p){
        var menu=p.getAttached(Dining.PANEL);
        int total=price(p,"ale")+price(p,"bread");
        h.assertTrue(Council.run(p,"dine order "+menu.getFirst()+" ale bread")==1,"Keeper rejected ale and bread");
        return total;
    }

    static List<Display.ItemDisplay> onTable(ServerPlayer p,BlockPos table,String id){
        return p.level().getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table.above()).inflate(.01),
            d->d.isAlive()&&d.blockPosition().equals(table.above())&&d.getItemStack().is(Ages.item(id)));
    }

    static void pickup(GameTestHelper h,ServerPlayer p,BlockPos table,String id){
        var items=onTable(p,table,id);
        var inv=p.getInventory();
        h.assertTrue(items.size()==1&&inv.countItem(Ages.item(id))==0,"Expected one physical "+id+" on table");
        var point=items.getFirst().position();
        var hit=new BlockHitResult(new Vec3(point.x,table.getY()+1,point.z),Direction.UP,table,false);
        var result=UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,hit);
        var item=id.startsWith("plated_")?Market.goods.get(id.substring(7)).item():Ages.item(id);
        h.assertTrue(result.consumesAction()&&inv.countItem(item)==1&&onTable(p,table,id).isEmpty(),
            "Right-click did not take exactly one "+id);
    }

    static void consume(GameTestHelper h,ServerPlayer p,String id,String empty,BlockPos top){
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            var stack=inv.getItem(i);
            if(!stack.is(Ages.item(id)))continue;
            inv.setItem(i,stack.finishUsingItem(p.level(),p));
            h.assertTrue(inv.countItem(Ages.item(id))==0&&inv.countItem(Ages.item(empty))==0&&onTable(p,top,empty).size()==1,
                "Expected one "+empty+" on the surface after finishing "+id);
            return;
        }
        throw new AssertionError("Missing "+id);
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
        var original=Taproom.trayStation(town,lot);
        var station=town.at(lot,2,2,5);
        h.assertTrue(w.isEmptyBlock(station),"No free counter for relocated tray");
        w.setBlockAndUpdate(station,w.getBlockState(original));
        w.setBlockAndUpdate(original,Blocks.AIR.defaultBlockState());
        h.assertTrue(station.equals(BarLayout.station(w,town,lot)),"Keeper did not find relocated tray");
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
            .thenWaitUntil(()->h.assertTrue(TableOrders.waiting(p,table),"Waiting for plated bread and ale"))
            .thenExecute(()->{
                h.assertTrue(new Purse(p).balance()==60-cost[0]&&stock(w,town,lot)==full-1,"Incorrect payment or stock");
                pickup(h,p,table,"plated_bread");
                h.assertTrue(TableOrders.waiting(p,table),"Ale disappeared with the plate");
                pickup(h,p,table,"ale");
                h.assertTrue(!TableOrders.waiting(p,table),"Picked-up order still waiting");
                consume(h,p,"ale","empty_tankard",table);
                h.assertTrue(onTable(p,table,"empty_plate").size()==1&&p.getInventory().countItem(Ages.item("plated_bread"))==0,
                    "The empty plate must stay at the table");
            })
            .thenWaitUntil(()->h.assertTrue(onTable(p,table,"empty_tankard").isEmpty()&&onTable(p,table,"empty_plate").isEmpty()
                &&stock(w,town,lot)==full&&!keeper.entityTags().contains(Dining.STAFF)
                &&!ServingTray.away(w.getBlockState(station)),"Waiting for plate and mug collection and shelf return"))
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
                h.assertTrue(w.isEmptyBlock(original)&&ServingTray.isStation(w.getBlockState(station)),"Tray moved back to generated position");
                h.assertTrue(new Purse(p).balance()==60-cost[0]&&p.getInventory().countItem(ale)==0&&!TableOrders.waiting(p,table),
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
