package ages.town;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Customer-specific quote. No items occupy container slots while an order is in flight. */
final class DiningScreen extends Screen {
    private static final int DARK=0xff152720,INK=0xff352116,PAPER=0xffeddbb2,GOLD=0xffedbd62,
        PALE=0xfffff1d0,TEAL=0xff25443c,RUST=0xff833e29,SELECTED=0xffb2dbb8;
    private record Choice(Market.Good good,int price,int stock){}
    private record Hit(int x,int y,int w,int h,Runnable action){
        boolean at(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private final List<Hit> hits=new ArrayList<>();
    private final List<Choice> choices=new ArrayList<>(),selected=new ArrayList<>();
    private final String token,name;
    private final int funds,people,paid;
    private final boolean game;
    private boolean sent;
    private int x,y,w,mx,my,page;
    private DiningScreen(List<String> data,boolean game){
        super(Component.literal(data.get(1)));
        this.game=game;
        token=data.get(0);name=data.get(2);
        funds=Integer.parseInt(data.get(3));
        people=Integer.parseInt(data.get(4));
        paid=Integer.parseInt(data.get(5));
        for(int i=6;i<data.size();i++){
            String[] fields=data.get(i).split(" ");
            choices.add(new Choice(Market.goods.get(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2])));
        }
    }
    static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null)return;
            var screen=mc.gui.screen();
            var data=mc.player.getAttached(Dining.PANEL);
            if(data==null){
                if(screen instanceof DiningScreen menu){
                    if(menu.game)GameScreen.resume(mc);else mc.gui.setScreen(null);
                }
            }else if(screen==null||screen instanceof GameScreen)
                mc.gui.setScreen(new DiningScreen(data,screen instanceof GameScreen));
        });
    }
    @Override public boolean isPauseScreen(){return false;}
    private void send(String action){
        if(sent||minecraft.getConnection()==null)return;
        var cmd=new StringBuilder("ages dine ").append(action).append(' ').append(token);
        if(!action.equals("done"))for(var dish:selected)cmd.append(' ').append(dish.good.key());
        minecraft.getConnection().sendCommand(cmd.toString());
        sent=true;
    }
    @Override public void onClose(){send("done");}
    private void text(GuiGraphicsExtractor g,String copy,int a,int b,int max,int color){
        if(font.width(copy)>max)copy=font.plainSubstrByWidth(copy,max-8)+"..";
        g.text(font,copy,x+a,y+b,color,false);
    }
    private void box(GuiGraphicsExtractor g,int a,int b,int width,int height,int color){
        g.fill(x+a,y+b,x+a+width,y+b+height,color);
    }
    private void button(GuiGraphicsExtractor g,String title,int a,int b,int width,int color,boolean enabled,Runnable action){
        var hit=new Hit(x+a,y+b,width,20,action);
        if(enabled)hits.add(hit);
        box(g,a,b,width,20,!enabled?0xff695b4b:hit.at(mx,my)?0xff417a62:color);
        text(g,title,a+Math.max(3,(width-font.width(title))/2),b+6,width-6,enabled?PALE:0xffdecfb5);
    }
    private void toggle(Choice line){
        if(selected.remove(line))return;
        if(selected.size()==2)selected.removeFirst();
        selected.add(line);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
        super.extractRenderState(g,mouseX,mouseY,partial);
        w=Math.min(380,width-16);x=(width-w)/2;y=(height-222)/2;mx=mouseX;my=mouseY;
        hits.clear();
        box(g,-3,-3,w+6,228,DARK);box(g,0,0,w,222,PAPER);
        box(g,0,0,w,26,TEAL);box(g,0,24,w,2,GOLD);
        text(g,getTitle().getString(),10,8,w-112,GOLD);
        text(g,"Purse  "+funds+" n",w-96,8,92,PALE);
        text(g,name+"   /   What can I get for you?",10,34,w-105,INK);
        text(g,"Choose up to two items. Pay on delivery.",10,48,w-105,RUST);
        if(choices.size()>8)button(g,page==0?"More >":"< Back",w-92,36,83,TEAL,true,()->page=1-page);
        int col=(w-22)/2;
        for(int i=0;i<8&&i+8*page<choices.size();i++){
            var line=choices.get(i+8*page);
            int a=9+(i%2)*(col+4),b=63+(i/2)*24;
            var hit=new Hit(x+a,y+b,col,22,()->toggle(line));
            if(line.stock>0)hits.add(hit);
            box(g,a,b,col,22,selected.contains(line)?SELECTED:line.stock>0&&hit.at(mx,my)?0xffffffe8:PALE);
            box(g,a,b,2,22,selected.contains(line)?TEAL:GOLD);
            var item=line.good.item() instanceof Tankards.Drink?line.good.item():ages.Ages.item("plated_"+line.good.key());
            g.item(item.getDefaultInstance(),x+a+4,y+b+3);
            text(g,line.good.title(),a+24,b+7,col-60,INK);
            text(g,line.stock==0?"Out":line.price==0?"Free":line.price+" n",a+col-32,b+7,32,RUST);
        }
        int cost=selected.stream().mapToInt(Choice::price).sum();
        box(g,9,162,w-18,1,0xffc29657);
        text(g,"Order  "+cost+" nickel",10,169,w/2-10,cost>funds?RUST:INK);
        text(g,"Paid  "+paid+" nickel",w/2,169,w/2-10,TEAL);
        int cell=(w-26)/3;
        button(g,people>1?"For me":"Order",9,190,cell,TEAL,!selected.isEmpty()&&cost<=funds,()->send("order"));
        button(g,"Round ("+people+") "+(cost*people)+" n",13+cell,190,cell,TEAL,
            people>1&&!selected.isEmpty()&&cost*people<=funds&&selected.stream().allMatch(c->c.stock>=people),()->send("round"));
        button(g,paid>0?"Settle bill":"No thanks",17+cell*2,190,cell,RUST,true,this::onClose);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()!=InputConstants.MOUSE_BUTTON_LEFT)return false;
        for(var hit:hits)if(hit.at(event.x(),event.y())){
            AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
            hit.action.run();return true;
        }
        return true;
    }
}
