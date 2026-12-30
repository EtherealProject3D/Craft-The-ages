package ages.town;

import ages.Decor;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class GuestLedgerTest {
    private static ServerPlayer guest(ServerLevel w,String name,BlockPos at){
        var p=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),name),ClientInformation.createDefault());
        p.connection=new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),
            p,CommonListenerCookie.createInitial(p.getGameProfile(),false));
        p.snapTo(Vec3.atBottomCenterOf(at),0,0);
        w.addNewPlayer(p);
        return p;
    }
    private static List<String> open(GameTestHelper h,ServerPlayer p,BlockPos pos){
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var result=UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,hit);
        var page=p.getAttached(GuestLedger.PANEL);
        h.assertTrue(result.consumesAction()&&page!=null&&page.get(2).equals(Long.toString(pos.asLong())),
            "Right-click should open the selected guest ledger");
        return page;
    }
    private static String token(ServerPlayer p){return p.getAttached(GuestLedger.PANEL).getFirst();}

    @GameTest public void guestSignatures(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var other=pos.east();
        var book=Decor.state("guest_ledger",Direction.NORTH);
        w.setBlockAndUpdate(pos,book);
        w.setBlockAndUpdate(other,book);
        var a=guest(w,"Aster",pos.north().below());
        var b=guest(w,"Birch",other.north().below());
        long clock=w.getOverworldClockTime();
        try{
            h.setTime(6000);
            var first=open(h,a,pos);
            var second=open(h,b,pos);
            int start=GuestLedger.FIRST_ENTRY;
            h.assertTrue(first.size()==start&&second.size()==start,"New book already has visitors");
            h.assertTrue(Council.run(b,"ledger sign "+first.getFirst()+" Forged")==0,"Borrowed another visitor's page");
            String note="Good beds | warm fire / ages dine";
            h.assertTrue(Council.run(a,"ledger sign "+first.getFirst()+" "+note)==1,"First signature failed");
            h.assertTrue(Council.run(a,"ledger sign "+first.getFirst())==0&&Council.run(a,"ledger sign "+token(a))==0,
                "Replay or second signature on the same day");
            h.assertTrue(Council.run(b,"ledger sign "+second.getFirst())==1,"Second guest could not sign without a note");
            h.assertTrue(Council.run(a,"ledger refresh "+token(a))==1,"Refresh failed");
            var page=a.getAttached(GuestLedger.PANEL);
            h.assertTrue(page.subList(start,page.size()).equals(List.of("Birch","Day 1  ·  12:00","",
                "Aster","Day 1  ·  12:00",note)),"Lost concurrent visit, author, timestamp or literal text");

            h.assertTrue(open(h,a,other).size()==start,"Adjacent ledger inherited visits");
            h.assertTrue(Council.run(a,"ledger sign "+token(a)+" "+"x".repeat(GuestLedger.MAX_NOTE+1))==0,
                "Oversized note accepted");
            h.assertTrue(Council.run(a,"ledger sign "+token(a)+" §4Changed")==0,"Formatting accepted");
            var remote=token(a);
            a.setPos(Vec3.atBottomCenterOf(pos.north(12)));
            h.assertTrue(Council.run(a,"ledger sign "+remote)==0,"Signed from outside interaction range");
            a.setPos(Vec3.atBottomCenterOf(pos.north().below()));
            h.assertTrue(open(h,a,other).size()==start&&Council.run(a,"ledger sign "+token(a)+" At the desk")==1,
                "A different book should accept a same-day visit");
            h.setTime(24000);
            open(h,b,pos);
            h.assertTrue(Council.run(b,"ledger sign "+token(b)+" Dawn")==1,"Next day did not reopen signatures");
            var beforeBreak=token(b);
            w.removeBlock(pos,false);
            w.setBlockAndUpdate(pos,book);
            h.assertTrue(Council.run(b,"ledger sign "+beforeBreak)==0&&open(h,b,pos).size()==start,
                "Replaced ledger retained an old page or signatures");
            h.assertTrue(open(h,b,other).contains("At the desk"),"Removing one ledger erased its neighbor");
        }finally{
            h.setTime(clock);
            w.removeBlock(pos,false);
            w.removeBlock(other,false);
            w.removePlayerImmediately(a,Entity.RemovalReason.DISCARDED);
            w.removePlayerImmediately(b,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}
