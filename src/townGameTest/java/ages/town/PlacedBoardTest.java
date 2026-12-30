package ages.town;

import ages.Decor;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class PlacedBoardTest {
    private static void use(GameTestHelper h,ServerPlayer p,BlockPos pos){
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var result=UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,hit);
        h.assertTrue(result.consumesAction(),"Furniture use did not reach the server at "+pos);
    }
    @GameTest public void placedGamesTable(GameTestHelper h){
        var w=h.getLevel();
        var server=w.getServer();
        var board=h.absolutePos(new BlockPos(3,1,3));
        var first=board.west();
        var second=board.east();
        for(int x=1;x<=5;x++)for(int z=1;z<=5;z++)h.setBlock(new BlockPos(x,0,z),Blocks.OAK_PLANKS);
        w.setBlockAndUpdate(board,Decor.state("games_table",Direction.NORTH));
        w.setBlockAndUpdate(first,Decor.state("armchair",Direction.EAST));
        w.setBlockAndUpdate(second,Blocks.SPRUCE_STAIRS.defaultBlockState());
        // Games resolves live participants through the server's player list.
        var host=h.makeMockServerPlayerInLevel();
        var guest=h.makeMockServerPlayerInLevel();
        long clock=w.getOverworldClockTime();
        try{
            h.setTime(21500);
            h.assertTrue(Town.find(w,board)==null&&!Hours.open(Resident.Trade.TAVERN,w),
                "Expected a board outside town at 03:30, after tavern closing");
            host.snapTo(Vec3.atBottomCenterOf(first.north()),0,0);
            guest.snapTo(Vec3.atBottomCenterOf(second.north()),0,0);
            host.getInventory().setItem(8,new ItemStack(Purse.NICKEL,3));
            guest.getInventory().setItem(8,new ItemStack(Purse.NICKEL,3));
            String practice="games npc checkers 0 "+board.asLong();
            h.assertTrue(Council.run(host,practice)==0,"Standing host started a game");
            use(h,host,first);
            h.assertTrue(Seat.mount(host.getVehicle())&&GameTable.at(host,board)==null,
                "A staircase cannot stand in for the opposing chair");
            w.setBlockAndUpdate(second,Decor.state("armchair",Direction.WEST));
            var table=GameTable.at(host,board);
            h.assertTrue(table!=null&&!table.tavern()&&table.other().pos().equals(second),"Wrong opposed pair");
            use(h,host,board);
            var menu=host.getAttached(Games.PANEL);
            h.assertTrue(menu.get(1).equals("menu")&&menu.contains("local"),"Missing home table menu");
            h.assertTrue(Council.run(host,"games npc checkers 1 "+board.asLong())==0&&new Purse(host).balance()==3,
                "A portable board created a house bankroll");
            h.assertTrue(Council.run(host,practice)==1&&Games.playing(host),"Practice requires a tavern keeper");
            String match=host.getAttached(Games.PANEL).get(3);
            h.assertTrue(Council.run(host,"games move "+match+" g3h4")==1,"Practice could not play a move");
            w.removeBlock(second,false);
            Games.heartbeat(server);
            h.assertTrue(!Games.playing(host)&&!Games.reserved(w,second,guest),"Missing chair left the match active");
            w.setBlockAndUpdate(second,Decor.state("armchair",Direction.WEST));

            String roster="games invite chess 2 "+board.asLong();
            String invite=roster+" "+guest.getStringUUID();
            guest.snapTo(Vec3.atBottomCenterOf(second.north(20)),0,0);
            h.assertTrue(Council.run(host,invite)==0,"Invited a distant player");
            guest.snapTo(Vec3.atBottomCenterOf(second.north()),0,0);
            h.assertTrue(Council.run(host,roster)==1&&host.getAttached(Games.PANEL).contains(guest.getStringUUID()),
                "Local guest missing from roster");
            h.assertTrue(Council.run(host,invite)==1,"Could not invite a nearby player");
            String key=Games.invitation(host,guest);
            h.assertTrue(key!=null&&Council.run(guest,"games join "+key)==0,"Standing guest joined");
            use(h,guest,second);
            h.assertTrue(Council.run(guest,"games join "+key)==1&&Games.playing(host)&&Games.playing(guest),
                "Seated guest could not join");
            h.assertTrue(new Purse(host).balance()==1&&new Purse(guest).balance()==1,"Two stakes not reserved");
            h.assertTrue(Council.run(guest,"games resign "+key+".0")==1&&new Purse(host).balance()==5
                &&new Purse(guest).balance()==1&&!Games.playing(guest)&&!Games.playing(host),
                "Player wager did not settle on resignation");
        }finally{
            w.removeBlock(board,false);
            Games.heartbeat(server);
            host.stopRiding();
            guest.stopRiding();
            server.getPlayerList().remove(guest);
            server.getPlayerList().remove(host);
            h.setTime(clock);
        }
        h.succeed();
    }
}
