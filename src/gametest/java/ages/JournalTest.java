package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;

public final class JournalTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c) {
        try(var world=c.worldBuilder().create()){
            world.getConnection().waitForChunksDownload();
            world.getServer().runCommand("give @a minecraft:stick");
            c.waitFor(mc->mc.player!=null&&(mc.player.getAttachedOrElse(Journal.pages,0)&1)!=0,200);
            c.waitTicks(110);
            c.getInput().pressKey(InputConstants.KEY_J);
            c.waitForScreen(BookViewScreen.class);
            c.waitTicks(5);
            c.takeScreenshot(TestScreenshotOptions.of("journal"));
            c.runOnClient(mc->mc.gui.setScreen(null));
        }
    }
}
