package ages;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;

// This list is deliberately independent of the planner. A shifted street or
// missing building on the tour seed should fail here, even if generation succeeds.
final class DistrictTest {
    private record Stop(String name,int x,int y,int z,int dx,int dz,int depth){
        BlockPos at(int u,int h,int v){return new BlockPos(x+dx*v+dz*u,y+h,z+dz*v-dx*u);}
        boolean publicGround(){return name.equals("plot")||name.equals("cemetery");}
        int start(){return switch(name){
            case "fishery","coop","farmstead" -> 3;
            case "tannery","sawmill" -> 2;
            default -> 0;
        };}
    }
    private static final Stop[] CITY={
        new Stop("store",-6853,64,13,-1,0,7),
        new Stop("farmstead",-6853,64,23,-1,0,9),
        new Stop("coop",-6845,64,13,1,0,7),
        new Stop("plot",-6845,64,31,1,0,7),
        new Stop("townhouse",-6915,69,66,0,-1,7),
        new Stop("carpenter",-6906,67,66,0,-1,7),
        new Stop("tailor",-6897,67,66,0,-1,7),
        new Stop("fishery",-6853,64,33,-1,0,7),
        new Stop("granary",-6816,66,71,0,-1,7),
        new Stop("brewery",-6849,72,112,1,0,7),
        new Stop("cemetery",-6857,73,115,-1,0,7),
        new Stop("library",-6849,73,122,1,0,9),
        new Stop("watermill",-6857,64,51,-1,0,9),
        new Stop("apothecary",-6857,74,125,-1,0,7),
        new Stop("sawmill",-6813,66,81,0,1,7),
        new Stop("tannery",-6800,65,83,0,1,7),
        new Stop("warehouse",-6909,71,77,-1,0,9),
        new Stop("court",-6868,72,100,-1,0,9),
        new Stop("bounty",-6902,70,76,1,0,7),
        new Stop("manor",-6834,64,19,1,0,9),
        new Stop("barracks",-6810,64,60,0,-1,9),
        new Stop("treasury",-6868,75,131,-1,0,7),
        new Stop("bookshop",-6832,64,37,1,0,7),
        new Stop("jeweler",-6807,68,94,0,1,7),
        new Stop("townhouse",-6866,64,13,-1,0,7),
        new Stop("plot",-6879,64,13,-1,0,7),
        new Stop("farmstead",-6892,64,14,-1,0,9),
        new Stop("townhouse",-6915,67,53,0,-1,7),
        new Stop("townhouse",-6915,67,40,0,-1,7),
        new Stop("townhouse",-6915,66,27,0,-1,7)
    };

    private static void board(ServerLevel w,int x,int y,int z,String size){
        var pos=new BlockPos(x-4,y+2,z+3);
        if(!(w.getBlockEntity(pos) instanceof SignBlockEntity sign)
            ||sign.getText(SignTextSlot.FRONT).getMessages(false).stream().noneMatch(c->c.getString().contains(size)))
            throw new AssertionError("Missing "+size+" notice board "+pos+" "+w.getBlockState(pos));
        System.out.println("TOWN verified "+size+" "+pos);
    }

    private static void testSeat(ClientGameTestContext c,TestServerContext server,BlockPos pos,String model,Direction view){
        var id=Identifier.parse("mcwfurnitures:"+model);
        boolean furniture=BuiltInRegistries.BLOCK.containsKey(id);
        var approach=pos.relative(view);
        // Approach the garden chair from the side, clear of the table.
        if(model.equals("oak_chair"))approach=pos.south();
        server.runCommand("tp @a "+approach.getX()+" "+approach.getY()+" "+approach.getZ());
        c.waitTicks(10);
        server.runOnServer(s->{
            var w=s.overworld();
            var state=w.getBlockState(pos);
            if((furniture?!BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id):!state.is(Blocks.SPRUCE_STAIRS))
                    ||state.getValue(BlockStateProperties.HORIZONTAL_FACING)!=(furniture?view:view.getOpposite()))
                throw new AssertionError("Incorrect seat at "+pos+" "+state);
            if(furniture){
                var player=w.players().getFirst();
                var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
                var result=player.gameMode.useItemOn(player,w,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                if(!player.isPassenger())throw new AssertionError("Cannot sit at "+pos+" "+result);
                player.stopRiding();
                if(player.isPassenger())throw new AssertionError("Cannot leave seat at "+pos);
            }
            System.out.println("TOWN verified "+(furniture?"sit and dismount ":"fallback seat ")+pos+" "+state);
        });
    }

    private static void outdoors(ServerLevel w){
        // Check each addition from the original room to the far end.
        for(int[] spec:new int[][]{
            {-6906,67,59,0,-1,5},
            {-6894,67,63,1,0,4},
            {-6842,72,112,1,0,5},
            {-6797,65,87,1,0,4},
            {-6831,64,24,0,1,5},
            {-6829,64,34,0,-1,4},
            {-6804,68,97,1,0,5},
            {-6897,64,18,0,1,5},
            {-6912,67,50,1,0,5},
            {-6912,67,37,1,0,5},
            {-6912,66,24,1,0,5}
        }){
            var door=new BlockPos(spec[0],spec[1],spec[2]);
            for(int i=-1;i<spec[5];i++){
                var pos=door.offset(i*spec[3],0,i*spec[4]);
                var state=w.getBlockState(pos);
                if(!w.getBlockState(pos.below()).isSolidRender()||
                    !state.isAir()&&!state.is(Blocks.CARPET.red())||!w.getBlockState(pos.above()).isAir())
                    throw new AssertionError("Blocked connection "+pos+" "+state);
            }
            if(!w.getBlockState(door.above(2)).is(Blocks.DARK_OAK_LOG))
                throw new AssertionError("Missing lintel "+door);
        }
        if(!w.getBlockState(new BlockPos(-6848,74,131)).is(Blocks.CHERRY_LOG)
          ||!w.getBlockState(new BlockPos(-6851,74,131)).isAir()
          ||!w.getBlockState(new BlockPos(-6863,75,96)).is(Blocks.IRON_CHAIN)
          ||!w.getBlockState(new BlockPos(-6805,64,72)).is(Blocks.DARK_OAK_LOG)
          ||!w.getBlockState(new BlockPos(-6808,68,72)).is(Blocks.LANTERN))
            throw new AssertionError("Missing street details");
        var spring=new BlockPos(-6839,64,23);
        if(!w.getBlockState(spring).is(Blocks.WATER))throw new AssertionError("Missing fountain");
        for(int i=-2;i<=2;i++)for(int sign:new int[]{-2,2}){
            if(!w.getBlockState(spring.offset(i,0,sign)).isSolidRender()
                ||!w.getBlockState(spring.offset(sign,0,i)).isSolidRender())
                throw new AssertionError("Missing fountain rim");
        }
        System.out.println("TOWN verified eleven additions, garden and street furniture");
    }
    private static void city(ServerLevel w){
        board(w,-6856,66,72,"CITY");
        outdoors(w);
        int sails=0,wheels=0;
        for(var e:w.getAllEntities())if(Math.abs(e.getX()+6856)<76&&Math.abs(e.getZ()-72)<76){
            if(e.entityTags().contains("cta_sails"))sails++;
            if(e.entityTags().contains("cta_waterwheel"))wheels++;
        }
        if(sails!=1||wheels!=1)throw new AssertionError("Missing or duplicate mill rotors "+sails+"/"+wheels);
        System.out.println("BETA windmill and waterwheel anchors OK");
        var houses=new HashSet<net.minecraft.world.level.block.Block>();
        for(var site:CITY){
            var pos=site.at(0,0,site.start());
            if(site.publicGround()){
                if(!w.getBlockState(site.at(1,0,0)).is(site.name.equals("plot")?Blocks.SPRUCE_LOG:Blocks.COBBLESTONE_WALL))
                    throw new AssertionError("Missing "+site.name+" "+pos);
                continue;
            }
            if(site.name.equals("townhouse")||site.name.equals("manor")){
                if(site.name.equals("townhouse"))houses.add(w.getBlockState(site.at(0,5,site.depth)).getBlock());
                for(int v=2;v<=4;v++)if(w.getBlockState(site.at(-2,4,v)).isAir())
                    throw new AssertionError("Missing loft furniture "+site);
                for(int v=-1;v<=site.depth-2;v++)for(int h=4;h<=5;h++)
                    if(v!=0&&!w.getBlockState(site.at(0,h,v)).isAir())
                        throw new AssertionError("Blocked upper passage "+site);
                if(!w.getBlockState(site.at(0,4,0)).is(Blocks.SPRUCE_DOOR)
                    ||!w.getBlockState(site.at(0,4,-1)).isAir())throw new AssertionError("Blocked balcony "+site);
                for(int h=0;h<4;h++){
                    var step=site.at(2,h,h+2);
                    if(!w.getBlockState(step).is(Blocks.SPRUCE_STAIRS))throw new AssertionError("Missing stair "+site);
                    for(int j=1;j<=3;j++)if(!w.getBlockState(step.above(j)).isAir())
                        throw new AssertionError("Stair clearance "+site);
                }
                if(!w.getBlockState(site.at(2,0,1)).isAir()||!w.getBlockState(site.at(2,4,6)).isAir())
                    throw new AssertionError("Missing landing "+site);
            }
            if(!w.getBlockState(pos).is(Blocks.SPRUCE_DOOR))throw new AssertionError("Missing doorway "+site);
            for(int h=0;h<=1;h++){
                var bedside=site.at(-2,h,site.depth-3);
                if(!w.getBlockState(bedside).isAir())throw new AssertionError("Blocked bedside "+site+" "+bedside);
            }
            var sign=site.at(-1,1,site.start()-1);
            if(!(w.getBlockEntity(sign) instanceof SignBlockEntity))throw new AssertionError("Missing sign "+site);
            for(int v=-2;v<site.depth-1;v++)for(int h=0;h<=1;h++){
                if(v==site.start())continue;
                var step=site.at(0,h,v);
                var state=w.getBlockState(step);
                if(!state.getCollisionShape(w,step).isEmpty()&&!state.is(Blocks.CARPET.red()))
                    throw new AssertionError("Obstacle in "+site.name+" "+step+" "+state);
            }
        }
        if(BuiltInRegistries.BLOCK.containsKey(Identifier.parse("mcwfurnitures:spruce_chair"))){
            for(int x:new int[]{-6870,-6872})for(int z=99;z<=101;z++)
                if(!w.getBlockState(new BlockPos(x,72,z)).isAir())throw new AssertionError("Narrow court aisle");
        }
        if(!houses.equals(Set.of(Blocks.CALCITE,Blocks.PACKED_MUD,Blocks.BRICKS,Blocks.SMOOTH_SANDSTONE)))
            throw new AssertionError("Missing townhouse styles "+houses);
        for(var site:CITY){
            var detail=switch(site.name){
                case "store" -> Blocks.MELON;
                case "tailor" -> Blocks.WOOL.cyan();
                case "apothecary" -> Blocks.POTTED_ALLIUM;
                case "jeweler" -> Blocks.AMETHYST_CLUSTER;
                default -> null;
            };
            if(detail!=null&&!w.getBlockState(site.at(-2,1,-1)).is(detail))
                throw new AssertionError("Missing display "+site);
        }
        System.out.println("TOWN verified four townhouse styles, loft access and shop displays");
        for(int[] gate:new int[][]{{-6787,64,77,1,0},{-6853,74,141,0,1},{-6925,71,70,-1,0},{-6850,64,3,0,-1}}){
            var mid=new BlockPos(gate[0],gate[1],gate[2]);
            for(int v=-2;v<=2;v++)for(int h=0;h<4;h++){
                var pos=mid.offset(v*gate[3],h,v*gate[4]);
                if(!w.getBlockState(pos).isAir())throw new AssertionError("Blocked city gate "+pos);
            }
            if(!w.getBlockState(mid.above(7)).is(Blocks.STONE_BRICKS))throw new AssertionError("Missing gate "+mid);
        }
        for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1}){
            var base=new BlockPos(-6856+dx*69,63,72+dz*69);
            // The ladder occupies the outside corner. Locate its foot even
            // where the foundation extends below the waterline.
            var ladder=base.offset(dx,1,dz);
            while(ladder.getY()<140&&!w.getBlockState(ladder).is(Blocks.LADDER))ladder=ladder.above();
            for(int h=0;h<10;h++)if(!w.getBlockState(ladder.above(h)).is(Blocks.LADDER))
                throw new AssertionError("Missing watchtower ladder "+ladder.above(h));
            for(int[] step:new int[][]{{3,3},{3,2},{2,2},{1,2},{1,1},{0,1},{0,0}}){
                var pos=ladder.offset(-dx*(1+step[0]),0,-dz*(1+step[1]));
                if(!w.getBlockState(pos).isAir()||!w.getBlockState(pos.above()).isAir()||
                   !w.getBlockState(pos.below()).isSolidRender())throw new AssertionError("Blocked tower "+pos);
            }
        }
        System.out.println("TOWN verified 30 district sites and four gates and four watchtowers");
    }
    private static boolean shift(ServerLevel w,int phase,boolean report){
        var people=new ArrayList<Mob>();
        for(var entity:w.getAllEntities())
            if(entity instanceof Mob m&&m.entityTags().contains("crafttheages_outer")&&Math.abs(m.getX()+6856)<76&&Math.abs(m.getZ()-72)<76)people.add(m);
        int ready=0;
        for(var site:CITY){
            if(site.publicGround())continue;
            var target=switch(phase){case 1 -> site.at(0,0,-2);case 2 -> site.at(-2,0,site.depth-2);default -> site.at(1,0,site.depth-2);};
            if(people.stream().anyMatch(m->m.entityTags().contains("crafttheages_"+site.name)
                &&m.blockPosition().distSqr(target)<=2&&(phase==1|| (phase==2?m.isSleeping():!m.getMainHandItem().isEmpty()))))ready++;
            else if(report)System.out.println("TOWN missing "+site.name+" at "+target+" found "+people.stream()
                .filter(m->m.entityTags().contains("crafttheages_"+site.name)).map(m->m.position()+" target "+m.getNavigation().getTargetPos()+" riding "+m.isPassenger()).toList());
        }
        if(report)System.out.println("TOWN district shift "+phase+" "+ready+"/"+people.size());
        return people.size()==27&&ready==27;
    }
    private static void checkShift(TestServerContext server,int phase){
        int begin=server.computeOnServer(s->s.getTickCount());
        server.waitFor(s->{
            int elapsed=s.getTickCount()-begin;
            return elapsed>360||(elapsed>=75&&elapsed%10==0&&shift(s.overworld(),phase,false));
        },550);
        if(!server.computeOnServer(s->shift(s.overworld(),phase,true)))throw new AssertionError("Incomplete district shift "+phase);
    }

    private static Set<UUID> seatedResidents(ServerLevel w){
        var ids=new HashSet<UUID>();
        for(var e:w.getAllEntities())if(e.entityTags().contains("crafttheages_seat")&&e.isVehicle())
            ids.add(e.getFirstPassenger().getUUID());
        return ids;
    }

    private static boolean resident(Mob m){
        return BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString().equals("crafttheages:resident");
    }

    private static int asleep(ServerLevel w,boolean report){
        int sleeping=0;
        for(var e:w.getAllEntities())if(e instanceof Mob m&&resident(m)){
            if(m.isSleeping())sleeping++;
            else if(report)System.out.println("TOWN awake "+m.getName().getString()+" "+m.position()+" to "+m.getNavigation().getTargetPos());
        }
        return sleeping;
    }

    private static void removeOccupiedSeat(ClientGameTestContext c,TestServerContext server){
        record Taken(BlockPos pos,UUID rider,net.minecraft.world.level.block.state.BlockState state){}
        var taken=server.computeOnServer(s->{
            var w=s.overworld();
            for(var e:w.getAllEntities())if(e.entityTags().contains("crafttheages_tavern")&&e.isVehicle()){
                var pos=e.blockPosition();
                return new Taken(pos,e.getFirstPassenger().getUUID(),w.getBlockState(pos));
            }
            throw new AssertionError("Expected a tavern guest");
        });
        server.runCommand("tp @a "+taken.pos.getX()+" 69 87 180 10");
        server.runCommand("gamemode creative @a");
        c.waitTicks(10);
        server.runOnServer(s->{
            var w=s.overworld();
            var player=w.players().getFirst();
            var hit=new BlockHitResult(Vec3.atCenterOf(taken.pos),Direction.UP,taken.pos,false);
            player.gameMode.useItemOn(player,w,player.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,hit);
            if(player.isPassenger())throw new AssertionError("Player shared occupied seat");
            w.setBlockAndUpdate(taken.pos,Blocks.AIR.defaultBlockState());
        });
        c.waitTicks(12);
        server.runOnServer(s->{
            var w=s.overworld();
            var rider=w.getEntity(taken.rider);
            if(rider==null||rider.isPassenger())throw new AssertionError("Lost or stuck rider after chair removal");
            w.setBlockAndUpdate(taken.pos,taken.state);
            System.out.println("TOWN verified occupied seat and removal "+taken.pos);
        });
        server.runCommand("gamemode spectator @a");
    }

    private static void checkSeats(ServerLevel w,boolean evening){
        var places=new HashSet<BlockPos>();
        int tavern=0;
        for(var e:w.getAllEntities()){
            if(!e.entityTags().contains("crafttheages_seat"))continue;
            var pos=e.blockPosition();
            if(!places.add(pos)||e.getPassengers().size()!=1||!(e.getFirstPassenger() instanceof Mob m)
                    ||!resident(m)
                    ||!m.getMainHandItem().isEmpty()||!e.getType().canSerialize())
                throw new AssertionError("Invalid seat at "+pos);
            double height=m.getY()-pos.getY();
            if(height< -0.25||height>0)throw new AssertionError("Seat height "+height);
            boolean inside=e.entityTags().contains("crafttheages_tavern");
            if(inside)tavern++;
            System.out.println("TOWN seated "+m.getName().getString()+" "+pos+" "+m.position()+" "+e.getYRot());
        }
        System.out.println("TOWN seats "+tavern+" in tavern, "+(places.size()-tavern)+" outside");
        if(evening?(tavern==0||places.size()==tavern):!places.isEmpty())
            throw new AssertionError("Incorrect evening seating "+places);
    }

    static void run(ClientGameTestContext c,TestServerContext server,boolean cityOnly){
        for(String spec:new String[]{"HAMLET 1368 69 -1480","VILLAGE 1352 64 1080","BOROUGH 4776 64 40","CITY -6856 66 72"}){
            if(cityOnly&&!spec.startsWith("CITY "))continue;
            var tokens=spec.split(" ");
            int x=Integer.parseInt(tokens[1]),y=Integer.parseInt(tokens[2]),z=Integer.parseInt(tokens[3]);
            server.runCommand("tp @a "+x+" "+(y+80)+" "+z+" 0 90");
            c.waitTicks(100);
            server.runOnServer(s->board(s.overworld(),x,y,z,tokens[0]));
            server.runCommand("tp @a "+(x+17)+" "+(y+43)+" "+(z+34)+" 155 44");
            c.waitTicks(35);
            c.takeScreenshot(TestScreenshotOptions.of(tokens[0]));
        }
        server.runCommand("tp @a -6856 85 72");
        c.waitTicks(35);
        server.runOnServer(s->city(s.overworld()));
        checkShift(server,0);
        server.runCommand("time set 10500");
        checkShift(server,1);
        server.runCommand("time set 11200");
        c.waitTicks(310);
        server.runOnServer(s->checkSeats(s.overworld(),true));
        for(String shot:new String[]{"taproom -6861 69 88 145 10","supper -6865 69 88 -140 10",
                "benchBreak -6827 65 74 125 9","gardenBreak -6845 74 131 90 9"}){
            String[] parts=shot.split(" ",2);
            server.runCommand("tp @a "+parts[1]);c.waitTicks(20);
            c.takeScreenshot(TestScreenshotOptions.of(parts[0]));
        }
        server.runCommand("tp @a -6861 69 88 145 10");
        c.waitTicks(20);
        server.runCommand("time set 11800");
        c.waitTicks(10);
        server.runOnServer(s->{
            int guests=0;
            for(var e:s.overworld().getAllEntities())if(e.entityTags().contains("crafttheages_tavern")
                    &&e.getFirstPassenger() instanceof Mob m&&m.isUsingItem())guests++;
            if(guests==0)throw new AssertionError("No tavern guests eating");
            System.out.println("TOWN supper "+guests);
        });
        c.takeScreenshot(TestScreenshotOptions.of("dining"));
        c.waitTicks(55);
        server.runOnServer(s->checkSeats(s.overworld(),true));
        {
            var ids=server.computeOnServer(s->seatedResidents(s.overworld()));
            server.runCommand("tp @a 1368 110 -1480");
            server.waitFor(s->seatedResidents(s.overworld()).isEmpty(),600);
            server.runCommand("tp @a -6856 85 72");
            server.waitFor(s->seatedResidents(s.overworld()).containsAll(ids),600);
            server.runOnServer(s->{
                checkSeats(s.overworld(),true);
                if(ids.isEmpty()||!seatedResidents(s.overworld()).equals(ids))
                    throw new AssertionError("Seated visitors changed across chunk unload");
            });
            System.out.println("TOWN seated residents reloaded "+ids.size());
        }
        if(cityOnly)removeOccupiedSeat(c,server);
        server.runCommand("tp @a -6856 85 72");
        c.waitTicks(45);
        server.runCommand("time set midnight");
        checkShift(server,2);
        // The baker crosses the entire city from the tavern to the north gate.
        int begin=server.computeOnServer(s->s.getTickCount());
        server.waitFor(s->s.getTickCount()-begin>=480||s.getTickCount()%10==0&&asleep(s.overworld(),false)==41,600);
        server.runOnServer(s->{
            checkSeats(s.overworld(),false);
            int sleeping=asleep(s.overworld(),true);
            System.out.println("TOWN asleep "+sleeping);
            if(sleeping!=41)throw new AssertionError("Incomplete bedtime in the city");
        });
        server.runCommand("time set noon");
        checkShift(server,0);
        for(String shot:new String[]{
                "southGarden -6856 78 132 -98 20","green -6842 84 124 46 38",
                "courtLane -6858 75 100 153 17","linen -6858 75 101 136 15",
                "handcart -6807 66 77 -158 14","seating -6833 67 75 -160 20",
                "gardenRoom -6890 69 30 140 16","reading -6911 67 37 -90 11",
                "sideRooms -6897 78 55 125 24","greenhouse -6903 68 26 -126 18",
                "basin -6847 68 29 -126 18","spring -6843 66 30 -150 16",
                "lanes -6878 89 39 74 30","shed -6899 72 53 60 22",
                "row -6900 82 58 127 24","eaves -6921 77 62 173 20",
                "fronts -6845 69 14 96 13","corner -6849 72 32 -136 17",
                "manorFront -6847 72 24 -110 11","highStreet -6852 80 117 4 11",
                "carpentry -6907 71 75 -174 7","books -6842 70 37 -90 15",
                "topFloor -6915 73 65 -144 12"}){
            String[] parts=shot.split(" ",2);
            server.runCommand("tp @a "+parts[1]);c.waitTicks(18);
            c.takeScreenshot(TestScreenshotOptions.of(parts[0]));
        }
        server.runCommand("time set 12900");
        server.runCommand("tp @a -6856 78 132 -98 20");c.waitTicks(36);
        c.takeScreenshot(TestScreenshotOptions.of("evening"));
        server.runCommand("time set noon");
        server.runCommand("gamemode creative @a");
        testSeat(c,server,new BlockPos(-6831,65,71),"spruce_chair",Direction.EAST);
        testSeat(c,server,new BlockPos(-6849,74,129),"oak_chair",Direction.EAST);
        server.runCommand("gamemode spectator @a");
        if(cityOnly)return;
        for(String shot:new String[]{"gate -6767 72 80 99 12","tower -6769 85 -9 45 27","streets -6871 102 130 -165 35","harbour -6910 102 15 -47 30","board -6859 67 71 10 7"}){
            String[] parts=shot.split(" ",2);
            server.runCommand("tp @a "+parts[1]);c.waitTicks(24);
            c.takeScreenshot(TestScreenshotOptions.of(parts[0]));
        }
        var seen=new HashSet<String>();
        for(var stop:CITY)if(seen.add(stop.name)){
            boolean tall=stop.name.equals("townhouse")||stop.name.equals("manor");
            var eye=stop.at(1,tall?8:5,tall?-10:-8);
            double yaw=Math.toDegrees(Math.atan2(-stop.dx,stop.dz))+6;
            server.runCommand("tp @a "+eye.getX()+" "+eye.getY()+" "+eye.getZ()+" "+yaw+" 13");
            c.waitTicks(15);
            c.takeScreenshot(TestScreenshotOptions.of(stop.name));
        }
    }
}
