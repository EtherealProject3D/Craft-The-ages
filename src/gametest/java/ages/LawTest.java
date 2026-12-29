package ages;

import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.AbstractBedBlock;
import static ages.TradeTest.*;

final class LawTest {
    private static Mob loaded(ServerPlayer p,String name){
        for(var e:p.level().getAllEntities())if(e instanceof Mob m&&m.isAlive()&&m.getName().getString().contains(name))return m;
        return null;
    }
    private static Mob find(ServerPlayer p,String name){
        var m=loaded(p,name);
        if(m!=null)return m;
        throw new AssertionError("LAW Missing "+name);
    }
    // On the third conviction and later, banishment moves the player beyond a
    // random town edge. Returning to the board loads the block immediately,
    // but the residents in other chunks may take several ticks to be tracked.
    private static void afterBanishment(ClientGameTestContext c,TestServerContext server,String name,
            java.util.function.BiConsumer<ServerPlayer,Mob> interact){
        for(int i=0;i<40;i++){
            if(server.computeOnServer(s->{
                var p=s.overworld().players().getFirst();
                var m=loaded(p,name);
                if(m==null)return false;
                interact.accept(p,m);
                return true;
            }))return;
            if(i==0)System.out.println("LAW waiting for "+name+" to load after banishment");
            c.waitTicks(5);
        }
        throw new AssertionError("LAW Missing "+name+" after returning to the board");
    }
    private static String label(ServerPlayer p,int i){return icon(p,i).getHoverName().getString();}
    private static void watch(ServerPlayer p,String status){
        board(p);
        click(p,20,0);
        check(label(p,10).equals(status),"LAW expected "+status+", got "+label(p,10));
    }
    private static void cell(ServerPlayer p){
        check(p.level().getBlockState(p.blockPosition()).getBlock() instanceof AbstractBedBlock,
            "LAW cell "+p.position()+" "+p.level().getBlockState(p.blockPosition()));
        check(use(p,p.blockPosition())==net.minecraft.world.InteractionResult.FAIL,"LAW cell use blocked");
    }
    private static void steal(ServerPlayer p){
        shop(p,"Baker");
        int n=count(p,Items.BREAD);
        click(p,43,0);
        check(count(p,Items.BREAD)==n&&label(p,43).startsWith("Confirm"),"LAW confirm theft");
        click(p,43,0);
        check(count(p,Items.BREAD)==n+1,"LAW bread");
        watch(p,"Petty theft");
    }
    static void surrender(ClientGameTestContext c,TestServerContext server){
        server.runCommand("tp @a -6856 93 72");
        c.waitTicks(280);
        server.runCommand("tp @a -6859 68 73");
        server.runCommand("gamemode survival @a");
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.getInventory().clearContent();
            watch(p,"No local warrant");
            click(p,12,0);
            check(label(p,13).contains("Abandon"),"LAW contract");
        });
        shot(c,"watch");
        c.waitTicks(48);
        c.runOnClient(mc->{
            var pages=new java.util.ArrayList<net.minecraft.network.chat.Component>();
            for(var extra:JournalClient.supplements)extra.accept(mc.player,pages);
            check(pages.stream().anyMatch(n->n.getString().contains("Search the market")),"LAW journal contract");
        });
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.closeContainer();
            var f=find(p,"Fugitive");
            p.teleportTo(f.getX(),f.getY(),f.getZ());
            f.interact(p,InteractionHand.MAIN_HAND,f.position());
            check(balance(p)==8&&!f.isAlive(),"LAW capture");
            watch(p,"No local warrant");
            click(p,12,0);
            check(label(p,12).contains("paid")&&balance(p)==8,"LAW one payout");
            System.out.println("LAW fugitive and payout OK");
            steal(p);
            p.closeContainer();
            council(p,"fine");
            watch(p,"Petty theft");
            p.closeContainer();
            p.getInventory().setItem(5,new ItemStack(coin(true),3));
            council(p,"court");
            council(p,"fine");
            council(p,"fine");
            check(balance(p)==14,"one fine with change");
            watch(p,"No local warrant");
            p.closeContainer();
            p.getInventory().clearContent();
            p.getInventory().setItem(0,new ItemStack(coin(false),8));
            System.out.println("BETA rejected and paid court fine OK");
            steal(p);
            click(p,11,0);
            cell(p);
            System.out.println("LAW theft and surrender OK");
        });
        c.waitTicks(20);
    }
    static void afterRestart(ClientGameTestContext c,TestServerContext server){
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            cell(p);
            check(!mayBreak(p,p.blockPosition()),"LAW cell protected after reconnect");
            System.out.println("LAW custody survived a saved world restart");
        });
        server.runCommand("tp @a -6859 68 73");
        c.waitTicks(20);
        server.runOnServer(s->cell(s.overworld().players().getFirst()));
        server.runCommand("time add 24000");
        c.waitTicks(24);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            watch(p,"No local warrant");
            steal(p);
            var guest=customer(p);
            use(guest,new BlockPos(-6860,68,75));
            click(guest,20,0);
            check(label(guest,19).equals(p.getName().getString()),"LAW posted player warrant");
            click(guest,19,0);
            check(label(guest,12).equals(p.getName().getString()),"LAW accept player contract");
            guest.containerMenu=guest.inventoryMenu;
            UseEntityCallback.EVENT.invoker().interact(guest,p.level(),InteractionHand.MAIN_HAND,p,null);
            cell(p);
            check(balance(guest)==4,"LAW player payout");
            UseEntityCallback.EVENT.invoker().interact(guest,p.level(),InteractionHand.MAIN_HAND,p,null);
            check(balance(guest)==4,"LAW no duplicate player payout");
            System.out.println("LAW public warrant, player capture and payment OK");
        });
        server.runCommand("time add 24000");
        c.waitTicks(24);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            watch(p,"No local warrant");
            p.closeContainer();
            var personal=EntityTypes.COW.create(p.level(),EntitySpawnReason.COMMAND);
            personal.snapTo(p.blockPosition().east(),0,0);
            p.level().addFreshEntity(personal);
            p.getInventory().setItem(7,new ItemStack(Items.LEAD));
            p.getInventory().setSelectedSlot(7);
            UseEntityCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,personal,null);
            personal.setLeashedTo(p,true);
        });
        c.waitTicks(5);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            for(var e:p.level().getAllEntities())if(e instanceof Mob m&&m.getLeashHolder()==p){
                m.dropLeash();
                m.discard();
                break;
            }
            p.getInventory().setSelectedSlot(0);
            watch(p,"No local warrant");
            p.closeContainer();
            var cow=find(p,"Cow");
            p.teleportTo(cow.getX(),cow.getY()+1,cow.getZ());
            // Keep the earlier reward when equipping the lead.
            check(p.getInventory().getItem(8).isEmpty(),"LAW spare slot");
            p.getInventory().setItem(8,p.getInventory().getItem(0).copy());
            p.getInventory().setItem(0,new ItemStack(Items.LEAD));
            check(balance(p)==8,"LAW keep reward");
            UseEntityCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,cow,null);
            cow.setLeashedTo(p,true);
        });
        c.waitTicks(3);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            find(p,"Cow").dropLeash();
            watch(p,"Livestock theft");
            click(p,11,0);
            cell(p);
        });
        server.runCommand("time add 24000");
        c.waitTicks(20);
        server.runOnServer(s->cell(s.overworld().players().getFirst()));
        server.runCommand("time add 24000");
        c.waitTicks(20);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            watch(p,"No local warrant");
            System.out.println("LAW enforced custody and 1/2 dawn releases OK");
            p.closeContainer();
        });
        afterBanishment(c,server,"Town guard",(p,r)->{
            r.hurtServer(p.level(),p.damageSources().playerAttack(p),1);
            watch(p,"Assault on the watch");
            p.closeContainer();
            p.teleportTo(r.getX(),r.getY(),r.getZ());
        });
        c.waitTicks(125);
        server.runOnServer(s->cell(s.overworld().players().getFirst()));
        server.runCommand("time add 48000");
        c.waitTicks(20);
        server.runOnServer(s->cell(s.overworld().players().getFirst()));
        server.runCommand("time add 24000");
        c.waitTicks(20);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            watch(p,"No local warrant");
            System.out.println("LAW guard arrest and three nights OK");
            p.closeContainer();
        });
        afterBanishment(c,server,"Baker",(p,r)->{
            r.hurtServer(p.level(),p.damageSources().playerAttack(p),1);
            watch(p,"Assault");
            p.closeContainer();
        });
        server.runCommand("tp @a 1364 71 -1479");
        c.waitTicks(190);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            use(p,new BlockPos(1364,71,-1477));
            click(p,20,0);
            check(label(p,10).equals("No local warrant"),"LAW wrong town");
            p.closeContainer();
            System.out.println("LAW clean in second town OK");
        });
        c.runOnClient(mc->{
            var pages=new java.util.ArrayList<net.minecraft.network.chat.Component>();
            for(var extra:JournalClient.supplements)extra.accept(mc.player,pages);
            check(pages.stream().anyMatch(n->n.getString().contains("Assault")),"LAW journal warrant");
        });
        // The integrated server can lag client ticks during the second town load.
        // Wait for a real dispatch, including the two-second polling interval.
        c.waitTicks(930);
        boolean[] seen={false};
        for(int i=0;i<90&&!seen[0];i++){
            c.waitTicks(5);
            server.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                for(var e:p.level().getAllEntities())if(e instanceof Mob h&&h.isAlive()
                        &&h.getName().getString().contains("Bounty hunter")){
                    seen[0]=true;
                    p.teleportTo(h.getX(),h.getY(),h.getZ());
                    return;
                }
            });
        }
        check(seen[0],"LAW traveling hunter dispatched");
        c.waitTicks(38);
        server.runOnServer(s->cell(s.overworld().players().getFirst()));
        server.runCommand("time add 24000");
        c.waitTicks(80);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            watch(p,"No local warrant");
            System.out.println("LAW traveling hunter arrest OK");
            p.closeContainer();
        });
        afterBanishment(c,server,"Town guard",(p,r)->{
            r.hurtServer(p.level(),p.damageSources().playerAttack(p),100);
            watch(p,"Murder");
            var guest=customer(p);
            use(guest,new BlockPos(-6860,68,75));
            click(guest,20,0);
            click(guest,19,0);
            guest.containerMenu=guest.inventoryMenu;
            for(int i=1;i<36;i++)guest.getInventory().setItem(i,new ItemStack(Items.DIRT,64));
            UseEntityCallback.EVENT.invoker().interact(guest,p.level(),InteractionHand.MAIN_HAND,p,null);
            check(balance(guest)==0&&p.containerMenu!=p.inventoryMenu,"LAW no partial payout or arrest");
            click(p,11,0);
            var spawn=p.level().getRespawnData().pos();
            check(p.blockPosition().closerThan(spawn,8),"LAW return to "+spawn+" got "+p.position());
            check(balance(p)==8,"LAW preserve coins after sentence");
            System.out.println("LAW capital sentence OK");
        });
    }
}
