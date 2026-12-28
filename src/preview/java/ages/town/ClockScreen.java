package ages.town;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static ages.town.Resident.Trade.*;

final class ClockScreen extends Screen {
    private final Screen parent;
    private int x,y,w,selected;
    private boolean pending;
    ClockScreen(Screen parent){super(Component.literal("Town clock"));this.parent=parent;}
    public boolean isPauseScreen(){return false;}
    private int now(){return minecraft.level==null?0:Math.floorMod(minecraft.level.getOverworldClockTime(),24000);}
    private void cell(int i,int cols,int row,String label,String cmd){
        int unit=(w+3)/cols;
        addRenderableWidget(Button.builder(Component.literal(label),b->send(cmd))
            .bounds(x+unit*i,y+row,unit-3,18).build());
    }
    private void send(String cmd){
        if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages clock "+cmd);
        if(cmd.startsWith("set ")||cmd.startsWith("step ")){
            int value=Integer.parseInt(cmd.substring(cmd.indexOf(' ')+1));
            selected=Math.floorMod((cmd.startsWith("step ")?now():0)+value+6000,24000)*60/1000;
            pending=true;rebuildWidgets();
        }
    }
    private static String time(int minutes){return String.format(java.util.Locale.ROOT,"%02d:%02d",minutes/60,minutes%60);}
    @Override protected void init(){
        w=Math.min(390,width-24);x=(width-w)/2;y=(height-220)/2;
        int[] hours={5,7,9,12,16,17,19,22,0,2};
        for(int i=0;i<hours.length;i++)cell(i%5,5,27+i/5*20,time(hours[i]*60),"set "+Math.floorMod(hours[i]-6,24)*1000);
        int[] steps={-1000,-250,250,1000};
        String[] labels={"-1 hour","-15 min","+15 min","+1 hour"};
        for(int i=0;i<4;i++)cell(i,4,68,labels[i],"step "+steps[i]);
        if(!pending)selected=Math.floorMod(now()+6000,24000)*60/1000;
        addRenderableWidget(new AbstractSliderButton(x,y+89,w-65,18,Component.literal("Set time    "+time(selected)),selected/1439.0){
            protected void updateMessage(){setMessage(Component.literal("Set time    "+time((int)Math.round(value*1439))));}
            protected void applyValue(){selected=(int)Math.round(value*1439);}
        });
        addRenderableWidget(Button.builder(Component.literal("Apply"),b->send("set "+Math.floorMod((selected*1000+59)/60-6000,24000)))
            .bounds(x+w-62,y+89,62,18).build());
        int i=0;
        for(int speed:new int[]{0,1,2,5,10})cell(i++,5,111,speed==0?"Freeze":speed==1?"Resume":speed+"x","speed "+speed);
        addRenderableWidget(Button.builder(Component.literal("Town design"),b->minecraft.gui.setScreen(parent)).bounds(x,y+198,w/2-2,19).build());
        addRenderableWidget(Button.builder(Component.literal("Return to town"),b->onClose()).bounds(x+w/2+2,y+198,w/2-2,19).build());
    }
    public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(x-7,y-5,x+w+7,y+223,0xf2172929);
        g.fill(x-7,y-5,x+w+7,y-3,0xffedc576);
        int t=now(),speed=minecraft.level==null?1:minecraft.level.getAttachedOrElse(DesignClock.SPEED,1);
        g.text(font,"TOWN CLOCK    /    "+time(Math.floorMod(t+6000,24000)*60/1000)+"    "+(speed==0?"Frozen":speed+"x"),x,y+3,0xffffcc75,false);
        g.text(font,"Changes time for everyone. Residents keep moving.",x,y+15,0xfff6e5c8,false);
        var roles=new Resident.Trade[]{INNKEEPER,BAKER,GROCER,SMITH,GROOM,STORE,TAVERN,BUTCHER,MILLER};
        for(int i=0;i<roles.length;i++){
            var role=roles[i];
            boolean open=Hours.window(role).contains(t);
            String label=Establishments.kind(role);
            g.text(font,(open?"+ ":"- ")+label,x+(i%3)*w/3,y+138+(i/3)*14,open?0xff93e6ae:0xffdfaaa1,false);
        }
        g.text(font,"+ Open     - Closed     /     Creative with commands",x,y+183,0xffc9deda,false);
        super.extractRenderState(g,mx,my,partial);
    }
}
