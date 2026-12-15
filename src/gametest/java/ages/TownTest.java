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

    @Override public void runTest(ClientGameTestContext c) {
        try(var world=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setGenerateStructures(true);
            settings.setSeed("777777");
        }).create()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,500);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set noon");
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
                    int ovens=0,doors=0,roofs=0,windows=0,min=320,max=0;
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
                    if(ovens!=doors||flights.size()<2)throw new AssertionError("Missing interior");
                    if(doors<6)throw new AssertionError("Incomplete houses");
                    if(target[1]==0)throw new AssertionError("No town well");
                });
                int y=target[1];
                if(startX==1800)c.getInput().pressKey(InputConstants.KEY_F1);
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
                int[][] streets={{-32,37,-37,-40,34},{2,5,-13,4,10},{0,55,0,0,90},{16,24,28,150,27},{-9,3,2,-92,7},{18,13,-21,39,20}};
                for(int i=0;i<streets.length;i++){
                    int[] v=streets[i];
                    world.getServer().runCommand("tp @a "+(x+v[0])+" "+(y+v[1])+" "+(z+v[2])+" "+v[3]+" "+v[4]);
                    c.waitTicks(35);
                    c.takeScreenshot(TestScreenshotOptions.of((startX==1800?"town":"west")+i));
                }
            }
        }
    }
}
