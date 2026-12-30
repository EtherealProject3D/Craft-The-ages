package ages.town;

import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** A page of the visitors' book. Only a deliberate interaction can open a new screen. */
final class GuestLedgerScreen extends Screen {
    private static final int INK=0xff34251b, TEAL=0xff24473f, GOLD=0xfff1c778, CREAM=0xfffff1d0,
        RUST=0xff82442e, ROW=37;
    private static List<String> last;
    private final List<String> data;
    private final BlockPos pos;
    private int x,y,w,rows,page,pages,footer;
    private String draft="";
    private EditBox note;
    private boolean sent;

    private GuestLedgerScreen(List<String> data){
        super(Component.literal("Guest ledger"));
        this.data=data;
        pos=BlockPos.of(Long.parseLong(data.get(2)));
    }
    static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null){last=null;return;}
            var current=mc.gui.screen();
            var data=mc.player.getAttached(GuestLedger.PANEL);
            if(data==null){
                last=null;
                if(current instanceof GuestLedgerScreen)mc.gui.setScreen(null);
                return;
            }
            if(data.equals(last))return;
            last=data;
            if(data.size()<GuestLedger.FIRST_ENTRY)return;
            if(current instanceof GuestLedgerScreen book){
                var updated=new GuestLedgerScreen(data);
                if(book.pos.equals(updated.pos))updated.draft=book.draft;
                mc.gui.setScreen(updated);
            }else if(current==null&&data.get(1).equals("open"))mc.gui.setScreen(new GuestLedgerScreen(data));
        });
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isWithinBlockInteractionRange(pos,.5))onClose();
    }
    private int count(){return (data.size()-GuestLedger.FIRST_ENTRY)/3;}
    private void send(String action){
        if(sent||minecraft.getConnection()==null)return;
        String message=action.equals("sign")&&!draft.isBlank()?" "+draft.strip():"";
        minecraft.getConnection().sendCommand("ages ledger "+action+" "+data.getFirst()+message);
        sent=true;
    }
    private Button button(String title,int left,int top,int span,Runnable click){
        return addRenderableWidget(Button.builder(Component.literal(title),b->click.run())
            .bounds(left,top,span,19).build());
    }
    @Override protected void init(){
        w=Math.min(width-22,388);
        rows=Math.clamp((height-116)/ROW,1,6);
        pages=Math.max(1,(count()+rows-1)/rows);
        page=Math.min(page,pages-1);
        x=(width-w)/2;y=(height-94-rows*ROW)/2;
        footer=y+25+rows*ROW;
        if(data.get(3).isEmpty()){
            note=addRenderableWidget(new EditBox(font,x+7,footer+18,w-100,19,Component.literal("Public note")));
            note.setMaxLength(GuestLedger.MAX_NOTE);
            note.setHint(Component.literal("Optional public note"));
            note.setValue(draft);
            note.setResponder(value->draft=value);
            button("Sign ledger",x+w-89,footer+18,82,()->send("sign"));
        }
        int step=(w-10)/4,top=footer+44;
        button("Newer",x+7,top,step-4,()->{page--;rebuildWidgets();}).active=page>0;
        button("Older",x+7+step,top,step-4,()->{page++;rebuildWidgets();}).active=page+1<pages;
        button("Refresh",x+7+2*step,top,step-4,()->send("refresh"));
        button("Done",x+7+3*step,top,step-4,this::onClose);
    }
    private void right(GuiGraphicsExtractor g,String text,int top,int color){
        g.text(font,text,x+w-10-font.width(text),top,color,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        int bottom=footer+69;
        g.fill(x-5,y-5,x+w+5,bottom+5,0xff40251a);
        g.outline(x-3,y-3,w+6,bottom-y+6,0xffb68044);
        g.fill(x,y,x+w,bottom,0xff182f2a);
        g.fill(x,y,x+w,y+23,TEAL);
        g.fill(x,y+23,x+w,y+25,GOLD);
        // Gilded quill above the ruled parchment.
        for(int i=0;i<12;i++){
            int b=i<3||i>9?1:3;
            g.fill(x+10+i,y+16-i,x+11+i+b,y+17-i+b,i<4?GOLD:CREAM);
        }
        g.text(font,getTitle(),x+31,y+8,GOLD,false);
        right(g,"Page "+(page+1)+" / "+pages,y+8,CREAM);
        g.fill(x,y+25,x+w,footer,0xfff3e2bc);
        g.fill(x+15,y+25,x+16,footer,0xffce9471);
        for(int i=0;i<rows;i++){
            int top=y+25+ROW*i,entry=page*rows+i;
            g.fill(x+2,top+ROW-1,x+w-2,top+ROW,0xffd6ba92);
            if(entry>=count())continue;
            int a=GuestLedger.FIRST_ENTRY+entry*3;
            g.fill(x+6,top+7,x+10,top+11,RUST);
            g.text(font,data.get(a),x+23,top+5,TEAL,false);
            right(g,data.get(a+1),top+5,RUST);
            String line=data.get(a+2);
            if(line.isEmpty())g.text(font,"Signed the ledger",x+23,top+18,0xff785e45,false);
            else{
                var lines=font.split(Component.literal(line),w-33);
                for(int j=0;j<Math.min(2,lines.size());j++)g.text(font,lines.get(j),x+23,top+15+j*10,INK,false);
                if(lines.size()>2&&my>=top&&my<top+ROW&&mx>=x&&mx<x+w)
                    g.setTooltipForNextFrame(lines,mx,my);
            }
        }
        if(count()==0){
            g.text(font,"Be the first to sign this ledger.",x+23,y+37,RUST,false);
        }
        if(note!=null){
            String hint=sent?"Waiting for the ledger…":data.get(4).isEmpty()?"Sign once a day, with or without a note.":data.get(4);
            g.text(font,hint,x+7,footer+6,CREAM,false);
            right(g,draft.length()+"/"+GuestLedger.MAX_NOTE,footer+6,GOLD);
        }else{
            g.text(font,data.get(3),x+8,footer+9,GOLD,false);
            g.text(font,"Refresh after 06:00 to sign again.",x+8,footer+23,CREAM,false);
        }
        super.extractRenderState(g,mx,my,partial);
    }
}
