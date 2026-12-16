package ages;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;

// Drive the same server-side interactions as a client. Only vanilla/Fabric
// types here, so the same tests work against an isolated release JAR.
final class TradeTest {
    static void check(boolean condition,String what){
        if(!condition)throw new AssertionError("COMMERCE "+what);
    }
    static Item coin(boolean gold){return Ages.item(gold?"gold_coin":"nickel_coin");}
    static int count(ServerPlayer p,Item item){
        return p.getInventory().getNonEquipmentItems().stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    static int balance(ServerPlayer p){return count(p,coin(true))*10+count(p,coin(false));}
    static void click(ServerPlayer p,int slot,int button){
        var menu=p.containerMenu;
        check(menu!=p.inventoryMenu&&menu.stillValid(p),"closed menu "+slot);
        menu.clicked(slot,button,ContainerInput.PICKUP,p);
    }
    static ItemStack icon(ServerPlayer p,int slot){return p.containerMenu.getSlot(slot).getItem();}
    static void shop(ServerPlayer p,String role){
        p.closeContainer();
        for(var e:p.level().getAllEntities())if(e instanceof Mob m&&m.getName().getString().endsWith(" "+role)){
            p.teleportTo(m.getX(),m.getY()+1,m.getZ());
            m.interact(p,InteractionHand.MAIN_HAND,m.position());
            check(p.containerMenu!=p.inventoryMenu&&p.containerMenu.stillValid(p),"shop "+role+" "+m.position()+" "+m.getMainHandItem());
            return;
        }
        throw new AssertionError("Missing "+role);
    }
    static InteractionResult use(ServerPlayer p,BlockPos pos){
        return UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
    }
    static boolean mayBreak(ServerPlayer p,BlockPos pos){
        var w=p.level();
        return net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker()
            .beforeBlockBreak(w,p,pos,w.getBlockState(pos),w.getBlockEntity(pos));
    }
    static void board(ServerPlayer p){
        p.closeContainer();
        p.teleportTo(-6859.5,68,73.5);
        use(p,new BlockPos(-6860,68,75));
        check(p.containerMenu!=p.inventoryMenu&&icon(p,10).getCount()==1,"board");
    }
    static void shot(ClientGameTestContext c,String name){
        c.waitTicks(12);
        c.takeScreenshot(TestScreenshotOptions.of(name));
    }
    static ServerPlayer customer(ServerPlayer host){
        var level=host.level();
        var second=new ServerPlayer(level.getServer(),level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Guest"),
                net.minecraft.server.level.ClientInformation.createDefault()){
            @Override public OptionalInt openMenu(MenuProvider provider){
                containerMenu=provider.createMenu(42,getInventory(),this);
                return OptionalInt.of(42);
            }
            @Override public void sendOverlayMessage(Component text){}
            @Override public void sendSystemMessage(Component text){}
        };
        second.setPos(-6859.5,68,73.5);
        return second;
    }
    static void run(ClientGameTestContext c,TestServerContext server){
        server.runCommand("tp @a -6856 93 72");
        c.waitTicks(280);
        server.runCommand("gamemode creative @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            var inv=p.getInventory();
            inv.clearContent();
            inv.setItem(0,new ItemStack(Items.WHEAT,10));
            var w=p.level();
            int frames=0,visitors=0;
            for(var entity:w.getAllEntities()){
                if(entity.entityTags().contains("crafttheages_display"))frames++;
                if(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("crafttheages:visitor"))visitors++;
            }
            check(frames>=20&&visitors>0,"frames and visitors "+frames+" / "+visitors);
            System.out.println("COMMERCE displays "+frames+" visitors "+visitors);
            check(!mayBreak(p,new BlockPos(-6860,68,75))&&!mayBreak(p,new BlockPos(-6860,68,76)),"board and backing");
            check(!mayBreak(p,new BlockPos(-6844,64,31)),"unclaimed plot");
            var stall=new BlockPos(-6861,67,69);
            check(w.getBlockEntity(stall) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,"numbered stall");
            p.teleportTo(-6860.5,67,70.5);
            use(p,stall);
            check(icon(p,13).getHoverName().getString().contains("Rent stall 1"),"stall interaction");
            click(p,47,0);
            shop(p,"Baker");
            check(icon(p,12).is(Items.WHEAT),"wheat offer");
            p.containerMenu.clicked(12,0,ContainerInput.QUICK_MOVE,p);
            check(count(p,Items.WHEAT)==10&&balance(p)==0,"shift-click");
            click(p,5,0);
            click(p,12,0);
            click(p,5,0);
            check(count(p,Items.WHEAT)==5&&balance(p)>=5,"earn from harvest");
            for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.DIRT,64));
            inv.setItem(0,new ItemStack(coin(true),3));
            click(p,10,0);
            check(balance(p)==30&&count(p,Items.BREAD)==0,"reject full inventory");
            inv.clearContent();
            inv.setItem(0,new ItemStack(coin(true),8));
            click(p,10,0);
            check(balance(p)>70&&balance(p)<80&&count(p,Items.BREAD)==1,"pay with change");
            System.out.println("COMMERCE market sales, bulk, purchase, change, full inventory and shift clicks OK");
            shop(p,"Blacksmith");
            check(icon(p,10).is(Items.COPPER_INGOT),"smith");
            int before=balance(p);
            click(p,12,0);
            check(balance(p)==before&&count(p,Items.IRON_INGOT)==0,"iron discovery required");
            click(p,53,0);
            check(!icon(p,10).isEmpty(),"catalog page two");
            click(p,45,0);
        });
        shot(c,"smithTrade");
        c.runOnClient(mc->{
            var screen=mc.gui.screen();
            check(screen!=null,"trade screen");
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
                (screen.width-Math.min(406,screen.width-10))/2+15,(screen.height-226)/2+55,
                new net.minecraft.client.input.MouseButtonInfo(0,0)),false);
        });
        c.waitTicks(10);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(count(p,Items.COPPER_INGOT)==1,"client purchase");
            Journal.produced(p,new ItemStack(Items.IRON_INGOT));
            click(p,12,0);
            check(count(p,Items.IRON_INGOT)==1,"unlocked iron");
            shop(p,"Innkeeper");
            int before=balance(p);
            click(p,38,0);
            click(p,38,0);
            click(p,42,0);
            check(balance(p)==before-6,"room charged once");
            System.out.println("COMMERCE progression and room rental OK");
        });
        shot(c,"innTrade");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            board(p);
            int before=balance(p);
            int coins=count(p,coin(false));
            click(p,7,0);
            check(count(p,coin(false))==coins+10,"gold to nickel");
            click(p,8,0);
            check(count(p,coin(false))==coins,"nickel to gold");
            check(balance(p)==before,"exchange");
            var supply=icon(p,10).getItem();
            p.getInventory().setItem(5,new ItemStack(supply,16));
            click(p,10,0);
            int after=balance(p);
            click(p,10,0);
            check(after>before&&balance(p)==after&&count(p,supply)==8,"daily order paid once");
        });
        shot(c,"townBoard");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            click(p,15,0);
            check(icon(p,1).is(Items.FILLED_MAP)&&icon(p,10).is(Items.SPRUCE_FENCE_GATE),"gate directory");
        });
        shot(c,"townAtlas");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            click(p,53,0);
            check(!icon(p,10).isEmpty(),"second map page");
            click(p,47,0);
        });
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            int before=balance(p);
            click(p,28,0);
            click(p,13,0);
            check(balance(p)==before-10,"stall fee");
            p.getInventory().setSelectedSlot(6);
            p.getInventory().setItem(6,new ItemStack(Items.OAK_LOG,8));
            click(p,5,0);
            click(p,15,0);
            click(p,13,0);
            check(count(p,Items.OAK_LOG)==0,"escrow goods");
            board(p);
            click(p,28,0);
            check(icon(p,13).is(Items.OAK_LOG),"escrow saved");
            var other=customer(p);
            other.getInventory().setItem(0,new ItemStack(coin(true),1));
            use(other,new BlockPos(-6860,68,75));
            click(other,28,0);
            click(other,13,0);
            check(count(other,Items.OAK_LOG)==1&&balance(other)==4,"customer purchase");
            click(p,13,0);
            check(count(p,Items.OAK_LOG)==0,"stale quote");
            int cash=balance(p);
            click(p,31,0);
            click(p,31,0);
            check(balance(p)==cash+6,"collect once");
            click(p,13,0);
            check(count(p,Items.OAK_LOG)==7,"reclaim remaining goods");
            click(p,35,0);
            System.out.println("COMMERCE daily delivery, exchange and stall escrow OK");
            // Keep a second cheap listing for a morning business purchase.
            board(p);
            click(p,29,0);
            click(p,13,0);
            p.getInventory().setSelectedSlot(6);
            p.getInventory().setItem(6,new ItemStack(Items.WHEAT,8));
            click(p,13,0);
            check(count(p,Items.WHEAT)==0,"morning listing");
            board(p);
            var work=icon(p,13);
            String role=work.getHoverName().getString().substring("Work for ".length());
            click(p,13,0);
            shop(p,role);
            check(icon(p,46).is(work.getItem()),"active delivery for "+role);
            p.getInventory().setItem(4,new ItemStack(work.getItem(),16));
            int old=balance(p);
            click(p,46,0);
            check(balance(p)>old&&icon(p,46).isEmpty(),"job payment");
            old=balance(p);
            click(p,46,0);
            check(balance(p)==old,"no repeat wage");
            System.out.println("COMMERCE paid delivery job OK");
            p.closeContainer();
            p.teleportTo(-6847.5,65,30.5);
            var pos=new BlockPos(-6846,65,30);
            use(p,pos);
            check(p.containerMenu!=p.inventoryMenu,"plot sign "+p.level().getBlockState(pos));
            p.getInventory().clearContent();
            p.getInventory().setItem(0,new ItemStack(coin(true),12));
            check(use(p,new BlockPos(-6844,64,31))==InteractionResult.FAIL,"unclaimed plot protected");
            click(p,31,0);
            check(balance(p)==120,"deed confirmation");
            click(p,31,0);
            check(balance(p)==20&&icon(p,31).isEmpty(),"deed recorded");
            p.closeContainer();
            use(p,pos);
            check(icon(p,31).isEmpty(),"no second owner");
            p.closeContainer();
            check(use(p,new BlockPos(-6844,64,31))!=InteractionResult.FAIL,"owner can use land");
            check(mayBreak(p,new BlockPos(-6844,64,31))&&!mayBreak(other,new BlockPos(-6844,64,31)),"owner and guest building rights");
            check(use(other,new BlockPos(-6844,64,31))==InteractionResult.FAIL,"other player blocked");
            check(use(other,new BlockPos(-6863,73,92))==InteractionResult.FAIL,"other guest blocked");
            System.out.println("COMMERCE second player, stale quote, homestead and room access OK");
        });
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a 1368 105 -1480");
        c.waitTicks(100);
        server.runCommand("tp @a -6856 92 72");
        c.waitTicks(110);
        server.runCommand("gamemode creative @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            board(p);
            check(icon(p,10).getHoverName().getString().contains("Filled"),"orders reloaded");
            var supply=icon(p,10).getItem();
            p.getInventory().setItem(2,new ItemStack(supply,10));
            click(p,10,0);
            check(count(p,supply)==10,"no duplicate payout after revisit");
            p.closeContainer();
            System.out.println("COMMERCE return trip OK");
        });
        server.runCommand("time add 24000");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            board(p);
            var item=icon(p,10).getItem();
            int before=balance(p);
            p.getInventory().setItem(4,new ItemStack(item,10));
            click(p,10,0);
            check(balance(p)>before,"fresh daily order");
            check(icon(p,14).getHoverName().getString().startsWith("Neighbor"),"local standing");
            before=balance(p);
            click(p,29,0);
            click(p,31,0);
            check(balance(p)==before+4,"four morning sales");
            System.out.println("COMMERCE business restock, stall proceeds and standing OK");
            check(use(p,new BlockPos(-6863,73,92))==InteractionResult.FAIL,"unrented in creative");
            var doors=new ArrayList<BlockPos>();
            for(var pos:BlockPos.betweenClosed(-6870,75,82,-6854,75,99)){
                if(p.level().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign){
                    var label=sign.getText(net.minecraft.world.level.block.entity.SignTextSlot.FRONT).getMessages(false);
                    if(label.stream().anyMatch(line->line.getString().endsWith(" room"))){
                        for(var side:Direction.Plane.HORIZONTAL){
                            var door=pos.relative(side).below(2);
                            if(p.level().getBlockState(door).is(net.minecraft.world.level.block.Blocks.SPRUCE_DOOR))doors.add(door.immutable());
                        }
                    }
                }
            }
            check(doors.size()==2&&doors.stream().allMatch(d->use(p,d)==InteractionResult.FAIL),"locked labeled doors "+doors);
            shop(p,"Innkeeper");
            before=balance(p);
            click(p,38,0);
            check(balance(p)==before-6,"rental expires");
            check(doors.stream().filter(d->use(p,d)==InteractionResult.PASS).count()==1,"one guest key");
            p.closeContainer();
            System.out.println("COMMERCE dawn reset OK");
            board(p);
            click(p,13,0);
            check(!icon(p,46).isEmpty(),"drop box");
            p.getInventory().setItem(4,new ItemStack(icon(p,46).getItem(),24));
        });
        server.runCommand("time add 8000");
        c.waitTicks(5);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            board(p);
            int pay=balance(p);
            click(p,46,0);
            check(balance(p)>pay&&icon(p,46).isEmpty(),"after hours drop box");
            p.closeContainer();
            System.out.println("COMMERCE map, access and after hours delivery OK");
        });
        c.waitTicks(8);
        c.runOnClient(mc->{
            var pages=new ArrayList<Component>();
            for(var extra:JournalClient.supplements)extra.accept(mc.player,pages);
            check(pages.stream().anyMatch(n->n.getString().contains("Home ")&&n.getString().contains("Stall 2")
                &&n.getString().contains("Neighbor")),"journal did not sync");
        });
        c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
        c.waitForScreen(PlaytestScreen.class);
        shot(c,"townTests");
        JournalTest.press(c,"Law and bounties");
        JournalTest.press(c,"All sections");
        if(c.computeOnClient(mc->mc.gui.screen().children().stream().anyMatch(e->
            e instanceof net.minecraft.client.gui.components.Button b&&b.getMessage().getString().equals("Show passed"))))
            JournalTest.press(c,"Show passed");
        JournalTest.press(c,"Buying and selling");
        JournalTest.press(c,"First coins");
        JournalTest.press(c,"Pass");
        JournalTest.press(c,"Sections");
        JournalTest.press(c,"Survival");
        JournalTest.press(c,"Towns");
        JournalTest.press(c,"Save report");
        JournalTest.press(c,"Done");
        c.waitTicks(5);
        System.out.println("COMMERCE journal, checklist and session switch OK");
    }
}
