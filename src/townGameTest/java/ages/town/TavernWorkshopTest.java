package ages.town;

import ages.Decor;
import ages.TavernPlot;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.AABB;

/** Exercise the public commands and live surveys on the server's disposable flat map. */
public final class TavernWorkshopTest {
    private static BlockPos door(int i,int y){return new BlockPos(-656+(i%5)*40,y+1,(i/5)*48);}

    @GameTest(maxTicks=300) public void editableWorkshop(GameTestHelper h){
        var w=h.getLevel();
        var flat=(FlatLevelSource)w.getChunkSource().getGenerator();
        int y=w.getMinY()+flat.settings().getLayers().size()-1;
        var first=door(0,y);
        var last=door(14,y);
        long clock=w.getOverworldClockTime();
        var books=w.getAttached(Commerce.BOOKS);
        var editor=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Builder"),ClientInformation.createDefault()){
            boolean operator=true;
            @Override public PermissionSet permissions(){return operator?PermissionSet.ALL_PERMISSIONS:PermissionSet.NO_PERMISSIONS;}
            @Override public GameType gameMode(){return GameType.CREATIVE;}
        };
        editor.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            editor,CommonListenerCookie.createInitial(editor.getGameProfile(),false));
        w.addNewPlayer(editor);
        var forced=new ArrayList<ChunkPos>();
        for(int i=0;i<15;i++){
            var work=door(i,y).offset(3,0,3);
            var chunk=new ChunkPos(work.getX()>>4,work.getZ()>>4);
            if(w.setChunkForced(chunk.x(),chunk.z(),true))forced.add(chunk);
        }
        h.startSequence().thenWaitUntil(()->{
            for(int i=0;i<15;i++)h.assertTrue(w.isPositionEntityTicking(door(i,y).offset(3,0,3)),"Loading plot "+i);
        }).thenExecute(()->{
            try{
                h.assertTrue(Council.run(editor,"design A1")==0&&Town.find(w,first)==null,"A jump created a workshop");
                h.assertTrue(w.isEmptyBlock(last),"Expected untouched Superflat ground at C5");
                w.setBlockAndUpdate(last,Blocks.GOLD_BLOCK.defaultBlockState());
                long before=w.getOverworldClockTime();
                h.assertTrue(Council.run(editor,"design workshop")==0&&w.getBlockState(last).is(Blocks.GOLD_BLOCK)
                    &&w.isEmptyBlock(first)&&w.getOverworldClockTime()==before,"Unsafe partial build on occupied land");
                w.removeBlock(last,false);
                editor.operator=false;
                h.assertTrue(Council.run(editor,"design workshop")==0,"Unprivileged creation");
                editor.operator=true;
                h.assertTrue(Council.run(editor,"design workshop")==1&&Hours.time(w)==11000,"Failed to create workshop at 17:00");
                var ids=new HashSet<String>();
                for(int i=0;i<15;i++){
                    var plot=TavernPlot.ALL.get(i);
                    var door=door(i,y);
                    h.assertTrue(Council.run(editor,"design "+plot.id())==1&&editor.blockPosition().equals(door.north(10)),
                        "Wrong landing for "+plot.id());
                    var town=Town.find(w,door);
                    h.assertTrue(town!=null&&ids.add(town.id)&&town.premises.size()==1&&town.stalls.isEmpty(),
                        "Incorrect survey at "+plot.id());
                    var lot=town.plan.taverns.getFirst();
                    h.assertTrue(town.plan.pub(lot)==i%5&&lot.style()==i%5&&lot.depth()==8+3*(i/5)&&lot.span()==(i>=10?6:5)
                        &&w.getBlockEntity(door.offset(-3,1,-7)) instanceof Signboard sign
                        &&sign.first.startsWith(plot.id())&&sign.second.equals(plot.style()),"Mismatched variant "+plot.id());
                    var seat=town.seats().stream().filter(Seat::game).findFirst().orElseThrow();
                    h.assertTrue(Seat.intact(w,seat.pos())&&Tankards.shelf(w,town,lot)!=null
                        &&Decor.id(w.getBlockState(town.at(lot,-3,1,3))).equals("games_table"),"Unusable furnishings "+plot.id());
                    editor.snapTo(door.south(3),0,0);
                    h.assertTrue(Taverns.music(editor)>0&&!Commerce.denied(editor,seat.pos()),"Missing music or edit access "+plot.id());
                    editor.operator=false;
                    h.assertTrue(!TavernWorkshop.canEdit(editor,town),"Unprivileged edit");
                    editor.operator=true;
                    var workers=w.getEntitiesOfClass(Resident.class,new AABB(door).inflate(12),r->r.trade()==Resident.Trade.TAVERN);
                    h.assertTrue(workers.size()==(i>=10?2:1)&&workers.stream().allMatch(r->r.serving()
                        &&Town.find(w,r.hometown())==town),"Missing on-duty staff "+plot.id());
                    var area=Neighborhood.of(town);
                    h.assertTrue(!area.streets.isEmpty()&&!area.edge.isEmpty()&&area.travelers==0&&area.locals==2+i/5,
                        "Invalid roster "+plot.id());
                    for(var road:area.streets)w.getChunkAt(road);
                    Visitor.populate(w,town,Hours.time(w),workers,Ledger.read(w,town));
                    h.assertTrue(workers.stream().filter(Visitor.class::isInstance).count()==area.locals,"Failed to spawn patrons "+plot.id());
                }
                w.setBlockAndUpdate(first,Blocks.DIAMOND_BLOCK.defaultBlockState());
                h.setTime(5000);
                h.assertTrue(Council.run(editor,"design workshop")==1&&w.getBlockState(first).is(Blocks.DIAMOND_BLOCK)
                    &&Hours.time(w)==5000&&new Purse(editor).balance()==64,"Return visit rebuilt, reset time or repeated coins");
            }finally{
                w.removePlayerImmediately(editor,Entity.RemovalReason.DISCARDED);
                for(var cp:forced)w.setChunkForced(cp.x(),cp.z(),false);
                h.setTime(clock);
                if(books==null)w.removeAttached(Commerce.BOOKS);else w.setAttached(Commerce.BOOKS,books);
            }
        }).thenSucceed();
    }
}
