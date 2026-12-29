package ages.town;

import ages.Ages;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.phys.Vec3;

/** Match time advances even when the tavern stays open past its normal closing tick. */
public final class TavernClockTest implements FabricClientGameTest {
    private static void check(boolean ok,String why){
        if(!ok)throw new AssertionError("TAVERN CLOCK "+why);
    }
    private static void command(ServerPlayer p,String input){
        check(Council.run(p,input)==1,input);
    }
    @Override public void runTest(ClientGameTestContext c){
        TestWorldSave save;
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var server=world.getServer();
            server.runCommand("gamemode creative @a");
            server.runCommand("time set 13000");
            server.runOnServer(s->command(s.overworld().players().getFirst(),"design games"));
            c.waitTicks(110);
            long[] ticks=new long[2];
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                var town=Town.find(w,p.blockPosition());
                check(Seat.sit(w,town.at(town.plan.taverns.getFirst(),-2,1,3),p,true),"sit at board");
                command(p,"clock speed 2");
                command(p,"games npc checkers 0");
                check(!Games.allPlaying(List.of())&&!Games.allPlaying(List.of(p,SocialTest.guest(w))),
                    "an empty server or an idle arrival must not hold time");
            });
            c.waitTicks(6);
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                command(p,"clock set 19999");
                ticks[0]=w.getOverworldClockTime();
                ticks[1]=w.getGameTime();
            });
            c.waitTicks(24);
            c.runOnClient(mc->check(mc.level.clockManager().getInstance(mc.level.registryAccess()
                .get(net.minecraft.world.clock.WorldClocks.OVERWORLD).orElseThrow()).rate()==0,"client clock indicator"));
            c.takeScreenshot("tavern-clock-paused");
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(w.getGameTime()>ticks[1]&&w.getOverworldClockTime()==ticks[0]&&Games.playing(p),
                    "the board must stay playable one tick before closing while server ticks continue");
                command(p,"games move "+p.getAttached(Games.PANEL).get(3)+" g3h4");
                var key=w.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
                var clock=w.clockManager().getInstance(key);
                check(clock.isPaused()&&clock.packState().rate()>0&&!clock.packState().paused(),
                    "temporary hold must not be written to the save");
                // Exercise the exact saveEverything path and flags used by MinecraftServer.autoSave.
                check(s.saveEverything(true,false,false),"mid-match save skipped");
                var panel=p.getAttached(Games.PANEL);
                command(p,"games move "+panel.get(3)+" "+panel.get(8).split(" ")[0]);
                check(Games.playing(p)&&clock.isPaused()&&w.getOverworldClockTime()==ticks[0],
                    "checkers must continue after a save");
                System.out.println("TAVERN CLOCK checkers saved during play, then accepted another move");
                command(p,"games resign "+p.getAttached(Games.PANEL).get(3));
            });
            c.waitTicks(24);
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(w.getOverworldClockTime()>ticks[0]&&Ages.clockSpeed.applyAsInt(w)==2,"resume at F7 speed");
                command(p,"clock set 13000");
                humanMatch(p);
                ticks[0]=w.getOverworldClockTime();
            });
            c.waitTicks(16);
            server.runOnServer(s->{
                var w=s.overworld();
                check(w.getOverworldClockTime()==ticks[0],"manual freeze lost");
                var key=w.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
                var manager=w.clockManager();
                manager.setPaused(key,true);
                command(w.players().getFirst(),"clock speed 1");
                check(manager.getInstance(key).packState().paused(),"cleared vanilla time pause");
                manager.setPaused(key,false);
                command(w.players().getFirst(),"clock speed 0");
                check(s.saveEverything(true,true,true),"save while F7 is frozen");
            });
            save=world.getWorldSave();
            System.out.println("TAVERN CLOCK closing, moves, roster, invitation, resignation and F7 settings passed");
        }
        try(var reopened=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            long time=c.computeOnClient(mc->mc.level.getOverworldClockTime());
            c.waitTicks(24);
            reopened.getServer().runOnServer(s->check(s.overworld().getOverworldClockTime()>time,"stuck clock after reload"));
            System.out.println("TAVERN CLOCK saved during F7 freeze and resumed on reload");
        }
    }

    // The local guest is in the world but has no network login. Supply both players to the roster check.
    private static void humanMatch(ServerPlayer p){
        var w=p.level();var table=GameTable.at(p,null);
        var guest=SocialTest.guest(w);
        guest.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            guest,CommonListenerCookie.createInitial(guest.getGameProfile(),false));
        guest.snapTo(Vec3.atBottomCenterOf(table.town().at(table.lot(),-3,1,2)),0,0);
        w.addNewPlayer(guest);
        try{
            var roster=List.of(p,guest);
            command(p,"games invite chess 0 "+table.pos().asLong()+" "+guest.getStringUUID());
            check(!Games.allPlaying(roster)&&Ages.clockSpeed.applyAsInt(w)==2,"invitation must not pause time");
            String key=Games.invitation(p,guest);
            check(Seat.sit(w,table.other().pos(),guest,true),"guest seat");
            command(guest,"games join "+key);
            check(Games.allPlaying(roster),"both humans playing");
            command(p,"clock speed 0");
            command(guest,"games resign "+key+".0");
            check(!Games.allPlaying(roster),"finished match still counted");
        }finally{
            guest.stopRiding();
            w.removePlayerImmediately(guest,Entity.RemovalReason.DISCARDED);
        }
    }
}
