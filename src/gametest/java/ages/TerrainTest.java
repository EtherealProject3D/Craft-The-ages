package ages;

import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;

final class TerrainTest {
    static void livingChecklist(ClientGameTestContext client){
        JournalTest.press(client,"Living world");
        client.waitTicks(3);
        client.runOnClient(mc->{
            var buttons=mc.gui.screen().children().stream()
                .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast).toList();
            var footer=buttons.stream().filter(b->b.getMessage().getString().equals("All sections")).findFirst().orElseThrow();
            var rows=buttons.stream().filter(b->b.getMessage().getString().matches(".*[0-9]+[.] .*")).toList();
            if(rows.size()!=12||rows.stream().anyMatch(b->b.getY()+b.getHeight()>=footer.getY()))
                throw new AssertionError("Missing or obscured field checks "+rows.size());
        });
        client.takeScreenshot("living-checklist");
        JournalTest.press(client,"Road escort");
        client.waitTicks(3);
        JournalTest.press(client,"Sections");
        System.out.println("FIELD twelve visible rows and last check opened OK");
    }
    private static boolean realms(){return "realms".equals(System.getenv("CTA_TOWN_TEST"));}
    private static void applyRealms(Object screen){
        try(var in=TerrainTest.class.getResourceAsStream("/medieval-realms.json")){
            var settings=Class.forName("raccoonman.reterraforged.data.worldgen.preset.settings.Preset");
            var codec=(com.mojang.serialization.Codec<?>)settings.getField("DIRECT_CODEC").get(null);
            var json=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8));
            var preset=codec.parse(com.mojang.serialization.JsonOps.INSTANCE,json).getOrThrow();
            var create=Class.forName("raccoonman.reterraforged.client.gui.screen.createworld.RTFCreateWorld");
            create.getMethod("apply",net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.class,
                net.minecraft.network.chat.Component.class,settings).invoke(null,screen,
                    net.minecraft.network.chat.Component.literal("Medieval Realms"),preset);
        }catch(Exception e){throw new AssertionError("Medieval Realms preset",e);}
    }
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
        if(realms()){
            c.runOnClient(mc->applyRealms(mc.gui.screen()));
            c.waitTicks(60);
            c.waitFor(mc->mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen,1200);
        }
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
        ChecklistTest.filters();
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
                if(!realms()&&(id.equals("wayside")&&(x!=344||z!=40) || id.equals("outlaw_camp")&&(x!=-760||z!=184)
                        || id.equals("market_town")&&(x!=6376||z!=-216)))throw new AssertionError("Tour stop moved "+id+" "+x+" "+z);
                System.out.println("TERRAIN "+id+" "+x+" "+z);
            }
        });
        test.runCommand("tp @a "+center[0]+" 150 "+center[2]+" 0 80");
        client.waitTicks(100);
        test.runOnServer(server->{
            var level=server.overworld();
            ForestTest.survey(level,center[0],center[2]);
            ForestTest.clearance(level,center[0],center[2]);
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
                    var pl=level.players().getFirst();
                    var ground=new BlockPos(center[0],y-1,center[2]);
                    var original=level.getChunkSource().getGenerator().getBaseHeight(ground.getX(),ground.getZ(),
                        net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,level.getChunkSource().randomState())-1;
                    var floor=ground.atY(Math.min(original,y-1));
                    if(!Camping.protectedSite.test(pl,floor.below(9))||Camping.protectedSite.test(pl,floor.below(10)))
                        throw new AssertionError("Town depth");
                    if(!level.getBlockState(ground.offset(4,1,-4)).is(Blocks.SPRUCE_PLANKS))
                        throw new AssertionError("Missing square platform");
                    System.out.println("TERRAIN depth and platform OK");
                    System.out.println("TERRAIN well "+center[0]+" "+y+" "+center[2]);
                    return;
                }
            }
            throw new AssertionError("Missing market well");
        });
        if(realms()){
            test.runOnServer(server->{
                if(!TerrainProfile.tour(server).equals("Medieval Realms"))throw new AssertionError("Default stops active on Medieval Realms");
            });
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
            client.waitForScreen(PlaytestScreen.class);
            JournalTest.press(client,"Travel");
            client.waitTicks(3);
            JournalTest.press(client,"Highgate");
            client.waitTicks(25);
            test.runOnServer(server->{
                if(!server.overworld().players().getFirst().blockPosition().equals(new BlockPos(-792,130,-248)))
                    throw new AssertionError("Highgate F7");
            });
            test.runCommand("execute as @a at @s run ages terrain");
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
            client.waitTicks(25);
            client.takeScreenshot("realms");
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
            client.waitForScreen(PlaytestScreen.class);
            livingChecklist(client);
            JournalTest.press(client,"Business");
            client.waitTicks(3);
            JournalTest.press(client,"All sections");
            JournalTest.press(client,"Town life");
            client.waitTicks(3);
            JournalTest.press(client,"All sections");
            JournalTest.press(client,"Town justice");
            client.waitTicks(3);
            JournalTest.press(client,"All sections");
            JournalTest.press(client,"Woodcutting");
            client.waitTicks(3);
            JournalTest.press(client,"All sections");
            JournalTest.press(client,"Woodland");
            client.waitTicks(3);
            JournalTest.press(client,"All sections");
            JournalTest.press(client,"Travel");
            JournalTest.press(client,"Woodland");
            client.waitTicks(10);
            test.runOnServer(server->{
                if(!server.overworld().players().getFirst().blockPosition().equals(new BlockPos(-850,65,-242)))
                    throw new AssertionError("Woodland F7");
            });
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
            client.waitTicks(25);
            client.takeScreenshot("forest");
            client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
            System.out.println("TERRAIN Medieval Realms OK");
            return;
        }
        test.runOnServer(server->{
            var host=server.overworld().players().getFirst();
            var owner=TradeTest.customer(host);
            var sign=new BlockPos(-1262,86,-1123);
            owner.setPos(sign.getX(),sign.getY(),sign.getZ());
            owner.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(TradeTest.coin(true),20));
            var inside=sign.offset(-1,-2,3);
            if(TradeTest.mayBreak(owner,inside))throw new AssertionError("Unclaimed deed open");
            TradeTest.use(owner,sign);
            TradeTest.click(owner,31,0);
            TradeTest.click(owner,31,0);
            owner.containerMenu=owner.inventoryMenu;
            if(!TradeTest.mayBreak(owner,inside)||!Camping.protectedSite.test(host,inside))
                throw new AssertionError("Private deed");
            TradeTest.council(owner,"trust "+host.getGameProfile().name());
            if(Camping.protectedSite.test(host,inside))throw new AssertionError("Trusted guest");
            TradeTest.council(owner,"revoke "+host.getGameProfile().name());
            if(!Camping.protectedSite.test(host,inside))throw new AssertionError("Revoke");
            System.out.println("TERRAIN deed, guest and revocation OK");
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
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F7);
        client.waitForScreen(PlaytestScreen.class);
        JournalTest.press(client,"Travel");
        client.waitTicks(3);
        JournalTest.press(client,"Oakhill");
        client.waitTicks(100);
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        test.runOnServer(server->{
            var level=server.overworld();
            if(!level.players().getFirst().blockPosition().equals(new BlockPos(6376,175,-216)))
                throw new AssertionError("Oakhill F7");
            int y=level.getSeaLevel();
            while(y<=level.getMaxY()&&!level.getBlockState(new BlockPos(6376,y,-216)).is(Blocks.WATER_CAULDRON))y++;
            if(y!=67)throw new AssertionError("Oakhill well moved "+y);
            System.out.println("TERRAIN Eastern market well "+y);
        });
        test.runCommand("execute as @a at @s run ages terrain");
        client.waitTicks(15);
        client.takeScreenshot("eastern-town");
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        test.runCommand("tp @a 344 130 40 0 80");
        client.waitTicks(55);
        test.runOnServer(server->{
            var w=server.overworld();
            int doors=0;
            for(int y=w.getSeaLevel();y<w.getMaxY();y++)
                if(w.getBlockState(new BlockPos(344,y,42)).is(Blocks.SPRUCE_DOOR))doors++;
            if(doors!=2)throw new AssertionError("Wayside entrance "+doors);
            System.out.println("TERRAIN wayside door OK");
        });
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        test.runCommand("tp @a -756 91 202 180 65");
        client.waitTicks(85);
        test.runOnServer(server->{
            var w=server.overworld();
            int deck=0;
            for(int x=-758;x<=-755;x++)for(int z=192;z<=199;z++)
                if(w.getBlockState(new BlockPos(x,76,z)).is(Blocks.OAK_PLANKS))deck++;
            if(deck<6)throw new AssertionError("Ravine bridge "+deck);
            System.out.println("TERRAIN ravine bridge OK "+deck);
        });
        client.takeScreenshot("ravine");
        client.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        System.out.println("TERRAIN town generated OK");
    }
    static void reloaded(ClientGameTestContext client,TestServerContext test){
        client.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
        if(realms()){
            test.runOnServer(server->{
                if(!TerrainProfile.active(server.registryAccess())||!TerrainProfile.tour(server).equals("Medieval Realms"))
                    throw new AssertionError("Realms reload");
                System.out.println("TERRAIN Realms reload OK");
            });
            return;
        }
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
