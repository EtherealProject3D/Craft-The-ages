package ages.town;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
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
    private int group,pin=10,supplyPage;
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
            String price=locked?"Lock":buy&&parts[1].equals("0 n")?"Free":(sell?"+":"-")+parts[1].replace(" ","");
            int size=font.width(price);
            text(g,parts[0],x+23,y+6,w-30-size,INK);
            text(g,price,x+w-4-size,y+6,size,tone);
        }else{
            text(g,title,x+23,y+(h>=28?5:6),w-26,INK);
            if(h>=28)text(g,detail(slot,0),x+23,y+17,w-26,0xff6e4b29);
        }
    }
    private void control(GuiGraphicsExtractor g,int slot,String title,int x,int y,int w,int mx,int my,boolean selected){
        var cell=new Cell(slot,x,y,w,16);
        cells.add(cell);
        box(g,x,y,w,16,cell.hit(mx,my)?0xff547b70:selected?0xff915633:0xff224740);
        if(selected)box(g,x,y+15,w,1,GOLD);
        text(g,title,x+Math.max(2,(w-font.width(title))/2),y+4,w-4,selected?GOLD:CREAM);
    }
    private void atlas(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        if(icon(pin).isEmpty())pin=10;
        var lore=icon(1).get(DataComponents.LORE);
        if(lore==null||lore.lines().size()<2)return;
        int n=lore.lines().size()-1;
        int size=Math.min(144,w/2-12),left=x+9,top=y+46;
        box(g,left-2,top-2,size+4,size+4,GOLD);
        for(int row=0;row<n;row++){
            String line=detail(1,row+1);
            for(int a=0;a<n&&a<line.length();){
                char kind=line.charAt(a);
                int end=a+1;
                while(end<n&&end<line.length()&&line.charAt(end)==kind)end++;
                int color=switch(kind){case 'h'->0xff995b3e;case 'r'->0xffeddaa3;case 'g'->0xff28232a;default->0xff819664;};
                g.fill(left+a*size/n,top+row*size/n,left+end*size/n,top+(row+1)*size/n,color);
                a=end;
            }
        }
        int list=left+size+8;
        text(g,"NORTH UP   /   Select a destination",x+9,y+31,w-88,GOLD);
        text(g,label(50),x+w-79,y+31,74,CREAM);
        for(int i=10;i<=16;i++)if(!icon(i).isEmpty()){
            int yy=top+(i-10)*19;
            tile(g,i,list,yy,x+w-list-8,18,mx,my);
            if(i==pin)box(g,list,yy,3,18,0xffb12a21);
        }
        String targetLabel=label(pin);
        int split=targetLabel.lastIndexOf(" · ");
        String hours=split<0?"":"    "+targetLabel.substring(split+3);
        text(g,detail(pin,0)+hours,list,top+135,x+w-list-8,GOLD);
        var center=detail(1,0).split(", ");
        var target=detail(pin,0).split(", ");
        if(center.length!=2||target.length!=3)return;
        int px=Integer.parseInt(center[0]),pz=Integer.parseInt(center[1]);
        int tx=Integer.parseInt(target[0]),tz=Integer.parseInt(target[2]);
        int ax=left+size/2,az=top+size/2;
        int bx=ax+(tx-px)*size/(2*n),bz=az+(tz-pz)*size/(2*n);
        box(g,ax-2,az-2,5,5,0xff2563af);
        box(g,bx-4,bz-4,9,9,CREAM);
        box(g,bx-3,bz-3,7,7,0xffb12a21);
        box(g,bx-1,bz-1,3,3,CREAM);
    }
    private void body(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        boolean board=icon(1).is(Items.COMPASS),shop=icon(2).is(Items.EMERALD);
        if(icon(1).is(Items.FILLED_MAP)){
            atlas(g,x,y,w,mx,my);
            return;
        }
        if(board){
            String[] names={"Orders","Work","Map","Law","Stalls","Land"};
            for(int i=0;i<names.length;i++){
                int unit=(w-12)/names.length;
                control(g,-1-i,names[i],x+7+i*unit,y+30,unit-2,mx,my,i==group);
            }
        }else{
            String heading=shop?"Prices in nickel":label(4);
            boolean qty=!icon(5).isEmpty();
            boolean business=icon(48).is(Items.LECTERN);
            if(shop&&!icon(6).isEmpty())control(g,6,"Offer goods",x+7,y+29,81,mx,my,false);
            else text(g,heading,x+10,y+33,w-(business?198:shop?120:qty?74:18),GOLD);
            if(business)control(g,48,"Business",x+w-185,y+29,69,mx,my,false);
            if(!icon(3).isEmpty())control(g,3,"Talk",x+w-113,y+29,48,mx,my,false);
            if(qty)control(g,5,label(5),x+w-62,y+29,55,mx,my,label(5).endsWith("5"));
        }
        var active=new ArrayList<Integer>();
        for(int slot=10;slot<=43;slot++)if(!icon(slot).isEmpty()){
            if(board){
                boolean show=switch(group){
                    case 1->slot==13||slot==14||slot==16||slot==17;
                    case 4->slot==19||slot>=28&&slot<=31;
                    case 5->slot>=35;
                    default->slot<=12;
                };
                if(!show)continue;
            }
            active.add(slot);
        }
        boolean compact=active.size()>10;
        int cols=active.size()>14?3:active.size()<=3?1:2;
        int step=compact?21:active.size()<=3?40:29;
        int cw=(w-12)/cols;
        for(int i=0;i<active.size();i++){
            int row=compact?i%7:i/cols,col=compact?i/7:i%cols;
            tile(g,active.get(i),x+7+cw*col,y+47+step*row,cw-2,step-2,mx,my);
        }
        if(active.isEmpty())text(g,"No homesteads were surveyed here.",x+11,y+63,w-22,CREAM);
        if(active.size()<=3){
            String tip=board?switch(group){
                case 1->"Hand in jobs here or at the shop before dawn.";
                case 5->"Visit the sign on the plot to purchase it.";
                default->"Bring goods here for payment. Orders refresh at dawn.";
            }:detail(49,0);
            text(g,tip,x+10,y+175,w-20,CREAM);
        }
    }
    private void employment(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        text(g,label(1),x+10,y+11,w-130,CREAM);
        text(g,detail(1,0),x+w-115,y+11,110,GOLD);
        int pay=x+w-128,door=x+w-91;
        text(g,"Trade",x+12,y+33,81,GOLD);
        text(g,"Bring to the counter",x+97,y+33,w-228,GOLD);
        text(g,"Pay",pay,y+33,35,GOLD);
        text(g,"Door",door,y+33,78,GOLD);
        String hint=detail(1,1);
        for(int i=0;i<11;i++){
            int slot=10+i,top=y+45+i*13;
            if(icon(slot).isEmpty())break;
            boolean hover=mx>=x+7&&mx<x+w-7&&my>=top&&my<top+13;
            box(g,x+7,top,w-14,13,hover?0xfffff6de:i%2==0?PAPER:0xffe3ca9d);
            text(g,label(slot),x+12,top+3,82,INK);
            text(g,detail(slot,0),x+97,top+3,w-228,INK);
            text(g,detail(slot,1),pay,top+3,35,SELL);
            text(g,detail(slot,2),door,top+3,83,INK);
            if(hover)hint=detail(slot,3)+"   ·   "+detail(slot,2);
        }
        tab(g,47,x+7,y+201,61,"Board",mx,my);
        text(g,hint,x+74,y+206,w-82,LIGHT);
    }
    private void business(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        text(g,label(1),x+11,y+11,w/2-14,CREAM);
        text(g,detail(1,0),x+w/2,y+11,w/2-70,GOLD);
        text(g,detail(1,3),x+w-61,y+11,55,LIGHT);
        int unit=(w-12)/4;
        for(int slot=2;slot<=5;slot++)if(!icon(slot).isEmpty())
            control(g,slot,label(slot),x+7+(slot-2)*unit,y+31,unit-2,mx,my,label(slot).equals(detail(1,1)));
        text(g,detail(1,2),x+10,y+53,w-20,GOLD);
        int width=(w-12)/2;
        for(int i=0;i<6;i++)if(!icon(10+i).isEmpty())
            tile(g,10+i,x+7+i%2*width,y+68+i/2*35,width-3,32,mx,my);
        if(detail(1,1).equals("Accounts")){
            box(g,x+7,y+104,w-15,69,PAPER);
            for(int i=0;i<6;i++)text(g,label(20+i),x+13,y+107+i*11,w-25,INK);
        }
        text(g,label(48),x+10,y+180,w-19,GOLD);
        box(g,x+7,y+195,w-14,1,0xff866339);
        tab(g,47,x+7,y+201,61,"Shop",mx,my);
        text(g,label(49),x+74,y+206,w-82,LIGHT);
        for(var cell:cells)if(cell.hit(mx,my)){
            var lore=icon(cell.slot).get(DataComponents.LORE);
            if(lore!=null&&lore.lines().size()>1)g.setComponentTooltipForNextFrame(font,lore.lines(),mx,my);
        }
    }
    private void conversation(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        text(g,label(1),x+12,y+11,w-125,CREAM);
        text(g,detail(1,1),x+w-106,y+11,98,GOLD);
        text(g,detail(1,0),x+12,y+34,w-96,GOLD);
        int score;
        try{score=Integer.parseInt(detail(1,3));}catch(NumberFormatException ignored){score=0;}
        for(int i=0;i<6;i++)
            box(g,x+w-77+i*11,y+36,8,5,i>=Math.abs(score)?0xff4b604e:score<0?0xffed9276:GOLD);
        box(g,x+9,y+51,w-18,84,PAPER);
        box(g,x+9,y+51,3,84,0xffb97541);
        int top=y+62;
        for(var line:font.split(net.minecraft.network.chat.Component.literal(detail(1,2)),w-48)){
            if(top>y+122)break;
            g.text(font,line,x+23,top,INK,false);
            top+=11;
        }
        int col=(w-16)/3;
        for(int i=0;i<6;i++)control(g,10+i,label(10+i),x+9+i%3*col,y+146+i/3*21,col-3,mx,my,false);
        box(g,x+7,y+195,w-14,1,0xff866339);
        tab(g,47,x+7,y+201,60,label(47),mx,my);
        text(g,label(49),x+78,y+206,w-87,LIGHT);
    }
    private void merchant(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        text(g,label(1),x+12,y+11,w-111,CREAM);
        text(g,label(0).replace("  "," ").replace(" nickel"," n"),x+w-93,y+11,86,GOLD);
        if(icon(1).is(Items.NAME_TAG)){
            text(g,"Open   "+detail(1,1),x+11,y+34,w-22,GOLD);
            box(g,x+8,y+49,w-16,54,PAPER);
            box(g,x+8,y+49,3,54,0xffb97541);
            int top=y+57;
            for(var line:font.split(Component.literal(detail(1,0)),w-46)){
                if(top>y+79)break;
                g.text(font,line,x+20,top,INK,false);
                top+=11;
            }
            text(g,detail(1,2),x+20,y+88,w-46,SELL);
            int col=(w-16)/2;
            tile(g,2,x+9,y+111,col-2,30,mx,my);
            tile(g,6,x+9+col,y+111,col-2,30,mx,my);
            control(g,3,"Talk",x+9,y+147,col-2,mx,my,false);
            if(!icon(48).isEmpty())control(g,48,"Work & business",x+9+col,y+147,col-2,mx,my,false);
            if(!icon(46).isEmpty())control(g,46,"Deliver contract",x+9,y+171,w-20,mx,my,false);
        }else if(icon(1).is(Items.BUNDLE)){
            supplies(g,x,y,w,mx,my);
        }else{
            text(g,"MERCHANT OFFER",x+12,y+36,w-22,GOLD);
            box(g,x+8,y+52,w-16,59,PAPER);
            g.item(icon(10),x+18,y+61);
            text(g,detail(1,0),x+41,y+65,w-56,INK);
            text(g,detail(1,1),x+18,y+90,w-35,SELL);
            text(g,label(10),x+12,y+128,w-185,CREAM);
            for(int slot=11;slot<=14;slot++)if(!icon(slot).isEmpty())
                control(g,slot,label(slot),x+w-170+(slot-11)*40,y+124,37,mx,my,false);
            control(g,31,label(31),x+9,y+161,w-18,mx,my,true);
        }
        box(g,x+7,y+195,w-14,1,0xff866339);
        tab(g,47,x+7,y+201,73,label(47),mx,my);
        text(g,label(49).equals("Hover for details")?"Choose how to trade.":label(49),x+86,y+206,w-96,LIGHT);
    }
    private void supplies(GuiGraphicsExtractor g,int x,int y,int w,int mx,int my){
        text(g,detail(1,0)+"   /   "+detail(1,1),x+10,y+34,w-21,GOLD);
        int right=x+w-179,left=x+8,list=right-left-8,last=10;
        while(last<31&&!icon(last).isEmpty())last++;
        int pages=(last-4)/7;
        supplyPage=Math.clamp(supplyPage,0,pages-1);
        text(g,"Wanted",left,y+49,list-45,GOLD);
        text(g,"Each",left+list-31,y+49,31,GOLD);
        text(g,"Your inventory",right,y+49,171,GOLD);
        String tip="Choose a highlighted item";
        for(int i=0;i<7;i++){
            int slot=10+supplyPage*7+i,top=y+61+i*18;
            if(slot>=last)break;
            var cell=new Cell(slot,left,top,list,17);
            cells.add(cell);
            boolean hover=cell.hit(mx,my),wanted=!detail(slot,3).equals("0");
            box(g,left,top,list,17,hover?LIGHT:wanted?PAPER:0xff96886e);
            g.item(icon(slot),left+2,top);
            text(g,label(slot),left+22,top+5,list-51,INK);
            text(g,wanted?detail(slot,2)+"n":"--",left+list-26,top+5,24,BUY);
            if(hover)tip=detail(slot,0);
        }
        for(int i=0;i<36;i++){
            int col=right+i%9*19,top=y+61+i/9*19+(i>=27?3:0);
            // The vanilla chest layout appends backpack and hotbar in this order.
            var stack=icon(54+i);
            int slot=-1;
            if(!stack.isEmpty())for(int j=10;j<last;j++)
                if(icon(j).is(stack.getItem())&&!detail(j,3).equals("0")
                        &&ItemStack.isSameItemSameComponents(stack,new ItemStack(stack.getItem()))){slot=j;break;}
            var cell=new Cell(slot,col,top,18,18);
            boolean hover=cell.hit(mx,my);
            if(slot>=0)cells.add(cell);
            box(g,col,top,18,18,slot>=0?hover?LIGHT:GOLD:TEAL);
            if(stack.isEmpty())continue;
            g.item(stack,col+1,top+1);
            if(stack.getCount()>1){
                String count=String.valueOf(stack.getCount());
                g.text(font,count,col+18-font.width(count),top+10,0xffffffff,true);
            }
            if(slot<0)box(g,col,top,18,18,0x96213231);
            if(hover)tip=slot>=0?detail(slot,0):"No offer for this stack.";
        }
        if(pages>1){
            control(g,-8,"Prev",right,y+146,44,mx,my,false);
            text(g,(supplyPage+1)+" / "+pages,right+70,y+150,47,CREAM);
            control(g,-9,"Next",right+126,y+146,44,mx,my,false);
        }
        for(var line:font.split(Component.literal(tip),171)){
            g.text(font,line,right,y+168,CREAM,false);y+=11;
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        cells.clear();
        int w=Math.min(406,width-10),x=(width-w)/2,y=(height-226)/2;
        box(g,x-2,y-2,w+4,230,0xff26190f);
        box(g,x-1,y-1,w+2,228,0xffba8852);
        box(g,x,y,w,226,DARK);
        box(g,x+4,y+3,w-8,24,TEAL);
        if(icon(1).is(Items.BELL)){employment(g,x,y,w,mx,my);return;}
        if(icon(1).is(Items.LECTERN)){business(g,x,y,w,mx,my);return;}
        if(icon(1).is(Items.WRITABLE_BOOK)){conversation(g,x,y,w,mx,my);return;}
        if(icon(1).is(Items.NAME_TAG)||icon(1).is(Items.BUNDLE)||icon(1).is(Items.PAPER)){
            merchant(g,x,y,w,mx,my);
            return;
        }
        String balance=label(0).replace("Purse  ","").replace(" nickel"," n");
        text(g,title.getString(),x+11,y+11,w-208,CREAM);
        text(g,balance,x+w-193,y+11,53,GOLD);
        control(g,8,"10n > 1g",x+w-138,y+7,63,mx,my,false);
        control(g,7,"1g > 10n",x+w-72,y+7,64,mx,my,false);
        body(g,x,y,w,mx,my);
        box(g,x+7,y+195,w-14,1,0xff866339);
        tab(g,45,x+7,y+201,55,"Prev",mx,my);
        tab(g,47,x+7,y+201,55,label(47).equals("Close")?"Close":"Back",mx,my);
        tab(g,53,x+w-62,y+201,55,"Next",mx,my);
        tab(g,46,x+67,y+201,71,"Deliver",mx,my);
        int left=!icon(46).isEmpty()?x+142:x+(icon(45).isEmpty()&&icon(47).isEmpty()?10:68);
        String status=label(49);
        if(status.equals("Hover for details"))status=icon(50).isEmpty()?status:label(50)+"    /    "+status;
        text(g,status,left,y+206,x+w-left-(icon(53).isEmpty()?8:68),LIGHT);
        for(var cell:cells)if(cell.hit(mx,my)){
            var lines=new ArrayList<Component>();
            if(cell.slot<0)continue;
            lines.add(icon(cell.slot).getHoverName());
            var lore=icon(cell.slot).get(DataComponents.LORE);
            if(lore!=null)lines.addAll(lore.lines());
            g.setComponentTooltipForNextFrame(font,lines,mx,my);
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return true;
        for(var cell:cells)if(cell.hit(e.x(),e.y())){
            int slot=cell.slot;
            if(slot==-8||slot==-9){supplyPage+=slot==-8?-1:1;return true;}
            if(slot<0){
                int tab=-1-slot;
                if(tab==2){slot=15;pin=10;}
                else if(tab==3)slot=20;
                else {group=tab;return true;}
            }
            if(icon(1).is(Items.FILLED_MAP)&&slot>=10&&slot<=16){pin=slot;return true;}
            if(slot==45||slot==53)pin=10;
            minecraft.gameMode.handleContainerInput(menu.containerId,slot,0,ContainerInput.PICKUP,minecraft.player);
            break;
        }
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){return true;}
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){return true;}
}
