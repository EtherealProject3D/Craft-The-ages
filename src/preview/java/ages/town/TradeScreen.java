package ages.town;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

// A compact merchant ledger. The same vanilla menu slots carry icons, titles
// and detailed quotes to this screen on both integrated and dedicated servers.
final class TradeScreen extends AbstractContainerScreen<ChestMenu> {
    private static final int INK=0xff302217,PAPER=0xffefdbaf,LIGHT=0xffffedc7,DARK=0xff152423,
        TEAL=0xff25433f,GOLD=0xffefc16d,CREAM=0xffffefd0,BUY=0xff206447,SELL=0xff92461b,LOCK=0xff902e29;
    private record Cell(int slot,int x,int y,int w,int h){
        boolean hit(double mx,double my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    }
    private final List<Cell> cells=new ArrayList<>();
    TradeScreen(ChestMenu menu,Inventory inventory,Component title){
        super(menu,inventory,title,406,226);
    }
    private ItemStack icon(int slot){return menu.getSlot(slot).getItem();}
    private String label(int slot){return icon(slot).isEmpty()?"":icon(slot).getHoverName().getString();}
    private String detail(int slot,int line){
        var lore=icon(slot).get(DataComponents.LORE);
        return lore==null||lore.lines().size()<=line?"":lore.lines().get(line).getString();
    }
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int width,int color){
        if(font.width(s)>width)s=font.plainSubstrByWidth(s,Math.max(0,width-7))+"..";
        g.text(font,s,x,y,color,false);
    }
    private void box(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){g.fill(x,y,x+w,y+h,color);}
    private void tab(GuiGraphicsExtractor g,int slot,int x,int y,int w,String title,int mx,int my){
        if(icon(slot).isEmpty())return;
        var cell=new Cell(slot,x,y,w,18);
        cells.add(cell);
        box(g,x,y,w,18,cell.hit(mx,my)?0xff48756a:TEAL);
        g.item(icon(slot),x+2,y+1);
        text(g,title,x+21,y+5,w-23,CREAM);
    }
    private void tile(GuiGraphicsExtractor g,int slot,int x,int y,int w,int h,int mx,int my){
        var cell=new Cell(slot,x,y,w,h);
        cells.add(cell);
        String title=label(slot);
        boolean buy=title.startsWith("Buy  "),sell=title.startsWith("Sell  ");
        boolean locked=detail(slot,1).startsWith("Locked");
        int tone=locked?LOCK:buy?BUY:sell?SELL:0xff78522d;
        box(g,x,y,w,h,cell.hit(mx,my)?0xfffff6de:PAPER);
        box(g,x,y,2,h,tone);
        g.item(icon(slot),x+4,y+(h-16)/2);
        if(buy||sell){
            var parts=title.substring(buy?5:6).split("   ");
            String price=locked?"Lock":(sell?"+":"-")+parts[1].replace(" ","");
            int size=font.width(price);
            text(g,parts[0],x+23,y+6,w-30-size,INK);
            text(g,price,x+w-4-size,y+6,size,tone);
        }else{
            text(g,title,x+23,y+(h>=28?5:6),w-26,INK);
            if(h>=28)text(g,detail(slot,0),x+23,y+17,w-26,0xff6e4b29);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        cells.clear();
        int w=Math.min(406,width-10),x=(width-w)/2,y=(height-226)/2;
        box(g,x-2,y-2,w+4,230,0xff26190f);
        box(g,x-1,y-1,w+2,228,0xffba8852);
        box(g,x,y,w,226,DARK);
        box(g,x+4,y+3,w-8,24,TEAL);
        String balance=label(0).replace("Purse  ","").replace(" nickel"," n");
        text(g,title.getString(),x+11,y+11,w-180,CREAM);
        text(g,balance,x+w-151,y+11,65,GOLD);
        tab(g,8,x+w-85,y+6,79,"Exchange",mx,my);
        boolean shop=icon(2).is(Items.EMERALD);
        String heading=shop?"BUY -   /   SELL +      Nickel      Left  1     Right  5":
            !icon(15).isEmpty()&&icon(15).is(Items.WRITABLE_BOOK)?"ORDERS    /    WORK    /    SHOPS    /    STALLS    /    LAND":label(4);
        text(g,heading,x+10,y+32,w-20,GOLD);
        if(shop){
            text(g,"BUY -",x+10,y+32,32,0xff78dda7);
            text(g,"SELL +",x+10+font.width("BUY -   /   "),y+32,38,0xffffaa72);
        }
        var active=new ArrayList<Integer>();
        for(int slot=10;slot<=43;slot++)if(!icon(slot).isEmpty())active.add(slot);
        boolean compact=active.size()>10;
        int cols=active.size()>14?3:active.size()<=3?1:2;
        int step=compact?21:active.size()<=3?40:29;
        int cw=(w-12)/cols;
        for(int i=0;i<active.size();i++){
            int row=compact?i%7:i/cols,col=compact?i/7:i%cols;
            tile(g,active.get(i),x+7+cw*col,y+45+step*row,cw-2,step-2,mx,my);
        }
        if(active.size()<=3){
            String tip=detail(49,0);
            text(g,tip,x+10,y+175,w-20,CREAM);
        }
        box(g,x+7,y+195,w-14,1,0xff866339);
        tab(g,45,x+7,y+201,55,"Prev",mx,my);
        tab(g,47,x+7,y+201,55,"Back",mx,my);
        tab(g,53,x+w-62,y+201,55,"Next",mx,my);
        tab(g,46,x+67,y+201,71,"Deliver",mx,my);
        int left=!icon(46).isEmpty()?x+142:x+(icon(45).isEmpty()&&icon(47).isEmpty()?10:68);
        String status=label(49);
        if(status.equals("Hover for details"))status=icon(50).isEmpty()?status:label(50)+"    /    "+status;
        text(g,status,left,y+206,x+w-left-(icon(53).isEmpty()?8:68),LIGHT);
        for(var cell:cells)if(cell.hit(mx,my)){
            var lines=new ArrayList<Component>();
            lines.add(icon(cell.slot).getHoverName());
            var lore=icon(cell.slot).get(DataComponents.LORE);
            if(lore!=null)lines.addAll(lore.lines());
            if(shop&&cell.slot>=10&&cell.slot<=34)lines.add(Component.literal(detail(6,0)));
            g.setComponentTooltipForNextFrame(font,lines,mx,my);
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()>1)return true;
        for(var cell:cells)if(cell.hit(e.x(),e.y())){
            minecraft.gameMode.handleContainerInput(menu.containerId,cell.slot,e.button(),ContainerInput.PICKUP,minecraft.player);
            break;
        }
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){return true;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){return true;}
}
