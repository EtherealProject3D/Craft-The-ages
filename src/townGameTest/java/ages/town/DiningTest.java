package ages.town;

import ages.TestMouse;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Real generated tables, server AI, the client sound engine and mouse-driven orders. */
public final class DiningTest implements FabricClientGameTest {
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("DINING "+what);
    }
    private static void click(ClientGameTestContext c,int x,int y){
        TestMouse.panel(c,380,16,222,x,y);
        c.waitTicks(3);
    }
    private static void sit(ServerPlayer p,BlockPos chair){
        var w=p.level();
        var seat=Town.find(w,chair).seats().stream().filter(s->s.pos().equals(chair)).findFirst().orElseThrow();
        var pos=seat.approach();
        p.teleportTo(w,pos.getX()+.5,pos.getY()+.1,pos.getZ()+.5,Set.of(),0,0,false);
        check(Seat.sit(w,chair,p,true),"mount "+chair);
    }
    @Override public void runTest(ClientGameTestContext c){
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("gamemode creative @a");
            test.runCommand("time set 10500");
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(Design.visit(p,"tavern2")==1,"missing tavern");
                p.getInventory().clearContent();
                p.getInventory().setItem(8,new ItemStack(Purse.NICKEL,60));
            });
            c.waitTicks(55);
            c.runOnClient(mc->{
                check(Dining.quiet(mc.player),"standing diner");
                for(var sound:new net.minecraft.sounds.SoundEvent[]{SoundEvents.GENERIC_EAT.value(),
                    SoundEvents.GENERIC_DRINK.value(),SoundEvents.PLAYER_BURP,SoundEvents.HONEY_DRINK.value()}){
                    check(mc.getSoundManager().play(SimpleSoundInstance.forUI(sound,1f))==SoundEngine.PlayResult.NOT_STARTED,
                        "meal sound "+sound.location());
                }
                check(!Dining.mealSound(SoundEvents.NOTE_BLOCK_BELL.value().location()),"music");
            });
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(Dining.call(p)==0,"standing");
                var t=Town.find(w,p.blockPosition());
                sit(p,t.at(t.plan.taverns.get(1),3,1,11));
            });
            test.runCommand("gamemode survival @a");
            c.waitTicks(65);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(Dining.quiet(p)&&p.isPassenger(),"quiet seated "+p.blockPosition()+" "+p.getVehicle());
                var servers=w.getEntitiesOfClass(Resident.class,new AABB(p.blockPosition()).inflate(22),
                    v->v.entityTags().contains(Dining.STAFF));
                System.out.println("DINING seated "+p.blockPosition()+" "+servers);
                check(servers.size()==1,"dispatch");
            });
            c.waitFor(mc->mc.gui.screen() instanceof DiningScreen,450);
            c.waitTicks(5);
            int total=test.computeOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(w.getEntitiesOfClass(Resident.class,new AABB(p.blockPosition()).inflate(3),
                    v->v.entityTags().contains(Dining.STAFF)).size()==1,"one nearby server");
                var lines=p.getAttached(Dining.PANEL);
                check(lines.get(6).startsWith("ale ")&&lines.get(9).startsWith("bread "),"menu");
                return Integer.parseInt(lines.get(6).split(" ")[1])+Integer.parseInt(lines.get(9).split(" ")[1]);
            });
            click(c,45,74);
            click(c,213,98);
            c.takeScreenshot("dining-order");
            click(c,47,200);
            c.waitFor(mc->mc.gui.screen()==null,60);
            test.runOnServer(s->check(new Purse(s.overworld().players().getFirst()).balance()==60,"early charge"));
            c.waitFor(mc->mc.player.getInventory().countItem(ages.Ages.item("ale"))==1,650);
            c.waitTicks(3);
            c.takeScreenshot("dining-served");
            test.runOnServer(s->{
                var p=s.overworld().players().getFirst();var purse=new Purse(p);
                check(purse.balance()==60-total&&purse.count(net.minecraft.world.item.Items.BREAD)==1,"individual payment");
                check(Council.run(p,"dine")==1,"another order");
            });
            c.waitFor(mc->mc.gui.screen() instanceof DiningScreen,420);
            c.waitTicks(5);
            click(c,45,74);
            click(c,47,200);
            test.runOnServer(s->s.overworld().players().getFirst().stopRiding());
            c.waitTicks(45);
            test.runCommand("gamemode creative @a");
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(new Purse(p).balance()==60-total,"cancel on leaving");
                check(Design.visit(p,"inn")==1,"missing inn");
                var t=Town.find(w,p.blockPosition());var l=t.plan.lots.getFirst();
                sit(p,t.at(l,(l.style()%2==0?1:-1)*(l.span()-2),1,l.depth()-4));
            });
            c.waitFor(mc->mc.gui.screen() instanceof DiningScreen,420);
            c.waitTicks(5);
            c.runOnClient(mc->check(Dining.quiet(mc.player),"inn quiet"));
            c.takeScreenshot("inn-order");
            click(c,304,200);
            c.waitFor(mc->mc.gui.screen()==null,60);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                p.stopRiding();
                check(Design.visit(p,"tavern")==1,"missing bar");
                var t=Town.find(w,p.blockPosition());
                // Evening customers can already occupy the first bar stool.
                var bar=t.plan.taverns.getFirst();
                var free=java.util.Arrays.stream(t.plan.stools(bar)).mapToObj(v->t.at(bar,1,1,v))
                    .filter(pos->Seat.available(w,pos,p)).findFirst()
                    .orElseThrow(()->new AssertionError("No free bar stool for manual service"));
                sit(p,free);
                check(Dining.call(p)==0,"bar is manual");
            });
            c.waitTicks(55);
            c.runOnClient(mc->check(mc.gui.screen()==null,"manual bar"));
            var guest=test.computeOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                var t=Town.find(w,p.blockPosition());
                p.stopRiding();
                var l=t.plan.taverns.getFirst();
                sit(p,t.at(l,-2,1,3));
                var table=GameTable.at(p,null);
                check(table!=null,"game table");
                var other=SocialTest.guest(w);
                other.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(s,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),other,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(other.getGameProfile(),false));
                other.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(table.other().approach()),0,0);
                w.addNewPlayer(other);
                check(Council.run(p,"games invite chess 0 "+table.pos().asLong()+" "+other.getStringUUID())==1,"invite guest");
                var invitation=Games.invitation(p,other);
                check(Seat.sit(w,table.other().pos(),other,true),"second diner seated");
                check(Council.run(other,"games join "+invitation)==1,"guest accepted");
                check(Dining.call(other)==1,"service at game table");
                return other;
            });
            c.waitFor(mc->mc.gui.screen() instanceof GameScreen,90);
            c.waitTicks(5);
            var match=c.computeOnClient(mc->mc.player.getAttached(Games.PANEL));
            int width=c.computeOnClient(mc->Math.min(394,mc.gui.screen().width-16));
            TestMouse.panel(c,394,16,222,width-57,11);
            c.waitFor(mc->mc.gui.screen() instanceof DiningScreen,420);
            c.waitTicks(5);
            int round=test.computeOnServer(s->{
                var p=s.overworld().players().getFirst();
                var lines=p.getAttached(Dining.PANEL);
                check(lines.get(4).equals("2"),"two game table guests");
                check(Council.run(p,"dine order fake ale")==0,"stale quote");
                return 2*Integer.parseInt(lines.get(6).split(" ")[1]);
            });
            click(c,45,74);
            c.takeScreenshot("game-table-round");
            click(c,170,200);
            c.waitFor(mc->mc.gui.screen() instanceof GameScreen,90);
            c.runOnClient(mc->check(mc.player.getAttached(Games.PANEL).equals(match),"same match after ordering"));
            c.waitFor(mc->mc.player.getInventory().countItem(ages.Ages.item("ale"))==2,640);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(new Purse(p).balance()==60-total-round,"round host payment");
                check(new Purse(guest).balance()==0&&guest.getInventory().countItem(ages.Ages.item("ale"))==1,"round guest");
                check(Council.run(p,"games resign "+match.get(3))==1,"match still active");
                guest.stopRiding();
                w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            });
            test.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                p.stopRiding();
                check(Design.visit(p,"city")==1,"town centre");
            });
            c.waitFor(mc->!Dining.quiet(mc.player),90);
            System.out.println("DINING tavern, inn, quiet meals, delivery, cancellation, manual bar, chess and two-player round passed");
        }
    }
}
