package ages.town;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A transparent input layer. Minecraft handles releasing and recapturing the pointer. */
final class BuilderCursor extends Screen {
    private final KeyMapping binding;

    private BuilderCursor(KeyMapping binding){
        super(Component.translatable(binding.getName()));
        this.binding=binding;
    }

    static void register(){
        var key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crafttheages.builder_cursor",
            InputConstants.KEY_V,KeyMapping.Category.MISC));
        ClientTickEvents.START_CLIENT_TICK.register(mc->{
            while(key.consumeClick()){
                if(key.isDown()&&!mc.options.keyDebugModifier.isDown()&&mc.gui.screen()==null&&available(mc))
                    mc.gui.setScreen(new BuilderCursor(key));
            }
        });
    }

    private static boolean available(Minecraft mc){
        return mc.gui.overlay()==null&&!mc.gui.hud.isHidden()&&mc.player!=null&&mc.player.isAlive()
            &&mc.getCameraEntity()==mc.player&&BuilderBar.enabled();
    }

    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float partialTick){}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float partialTick){
        if(!available(minecraft))return;
        int slot=BuilderHud.slotAt(width,height,x,y);
        BuilderHud.render(g,width,height,slot,true);
        if(slot<0)return;
        g.requestCursor(CursorTypes.POINTING_HAND);
        var item=BuilderBar.stack(slot);
        if(!item.isEmpty())g.setTooltipForNextFrame(font,item,x,y);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT&&available(minecraft)){
            int slot=BuilderHud.slotAt(width,height,event.x(),event.y());
            if(slot>=0)BuilderBar.select(slot);
        }
        return true;
    }

    // Opening a screen resets KeyMapping.isDown(). Listen for the actual release instead.
    @Override public boolean keyReleased(KeyEvent event){
        if(!binding.matches(event))return super.keyReleased(event);
        onClose();
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){
        if(binding.matchesMouse(event))onClose();
        return true;
    }
    @Override public void tick(){
        if(!available(minecraft)||!minecraft.isWindowActive())onClose();
    }
}
