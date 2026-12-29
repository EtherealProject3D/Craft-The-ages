package ages.town;

import ages.Decor;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Exercise the closing and opening routes with the actual installed furniture. */
public final class TavernTest implements FabricClientGameTest {
    private static void loft(ServerLevel w,Town town,Plan.Lot lot){
        int width=lot.span(),side=Architecture.stairSide(lot);
        for(int h=1;h<=4;h++)ArchitectureTest.tread(w,town.at(lot,side*(width+1),h,h));
        ArchitectureTest.door(w,town.at(lot,side*width,5,5));
        for(int v=0;v<=5;v++){
            boolean roof=false;
            for(int h=9;h<=16;h++)
                if(!w.getBlockState(town.at(lot,side*(width+1),h,v)).isAir())roof=true;
            if(!roof)throw new AssertionError("Gap over stair bay "+v+" "+lot);
        }
        var landing=town.at(lot,side*(width-1),5,5);
        ArchitectureTest.reachable(w,town,lot,landing,town.at(lot,side*(width-1),5,4));
        // The compact houses close the full loft. Larger taprooms keep a gallery.
        int last=lot.depth()==8?lot.depth()-1:4;
        if(lot.depth()>8){
            for(int h=5;h<=8;h++)
                if(!w.getBlockState(town.at(lot,0,h,7)).is(Blocks.IRON_CHAIN))
                    throw new AssertionError("Broken chandelier chain "+lot);
            if(!w.getBlockState(town.at(lot,0,4,5)).isAir())
                throw new AssertionError("Gallery extends into taproom "+lot);
            for(int v:new int[]{2,5,8}){
                var light=w.getBlockState(town.at(lot,3,3,v));
                if(light.isAir()||!light.getFluidState().isEmpty())throw new AssertionError("Missing or wet bar light "+light+" "+lot);
            }
        }
        for(int v=0;v<=last;v++)for(int u=1-width;u<width;u++){
            var tile=town.at(lot,u,4,v);
            if(!w.getBlockState(tile).isFaceSturdy(w,tile,Direction.UP))
                throw new AssertionError("Missing loft floor "+tile+" "+lot);
        }
        for(int u:width==6?new int[]{1-width,-2}:new int[]{1-width}){
            var foot=town.at(lot,u,5,1);
            ArchitectureTest.bed(w,foot);
            var facing=w.getBlockState(foot).getValue(BlockStateProperties.HORIZONTAL_FACING);
            if(!foot.relative(facing).equals(town.at(lot,u,5,0)))
                throw new AssertionError("Bed head outside front bay "+foot);
            ArchitectureTest.reachable(w,town,lot,landing,town.at(lot,u,5,3));
            ArchitectureTest.reachable(w,town,lot,landing,town.at(lot,u,5,2));
        }
    }

    private static void standardAlehouse(ServerLevel w,Town town,Plan.Lot lot){
        if(!Arrays.equals(town.plan.boards(lot),new int[]{3,5})||town.plan.board(lot,5)!=-3)
            throw new AssertionError("B1 second game board "+lot);
        var table=Mason.palette("mcwfurnitures:spruce_table",Blocks.SPRUCE_PLANKS,Direction.NORTH).getBlock();
        for(int v:new int[]{7,8}){
            var top=town.at(lot,-3,1,v);
            if(!w.getBlockState(top).is(table))throw new AssertionError("B1 missing long table "+top);
            for(int u:new int[]{-4,-2}){
                var seat=town.at(lot,u,1,v);
                var bench=w.getBlockState(seat);
                if(!Decor.id(bench).equals("street_bench")||
                    !seat.relative(bench.getValue(BlockStateProperties.HORIZONTAL_FACING)).equals(top))
                    throw new AssertionError("B1 missing facing bench "+seat);
            }
        }
        for(int v:new int[]{6,9})ArchitectureTest.reachable(w,town,lot,town.at(lot,-3,1,v));
    }

    // A separate row per size and orientation, outside the real settlement.
    // Use the production mason so collision shapes include any furniture mods.
    private static void floorplans(ServerLevel w){
        int y=w.getMinY()+3;
        int[] ground=new int[Plan.SIZE*Plan.SIZE];
        Arrays.fill(ground,y);
        var plan=new Plan(ground,2,y-3,Plan.CURRENT,District.Size.HAMLET);
        plan.taverns.clear();
        int z=100;
        for(var face:Direction.Plane.HORIZONTAL)for(int d:new int[]{8,11,14}){
            int dx=face.getStepX(),dz=face.getStepZ();
            var themes=new HashSet<Integer>();
            // Match Workshop 01's seed and plot order, including the shell's style.
            for(int i=0;i<5;i++){
                int style=(1+2*i)%5;
                var lot=new Plan.Lot((style-2)*24-dx*(d/2),z-dz*(d/2),dx,dz,d==14?6:5,d,y,style,3,0);
                plan.taverns.add(lot);
                if(plan.pub(lot)!=style)throw new AssertionError("Workshop style mismatch "+lot);
                themes.add(plan.pub(lot));
            }
            if(themes.size()!=5)throw new AssertionError("Missing tavern style "+d+" "+face);
            z+=24;
        }
        new Mason(w,new BoundingBox(-60,y,88,60,y+20,z-12),0,0).build(plan);
        var town=new Town(plan,0,0);
        int seats=0;
        for(var lot:plan.taverns){
            loft(w,town,lot);
            if(lot.depth()==11&&plan.pub(lot)==0)standardAlehouse(w,town,lot);
            var exit=town.at(lot,0,1,1);
            var placed=new HashSet<BlockPos>();
            var gameSeats=new HashSet<BlockPos>();
            for(int u=1-lot.span();u<lot.span();u++)for(int v=1;v<lot.depth();v++){
                var pos=town.at(lot,u,1,v);
                if(Seat.intact(w,pos))placed.add(pos);
                var top=Decor.id(w.getBlockState(pos.above()));
                if((top.equals("serving_tray")||top.equals("dice_tray")||top.equals("copper_tankard"))
                        &&(w.getBlockState(pos).isAir()||Decor.id(w.getBlockState(pos)).equals("bar_corner")))
                    throw new AssertionError("Unsupported "+top+" at "+pos);
                if((u==0||u==-1)&&v<lot.depth()-1)ArchitectureTest.reachable(w,town,lot,pos);
            }
            for(var seat:town.seats())if(exit.equals(seat.exit())){
                if(!placed.remove(seat.pos())||seat.pos().distSqr(seat.approach())!=1)
                    throw new AssertionError("Missing, duplicated or remote seat "+seat);
                if(seat.game())gameSeats.add(seat.pos());
                ArchitectureTest.reachable(w,town,lot,seat.approach());
                seats++;
            }
            if(!placed.isEmpty())throw new AssertionError("Unusable seats "+placed);
            for(int v:plan.stools(lot)){
                var rail=town.at(lot,2,1,v);
                if(!Decor.id(w.getBlockState(rail)).equals("bar_counter")||!w.getBlockState(rail.above()).isAir())
                    throw new AssertionError("Blocked serving window "+rail);
            }
            for(int v:plan.boards(lot)){
                int u=plan.board(lot,v);
                var table=town.at(lot,u,1,v);
                if(!Decor.id(w.getBlockState(table)).equals("games_table"))
                    throw new AssertionError("Missing game table "+table);
                if(!gameSeats.remove(town.at(lot,-2,1,v))||!gameSeats.remove(town.at(lot,-4,1,u==-4?v-1:v)))
                    throw new AssertionError("Game chair pair does not match table "+table);
                ArchitectureTest.reachable(w,town,lot,town.at(lot,u,1,v==6?7:v-1));
            }
            if(!gameSeats.isEmpty())throw new AssertionError("Unassigned game chairs "+gameSeats);
            for(int v=1;v<=(lot.depth()==14?9:5);v++)ArchitectureTest.reachable(w,town,lot,town.at(lot,3,1,v));
        }
        System.out.println("TAVERN "+plan.taverns.size()+" taprooms, "+seats+" accessible seats, game tables and service routes OK");
        System.out.println("TAVERN 15 workshops in four orientations, lofts, stairs, beds and B1 dining OK");
    }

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
        boolean layouts="taverns".equals(System.getenv("CTA_TOWN_TEST"));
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
            if(!layouts)c.runOnClient(mc->{
                if(mc.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("crafttheages:tavern.json")).isPresent()
                        &&(!TavernMusic.playing()||TavernMusic.size()==0))throw new AssertionError("No local music");
            });
            test.runCommand("time set 22600");
            waitForShift(c,test,false);
            test.runCommand("time set 11010");
            waitForShift(c,test,true);
            if(!layouts){
                c.waitTicks(320);
                test.runOnServer(s->eveningCrowd(s.overworld()));
            }
            c.takeScreenshot("tavern-reopened");
            test.runOnServer(s->floorplans(s.overworld()));
        }
    }
}
