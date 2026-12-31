package ages.town;

import ages.Ages;
import ages.TestMouse;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import static ages.town.Resident.Trade.TAVERN;

/** Follow the customer's route from the public aisle through a complete bar order. */
public final class TavernServiceTest implements FabricClientGameTest {
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("BAR "+what);
    }

    @Override public void runTest(ClientGameTestContext c){
        var warnings=new ArrayList<String>();
        ClientReceiveMessageEvents.GAME.register((text,overlay)->{
            if(text.getContents() instanceof TranslatableContents tr&&tr.getKey().startsWith("build.too"))
                warnings.add(text.getString());
        });
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("gamemode creative @a");
            test.runCommand("time set 10600");
            BlockPos[] bar=new BlockPos[2];
            var drinks=new ArrayList<String>();
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(Design.visit(p,"tavern")==1,"missing tavern");
                var t=Town.find(w,p.blockPosition());
                var lot=t.plan.taverns.getFirst();
                drinks.addAll(ages.Beverages.drinks(t.plan.pub(lot)).stream().filter(ages.Beverages.ALCOHOL::contains).toList());
                check(drinks.size()>=3,"house drinks");
                int row=t.plan.stools(lot)[0];
                bar[0]=t.at(lot,1,1,row);
                bar[1]=t.at(lot,3,1,3);
                var aisle=t.at(lot,0,1,row);
                p.teleportTo(w,aisle.getX()+.5,aisle.getY()+.1,aisle.getZ()+.5,Set.of(),0,0,false);
                p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,60));
                var ale=Market.goods.get("ale");
                var before=Ledger.read(w,t);
                check(Ledger.serve(w,t,(int)(2-before.day()),true)==ale.item()
                    &&Ledger.read(w,t).stock(ale)==before.stock(ale)-1,"guest stock deduction");
            });
            c.waitTicks(90);
            c.getInput().lookAt(bar[0]);
            c.waitFor(mc->mc.hitResult instanceof BlockHitResult hit&&hit.getBlockPos().equals(bar[0]),80);
            c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            c.waitFor(mc->mc.player.getVehicle() instanceof BenchSeat,100);
            c.waitTicks(8);
            c.runOnClient(mc->check(warnings.isEmpty(),"mount triggered "+warnings));
            c.takeScreenshot("bar-stool");
            test.runCommand("gamemode survival @a");
            c.getInput().lookAt(bar[1].above());
            // Idle polishing now moves between shelves. Greet the keeper
            // when they come back to the serving window.
            c.waitFor(mc->mc.hitResult instanceof EntityHitResult hit&&hit.getEntity() instanceof Resident r
                &&r.trade()==TAVERN&&r.getMainHandItem().isEmpty()&&!Dining.carrying(r),400);
            c.runOnClient(mc->mc.gui.hud.getChat().clearMessages(false));
            c.waitTicks(4);
            c.takeScreenshot("tavern-keeper");
            c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(8);
            c.takeScreenshot("tavern-menu");
            for(int i=0;i<drinks.size();i++){
                String name=drinks.get(i);
                var item=Ages.item(name);
                int slot=10+i;
                c.runOnClient(mc->check(mc.player.containerMenu.getSlot(slot).getItem().is(item),"offer "+name));
                int expected=test.computeOnServer(s->{
                    var w=s.overworld();var p=w.players().getFirst();
                    var t=Town.find(w,p.blockPosition());
                    return new Purse(p).balance()-Market.goods.get(name).price(t,Ledger.read(w,t));
                });
                c.runOnClient(mc->check(mc.player.containerMenu.getSlot(6).getItem().isEmpty(),"tavern serves customers only"));
                TestMouse.trade(c,40+(i%2)*190,56+(i/2)*29);
                c.waitTicks(8);
                test.runOnServer(s->{
                    var p=s.overworld().players().getFirst();
                    var purse=new Purse(p);
                    check(p.getInventory().countItem(item)==1&&purse.balance()==expected,"order and payment "+name);
                });
            }
            c.getInput().pressKey(InputConstants.KEY_ESCAPE);
            c.waitFor(mc->mc.gui.screen()==null,60);
            for(int i=0;i<drinks.size();i++){
                String name=drinks.get(i);
                var item=Ages.item(name);
                var stack=new ItemStack(item);
                check(stack.getUseAnimation()==ItemUseAnimation.DRINK&&stack.has(DataComponents.FOOD)
                    &&!stack.has(DataComponents.USE_REMAINDER),"drink components "+name);
                c.getInput().pressKey(InputConstants.KEY_1+i);
                c.waitFor(mc->mc.player.getMainHandItem().is(item),80);
                c.getInput().lookAt(bar[1].above());
                c.waitTicks(12);
                c.takeScreenshot("mug-"+name);
                c.getInput().lookAt(0,-65);
                c.waitTicks(3);
                c.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_RIGHT,40);
                c.waitFor(mc->mc.player.getMainHandItem().isEmpty(),60);
                test.runOnServer(s->{
                    var p=s.overworld().players().getFirst();var purse=new Purse(p);
                    check(p.getInventory().countItem(item)==0&&purse.count(Items.GLASS_BOTTLE)==0
                        &&purse.count(Ages.item("copper_tankard"))==0,"empty hand "+name);
                });
                System.out.println("BAR bought and drank "+name+" in Survival");
            }
            c.getInput().holdKeyFor(o->o.keyShift,4);
            c.waitFor(mc->!mc.player.isPassenger(),60);
            c.runOnClient(mc->check(warnings.isEmpty(),"unexpected building limit "+warnings));
            System.out.println("BAR stool, service, stock and dismount passed");
        }
    }
}
