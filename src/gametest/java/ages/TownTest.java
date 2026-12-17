package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import java.util.ArrayList;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class TownTest implements FabricClientGameTest {
    private record Flight(BlockPos start,Direction up) {}

    private static void landing(ServerLevel w,BlockPos pos){
        if(!w.getBlockState(pos.below()).isSolidRender())throw new AssertionError("Missing floor "+pos);
        for(int i=0;i<2;i++)if(!w.getBlockState(pos.above(i)).isAir())
            throw new AssertionError("Blocked approach "+pos+" by "+w.getBlockState(pos.above(i)));
    }

    private static Flight checkFlight(ServerLevel w,BlockPos first,Direction up){
        var start=first.relative(up.getOpposite());
        var end=start.relative(up,5).above(4);
        landing(w,start);
        landing(w,end);
        for(int step=0;step<4;step++){
            var p=first.relative(up,step).above(step);
            var state=w.getBlockState(p);
            if(!state.is(Blocks.OAK_STAIRS)||state.getValue(BlockStateProperties.HORIZONTAL_FACING)!=up)
                throw new AssertionError("Broken run "+p);
            for(int i=1;i<=3;i++)if(!w.getBlockState(p.above(i)).isAir())
                throw new AssertionError("Blocked stair "+p);
        }
        return new Flight(start,up);
    }

    private record View(String label,BlockPos eye,float yaw,int pitch){}

    private static void inspectYard(ServerLevel world,BlockPos anvil,Direction front,ArrayList<View> views){
        var oven=anvil.relative(front.getOpposite(),3);
        if(!world.getBlockState(oven).is(Blocks.BLAST_FURNACE))
            throw new AssertionError("No outdoor furnace at "+oven);
        landing(world,anvil.relative(front.getOpposite()));
        landing(world,anvil.relative(front));
        if(!world.getBlockState(oven.above()).is(Blocks.CAMPFIRE))
            throw new AssertionError("Missing hearth above furnace");
        for(var side:new Direction[]{front.getClockWise(),front.getCounterClockWise()}){
            var aisle=oven.relative(front);
            for(int i=2;i<=3;i++){
                var trough=aisle.relative(side,i);
                if(!world.getBlockState(trough).is(Blocks.WATER_CAULDRON))continue;
                if(!world.getBlockState(trough.relative(side.getOpposite()).relative(front.getOpposite(),2)).is(Blocks.SMITHING_TABLE))
                    throw new AssertionError("Missing smithing table");
                for(int j=1;j<=3;j++)landing(world,aisle.relative(side.getOpposite(),j));
                landing(world,anvil.relative(front,2).relative(side.getOpposite()));
                var camera=anvil.relative(front,6).relative(side,3).above(2);
                views.add(new View("forge",camera,front.getOpposite().toYRot()+(side==front.getClockWise()?21:-21),12));
                return;
            }
        }
        throw new AssertionError("Missing quench trough");
    }

    private static void inspectTavern(ServerLevel world,BlockPos lectern,Direction inward,ArrayList<View> views){
        for(var side:new Direction[]{inward.getClockWise(),inward.getCounterClockWise()})
            for(int i=2;i<=3;i++){
                var door=lectern.below(4).relative(inward.getOpposite()).relative(side,i);
                if(!world.getBlockState(door).hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))continue;
                for(int j=2;j<=7;j++)
                    if(!world.getBlockState(door.relative(inward,j)).is(Blocks.CARPET.red()))
                        throw new AssertionError("Interrupted tavern aisle");
                views.add(new View("tavern",door.relative(inward.getOpposite(),14).above(6),inward.toYRot(),7));
                views.add(new View("bar",door.relative(inward),inward.toYRot(),9));
                return;
            }
        throw new AssertionError("No tavern entrance");
    }

    // Street doors on the fixed regression seed, independent of the generator.
    private record Site(String label,int x,int y,int z,Direction inward,net.minecraft.world.level.block.Block station) {
        BlockPos point(int u,int h,int v){
            return new BlockPos(x,y+h,z).relative(inward,v).relative(inward.getCounterClockWise(),u);
        }
        boolean onBreak(Mob m){return m.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(point(0,0,-2)))<2;}
    }
    private static final Site[] EAST={
        new Site("butcher",1812,68,258,Direction.NORTH,Blocks.SMOKER),
        new Site("hall",1769,64,197,Direction.WEST,Blocks.CARTOGRAPHY_TABLE),
        new Site("chapel",1738,64,242,Direction.SOUTH,Blocks.BOOKSHELF),
        new Site("mill",1769,64,206,Direction.WEST,Blocks.GRINDSTONE),
        new Site("farm",1806,65,264,Direction.SOUTH,Blocks.COMPOSTER),
        new Site("guard",1746,64,221,Direction.NORTH,Blocks.BARREL),
        new Site("barn",1795,66,253,Direction.WEST,Blocks.HAY_BLOCK),
        new Site("stables",1803,66,252,Direction.SOUTH,Blocks.WATER_CAULDRON)};
    private static final Site[] WEST={
        new Site("butcher",-2070,67,506,Direction.NORTH,Blocks.SMOKER),
        new Site("hall",-2021,64,510,Direction.NORTH,Blocks.CARTOGRAPHY_TABLE),
        new Site("chapel",-2048,66,500,Direction.WEST,Blocks.BOOKSHELF),
        new Site("mill",-2075,66,546,Direction.SOUTH,Blocks.GRINDSTONE),
        new Site("farm",-2079,67,506,Direction.NORTH,Blocks.COMPOSTER),
        new Site("guard",-2023,66,496,Direction.EAST,Blocks.BARREL)};
    private static Site[] sites(int x){return x>0?EAST:WEST;}
    private static void inspectSites(ServerLevel w,int x,ArrayList<View> views){
        for(var site:sites(x)){
            var station=site.point(2,0,5);
            if(!w.getBlockState(station).is(site.station()))throw new AssertionError("Missing "+site.label()+" station "+station);
            landing(w,site.point(1,0,5));
            int entrance=switch(site.label()){case "farm","barn","stables" -> 2;default -> 0;};
            var door=site.point(0,0,entrance);
            if(!w.getBlockState(door).is(Blocks.SPRUCE_DOOR))throw new AssertionError("Missing door "+door);
            landing(w,site.point(0,0,-2));
            landing(w,site.point(0,0,entrance-1));
            if(site.label().equals("chapel")){
                var bell=site.point(0,10,0);
                if(!w.getBlockState(bell).is(Blocks.BELL)||
                    !((net.minecraft.world.level.block.BellBlock)Blocks.BELL).attemptToRing(w,bell,site.inward()))
                    throw new AssertionError("Bell failed at "+bell);
                landing(w,site.point(0,9,1));
                for(int h=9;h<=10;h++)if(!w.getBlockState(site.point(-1,h,1)).isAir())
                    throw new AssertionError("Blocked belfry exit");
                for(int h=0;h<9;h++)if(!w.getBlockState(site.point(-1,h,1)).is(Blocks.LADDER))
                    throw new AssertionError("Broken belfry ladder at "+site.point(-1,h,1)+" "+w.getBlockState(site.point(-1,h,1)));
            }
            if(site.label().equals("stables")||site.label().equals("barn")){
                for(int side:new int[]{1,-1}){
                    var pen=new net.minecraft.world.phys.AABB(site.point(side*2,0,0)).inflate(1.2);
                    var animal=site.label().equals("stables")?net.minecraft.world.entity.EntityTypes.HORSE:
                        side==1?net.minecraft.world.entity.EntityTypes.COW:net.minecraft.world.entity.EntityTypes.SHEEP;
                    if(w.getEntitiesOfClass(Mob.class,pen,m->m.getType()==animal).size()!=1)
                        throw new AssertionError("Missing livestock at "+pen);
                }
            }
            if(site.label().equals("guard")&&!w.getBlockState(site.point(1,0,2)).is(Blocks.IRON_DOOR))
                throw new AssertionError("Missing cell door");
            if(site.label().equals("mill")&&!w.getBlockState(site.point(0,8,-2)).is(Blocks.CHISELED_STONE_BRICKS))
                throw new AssertionError("Missing mill hub");
            if(x>0){
                boolean tall=site.label().equals("mill")||site.label().equals("chapel");
                int distance=switch(site.label()){
                    case "mill" -> 15;
                    case "chapel" -> 13;
                    case "butcher","hall" -> 8;
                    case "guard" -> 7;
                    case "barn" -> 10;
                    default -> 12;
                };
                int side=site.label().equals("butcher")?-1:site.label().equals("hall")?1:3;
                float yaw=(float)Math.toDegrees(Math.atan2(side,distance+1));
                views.add(new View(site.label(),site.point(side,tall?8:4,-distance),
                    site.inward().toYRot()+yaw,tall?8:10));
            }
        }
        if(x>0){
            views.add(new View("bakery",new BlockPos(1797,70,236),174,7));
            views.add(new View("guest",new BlockPos(1762,68,220),130,6));
            views.add(new View("guestbed",new BlockPos(1761,68,216),155,20));
            views.add(new View("cell",new BlockPos(1747,64,218),61,12));
        }
    }

    private static int awaitShift(TestServerContext server,int x,int z,String phase){
        int start=server.computeOnServer(s->s.getTickCount());
        server.waitFor(s->{
            int elapsed=s.getTickCount()-start;
            return elapsed>=480||(elapsed>=75&&elapsed%5==0&&residents(s.overworld(),x,z,phase,false)==6+sites(x).length);
        },700);
        return server.computeOnServer(s->residents(s.overworld(),x,z,phase,true));
    }

    private static int residents(ServerLevel w,int x,int z,String phase,boolean verbose){
        int total=0,ready=0;
        var names=new java.util.HashSet<String>();
        for(var entity:w.getAllEntities()){
            if(!(entity instanceof Mob m)||!BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString().equals("crafttheages:resident"))continue;
            if(m.entityTags().contains("crafttheages_outer"))continue;
            if(Math.abs(m.getX()-x)>60||Math.abs(m.getZ()-z)>60)continue;
            total++;
            names.add(m.getName().getString());
            boolean ok=switch(phase){
                case "work" -> !m.getMainHandItem().isEmpty()&&!m.isSleeping();
                // Promenade destinations are block coordinates. A resident at the
                // center of the fifth block on the east or south side is in bounds.
                case "visit" -> m.isPassenger()&&BuiltInRegistries.ENTITY_TYPE.getKey(m.getVehicle().getType()).equals(Identifier.parse("crafttheages:seat"))
                    ||Math.abs(m.blockPosition().getX()-x)<=5&&Math.abs(m.blockPosition().getZ()-z)<=5
                    ||java.util.Arrays.stream(sites(x)).anyMatch(site->site.onBreak(m));
                default -> m.isSleeping();
            };
            if(ok)ready++;
            if(verbose)System.out.println("CITIZEN "+phase+" "+m.getName().getString()+" "+m.blockPosition()+" "+m.getMainHandItem()+" asleep="+m.isSleeping()+" ok="+ok+(ok?"":" going to "+m.getNavigation().getTargetPos()+" from "+m.position()));
        }
        if(verbose)System.out.println("TOWN "+phase+" "+ready+"/"+total+" ready");
        if(verbose&&(total!=6+sites(x).length||names.size()!=total))throw new AssertionError("Expected distinct residents at each workplace, got "+total);
        return ready;
    }

    private static java.util.Set<java.util.UUID> identities(ServerLevel level,int x,int z){
        var ids=new java.util.HashSet<java.util.UUID>();
        for(var entity:level.getAllEntities())
            if(!entity.entityTags().contains("crafttheages_outer")&&BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("crafttheages:resident")
                    &&Math.abs(entity.getX()-x)<60&&Math.abs(entity.getZ()-z)<60)
                ids.add(entity.getUUID());
        return ids;
    }

    @Override public void runTest(ClientGameTestContext c) {
        var builder=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setGenerateStructures(true);
            settings.setSeed("777777");
            if("checklist".equals(System.getenv("CTA_TOWN_TEST")))settings.setAllowCommands(true);
        });
        String route=System.getenv("CTA_TOWN_TEST");
        if("layout".equals(route)){
            try(var world=builder.create()){
                c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
                c.getInput().pressKey(InputConstants.KEY_F7);
                c.waitForScreen(PlaytestScreen.class);
                JournalTest.press(c,"Terrain");
                c.waitTicks(3);
                TerrainTest.livingChecklist(c);
            }
            return;
        }
        if("forest".equals(route)){
            net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
            try(var world=builder.create()){
                c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,700);
                world.getServer().runCommand("tp @a 0 205 0");
                c.waitTicks(60);
                world.getServer().runOnServer(s->ForestTest.survey(s.overworld(),0,0));
                ForestTest.orchard(c,world.getServer());
                save=world.getWorldSave();
            }
            try(var reopened=save.open()){
                ForestTest.reloaded(c,reopened.getServer());
            }
            return;
        }
        if("terrain".equals(route)||"realms".equals(route)){
            net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave terrainSave;
            try(var world=TerrainTest.create(c)){
                c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,1200);
                TerrainTest.check(c,world.getServer());
                if("realms".equals(route))ForestTest.orchard(c,world.getServer());
                terrainSave=world.getWorldSave();
            }
            try(var reopened=terrainSave.open()){
                TerrainTest.reloaded(c,reopened.getServer());
                if("realms".equals(route))ForestTest.reloaded(c,reopened.getServer());
            }
            return;
        }
        if("trade".equals(route)||"law".equals(route)){
            boolean law="law".equals(route);
            net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
            int coins=0;
            try(var world=builder.create()){
                c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,500);
                var server=world.getServer();
                server.runCommand("gamemode spectator @a");
                server.runCommand("time set noon");
                c.getInput().pressKey(InputConstants.KEY_F1);
                if(law)LawTest.surrender(c,server);
                else {
                    TradeTest.run(c,server);
                    coins=server.computeOnServer(s->TradeTest.balance(s.overworld().players().getFirst()));
                }
                save=world.getWorldSave();
            }
            try(var reopened=save.open()){
                c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,600);
                c.waitTicks(45);
                if(law)LawTest.afterRestart(c,reopened.getServer());
                else TradeTest.afterRestart(c,reopened.getServer(),coins);
            }
            return;
        }
        try(var world=builder.create()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,500);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set noon");
            if("checklist".equals(System.getenv("CTA_TOWN_TEST"))){
                ChecklistTest.run(c,world.getServer());
                return;
            }
            c.getInput().pressKey(InputConstants.KEY_F1);
            if("wild".equals(System.getenv("CTA_TOWN_TEST"))){
                WildTest.run(c,world.getServer());
                return;
            }
            boolean cityOnly="city".equals(System.getenv("CTA_TOWN_TEST"));
            if(!"core".equals(route))DistrictTest.run(c,world.getServer(),cityOnly);
            if(cityOnly)return;
            var original=new java.util.HashSet<java.util.UUID>();
            for(int startX:new int[]{1800,-2400}){
                var flights=new ArrayList<Flight>();
                var views=new ArrayList<View>();
                int[] target=new int[3];
                world.getServer().runOnServer(server->{
                    for(var dim:server.getAllLevels()){
                        var sets=dim.getChunkSource().getGeneratorState().possibleStructureSets();
                        System.out.println("TOWN "+dim.dimension()+" sets "+sets.stream().map(s->s.unwrapKey().toString()).toList());
                        for(var set:sets)for(var entry:set.value().structures())
                            if(entry.structure().unwrapKey().orElseThrow().identifier().getNamespace().equals("minecraft"))
                                throw new AssertionError("Vanilla generation still active");
                    }
                    var level=server.overworld();
                    ResourceKey<Structure> key=ResourceKey.create(Registries.STRUCTURE,Identifier.parse("crafttheages:market_town"));
                    System.out.println("TOWN generation "+server.getWorldGenSettings().options().generateStructures());
                    var result=level.findNearestMapStructure(HolderSet.direct(level.registryAccess().get(key).orElseThrow()),new BlockPos(startX,80,0),80,false);
                    if(result==null)throw new AssertionError("No town found");
                    int x=(result.getX()>>4)*16+8,z=(result.getZ()>>4)*16+8;
                    target[0]=x;target[2]=z;
                    System.out.println("TOWN location "+result+" center "+x+" "+z);
                });
                int x=target[0],z=target[2];
                world.getServer().runCommand("tp @a "+x+" 140 "+z+" 0 80");
                c.waitTicks(90);
                world.getServer().runOnServer(server->{
                    var w=server.overworld();
                    int guestBeds=0,cakes=0,ovens=0,doors=0,roofs=0,windows=0,min=320,max=0;
                    for(int i=x-40;i<=x+40;i++)for(int j=z-40;j<=z+40;j++)for(int k=52;k<=296;k++){
                        var state=w.getBlockState(new BlockPos(i,k,j));
                        if(i==x&&j==z&&state.is(Blocks.WATER_CAULDRON))target[1]=k-1;
                        if(state.isAir())continue;
                        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        if(state.is(Blocks.SPRUCE_DOOR)||id.getNamespace().equals("mcwdoors")){
                                if(state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)!=DoubleBlockHalf.LOWER)continue;
                                var top=w.getBlockState(new BlockPos(i,k+1,j));
                                if(!top.is(state.getBlock()) || top.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)!=DoubleBlockHalf.UPPER)
                                    throw new AssertionError("Missing upper door at "+i+" "+k+" "+j);
                                doors++;
                                min=Math.min(min,k);
                                max=Math.max(max,k);
                            }
                        if(state.is(Blocks.FURNACE)||state.is(Blocks.BLAST_FURNACE)){
                            var p=new BlockPos(i,k,j);
                            var facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                            if(!w.getBlockState(p.relative(facing.getOpposite())).is(Blocks.STONE_BRICKS))
                                throw new AssertionError("Furnace not backed by chimney "+p);
                            landing(w,p.relative(facing));
                            ovens++;
                        }
                        if((state.is(Blocks.BED.blue())||state.is(Blocks.BED.green()))&&
                            state.getValue(net.minecraft.world.level.block.AbstractBedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD)guestBeds++;
                        if(state.is(Blocks.CAKE))cakes++;
                        if(state.is(Blocks.ANVIL))inspectYard(w,new BlockPos(i,k,j),state.getValue(BlockStateProperties.HORIZONTAL_FACING),views);
                        if(state.is(Blocks.LECTERN))inspectTavern(w,new BlockPos(i,k,j),state.getValue(BlockStateProperties.HORIZONTAL_FACING),views);
                        if(state.is(Blocks.LOOM)){
                            var inward=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                            var loom=new BlockPos(i,k,j);
                            // The hearth is against the other side of the common wall.
                            int distance=4;
                            while(distance<=6&&!w.getBlockState(loom.relative(inward,distance)).is(Blocks.FURNACE))distance++;
                            if(distance>6)throw new AssertionError("Detached side hall");
                            var focus=loom.relative(inward,distance);
                            var front=w.getBlockState(focus).getValue(BlockStateProperties.HORIZONTAL_FACING);
                            for(int t=0;t<distance;t++)landing(w,loom.relative(inward,t).relative(front));
                            views.add(new View("wing",focus.relative(inward.getOpposite(),11).relative(front,14).above(17),
                                inward.toYRot()+(front==inward.getClockWise()?-45:45),45));
                        }
                        if(state.is(Blocks.OAK_STAIRS)){
                            var p=new BlockPos(i,k,j);
                            var facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                            if(!w.getBlockState(p.relative(facing.getOpposite()).below()).is(Blocks.OAK_STAIRS))
                                flights.add(checkFlight(w,p,facing));
                        }
                        if(id.getNamespace().equals("mcwroofs"))roofs++;
                        if(id.getNamespace().equals("mcwwindows"))windows++;
                    }
                    System.out.println("TOWN base "+target[1]+" doors "+doors+" elevations "+min+"-"+max+" roofs "+roofs+" windows "+windows);
                    System.out.println("TOWN checked "+ovens+" furnaces and "+flights.size()+" staircases");
                    System.out.println("TOWN landmarks "+views);
                    if(views.size()!=4)throw new AssertionError("Missing town landmarks");
                    if(guestBeds!=2||cakes!=1)throw new AssertionError("Guest rooms or bakery missing "+guestBeds+"/"+cakes);
                    inspectSites(w,x,views);
                    if(ovens!=6||doors<8+sites(x).length||flights.size()<2)throw new AssertionError("Missing interior");
                    if(doors<6)throw new AssertionError("Incomplete houses");
                    if(target[1]==0)throw new AssertionError("No town well");
                });
                int y=target[1];
                world.getServer().runCommand("gamemode adventure @a");
                c.runOnClient(mc->mc.options.autoJump().set(false));
                for(var flight:flights){
                    var pos=flight.start();
                    world.getServer().runCommand("tp @a "+pos.getX()+" "+pos.getY()+" "+pos.getZ()+" "+flight.up().toYRot()+" 0");
                    c.waitTicks(10);
                    c.getInput().holdKeyFor(o->o.keyUp,31);
                    c.waitTicks(5);
                    var top=c.computeOnClient(mc->mc.player.blockPosition());
                    System.out.println("TOWN climb "+pos+" toward "+flight.up()+" landed "+top);
                    if(top.getY()!=pos.getY()+4||top.distSqr(pos.relative(flight.up(),5).above(4))>4)
                        throw new AssertionError("Failed climb "+top);
                    c.getInput().holdKeyFor(o->o.keyDown,36);
                    c.waitTicks(6);
                    var foot=c.computeOnClient(mc->mc.player.blockPosition());
                    if(!foot.equals(pos))throw new AssertionError("Failed descent "+foot+" to "+pos);
                }
                world.getServer().runCommand("gamemode spectator @a");
                for(var view:views){
                    var eye=view.eye();
                    world.getServer().runCommand("tp @a "+eye.getX()+" "+eye.getY()+" "+eye.getZ()+" "+view.yaw()+" "+view.pitch());
                    c.waitTicks(18);
                    c.takeScreenshot(TestScreenshotOptions.of((startX==1800?"east":"west")+view.label()));
                }
                var server=world.getServer();
                int worked=awaitShift(server,x,z,"work");
                if(startX==1800){
                    original.addAll(server.computeOnServer(s->identities(s.overworld(),x,z)));
                    for(var view:java.util.List.of(
                        new View("keeper",new BlockPos(1761,64,219),180,8),
                        new View("smith",new BlockPos(1776,64,211),-55,10),
                        new View("flowers",new BlockPos(1764,64,231),180,7))){
                        var eye=view.eye();
                        server.runCommand("tp @a "+eye.getX()+" "+eye.getY()+" "+eye.getZ()+" "+view.yaw()+" "+view.pitch());
                        c.waitTicks(16);
                        c.takeScreenshot(TestScreenshotOptions.of(view.label()));
                    }
                }
                server.runCommand("time set 10500");
                int met=awaitShift(server,x,z,"visit");
                server.runCommand("tp @a "+x+" "+(y+3)+" "+(z-10)+" 0 14");
                c.waitTicks(22);
                c.takeScreenshot(TestScreenshotOptions.of(startX==1800?"eastmeet":"westmeet"));
                server.runCommand("time set midnight");
                int slept=awaitShift(server,x,z,"rest");
                if(startX==1800){
                    server.runCommand("tp @a 1757 65 217 135 43");
                    c.waitTicks(15);
                    c.takeScreenshot(TestScreenshotOptions.of("bedtime"));
                }
                server.runCommand("time set noon");
                int returned=awaitShift(server,x,z,"work");
                if(worked+met+slept+returned!=4*(6+sites(x).length))throw new AssertionError("Incomplete day "+worked+"/"+met+"/"+slept+"/"+returned);
                int[][] streets={{-32,37,-37,-40,34},{2,5,-13,4,10},{0,55,0,0,90},{16,24,28,150,27},{-9,3,2,-92,7},{18,13,-21,39,20}};
                for(int i=0;i<streets.length;i++){
                    int[] v=streets[i];
                    world.getServer().runCommand("tp @a "+(x+v[0])+" "+(y+v[1])+" "+(z+v[2])+" "+v[3]+" "+v[4]);
                    c.waitTicks(35);
                    c.takeScreenshot(TestScreenshotOptions.of((startX==1800?"town":"west")+i));
                }
            }
            // Return after the first town has fallen well outside the loaded area.
            world.getServer().runCommand("tp @a 1768 80 232");
            c.waitTicks(100);
            var reloaded=world.getServer().computeOnServer(s->identities(s.overworld(),1768,232));
            if(original.size()!=6+EAST.length||!original.equals(reloaded))throw new AssertionError("Residents changed after revisit");
            System.out.println("TOWN revisit verified all original residents");
        }
    }
}
