package ages.town;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import static net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;

/** One layout for the in-world hotbar and the clickable Creative inventory palette. */
public final class BuilderHud {
    private static final Identifier BAR=Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier SELECTION=Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final Identifier LEFT=Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final Identifier RIGHT=Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
    private static final Identifier ATTACK=Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_background");
    private static final Identifier FILL=Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_progress");
    private static final int GAP=2, STEP_X=182+GAP, STEP_Y=22+GAP, WIDTH=STEP_X*3-GAP, HEIGHT=STEP_Y*2-GAP;

    private BuilderHud(){}

    public static void register(){
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR,original->(g,tick)->{
            if(!active())original.extractRenderState(g,tick);
            else if(!inventoryOpen()&&!(Minecraft.getInstance().gui.screen() instanceof BuilderCursor))
                render(g,g.guiWidth(),g.guiHeight(),-1,true);
        });
        // Lift the contextual bars and their labels together, including chat when unfocused.
        for(var layer:new Identifier[]{VanillaHudElements.INFO_BAR,VanillaHudElements.INFO_BAR_FOREGROUND,
                VanillaHudElements.MOUNT_HEALTH,VanillaHudElements.HELD_ITEM_TOOLTIP,
                VanillaHudElements.OVERLAY_MESSAGE,VanillaHudElements.CHAT}){
            HudElementRegistry.replaceElement(layer,original->(g,tick)->{
                int lift=active()&&!inventoryOpen()?g.guiHeight()-top(g.guiWidth(),g.guiHeight())-23:0;
                if(lift<=0){
                    original.extractRenderState(g,tick);
                    return;
                }
                g.pose().pushMatrix();
                g.pose().translate(0,-lift);
                try{original.extractRenderState(g,tick);}
                finally{g.pose().popMatrix();}
            });
        }
    }

    private static boolean active(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.getCameraEntity()==mc.player&&BuilderBar.enabled();
    }
    private static boolean inventoryOpen(){
        return Minecraft.getInstance().gui.screen() instanceof CreativeModeInventoryScreen;
    }

    // Reserve space on both edges so equipping the offhand never moves the slots.
    private static float scale(int width){return Math.min(1f,width/(float)(WIDTH+64));}
    public static int top(int width,int height){return height-(int)Math.ceil((HEIGHT+1)*scale(width));}
    public static int slotAt(int width,int height,double mx,double my){
        float factor=scale(width);
        double x=(mx-width/2)/factor+WIDTH/2, y=(my-height)/factor+HEIGHT;
        if(x<0||x>=WIDTH||y<0||y>=HEIGHT)return -1;
        int localX=(int)x%STEP_X-1, localY=(int)y%STEP_Y-1;
        if(localX<0||localX>=180||localY<0||localY>=20)return -1;
        return ((int)y/STEP_Y*3+(int)x/STEP_X)*9+localX/20;
    }

    public static void draw(GuiGraphicsExtractor g,int width,int height,int hover){
        render(g,width,height,hover,false);
    }
    static void render(GuiGraphicsExtractor g,int width,int height,int hover,boolean gameplay){
        float factor=scale(width);
        g.pose().pushMatrix();
        g.pose().translate(width/2,height).scale(factor,factor);
        try{
            int active=BuilderBar.group(),selected=BuilderBar.selected();
            for(int group=0;group<6;group++){
                int x=group%3*STEP_X-WIDTH/2,y=group/3*STEP_Y-HEIGHT;
                g.blitSprite(GUI_TEXTURED,BAR,x,y,182,22);
                if(group==active){
                    g.outline(x,y,182,22,0xffe6b762);
                    g.fill(x+1,y+1,x+181,y+21,0x27ffc663);
                }
                for(int i=0;i<9;i++){
                    int slot=group*9+i,left=x+i*20;
                    if(slot==selected)g.blitSprite(GUI_TEXTURED,SELECTION,left-1,y-1,24,23);
                    item(g,BuilderBar.stack(slot),left+3,y+3,slot+1);
                    if(slot==hover)g.fill(left+2,y+2,left+20,y+20,0x72ffffff);
                }
            }
            if(gameplay)drawSides(g);
        }finally{g.pose().popMatrix();}
    }

    private static void item(GuiGraphicsExtractor g,ItemStack stack,int x,int y,int seed){
        if(stack.isEmpty())return;
        var mc=Minecraft.getInstance();
        g.item(mc.player,stack,x,y,seed);
        g.itemDecorations(mc.font,stack,x,y);
    }

    private static void drawSides(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();
        boolean rightHanded=mc.player.getMainArm()==HumanoidArm.RIGHT;
        var offhand=mc.player.getOffhandItem();
        if(!offhand.isEmpty()){
            int x=rightHanded?-WIDTH/2-29:WIDTH/2;
            g.blitSprite(GUI_TEXTURED,rightHanded?LEFT:RIGHT,x,-23,29,24);
            item(g,offhand,x+(rightHanded?3:10),-19,55);
        }
        if(mc.options.attackIndicator().get()!=AttackIndicatorStatus.HOTBAR)return;
        float charge=mc.player.getAttackStrengthScale(0);
        if(charge>=1)return;
        int x=rightHanded?WIDTH/2+6:-WIDTH/2-24,progress=(int)(charge*19);
        g.blitSprite(GUI_TEXTURED,ATTACK,x,-20,18,18);
        if(progress>0)g.blitSprite(GUI_TEXTURED,FILL,18,18,0,18-progress,x,-2-progress,18,progress);
    }
}
