package ages;

import java.nio.file.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import ages.update.UpdateScreen;
import ages.update.VersionCheck;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;

public final class UpdateScreenTest implements FabricClientGameTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError("Settings test");}
    private static void button(ClientGameTestContext c,String label){
        c.runOnClient(mc->mc.gui.screen().children().stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(b->b.getMessage().getString().startsWith(label)).findFirst()
            .orElseThrow(()->new AssertionError("Missing "+label)).onPress(new KeyEvent(InputConstants.KEY_RETURN,0,0)));
        c.waitTicks(4);
    }
    // The standalone game-test harness can run with or without Mod Menu on its classpath.
    private static Screen modConfig(Screen parent){
        try{
            return (Screen)Class.forName("com.terraformersmc.modmenu.ModMenu")
                .getMethod("getConfigScreen",String.class,Screen.class).invoke(null,"crafttheages",parent);
        }catch(ReflectiveOperationException e){throw new AssertionError("Opening Craft the Ages in Mod Menu",e);}
    }
    @Override public void runTest(ClientGameTestContext c){
        try{
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try{
                var version=FabricLoader.getInstance().getModContainer("crafttheages")
                    .orElseThrow().getMetadata().getVersion().getFriendlyString();
                check(VersionCheck.accepts(true,buf.writeUtf(version)));
                check(!VersionCheck.accepts(true,buf.writeUtf("older-build")));
                check(!VersionCheck.accepts(false,null)&&!VersionCheck.accepts(true,buf));
            }finally{buf.release();}
            Path dir=Files.createTempDirectory("cta-clock"),file=dir.resolve("clock.properties");
            var fresh=Settings.load(file);
            check(fresh.dayMinutes()==20&&fresh.nightMinutes()==20&&fresh.rate(12000)==.5f);
            Files.writeString(file,"dayMinutes=20\nnightMinutes=10\ncustomKey=preserve\n");
            check(Settings.load(file).nightMinutes()==20&&Files.readString(file).contains("customKey=preserve"));
            Files.writeString(file,"dayMinutes=15\nnightMinutes=9\n");
            check(Settings.load(file).nightMinutes()==9);
            Files.writeString(file,"dayMinutes=20\nnightMinutes=10\nclockVersion=2\n");
            check(Settings.load(file).nightMinutes()==10);
            Files.delete(file);Files.delete(dir.resolve("crafttheages.properties.before-40-minute-clock"));Files.delete(dir);
            int d=Ages.CONFIG.dayMinutes(),n=Ages.CONFIG.nightMinutes();
            try{
                Settings.saveClock(17,23);
                // Shader compilation and other client extensions can delay the title screen.
                c.waitFor(mc->mc.gui.screen() instanceof TitleScreen,1200);
                c.waitTicks(12);
                c.takeScreenshot("cta-title");
                boolean modMenu=FabricLoader.getInstance().isModLoaded("modmenu");
                c.runOnClient(mc->{
                    var title=mc.gui.screen();
                    check(title.children().stream().noneMatch(w->w instanceof Button b&&b.getMessage().getString().startsWith("Craft the Ages")));
                    mc.gui.setScreen(modMenu?modConfig(title):new OptionsScreen(title,mc.options));
                });
                if(!modMenu)button(c,"Craft the Ages");
                c.waitForScreen(UpdateScreen.class);
                c.takeScreenshot("cta-settings");
                button(c,"Clock & settings");
                button(c,"Reset clock");
                c.takeScreenshot("cta-clock");
                button(c,"Save clock");
                check(Settings.load().dayMinutes()==20&&Ages.CONFIG.nightMinutes()==20);
                button(c,"Sync packs");c.takeScreenshot("cta-packs");
                button(c,"Receive from");button(c,"Back");button(c,"Back");
                button(c,"Updates");c.takeScreenshot("cta-updates");
                button(c,"What's new");button(c,"Back");button(c,"Back");
                button(c,"Done");
                if(!modMenu){
                    c.waitForScreen(OptionsScreen.class);
                    c.runOnClient(mc->mc.gui.screen().onClose());
                }
                c.waitForScreen(TitleScreen.class);
            }finally{Settings.saveClock(d,n);}
            System.out.println("UPDATE settings entry, pack controls, release notes, legacy migration, reset and clock persistence passed");
        }catch(java.io.IOException e){throw new AssertionError(e);}
    }
}
