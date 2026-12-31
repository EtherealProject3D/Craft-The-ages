package ages.town;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import static ages.town.BuilderSlots.*;

public final class BuilderBar {
    private BuilderBar(){}
    private static LocalPlayer owner;
    private static BuilderSlots predicted;

    static void register(){
        BuilderHud.register();
        BuilderCursor.register();
        var prev=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crafttheages.previous_group",
            InputConstants.KEY_LBRACKET,KeyMapping.Category.MISC));
        var next=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crafttheages.next_group",
            InputConstants.KEY_RBRACKET,KeyMapping.Category.MISC));
        ClientTickEvents.START_CLIENT_TICK.register(mc->{
            if(owner!=mc.player||owner!=null&&!owner.isCreative()){
                owner=null;
                predicted=null;
            }
            while(prev.consumeClick())if(mc.gui.screen()==null&&enabled())jump(-1);
            while(next.consumeClick())if(mc.gui.screen()==null&&enabled())jump(1);
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,width,height)->{
            if(screen instanceof CreativeModeInventoryScreen creative&&enabled())new Palette(creative,mc).attach();
        });
    }

    public static boolean enabled(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.player.isCreative()&&mc.getConnection()!=null
            &&ClientPlayNetworking.canSend(Switch.TYPE);
    }

    private static BuilderSlots current(LocalPlayer player){
        var saved=player.getAttachedOrElse(SAVED,EMPTY);
        if(owner==player&&predicted!=null&&predicted.revision()>saved.revision())return predicted;
        predicted=null;
        return saved;
    }

    public static int group(){return current(Minecraft.getInstance().player).group();}
    public static int selected(){return group()*N+Minecraft.getInstance().player.getInventory().getSelectedSlot();}
    public static ItemStack stack(int slot){
        var player=Minecraft.getInstance().player;
        return current(player).stack(player,slot);
    }

    public static void select(int slot){
        if(slot<0||slot>=TOTAL||!enabled())return;
        var player=Minecraft.getInstance().player;
        var bar=current(player);
        if(slot/N!=bar.group()){
            // The only request is a group number. The server uses its own saved items.
            ClientPlayNetworking.send(new Switch(slot/N));
            owner=player;
            predicted=bar.exchange(player,slot/N);
        }
        player.getInventory().setSelectedSlot(slot%N);
    }

    private static void jump(int direction){select(Math.floorMod(selected()+direction*N,TOTAL));}
    public static int scroll(int vanillaSlot){
        int old=selected();
        if(vanillaSlot==old%N)return vanillaSlot;
        int step=Math.floorMod(vanillaSlot-old,N)==1?1:-1;
        if(Minecraft.getInstance().hasControlDown())jump(step);
        else select(Math.floorMod(old+step,TOTAL));
        return selected()%N;
    }

    /** The inventory strip also lets builders place a carried item in any of the 54 slots. */
    private static final class Palette {
        private final CreativeModeInventoryScreen screen;
        private final Minecraft mc;
        private int pressed=-1;

        Palette(CreativeModeInventoryScreen screen,Minecraft mc){
            this.screen=screen;
            this.mc=mc;
        }
        private boolean compact(){return screen.height<320;}
        private int left(){return (screen.width-195)/2-57;}
        private int top(){return screen.height/2-18;}
        private int at(double x,double y){
            if(!compact())return BuilderHud.slotAt(screen.width,screen.height,x,y);
            x-=left();y-=top();
            if(x<0||x>=54||y<0||y>=36)return -1;
            return ((int)x/18+3*((int)y/18))*N+selected()%N;
        }
        void attach(){
            ScreenEvents.afterExtract(screen).register((s,g,x,y,delta)->{
                if(enabled())draw(g,x,y);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s,click)->{
                if(!enabled())return true;
                int slot=at(click.x(),click.y());
                if(slot<0)return true;
                pressed=click.button();
                if(pressed==InputConstants.MOUSE_BUTTON_LEFT)edit(slot,false);
                if(pressed==InputConstants.MOUSE_BUTTON_RIGHT&&!compact())edit(slot,true);
                return false;
            });
            // Keep a swap on the strip from also being handled as a drop outside the inventory.
            ScreenMouseEvents.allowMouseRelease(screen).register((s,click)->{
                if(pressed!=click.button())return true;
                pressed=-1;
                return false;
            });
        }
        private void edit(int slot,boolean clear){
            var menu=screen.getMenu();
            var held=menu.getCarried();
            if(clear&&!held.isEmpty())return;
            select(slot);
            if(compact()||!clear&&held.isEmpty())return;
            var inventory=mc.player.getInventory();
            var old=inventory.getItem(slot%N);
            var replacement=clear?ItemStack.EMPTY:held;
            inventory.setItem(slot%N,replacement);
            if(!clear)menu.setCarried(old);
            // Always send the edited slot, even when the previous group's slot looked identical.
            mc.gameMode.handleCreativeModeItemAdd(replacement,InventoryMenu.USE_ROW_SLOT_START+slot%N);
            mc.player.inventoryMenu.broadcastChanges();
        }
        private void draw(GuiGraphicsExtractor g,int x,int y){
            int hover=at(x,y);
            if(compact()){
                for(int i=0;i<GROUPS;i++){
                    int px=left()+i%3*18,py=top()+i/3*18;
                    g.fill(px,py,px+17,py+17,i==group()?0xff79542a:0xe41e2025);
                    g.outline(px,py,17,17,hover>=0&&hover/N==i?0xffffffff:i==group()?0xffffcd74:0xff969290);
                    g.centeredText(mc.font,Integer.toString(i+1),px+8,py+5,0xffffffff);
                }
                if(hover>=0)g.setTooltipForNextFrame(Component.literal("Use hotbar group "+(1+hover/N)),x,y);
                return;
            }
            int width=screen.width,height=screen.height;
            String hint=width>=430?"Click to select or place  ·  Right-click to clear  ·  Ctrl + wheel to switch groups"
                :"Click to select or place  ·  Right-click to clear";
            int yHint=BuilderHud.top(width,height)-11;
            g.centeredText(mc.font,hint,width/2,yHint,0xfff5e4c2);
            BuilderHud.draw(g,width,height,hover);
            if(hover>=0&&screen.getMenu().getCarried().isEmpty()&&!stack(hover).isEmpty())
                g.setTooltipForNextFrame(mc.font,stack(hover),x,y);
        }
    }
}
