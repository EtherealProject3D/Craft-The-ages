package ages.town;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;


/** A private view of one player at a table. No hidden cards or bot state on the client. */
final class GameScreen extends Screen {
    private static final int PAPER=0xffeddbb2, INK=0xff352116, GOLD=0xffedbd62, TEAL=0xff25443c,
        MINT=0xffa4e1be, CREAM=0xfffff1d0, DARK=0xff152720, RUST=0xff833e29;
    private static final String[] rules={
        "Bid how many dice show a face across both cups. Raise the count or face, or call a bluff. The loser drops a die. Keep the last die to win.",
        "Pick a main from 5 to 9 and roll two dice. The opening roll can win, lose, or give you a chance. Repeat that chance before the main.",
        "Build the highest single suit in three cards. Aces score 11. Three of a kind scores 30.5. Knock to give your opponent one last turn.",
        "Move diagonally toward the far edge to crown a king. Jumps are mandatory. Take every piece or leave your opponent unable to move.",
        "Place nine stones each. Line up three to capture. Slide along the lines, then fly when down to three. Trap your opponent or leave them two stones.",
        "Select a piece and a highlighted destination. P1 plays white. Move your king two spaces to castle. Checkmate wins."
    };
    private record Hit(int x,int y,int w,int h,Runnable click){
        boolean has(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private final List<Hit> hits=new ArrayList<>();
    private final List<String> data;
    private final String mode;
    private static List<String> last;
    private int x,y,w,mx,my,choice=-1,page;
    private String selected="";
    private boolean confirm;
    private GameScreen(List<String> state){
        super(Component.literal("Table games"));
        data=state;mode=state.get(1);
    }
    static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null){last=null;return;}
            var update=mc.player.getAttached(Games.PANEL);
            if(update==null||update.equals(last))return;
            last=update;
            if(update.size()<2)return;
            if(mc.gui.screen() instanceof GameScreen||mc.gui.screen()==null&&
                (!update.get(1).equals("result")||update.get(2).equals("Table unavailable")))
                mc.gui.setScreen(new GameScreen(update));
        });
    }
    static void resume(Minecraft mc){
        var state=mc.player==null?null:mc.player.getAttached(Games.PANEL);
        mc.gui.setScreen(state!=null&&state.size()>1&&state.get(1).equals("play")?new GameScreen(state):null);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){
        if(mode.equals("play")){confirm=!confirm;return;}
        if(mode.equals("waiting"))send("cancel "+data.get(5));
        super.onClose();
    }
    private void send(String command){
        if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages games "+command);
    }
    private void box(GuiGraphicsExtractor g,int a,int b,int width,int h,int color){
        g.fill(x+a,y+b,x+a+width,y+b+h,color);
    }
    private void text(GuiGraphicsExtractor g,String title,int a,int b,int width,int color){
        if(font.width(title)>width)title=font.plainSubstrByWidth(title,Math.max(1,width-7))+"..";
        g.text(font,title,x+a,y+b,color,false);
    }
    private void button(GuiGraphicsExtractor g,String title,int a,int b,int width,int h,int color,Runnable click){
        var hit=new Hit(x+a,y+b,width,h,click);
        hits.add(hit);
        box(g,a,b,width,h,hit.has(mx,my)?0xff537462:color);
        box(g,a,b+h-1,width,1,hit.has(mx,my)?GOLD:0xff102019);
        text(g,title,a+Math.max(2,(width-font.width(title))/2),b+(h-8)/2,width-4,CREAM);
    }
    private void paragraph(GuiGraphicsExtractor g,String copy,int a,int b,int width,int color){
        for(var line:font.split(Component.literal(copy),width)){
            g.text(font,line,x+a,y+b,color,false);b+=11;
        }
    }
    private void menu(GuiGraphicsExtractor g){
        boolean tray=data.get(4).equals("tray");
        if(choice<0){
            text(g,data.get(3)+"    /    Choose a game",10,32,w-20,INK);
            if(tray){
                int row=49;
                for(String game:Games.trayGames){
                    int index=Games.keys.indexOf(game);
                    button(g,"",9,row,w-18,49,TEAL,()->choice=index);
                    box(g,17,row+10,28,28,0xff163227);
                    emblem(g,17,row+10,index);
                    text(g,Games.titles.get(index),54,row+11,w-70,CREAM);
                    text(g,game.equals("dice")?"Raise the bid or call a bluff":"Pick a main and roll two dice",54,row+27,w-70,GOLD);
                    row+=54;
                }
                paragraph(g,"Play solo for free or invite a nearby player. Stay beside the tray until the game ends.",10,168,w-20,INK);
                return;
            }
            String[] family={"Bluffing","Two dice","Cards","Draughts","Three in a row","Strategy"};
            int cell=(w-22)/2;
            for(int i=0;i<6;i++){
                int a=9+i%2*(cell+4),b=47+i/2*47,n=i;
                button(g,"",a,b,cell,43,TEAL,()->choice=n);
                box(g,a+6,b+7,28,28,0xff163227);
                emblem(g,a+6,b+7,i);
                text(g,Games.titles.get(i),a+41,b+10,cell-44,CREAM);
                text(g,family[i],a+41,b+24,cell-44,GOLD);
            }
            text(g,"Click a game for rules and stakes. Practice is free.",10,199,w-20,INK);
            return;
        }
        text(g,Games.titles.get(choice),10,30,w-20,RUST);
        paragraph(g,rules[choice],10,44,w-20,INK);
        boolean local=tray||data.get(4).equals("local");
        for(int row=0;row<2;row++){
            String labelText=row==0?(local?"Solo practice":"Play the house")
                :tray?"Invite a nearby player":local?"Invite a player within 16 blocks":"Invite a player or tavern patron";
            text(g,labelText,10,85+row*43,w-20,INK);
            if(local&&row==0){
                button(g,"Play free",9,98,w-18,21,0xff206447,()->send("npc "+Games.keys.get(choice)+" 0 "+data.get(2)));
                continue;
            }
            int j=0,cell=(w-16)/4;
            for(int cost:new int[]{0,1,2,5}){
                String cmd=(row==0?"npc ":"invite ")+Games.keys.get(choice)+" "+cost+" "+data.get(2);
                String label=cost==0?(row==0?"Play free":"Invite free"):cost+" nickel";
                button(g,label,9+j++*cell,98+row*43,cell-3,21,cost==0?0xff206447:TEAL,()->send(cmd));
            }
        }
        paragraph(g,tray?"Stake per player. Leaving the tray or idling for two minutes forfeits.":
            "Stake per player. Leaving your chair or idling for two minutes forfeits.",10,169,w-20,RUST);
        button(g,"Back to games",9,195,w-18,19,TEAL,()->choice=-1);
    }
    private void roster(GuiGraphicsExtractor g){
        String game=data.get(2),stake=data.get(3),command="invite "+game+" "+stake+" "+data.get(4);
        text(g,data.get(5),10,33,w-20,INK);
        text(g,Games.titles.get(Games.keys.indexOf(game))+"   /   "+
            (stake.equals("0")?"Free game":stake+" nickel each"),10,47,w-20,RUST);
        int n=(data.size()-6)/3;
        if(n==0)paragraph(g,"No opponents available. Ask a friend to come closer to the table, then refresh.",10,76,w-20,INK);
        for(int i=0;i<5&&page*5+i<n;i++){
            int index=6+(page*5+i)*3,b=61+22*i;
            boolean player=data.get(index+1).equals("Player");
            button(g,"",9,b,w-18,20,player?0xff206447:TEAL,()->send(command+" "+data.get(index)));
            text(g,data.get(index+1),17,b+6,42,GOLD);
            text(g,data.get(index+2),62,b+6,w-132,CREAM);
            text(g,"Invite",w-55,b+6,42,GOLD);
        }
        if(page>0)button(g,"Previous",9,172,76,17,TEAL,()->page--);
        if((page+1)*5<n)button(g,"Next",w-86,172,76,17,TEAL,()->page++);
        if(n>0)text(g,(page+1)+" / "+((n+4)/5),w/2-14,176,44,INK);
        button(g,"Back to games",9,195,w/2-11,19,TEAL,()->send("menu "+data.get(4)));
        button(g,"Refresh",w/2+2,195,w/2-11,19,TEAL,()->send(command));
    }
    private void emblem(GuiGraphicsExtractor g,int a,int b,int game){
        switch(game){
            case 0 -> die(g,a+6,b+6,5);
            case 1 -> {die(g,a+2,b+2,3);die(g,a+10,b+10,4);}
            case 2 -> {
                box(g,a+4,b+4,13,17,0xffdb9e55);
                box(g,a+11,b+7,13,17,CREAM);
                text(g,"A",a+14,b+12,9,RUST);
            }
            case 3 -> {token(g,a+3,b+3,13,false,false);token(g,a+12,b+12,13,true,false);}
            case 4 -> {
                for(int r:new int[]{4,9})g.outline(x+a+r,y+b+r,28-2*r,28-2*r,GOLD);
                box(g,a+2,b+2,5,5,CREAM);box(g,a+21,b+21,5,5,RUST);
            }
            case 5 -> piece(g,a+3,b+3,22,'K',true);
        }
    }
    private void token(GuiGraphicsExtractor g,int a,int b,int size,boolean white,boolean crown){
        int color=white?CREAM:0xff4a1e18;
        box(g,a+2,b,size-4,size,color);box(g,a,b+2,size,size-4,color);
        box(g,a+2,b+size-2,size-4,2,white?0xffc49450:DARK);
        if(crown)text(g,"K",a+(size-6)/2,b+(size-8)/2,8,white?DARK:GOLD);
    }
    // Seven columns per rank. The solid silhouettes remain legible at GUI scale 3.
    private static final int[][] MEN={
        {8,28,28,8,28,28,62}, {85,127,62,28,28,62,127}, {20,30,63,51,24,28,62},
        {8,20,26,30,12,30,63}, {73,93,127,62,28,62,127}, {8,28,8,62,62,28,127}
    };
    private void piece(GuiGraphicsExtractor g,int a,int b,int side,char kind,boolean white){
        int unit=side>=16?2:1;
        int[] rows=MEN["PRNBQK".indexOf(Character.toUpperCase(kind))];
        int offset=(side-7*unit)/2;
        for(int r=0;r<7;r++)for(int col=0;col<7;col++)if((rows[r]&(1<<col))!=0){
            int u=a+offset+col*unit,v=b+offset+r*unit;
            box(g,u,v+1,unit,unit,INK);box(g,u,v,unit,unit,white?CREAM:0xff112520);
        }
    }
    private void die(GuiGraphicsExtractor g,int a,int b,int value){
        box(g,a,b,16,16,0xfffaf1d8);
        for(int i=0;i<9;i++)if(((new int[]{0,16,257,273,325,341,365})[value]&(1<<i))!=0)
            box(g,a+2+i%3*5,b+2+i/3*5,2,2,INK);
    }
    private void move(String m){send("move "+data.get(3)+" "+m);}
    private void square(String id,List<String> options){
        for(String m:options)if(m.equals(id)||m.equals("take"+id)||!selected.isEmpty()&&m.startsWith(selected+id)){
            if(m.length()==5){selected=m.substring(0,4);return;}
            move(m);return;
        }
        selected=options.stream().anyMatch(s->s.startsWith(id))?id:"";
    }
    private int coord(int point,boolean vertical,int side){
        var id=TavernRules.Morris.POINTS.get(point);
        return vertical?('7'-id.charAt(1))*side: (id.charAt(0)-'a')*side;
    }
    private void board(GuiGraphicsExtractor g,List<String> moves,String[] lines){
        var pieces=data.get(6);
        boolean mill=pieces.length()==24;
        int n=mill?7:8,side=Math.min(18,(w-137)/n),start=n*side+21;
        if(mill)for(int[] row:TavernRules.Morris.LINES){
            int f=row[0],l=row[2];
            box(g,11+side/2+coord(f,false,side),42+side/2+coord(l,true,side),
                2+coord(l,false,side)-coord(f,false,side),2+coord(f,true,side)-coord(l,true,side),INK);
        }
        for(int i=0;i<pieces.length();i++){
            String id=mill?TavernRules.Morris.POINTS.get(i):TavernRules.Board.square(i);
            int a=11+(id.charAt(0)-'a')*side,b=42+('0'+n-id.charAt(1))*side;
            boolean from=moves.stream().anyMatch(m->m.startsWith(id));
            boolean to=moves.stream().anyMatch(m->m.equals(id)||m.equals("take"+id)||!selected.isEmpty()&&m.startsWith(selected+id));
            var hit=new Hit(a+x,b+y,side,side,()->square(id,moves));
            hits.add(hit);
            // Keep the links between neighboring Morris points visible while
            // retaining the full click target, even on a small display.
            int inset=mill?2:0,size=side-2*inset;
            a+=inset;b+=inset;
            int fill=to?0xff82bf83:((i/n+i%n)%2==0?0xff996744:0xffd3a771);
            box(g,a,b,size,size,selected.startsWith(id)||hit.has(mx,my)?GOLD:fill);
            if(from||to)box(g,a+1,b+size-3,size-2,2,TEAL);
            char piece=pieces.charAt(i);
            if(piece!='.'){
                boolean white=mill?piece=='X':Character.isUpperCase(piece);
                if(data.get(2).equals("chess"))piece(g,a,b,size,piece,white);
                else token(g,a+2,b+2,size-4,white,Character.toUpperCase(piece)=='K');
            }
        }
        for(int i=0;i<n;i++){
            text(g,""+(char)('a'+i),11+side*i+side/2-2,32,side,INK);
            text(g,""+(n-i),3,42+side*i+side/2-4,8,INK);
        }
        int span=w-start-6;
        text(g,moves.isEmpty()?"Waiting for opponent":"Your turn   /   "+data.get(9),start,40,span,TEAL);
        String state=mill?lines[8].replace("on +","on green"):lines[0].replace("P1 capitals · P2 lowercase","P1 white · P2 dark");
        paragraph(g,state,start,58,span,INK);
        if(!mill&&lines[9].endsWith("Check"))text(g,"Check!",start,79,span,RUST);
        if(selected.length()==4){
            int row=0;
            for(String m:moves)if(m.startsWith(selected))
                button(g,"Promote to "+m.substring(4).toUpperCase(Locale.ROOT),start,93+row++*20,span,18,TEAL,()->move(m));
        }else{
            paragraph(g,rules[Games.keys.indexOf(data.get(2))],start,91,span,INK);
            text(g,selected.isEmpty()?"Select a marked square":"From "+selected+" to green",start,171,span,RUST);
        }
    }
    private void tabletop(GuiGraphicsExtractor g,List<String> moves,String[] lines){
        int row=34;
        for(String s:lines){
            if(s.startsWith("Your cup ")){
                var digits=s.replaceAll("[^1-6]","");
                for(int i=0;i<digits.length();i++)die(g,10+i*21,row,digits.charAt(i)-'0');
                row+=19;
            }else if(s.startsWith("Your hand  ")){
                var cards=s.substring(11).split(" ");
                for(int i=0;i<3;i++){
                    box(g,10+i*30,row,27,17,CREAM);
                    text(g,cards[i],17+i*30,row+5,22,"DH".indexOf(cards[i].charAt(1))>=0?RUST:INK);
                }
                text(g,cards[cards.length-1],108,row+4,68,INK);row+=20;
            }else{ text(g,s,10,row,w-20,INK);row+=11; }
        }
        int cell=(w-16)/6;
        for(int i=0;i<12&&page*12+i<moves.size();i++){
            String m=moves.get(page*12+i);
            String title=m.replace("take","Take ").replace("swap","Swap ");
            title=Character.toUpperCase(title.charAt(0))+title.substring(1);
            button(g,title,9+cell*(i%6),136+i/6*21,cell-3,19,TEAL,()->move(m));
        }
        if(page>0)button(g,"Previous",9,178,76,16,TEAL,()->page--);
        if((page+1)*12<moves.size())button(g,"More",w-78,178,68,16,TEAL,()->page++);
        if(moves.isEmpty())text(g,"Waiting for the other player",9,146,w-16,TEAL);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
        super.extractRenderState(g,mouseX,mouseY,partial);
        w=Math.min(394,width-16);x=(width-w)/2;y=(height-222)/2;mx=mouseX;my=mouseY;
        hits.clear();
        box(g,-3,-3,w+6,228,INK);box(g,0,0,w,222,PAPER);box(g,0,0,w,24,DARK);
        box(g,0,23,w,2,GOLD);
        String title=mode.equals("play")?Games.titles.get(Games.keys.indexOf(data.get(2)))+"    /    "+data.get(5)
            :mode.equals("menu")&&data.get(4).equals("tray")?"DICE TRAY":"TABLE GAMES";
        boolean service=mode.equals("play")&&data.get(10).equals("tavern")
            ||mode.equals("menu")&&data.get(4).equals("tavern");
        text(g,title,10,8,w-(service?122:46),GOLD);
        if(mode.equals("play")&&confirm){
            text(g,"Resign this game?",12,49,w-24,RUST);
            paragraph(g,"Your opponent wins. You give up your stake if you placed one.",12,76,w-24,INK);
            button(g,"Keep playing",9,197,w/2-11,18,TEAL,()->confirm=false);
            button(g,"Confirm resign",w/2+2,197,w/2-11,18,RUST,()->send("resign "+data.get(3)));
            return;
        }
        button(g,"X",w-23,4,18,16,RUST,this::onClose);
        if(service)button(g,"Call server",w-108,4,81,16,TEAL,()->{
            if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages dine");
        });
        switch(mode){
            case "menu" -> menu(g);
            case "roster" -> roster(g);
            case "play" -> {
                var choices=data.get(8).isBlank()?List.<String>of():Arrays.asList(data.get(8).split(" "));
                var lines=data.get(7).split("\n");
                if(data.get(6).isEmpty())tabletop(g,choices,lines);else board(g,choices,lines);
                var level=minecraft.level;
                boolean paused=level!=null&&level.clockManager().getInstance(
                    level.registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).orElseThrow()).isPaused();
                int label=paused?font.width("Clock paused")+10:0;
                text(g,data.get(4),9,201,w-120-label,INK);
                if(paused)text(g,"Clock paused",w-110-label,201,label,TEAL);
                button(g,"Resign",w-104,197,95,18,RUST,()->confirm=true);
            }
            case "join" -> {
                boolean ready=data.get(7).equals("ready");
                boolean tray=data.size()>8&&data.get(8).equals("tray");
                text(g,data.get(3)+" invites you to "+data.get(4),10,44,w-20,INK);
                text(g,data.get(6),10,65,w-20,TEAL);
                text(g,data.get(5),10,84,w-20,RUST);
                String prompt=tray?(ready?"Accept to start. Leaving the tray or idling for two minutes forfeits.":
                    "Stand beside the dice tray and right-click it within 30 seconds to accept."):
                    (ready?"Accept to start. Leaving your chair or idling for two minutes forfeits.":
                    "Sit opposite your challenger within 30 seconds. You can then accept the game.");
                paragraph(g,prompt,10,108,w-20,INK);
                button(g,ready?"Accept":tray?"Find the tray":"Find my seat",10,178,w/2-13,22,TEAL,
                    ready?()->send("join "+data.get(2)):this::onClose);
                button(g,"Decline",w/2+3,178,w/2-13,22,RUST,()->send("decline "+data.get(2)));
            }
            case "waiting" -> {
                text(g,data.get(7),10,44,w-20,TEAL);
                text(g,data.get(2)+"   /   "+data.get(3),10,66,w-20,RUST);
                text(g,data.get(4),10,90,w-20,INK);
                paragraph(g,data.get(6)+". This invitation lasts 30 seconds. Both stakes are taken when play starts.",10,108,w-20,INK);
                button(g,"Withdraw invitation",10,178,w-20,22,RUST,()->send("cancel "+data.get(5)));
            }
            case "result" -> {
                text(g,data.get(2),10,47,w-20,TEAL);
                paragraph(g,data.get(3),10,72,w-20,INK);
                text(g,data.get(4),10,120,w-20,RUST);
                if(!data.get(2).equals("Table unavailable"))
                    button(g,"Game menu",10,180,w/2-13,20,TEAL,()->send(data.size()>5?data.get(5):"menu"));
                button(g,"Done",w/2+3,180,w/2-13,20,TEAL,this::onClose);
            }
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()!=InputConstants.MOUSE_BUTTON_LEFT)return false;
        for(var hit:hits)if(hit.has(event.x(),event.y())){
            AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
            hit.click.run();
            return true;
        }
        return true;
    }
}
