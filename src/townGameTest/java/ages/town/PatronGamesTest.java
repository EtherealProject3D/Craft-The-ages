package ages.town;

import ages.Decor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class PatronGamesTest {
    private static Visitor visitor(ServerLevel w,Town t,int i,BlockPos pos){
        var v=new Visitor(TownPreview.VISITOR,w);
        v.joinTown(t,i,true);
        v.uniform(Resident.Trade.TOWNHOUSE);
        v.snapTo(Vec3.atBottomCenterOf(pos),0,0);
        w.addFreshEntity(v);
        return v;
    }

    @GameTest(maxTicks=500,padding=10) public void cardsAndTakeover(GameTestHelper h){
        var w=h.getLevel();
        var door=h.absolutePos(new BlockPos(5,0,0));
        var l=new Plan.Lot(0,0,0,1,5,8,door.getY(),1,3,0);
        var t=new Town(new Plan(l,2,Plan.CURRENT),door.getX(),door.getZ());
        long clock=w.getOverworldClockTime();
        h.setTime(11000);
        for(int x=0;x<=6;x++)for(int z=0;z<=7;z++)h.setBlock(new BlockPos(x,0,z),Blocks.OAK_PLANKS);
        var boards=GameTable.tables(t,l);
        h.assertTrue(boards.size()==2,"Expected A2's two generated boards");
        for(var g:boards){
            w.setBlockAndUpdate(g.pos(),Decor.state("games_table",Direction.NORTH));
            w.setBlockAndUpdate(g.host().pos(),Decor.state("armchair",Direction.WEST));
            w.setBlockAndUpdate(g.other().pos(),Decor.state("armchair",Direction.EAST));
        }
        var first=boards.getFirst();
        var second=boards.getLast();
        var a=visitor(w,t,0,t.at(l,-1,1,2));
        var b=visitor(w,t,1,t.at(l,-4,1,4));
        b.addTag(Dining.STAFF);
        h.assertTrue(!PatronGames.tryStart(w,t,l),"Staff should stay on duty");
        b.removeTag(Dining.STAFF);
        w.setBlockAndUpdate(first.pos(),Blocks.AIR.defaultBlockState());
        h.assertTrue(!PatronGames.tryStart(w,t,l),"Last working board should remain free");
        w.setBlockAndUpdate(first.pos(),Decor.state("games_table",Direction.NORTH));
        h.assertTrue(PatronGames.tryStart(w,t,l)&&!a.isPassenger()&&!b.isPassenger(),
            "Visitors should walk to their chairs");
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(second.ready(w,a,second.host())&&second.ready(w,b,second.other()),
                "Waiting for both seated visitors"))
            .thenWaitUntil(()->h.assertTrue(a.isSwinging()&&a.getMainHandItem().is(Items.PAPER)
                &&b.getMainHandItem().is(Items.PAPER),"Waiting for the first card move"))
            .thenExecute(()->{
                var p=h.makeMockServerPlayerInLevel();
                p.snapTo(Vec3.atBottomCenterOf(t.at(l,0,1,5)),0,0);
                h.assertTrue(!Games.playing(a)&&!Games.playing(b)&&Seat.available(w,first.host().pos(),p)
                    &&Seat.available(w,first.other().pos(),p),"Friendly hands must leave player games available");
                h.assertTrue(Seat.sit(w,second.host().pos(),p,true)&&second.ready(w,p,second.host()),
                    "A player must be able to take over the occupied table");
                h.assertTrue(!a.isPassenger()&&!b.isPassenger()&&a.getMainHandItem().isEmpty()
                    &&b.getMainHandItem().isEmpty()&&Seat.available(w,second.other().pos(),a),
                    "Former players should release both seats and put the cards away");
                p.stopRiding();
                w.getServer().getPlayerList().remove(p);
                a.discard();
                b.discard();
                h.setTime(clock);
            })
            .thenSucceed();
    }
}
