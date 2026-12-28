package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.Direction;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;

public final class JournalTest implements FabricClientGameTest {
    static void click(ClientGameTestContext c,int slot){
        c.runOnClient(mc->mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId,slot,0,
            net.minecraft.world.inventory.ContainerInput.PICKUP,mc.player));
    }
    static void press(ClientGameTestContext c,String name){
        c.runOnClient(mc->{
            var button=mc.gui.screen().children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.getMessage().getString().contains(name)).findFirst().orElseThrow(()->new AssertionError(name));
            button.onPress(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN,0,0));
        });
    }
    static void playtest(ClientGameTestContext c){
        c.getInput().pressKey(InputConstants.KEY_F7);
        c.waitForScreen(PlaytestScreen.class);
        if(PlaytestLog.towns)press(c,"Survival");
        c.waitTicks(3);
        c.takeScreenshot(TestScreenshotOptions.of("checklist"));
        press(c,"Show passed");
        press(c,"First morning");
        press(c,"Wooden tools retired");
        press(c,"Pass");
        c.runOnClient(mc->mc.gui.screen().children().stream().filter(MultiLineEditBox.class::isInstance)
            .map(MultiLineEditBox.class::cast).findFirst().orElseThrow().setValue("All four blocked"));
        c.getInput().pressKey(InputConstants.KEY_ESCAPE);
        c.waitTicks(4);
        c.getInput().pressKey(InputConstants.KEY_F7);
        c.waitForScreen(PlaytestScreen.class);
        if(PlaytestLog.towns)press(c,"Survival");
        c.runOnClient(mc->{
            var notes=mc.gui.screen().children().stream().filter(MultiLineEditBox.class::isInstance)
                .map(MultiLineEditBox.class::cast).findFirst().orElseThrow();
            if(!notes.getValue().equals("All four blocked"))throw new AssertionError("notes not saved");
        });
        c.waitTicks(3);
        c.takeScreenshot(TestScreenshotOptions.of("check"));
        press(c,"Recipes");
        c.waitTicks(3);
        c.takeScreenshot(TestScreenshotOptions.of("recipes"));
        press(c,"Back");
        press(c,"Sections");
        press(c,"Next untested");
        press(c,"Sections");
        press(c,"Save report");
        press(c,"Done");
        c.waitTicks(5);
    }
    @Override public void runTest(ClientGameTestContext c) {
        try(var world=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setSeed("267102");
        }).create()){
            world.getConnection().waitForChunksDownload();
            playtest(c);
            world.getServer().runOnServer(server->{
                var level=server.overworld();
                var origin=world.getConnection().getServerPlayer().blockPosition();
                int tin=0,nickel=0;
                var cursor=new net.minecraft.core.BlockPos.MutableBlockPos();
                for(int x=-40;x<40;x++)for(int z=-40;z<40;z++)for(int y=-48;y<130;y++){
                    cursor.set(origin.getX()+x,y,origin.getZ()+z);
                    var block=level.getBlockState(cursor).getBlock();
                    if(block==Metals.BLOCKS.get("tin_ore")||block==Metals.BLOCKS.get("deepslate_tin_ore"))tin++;
                    if(block==Metals.BLOCKS.get("nickel_ore")||block==Metals.BLOCKS.get("deepslate_nickel_ore"))nickel++;
                }
                System.out.println("Natural ore sample: tin="+tin+", nickel="+nickel);
                if(tin==0||nickel==0)throw new AssertionError("Missing natural ore");
            });
            world.getServer().runCommand("execute at @p run fill ~-12 189 ~-12 ~12 189 ~18 minecraft:grass_block");
            world.getServer().runCommand("execute at @p run tp @a ~ 190 ~ -25 0");
            c.waitTicks(20);
            world.getServer().runOnServer(server->{
                var p=world.getConnection().getServerPlayer();
                if(!Tent.place(server.overworld(),p,p.blockPosition().offset(4,0,7)))
                    throw new AssertionError("tent placement");
            });
            c.waitTicks(40);
            c.takeScreenshot(TestScreenshotOptions.of("tent"));
            world.getServer().runCommand("time set night");
            c.waitTicks(5);
            world.getServer().runOnServer(server->{
                var p=world.getConnection().getServerPlayer();
                var level=server.overworld();
                var foot=p.blockPosition().east();
                var head=foot.east();
                var bed=Blocks.STRAW_BED.defaultBlockState().setValue(AbstractBedBlock.FACING,Direction.EAST);
                level.setBlock(foot,bed,2);
                level.setBlockAndUpdate(head,bed.setValue(AbstractBedBlock.PART,BedPart.HEAD));
                var hit=new BlockHitResult(Vec3.atCenterOf(foot),Direction.UP,foot,false);
                var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
                if(Camping.use(p,level,hand,hit)!=net.minecraft.world.InteractionResult.FAIL)
                    throw new AssertionError("unsheltered bed warning");
                bed.useWithoutItem(level,p,hit);
                if(p.isSleeping())throw new AssertionError("unsheltered sleep");
                level.setBlockAndUpdate(head.east(5),Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true));
                bed.useWithoutItem(level,p,hit);
                if(!p.isSleeping())throw new AssertionError("warm bed refused sleep");
                p.stopSleepInBed(true,true);
                if(!level.getBlockState(head).is(Blocks.STRAW_BED)||!level.getBlockState(foot).is(Blocks.STRAW_BED))
                    throw new AssertionError("straw bed disappeared");
            });
            world.getServer().runCommand("time set day");
            world.getServer().runCommand("give @a minecraft:stick");
            c.waitFor(mc->mc.player!=null&&(mc.player.getAttachedOrElse(Journal.pages,0)&1)!=0,200);
            c.waitTicks(110);
            c.getInput().pressKey(InputConstants.KEY_J);
            c.waitForScreen(BookViewScreen.class);
            c.waitTicks(5);
            c.takeScreenshot(TestScreenshotOptions.of("journal"));
            c.runOnClient(mc->mc.gui.setScreen(null));
            world.getServer().runOnServer(server->{
                var p=world.getConnection().getServerPlayer();
                var pos=p.blockPosition().east(2);
                var state=net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState();
                p.level().setBlockAndUpdate(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                p.level().setBlockAndUpdate(pos,state);
                p.addItem(new net.minecraft.world.item.ItemStack(Ages.item("tool_steel_ingot"),3));
                Workshop.open(p,pos,state);
            });
            c.waitForScreen(net.minecraft.client.gui.screens.inventory.ContainerScreen.class);
            c.waitTicks(4);
            click(c,4);
            c.waitFor(mc->mc.player.containerMenu.getSlot(9).getItem().is(Ages.item("tool_steel_pickaxe_head")),100);
            c.takeScreenshot(TestScreenshotOptions.of("forge"));
            click(c,9);
            c.waitFor(mc->mc.player.getInventory().contains(s->s.is(Ages.item("tool_steel_pickaxe_head"))),100);
            c.runOnClient(mc->{
                if(!mc.player.containerMenu.getCarried().isEmpty())throw new AssertionError("ghost cursor");
                mc.player.closeContainer();
            });
            world.getConnection().waitForServerboundPackets();
            world.getServer().runOnServer(server->{
                var p=world.getConnection().getServerPlayer();
                var pos=p.blockPosition().east(2);
                var state=Metals.BLOCKS.get("reinforced_furnace").defaultBlockState();
                p.level().setBlockAndUpdate(pos,state);
                p.addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL,2));
                p.addItem(new net.minecraft.world.item.ItemStack(Ages.item("tool_steel_scrap")));
                Workshop.open(p,pos,state);
            });
            c.waitForScreen(net.minecraft.client.gui.screens.inventory.ContainerScreen.class);
            c.waitTicks(5);
            click(c,9);
            c.waitFor(mc->mc.player.containerMenu.getSlot(31).getItem().is(Ages.item("mild_steel_ingot")),100);
            c.takeScreenshot(TestScreenshotOptions.of("kiln"));
            c.runOnClient(mc->mc.player.closeContainer());
            world.getConnection().waitForServerboundPackets();
            world.getServer().runOnServer(server->{
                var p=world.getConnection().getServerPlayer();
                var pos=p.blockPosition().east(2);
                var state=net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE.defaultBlockState();
                p.level().setBlockAndUpdate(pos,state);
                var tier=Ages.item("tool_steel_helmet");
                var gear=new net.minecraft.world.item.ItemStack(tier);
                var protection=p.level().registryAccess().get(net.minecraft.world.item.enchantment.Enchantments.PROTECTION).orElseThrow();
                gear.enchant(protection,1);
                var inv=p.getInventory();
                inv.setItem(0,new net.minecraft.world.item.ItemStack(tier));
                inv.setItem(1,Binding.book(gear));
                inv.setItem(2,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LAPIS_LAZULI,2));
                p.giveExperienceLevels(3);
                p.setShiftKeyDown(true);
                if(!Workshop.open(p,pos,state))throw new AssertionError("library access");
                p.setShiftKeyDown(false);
            });
            c.waitForScreen(net.minecraft.client.gui.screens.inventory.ContainerScreen.class);
            c.waitTicks(4);
            c.takeScreenshot(TestScreenshotOptions.of("binding"));
            click(c,15);
            c.waitFor(mc->mc.player.getInventory().getItem(0).isEnchanted(),100);
            c.runOnClient(mc->mc.player.closeContainer());
        }
    }
}
