package ages;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Drive Minecraft's mouse handler, including conversion from window to GUI coordinates. */
public final class TestMouse {
    private TestMouse(){}
    public static void trade(ClientGameTestContext c,int x,int y){
        panel(c,406,10,226,x,y);
    }
    public static void panel(ClientGameTestContext c,int maxWidth,int padding,int height,int x,int y){
        var cursor=c.computeOnClient(mc->{
            var screen=mc.gui.screen();
            if(screen==null)throw new AssertionError("Expected a screen before clicking");
            var window=mc.getWindow();
            int w=Math.min(maxWidth,screen.width-padding);
            double guiX=(screen.width-w)/2+x+0.5,guiY=(screen.height-height)/2+y+0.5;
            return new double[]{guiX*window.getScreenWidth()/window.getGuiScaledWidth(),
                guiY*window.getScreenHeight()/window.getGuiScaledHeight()};
        });
        c.getInput().setCursorPos(cursor[0],cursor[1]);
        c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }
}
