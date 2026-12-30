package ages.town;

import ages.Decor;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class StandingDiceTest {
    private static void click(GameTestHelper h,ServerPlayer p,BlockPos tray){
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(tray).add(0,.1,0),Direction.UP,tray,false);
        var result=UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,hit);
        h.assertTrue(result.consumesAction(),"Right-click did not reach the dice tray");
    }

    @GameTest public void standingDice(GameTestHelper h){
        var w=h.getLevel();
        var server=w.getServer();
        var tray=h.absolutePos(new BlockPos(3,2,3));
        for(int x=0;x<7;x++)for(int z=0;z<7;z++)h.setBlock(new BlockPos(x,0,z),Blocks.OAK_PLANKS);
        w.setBlockAndUpdate(tray.below(),Decor.state("bar_counter",Direction.NORTH));
        w.setBlockAndUpdate(tray,Decor.state("dice_tray",Direction.NORTH));
        var host=h.makeMockServerPlayerInLevel();
        var guest=h.makeMockServerPlayerInLevel();
        try{
            h.assertTrue(Town.find(w,tray)==null,"Expected a player-placed tray outside town");
            var solo="games npc dice 0 "+tray.asLong();
            host.snapTo(Vec3.atBottomCenterOf(tray.west(3).below()),0,0);
            guest.snapTo(Vec3.atBottomCenterOf(tray.east(3).below()),0,0);
            h.assertTrue(Council.run(host,solo)==0,"Remote command started a game");
            host.snapTo(Vec3.atBottomCenterOf(tray.west().below()),0,0);
            click(h,host,tray);
            var menu=host.getAttached(Games.PANEL);
            h.assertTrue(menu.get(1).equals("menu")&&menu.get(4).equals("tray")&&!host.isPassenger(),"No standing tray menu");
            h.assertTrue(Council.run(host,"games npc chess 0 "+tray.asLong())==0,"Board game on a dice tray");
            h.assertTrue(Council.run(host,"games npc hazard 1 "+tray.asLong())==0,"Solo tray created a bankroll");
            h.assertTrue(Council.run(host,solo)==1&&Games.playing(host),"Liar's Dice needs a chair or a keeper");
            var play=host.getAttached(Games.PANEL);
            h.assertTrue(play.get(10).equals("tray")&&Council.run(host,"games move "+play.get(3)+" 1x1")==1,
                "Could not bid while standing");
            h.assertTrue(Council.run(host,"games resign "+host.getAttached(Games.PANEL).get(3))==1,"Could not resign");
            h.assertTrue(Council.run(host,"games menu "+tray.asLong())==1&&host.getAttached(Games.PANEL).get(4).equals("tray"),
                "Play again lost the tray");

            String invite="games invite hazard 0 "+tray.asLong();
            h.assertTrue(Council.run(host,invite)==1&&host.getAttached(Games.PANEL).contains(guest.getStringUUID()),
                "Missing nearby player");
            h.assertTrue(Council.run(host,invite+" "+guest.getStringUUID())==1,"Invite failed");
            var key=Games.invitation(host,guest);
            h.assertTrue(key!=null&&Council.run(guest,"games join "+key)==0,"Guest joined from too far away");
            guest.snapTo(Vec3.atBottomCenterOf(tray.east().below()),0,0);
            click(h,guest,tray);
            var prompt=guest.getAttached(Games.PANEL);
            h.assertTrue(prompt.get(1).equals("join")&&prompt.get(7).equals("ready")&&prompt.get(8).equals("tray"),
                "Returning guest got chair instructions");
            h.assertTrue(Council.run(guest,"games join "+key)==1&&Games.playing(host)&&Games.playing(guest),
                "Nearby players could not start Hazard");
            h.assertTrue(Council.run(host,"games move "+key+".0 7")==1,"Unable to choose Hazard main");
            guest.snapTo(Vec3.atBottomCenterOf(tray.east(3).below()),0,0);
            Games.heartbeat(server);
            h.assertTrue(!Games.playing(host)&&!Games.playing(guest)&&host.getAttached(Games.PANEL).get(2).contains("Resigned"),
                "Walking away failed to forfeit");
            h.assertTrue(Council.run(host,solo)==1,"Tray stayed busy after resignation");
            w.removeBlock(tray,false);
            Games.heartbeat(server);
            h.assertTrue(!Games.playing(host),"A removed tray left a live match");
        }finally{
            w.removeBlock(tray,false);
            Games.heartbeat(server);
            server.getPlayerList().remove(guest);
            server.getPlayerList().remove(host);
        }
        h.succeed();
    }
}
