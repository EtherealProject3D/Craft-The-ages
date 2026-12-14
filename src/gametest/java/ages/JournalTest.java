package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;

public final class JournalTest implements FabricClientGameTest {
    static void click(ClientGameTestContext c,int slot){
        c.runOnClient(mc->mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId,slot,0,
            net.minecraft.world.inventory.ContainerInput.PICKUP,mc.player));
    }
    @Override public void runTest(ClientGameTestContext c) {
        try(var world=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setSeed("267102");
        }).create()){
            world.getConnection().waitForChunksDownload();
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
