package ages;

import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;

final class TerrainTest {
    // The preset exports asynchronously. Fabric's normal builder expects the
    // creation screen to be ready on the very same frame.
    static TestSingleplayerContext create(ClientGameTestContext c){
        c.runOnClient(mc->net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc,()->{}));
        c.waitTicks(25);
        c.waitFor(mc->mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen,1200);
        var dir=c.computeOnClient(mc->{
            var screen=(net.minecraft.client.gui.screens.worldselection.CreateWorldScreen)mc.gui.screen();
            var ui=screen.getUiState();
            ui.setSeed("777777");
            ui.setAllowCommands(true);
            ui.setGenerateStructures(true);
            return mc.getLevelSource().getBaseDir().resolve(ui.getTargetFolder());
        });
        c.clickScreenButton("selectWorld.create");
        c.waitTicks(20);
        c.waitFor(mc->mc.gui.screen() instanceof net.minecraft.client.gui.screens.ConfirmScreen
            ||mc.getSingleplayerServer()!=null,800);
        c.tryClickScreenButton("selectWorld.experimentalsettings.proceed");
        c.tryClickScreenButton("gui.proceed");
        net.fabricmc.fabric.impl.client.gametest.util.ClientGameTestImpl.waitForWorldLoad(c);
        return new net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl(c,
            new net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl(c,dir),
            c.computeOnClient(mc->mc.getSingleplayerServer()));
    }

    static void check(ClientGameTestContext client, TestServerContext test){
        var loader=FabricLoader.getInstance();
        for(String id:new String[]{"reterraforged","distanthorizons","voxy"})
            loader.getModContainer(id).ifPresent(m->System.out.println("TERRAIN "+id+" "+m.getMetadata().getVersion()));
        test.runCommand("gamemode spectator @a");
        test.runCommand("time set noon");
        int[] center=new int[3];
        test.runOnServer(server->{
            var level=server.overworld();
            if(!TerrainProfile.active(level.registryAccess()))throw new AssertionError("Missing terrain preset registry");
            try {
                Object state=level.getChunkSource().randomState();
                var rtf=Class.forName("raccoonman.reterraforged.world.worldgen.RTFRandomState");
                if(rtf.getMethod("generatorContext").invoke(state)==null)
                    throw new AssertionError("ReTerraForged preset inactive");
            }catch(ReflectiveOperationException e){throw new AssertionError(e);}
            for(var dim:server.getAllLevels())
                for(var set:dim.getChunkSource().getGeneratorState().possibleStructureSets())
                    for(var entry:set.value().structures())
                        if(entry.structure().unwrapKey().orElseThrow().identifier().getNamespace().equals("minecraft"))
                            throw new AssertionError("Vanilla generation still active");
            ResourceKey<Structure> key=ResourceKey.create(Registries.STRUCTURE,Identifier.parse("crafttheages:market_town"));
            var town=level.findNearestMapStructure(HolderSet.direct(level.registryAccess().get(key).orElseThrow()),
                new BlockPos(0,80,0),128,false);
            if(town==null)throw new AssertionError("No town found");
            center[0]=(town.getX()>>4)*16+8;
            center[2]=(town.getZ()>>4)*16+8;
            System.out.println("TERRAIN town "+town+" center "+center[0]+" "+center[2]);
            var origin=level.getChunkSource().getGenerator().getOrigin(level.getChunkSource().randomState());
            long dx=(long)center[0]-origin.getMiddleBlockX(),dz=(long)center[2]-origin.getMiddleBlockZ();
            if(dx*dx+dz*dz<1600L*1600)throw new AssertionError("Too close to spawn");
            for(String id:new String[]{"wayside","outlaw_camp","market_town"}){
                var target=ResourceKey.create(Registries.STRUCTURE,Identifier.parse("crafttheages:"+id));
                var start=id.equals("market_town")?new BlockPos(6000,80,0):BlockPos.ZERO;
                var hit=level.findNearestMapStructure(HolderSet.direct(level.registryAccess().get(target).orElseThrow()),start,128,false);
                if(hit==null)throw new AssertionError("Missing "+id);
                int x=(hit.getX()>>4)*16+8,z=(hit.getZ()>>4)*16+8;
                if(id.equals("wayside")&&(x!=344||z!=40) || id.equals("outlaw_camp")&&(x!=-760||z!=184)
                        || id.equals("market_town")&&(x!=6264||z!=72))throw new AssertionError("Tour stop moved "+id+" "+x+" "+z);
                System.out.println("TERRAIN "+id+" "+x+" "+z);
            }
        });
        test.runCommand("tp @a "+center[0]+" 150 "+center[2]+" 0 80");
        client.waitTicks(100);
        test.runOnServer(server->{
            var level=server.overworld();
            int tin=0,nickel=0;
            var cursor=new BlockPos.MutableBlockPos();
            for(int x=-24;x<24;x++)for(int z=-24;z<24;z++)for(int y=-48;y<=136;y++){
                var state=level.getBlockState(cursor.set(center[0]+x,y,center[2]+z));
                if(state.is(Metals.BLOCKS.get("tin_ore"))||state.is(Metals.BLOCKS.get("deepslate_tin_ore")))tin++;
                if(state.is(Metals.BLOCKS.get("nickel_ore"))||state.is(Metals.BLOCKS.get("deepslate_nickel_ore")))nickel++;
            }
            System.out.println("TERRAIN tin "+tin+" nickel "+nickel);
            if(tin==0||nickel==0)throw new AssertionError("Missing ore");
            for(int y=level.getSeaLevel();y<level.getMaxY();y++){
                if(level.getBlockState(new BlockPos(center[0],y,center[2])).is(Blocks.WATER_CAULDRON)){
                    center[1]=y;
                    System.out.println("TERRAIN well "+center[0]+" "+y+" "+center[2]);
                    return;
                }
            }
            throw new AssertionError("Missing market well");
        });
        if(center[0]!=-1224||center[1]!=88||center[2]!=-1128)throw new AssertionError("Tour well moved");
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
        client.waitForScreen(PlaytestScreen.class);
        client.waitTicks(3);
        client.takeScreenshot("terrain-guide");
        JournalTest.press(client,"Travel");
        client.waitTicks(3);
        JournalTest.press(client,"Foxhill");
        client.waitTicks(40);
        test.runOnServer(server->{
            var p=server.overworld().players().getFirst();
            if(!p.blockPosition().equals(new BlockPos(-1224,130,-1156)))throw new AssertionError("Terrain F7 link "+p.position());
        });
        test.runCommand("execute as @a at @s run ages terrain");
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        client.waitTicks(20);
        client.takeScreenshot("terrain-view");
        test.runCommand("tp @a 6264 175 72 0 80");
        client.waitTicks(100);
        test.runOnServer(server->{
            var level=server.overworld();
            int y=level.getSeaLevel();
            while(y<=level.getMaxY()&&!level.getBlockState(new BlockPos(6264,y,72)).is(Blocks.WATER_CAULDRON))y++;
            if(y>level.getMaxY())throw new AssertionError("Eastern market missing");
            System.out.println("TERRAIN Eastern market well "+y);
        });
        test.runCommand("execute as @a at @s run ages terrain");
        client.waitTicks(15);
        client.takeScreenshot("eastern-town");
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        System.out.println("TERRAIN town generated OK");
    }
    static void reloaded(ClientGameTestContext client,TestServerContext test){
        client.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
        test.runCommand("tp @a -1224 130 -1156 0 55");
        client.waitTicks(60);
        test.runOnServer(server->{
            var level=server.overworld();
            if(!TerrainProfile.active(level.registryAccess())
                    ||!level.getBlockState(new BlockPos(-1224,88,-1128)).is(Blocks.WATER_CAULDRON))
                throw new AssertionError("Terrain or town missing after reload");
            System.out.println("TERRAIN reload OK");
        });
    }
}
