package ages;

import net.minecraft.client.gui.components.AbstractSliderButton;

// The town client supplies the control only when its optional module is present.
public final class TavernVolume {
    public interface Factory { AbstractSliderButton create(int x,int y,int width,int height); }
    public static Factory slider,ambience;
    public static java.util.function.Consumer<net.minecraft.client.gui.screens.Screen> clock;
    private TavernVolume(){}
}
