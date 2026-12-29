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
        meet(p,role);
        if(icon(p,1).is(Items.NAME_TAG))click(p,2,0);
    }
    static void meet(ServerPlayer p,String role){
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
    private static String label(ServerPlayer p,int slot){return icon(p,slot).getHoverName().getString();}
    private static String detail(ServerPlayer p,int slot){
        return icon(p,slot).get(net.minecraft.core.component.DataComponents.LORE).lines().getFirst().getString();
    }
    private static int number(String text){return Integer.parseInt(text.replaceAll("[^0-9]",""));}
    private static int quote(ServerPlayer p,int slot){return number(label(p,slot));}
    private static int bid(ServerPlayer p,int slot){
        return Integer.parseInt(icon(p,slot).get(net.minecraft.core.component.DataComponents.LORE).lines().get(2).getString());
    }
    static void council(ServerPlayer p,String input){
        p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(),"ages "+input);
    }
    static void beta(ServerPlayer p){
        var inv=p.getInventory();
        inv.clearContent();
        council(p,"career baker");
        council(p,"charter");
        check(balance(p)==0,"failed charter");
        inv.setItem(0,new ItemStack(coin(true),20));
        inv.setItem(1,new ItemStack(Items.WHEAT,6));
        inv.setItem(2,new ItemStack(Items.BRICK,16));
        council(p,"charter");
        check(balance(p)==140,"charter debit");
        council(p,"charter");
        check(balance(p)==140,"no duplicate charter");
        council(p,"shift");
        int paid=balance(p);
        council(p,"shift");
        check(paid>140&&balance(p)==paid&&count(p,Items.WHEAT)==4,"one shift");
        council(p,"supply");
        council(p,"make");
        council(p,"collect");
        council(p,"collect");
        check(count(p,Items.BREAD)==1&&count(p,Items.WHEAT)==0,"stable workshop stock");
        council(p,"hire");
        for(int i=0;i<4;i++)council(p,"fund granary");
        check(balance(p)==paid-66&&count(p,Items.BRICK)==4,"capped project and payroll");
        council(p,"guild");
        council(p,"works");
        council(p,"land");
        council(p,"town");
        council(p,"map");
        var second=customer(p);
        second.getInventory().setItem(0,new ItemStack(coin(true),20));
        var pos=new BlockPos(-6844,64,31);
        // Exercise trust through the same menu purchase and commands as a player.
        var open=new BlockPos(-6878,65,14);
        second.setPos(open.getX(),open.getY(),open.getZ());
        use(second,open);
        check(second.containerMenu!=second.inventoryMenu,"second plot sign");
        click(second,31,0);click(second,31,0);
        second.containerMenu=second.inventoryMenu;
        var inside=new BlockPos(-6880,64,13);
        check(mayBreak(second,inside)&&!mayBreak(p,inside),"second deed");
        String name=p.getGameProfile().name();
        council(second,"trust "+name);
        check(mayBreak(p,inside),"trusted build");
        council(second,"revoke "+name);
        check(!mayBreak(p,inside)&&mayBreak(p,pos),"revoked build");
        council(second,"career carpenter");
        council(second,"charter");
        council(second,"partner "+name);
        inv.setItem(6,new ItemStack(Items.OAK_LOG,8));
        council(p,"supply Guest");
        check(count(p,Items.OAK_LOG)==8,"offline partner safe");
        board(p);
        int deeds=0;
        for(int i=35;i<=43;i++)if(icon(p,i).is(Items.SPRUCE_FENCE))deeds++;
        check(deeds==7,"seven city deeds "+deeds);
        p.closeContainer();
        inv.clearContent();
        inv.setItem(0,new ItemStack(coin(true),6));
        inv.setItem(1,new ItemStack(Items.BRICK,12));
        for(int i=0;i<3;i++)council(p,"fund guildhall");
        board(p);
        check(icon(p,42).is(Items.SPRUCE_FENCE),"growth unlocks extra land");
        p.closeContainer();
        System.out.println("BETA seven city deeds and expansion OK");
        inv.clearContent();
        System.out.println("BETA charter, shifts, inventory, payroll, public works, trust and revocation OK");
    }
    private static void budget(ServerPlayer p){
        var inv=p.getInventory();
        int before=balance(p),budget=number(detail(p,1));
        var flour=icon(p,11).getItem();
        var stock=icon(p,11).get(net.minecraft.core.component.DataComponents.LORE).lines().get(1).getString().split("/");
        int room=number(stock[2])-number(stock[1]);
        inv.setItem(3,new ItemStack(flour,64));
        for(int i=0;i<room;i+=5){
            int unit=bid(p,11),amount=Math.min(5,room-i);
            click(p,11,0);
            for(int j=1;j<amount;j++)click(p,12,0);
            click(p,31,0);
            before+=amount*unit;
            budget-=amount*unit;
            check(balance(p)==before&&number(detail(p,1))==budget,"merchant till "+i);
        }
        click(p,11,0);
        check(room>=10&&balance(p)==before&&count(p,flour)==64-room
            &&number(detail(p,1))==budget&&label(p,49).contains("stock is full"),"full stock refusal");
        click(p,47,0);
        click(p,2,0);
        System.out.println("COMMERCE batch bids, budget and storage limits OK");
    }
    static void afterRestart(ClientGameTestContext c,TestServerContext server,int coins){
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(balance(p)==coins&&coins>0,"restart purse");
            check(mayBreak(p,new BlockPos(-6844,64,31))&&!mayBreak(customer(p),new BlockPos(-6844,64,31)),"restart deed");
            board(p);
            check(icon(p,10).getHoverName().getString().startsWith("Filled"),"restart order");
            check(icon(p,13).getHoverName().getString().startsWith("Completed"),"restart job");
            click(p,29,0);
            check(icon(p,13).is(Items.WHEAT),"restart stall owner and contents");
            int before=count(p,Items.WHEAT);
            click(p,13,0);
            check(count(p,Items.WHEAT)==before+4,"restart unsold quantity");
            p.closeContainer();
            System.out.println("COMMERCE verified restart of purse, plot, orders, job and stall");
        });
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
            meet(p,"Baker");
            check(icon(p,1).is(Items.NAME_TAG)&&!icon(p,6).isEmpty(),"merchant greeting");
        });
        shot(c,"counter-welcome");
        TestMouse.trade(c,240,122);
        shot(c,"merchant-bids");
        TestMouse.trade(c,25,69);
        shot(c,"merchant-quote");
        TestMouse.trade(c,24,207);
        c.waitTicks(8);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            var inv=p.getInventory();
            check(icon(p,1).is(Items.BUNDLE)&&icon(p,10).is(Items.WHEAT)&&label(p,49).contains("No goods"),"declined quote");
            p.containerMenu.clicked(10,0,ContainerInput.QUICK_MOVE,p);
            check(count(p,Items.WHEAT)==10&&balance(p)==0,"shift-click");
            var altered=new ItemStack(Items.WHEAT,6);
            altered.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("Seed stock"));
            inv.setItem(0,altered);
            click(p,10,0);
            check(count(p,Items.WHEAT)==6&&balance(p)==0,"renamed stack declined");
            inv.setItem(0,new ItemStack(Items.WHEAT,6));
            int earnings=bid(p,10);
            click(p,10,0);
            check(icon(p,1).is(Items.PAPER)&&balance(p)==0,"offer without exchange");
            var here=p.position();
            p.teleportTo(here.x,here.y()+3,here.z);
            click(p,31,0);
            check(balance(p)==0&&count(p,Items.WHEAT)==6&&label(p,49).contains("counter"),"no sale from upstairs");
            p.teleportTo(here.x,here.y,here.z);
            inv.setItem(0,altered);
            click(p,31,0);
            check(icon(p,1).is(Items.BUNDLE)&&balance(p)==0&&count(p,Items.WHEAT)==6,"stale inventory declined");
            inv.setItem(0,new ItemStack(Items.WHEAT,6));
            click(p,10,0);
            click(p,31,0);
            click(p,31,0);
            check(count(p,Items.WHEAT)==5&&balance(p)==earnings,"single sale");
            earnings+=5*bid(p,10);
            click(p,10,0);
            click(p,14,0);
            click(p,31,0);
            check(count(p,Items.WHEAT)==0&&balance(p)==earnings,"bulk harvest");
            budget(p);
            for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.DIRT,64));
            inv.setItem(0,new ItemStack(coin(true),3));
            click(p,10,0);
            check(balance(p)==30&&count(p,Items.BREAD)==0,"reject full inventory");
            inv.clearContent();
            inv.setItem(0,new ItemStack(coin(true),8));
            int price=quote(p,10);
            click(p,10,0);
            check(balance(p)==80-price&&count(p,coin(false))==10-price&&count(p,Items.BREAD)==1,"pay with change");
            System.out.println("COMMERCE market sales, bulk, purchase, change, full inventory and shift clicks OK");
            shop(p,"Blacksmith");
            check(icon(p,10).is(Items.COPPER_INGOT),"smith");
            inv.setItem(8,new ItemStack(coin(true),30));
            var pick=icon(p,13).getItem();
            check(BuiltInRegistries.ITEM.getKey(pick).getPath().equals("copper_pickaxe"),"first tool");
            int cost=quote(p,13),cash=balance(p);
            click(p,13,0);
            check(count(p,pick)==1&&balance(p)==cash-cost,"single tool from limited stock");
            click(p,5,0);
            click(p,13,0);
            check(count(p,pick)==1&&balance(p)==cash-cost,"oversize purchase blocked");
            click(p,5,0);
            int before=balance(p);
            click(p,12,0);
            check(balance(p)==before&&count(p,Items.IRON_INGOT)==0,"iron discovery required");
            click(p,53,0);
            check(!icon(p,10).isEmpty(),"catalog page two");
            click(p,45,0);
        });
        shot(c,"smithTrade");
        TestMouse.trade(c,15,55);
        c.waitTicks(10);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(count(p,Items.COPPER_INGOT)==1,"client purchase");
            Journal.produced(p,new ItemStack(Items.IRON_INGOT));
            click(p,12,0);
            check(count(p,Items.IRON_INGOT)==1,"unlocked iron");
            shop(p,"Innkeeper");
            check(icon(p,6).isEmpty(),"inn serves customers only");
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
            for(int slot:new int[]{11,12}){
                p.getInventory().setItem(slot,new ItemStack(icon(p,slot).getItem(),16));
                int cash=balance(p);
                click(p,slot,0);
                check(balance(p)>cash&&label(p,slot).startsWith("Filled"),"order "+slot);
                cash=balance(p);
                click(p,slot,0);
                check(balance(p)==cash,"repeat order "+slot);
            }
            check(label(p,14).startsWith("Neighbor"),"three deliveries");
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
            board(p);
            click(p,29,0);
            click(p,13,0);
            check(balance(p)==before-10&&label(p,13).startsWith("Rent stall"),"no second lease");
            board(p);
            click(p,28,0);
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
            other.containerMenu=other.inventoryMenu;
            other.getInventory().setItem(2,new ItemStack(coin(true),1));
            use(other,new BlockPos(-6860,68,75));
            click(other,28,0);
            click(other,13,0);
            check(balance(other)==4&&icon(other,13).is(Items.ITEM_FRAME),"released stall leased by second player");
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
            beta(p);
            System.out.println("COMMERCE second player, stale quote, homestead and room access OK");
        });
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a 1368 105 -1480");
        c.waitTicks(170);
        server.runCommand("gamemode creative @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.teleportTo(1364.5,71,-1478.5);
            use(p,new BlockPos(1364,71,-1477));
            check(label(p,14).startsWith("Visitor"),"standing scoped to city");
            p.closeContainer();
        });
        server.runCommand("gamemode spectator @a");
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
            p.closeContainer();
            p.teleportTo(-6859.5,68,73.5);
            int before=count(p,Items.BREAD);
            council(p,"collect");
            check(count(p,Items.BREAD)==before+1,"paid assistant at dawn");
            council(p,"town");
            System.out.println("BETA paid dawn production OK");
        });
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
            click(p,31,0);
            check(balance(p)==before+4&&detail(p,13).endsWith("4"),"four morning sales, one collection");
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
            var other=customer(p);
            check(doors.stream().allMatch(d->use(other,d)==InteractionResult.FAIL),"second player lacks door key");
            int allowed=0,locked=0;
            for(var pos:BlockPos.betweenClosed(-6873,73,82,-6850,73,100)){
                if(!(p.level().getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.AbstractBedBlock))continue;
                if(use(other,pos)==InteractionResult.FAIL){
                    if(use(p,pos)==InteractionResult.PASS)allowed++;else locked++;
                }
            }
            check(allowed==2&&locked>=2,"both halves of rented and locked beds "+allowed+"/"+locked);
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
        JournalTest.press(c,"All sections");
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
