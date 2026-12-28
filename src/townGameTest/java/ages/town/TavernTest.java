package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.server.level.ServerLevel;

/** Exercise the closing and opening routes with the actual installed furniture. */
public final class TavernTest implements FabricClientGameTest {
    private static List<Resident> staff(ServerLevel w){
        var result=new ArrayList<Resident>();
        for(var e:w.getAllEntities())if(e instanceof Resident r&&r.getType()==TownPreview.RESIDENT
            &&(r.trade()==Resident.Trade.TAVERN||r.trade()==Resident.Trade.MUSICIAN))result.add(r);
        return result;
    }
    private static void waitForShift(ClientGameTestContext c,TestServerContext test,boolean open){
        boolean[] done={false};
        for(int i=0;i<12&&!done[0];i++){
            c.waitTicks(50);
            test.runOnServer(s->{
                var all=staff(s.overworld());
                done[0]=all.stream().filter(Resident::server).count()>=1
                    &&all.stream().filter(r->!r.server()).count()==3&&all.stream().allMatch(r->r.trade()==Resident.Trade.TAVERN)
                    &&all.stream().allMatch(r->open?r.serving():r.isSleeping());
                if(done[0])System.out.println("TAVERN Three publicans and a second server "+(open?"on duty":"asleep"));
            });
        }
        if(!done[0])test.runOnServer(s->{
            for(var r:staff(s.overworld()))System.out.println("TAVERN "+r.trade()+" "+r.hometown()+" at "+r.position()
                +" serving "+r.serving()+" asleep "+r.isSleeping());
            throw new AssertionError("TAVERN missing staff at "+(open?"opening":"bedtime"));
        });
    }
    private static void eveningCrowd(ServerLevel w){
        var t=Town.find(w,w.players().getFirst().blockPosition());
        var district=Neighborhood.of(t);
        int locals=0,travelers=0,persistent=0,seated=0;
        var occupied=new HashSet<net.minecraft.core.BlockPos>();
        for(var e:w.getAllEntities())if(e instanceof Resident r){
            if(r instanceof Visitor){
                if(r.entityTags().contains("crafttheages_traveler"))travelers++;
                if(r.entityTags().contains("crafttheages_local"))locals++;
            }else if(r.getType()==TownPreview.RESIDENT)persistent++;
            if(FootTraffic.onWell(t,r.blockPosition()))throw new AssertionError("Standing on well "+r.getName());
            if(Seat.mount(r.getVehicle())){
                if(!occupied.add(r.getVehicle().blockPosition()))throw new AssertionError("Double-booked seat");
                if(r.getVehicle().entityTags().contains("crafttheages_tavern"))seated++;
            }
        }
        System.out.println("TAVERN "+persistent+" staff, "+locals+" locals, "+travelers+" travelers, "+seated+" dining");
        if(travelers<20||locals<district.locals*.65||persistent+locals<90||seated==0)
            throw new AssertionError("Missing evening crowds");
    }

    @Override public void runTest(ClientGameTestContext c){
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("gamemode creative @a");
            test.runCommand("time set 12300");
            test.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                if(Design.visit(p,"tavern")!=1)throw new AssertionError("Missing tavern");
            });
            c.waitTicks(80);
            c.runOnClient(mc->{
                if(mc.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("crafttheages:tavern.json")).isPresent()
                        &&(!TavernMusic.playing()||TavernMusic.size()==0))throw new AssertionError("No local music");
            });
            test.runCommand("time set 22600");
            waitForShift(c,test,false);
            test.runCommand("time set 11010");
            waitForShift(c,test,true);
            c.waitTicks(320);
            test.runOnServer(s->eveningCrowd(s.overworld()));
            c.takeScreenshot("tavern-reopened");
        }
    }
}
