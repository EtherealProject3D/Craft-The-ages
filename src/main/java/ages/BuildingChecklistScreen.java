package ages;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Local design notebook shared between the workshop saves and regular towns. */
final class BuildingChecklistScreen extends Screen {
    private static final int GOLD=0xffffcc75, IVORY=0xfff7f2df, MUTED=0xffb6d0c8,
        GREEN=0xff83e0ac, RED=0xffff9180;
    private static final int MAIN_GROUPS=6, ROWS=5;
    private enum Page { GROUPS, LIST, NOTES }

    private final Screen parent;
    private final PlaytestLog log;
    // Each group occupies a contiguous range in the same order as the export.
    private final int[] start;
    private Page page=Page.GROUPS;
    private int x,y,w,group,offset,index,saveDelay;

    BuildingChecklistScreen(Screen parent){
        super(Component.literal("Building design checklist"));
        this.parent=parent;
        log=PlaytestLog.buildings(minecraft.gameDirectory.toPath());
        start=new int[log.chapters.size()+1];
        for(int i=0;i<log.chapters.size();i++)start[i+1]=start[i]+log.chapters.get(i).tests().size();
        index=log.last();
    }

    private Button button(String label,int left,int top,int width,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run())
            .bounds(x+left,y+top,width,19).build());
    }
    private Button cell(String label,int col,int columns,int top,Runnable action){
        int unit=(w+4)/columns;
        return button(label,col*unit,top,col==columns-1?w-col*unit:unit-4,action);
    }
    private void show(Page target){
        flush();
        page=target;
        rebuildWidgets();
    }
    private void flush(){
        saveDelay=0;
        log.save();
    }
    private String count(int from,int to){
        int reviewed=0;
        for(int i=from;i<to;i++)if(log.passed(i))reviewed++;
        return reviewed+" / "+(to-from);
    }
    private void select(int item){
        index=item;
        group=0;
        while(item>=start[group+1])group++;
        offset=(item-start[group])/ROWS*ROWS;
        log.put("lastName",log.key(item));
        show(Page.NOTES);
    }
    private void toggle(int item){
        log.mark(item,log.passed(item)?PlaytestLog.Result.Untested:PlaytestLog.Result.Pass);
        flush();
    }

    @Override protected void init(){
        w=Math.min(394,width-24);
        x=(width-w)/2;
        y=(height-218)/2;
        switch(page){
            case GROUPS -> groups();
            case LIST -> list();
            case NOTES -> notes();
        }
        cell("Done",3,4,196,this::onClose);
    }
    private void groups(){
        for(int i=0;i<log.chapters.size();i++){
            int g=i,top=i<MAIN_GROUPS?35+i/2*22:124+(i-MAIN_GROUPS)/2*22;
            var chapter=log.chapters.get(i);
            String label=chapter.title()+"   "+count(start[i],start[i+1]);
            cell(label,i%2,2,top,()->{
                group=g;
                offset=0;
                show(Page.LIST);
            }).setTooltip(Tooltip.create(Component.literal(chapter.tip())));
        }
        cell("Back",0,4,196,()->minecraft.gui.setScreen(parent));
        var resume=cell("Resume",1,4,196,()->select(index));
        resume.active=!log.get("lastName").isEmpty();
        if(resume.active)resume.setTooltip(Tooltip.create(Component.literal(log.key(index))));
        cell("Save report",2,4,196,log::export)
            .setTooltip(Tooltip.create(Component.literal("Export all checks and notes to crafttheages-playtests.")));
    }
    private void list(){
        int first=start[group]+offset,end=start[group+1];
        for(int i=first;i<Math.min(first+ROWS,end);i++){
            int item=i,top=47+(i-first)*22;
            var check=button(log.passed(i)?"[x]":"[ ]",0,top,29,()->{
                toggle(item);
                rebuildWidgets();
            });
            check.setTooltip(Tooltip.create(Component.literal(log.passed(i)?"Reopen":"Mark reviewed")));
            var name=button(log.key(i),33,top,w-33,()->select(item));
            String note=log.get("note."+log.key(i));
            name.setTooltip(Tooltip.create(Component.literal(note.isBlank()?log.checks.get(i).steps()
                :note.substring(0,Math.min(160,note.length())))));
        }
        cell("Groups",0,4,196,()->show(Page.GROUPS));
        cell("Previous",1,4,196,()->{offset-=ROWS;rebuildWidgets();}).active=offset>0;
        cell("Next",2,4,196,()->{offset+=ROWS;rebuildWidgets();}).active=first+ROWS<end;
    }
    private String markLabel(){return log.passed(index)?"Reopen":"Mark reviewed";}
    private void notes(){
        String key="note."+log.key(index);
        var box=addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(y+88)
            .setPlaceholder(Component.literal("Plot ID, changes to make, or anything to recheck…"))
            .build(font,w,90,Component.literal("Notes for "+log.key(index))));
        box.setCharacterLimit(4096);
        box.setValue(log.get(key));
        box.setValueListener(value->{log.put(key,value);saveDelay=12;});
        button("Add XYZ",w-166,65,64,()->{
            if(minecraft.player==null)return;
            String current=box.getValue();
            String coords=(current.isEmpty()||current.endsWith("\n")?"":"\n")+minecraft.player.blockPosition().toShortString()+"  ";
            if(current.length()+coords.length()<=4096)box.setValue(current+coords);
        }).setTooltip(Tooltip.create(Component.literal("Append your current block coordinates to this note.")));
        button(markLabel(),w-98,65,98,()->{
            toggle(index);
            rebuildWidgets();
        });
        cell("List",0,4,196,()->show(Page.LIST));
        cell("Previous",1,4,196,()->select(index-1)).active=index>0;
        cell("Next",2,4,196,()->select(index+1)).active=index+1<log.checks.size();
    }
    @Override public void tick(){if(saveDelay>0&&--saveDelay==0)log.save();}
    @Override public void removed(){flush();super.removed();}
    @Override public boolean isPauseScreen(){return true;}
    private void text(GuiGraphicsExtractor g,String s,int left,int top,int color){
        g.text(font,s,x+left,y+top,color,false);
    }
    private void right(GuiGraphicsExtractor g,String s,int top,int color){
        text(g,s,w-font.width(s),top,color);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(x-9,y-7,x+w+9,y+225,0xfa112322);
        g.outline(x-9,y-7,w+18,232,0xff92744f);
        switch(page){
            case GROUPS -> {
                text(g,"BUILDING DESIGN",0,2,GOLD);
                right(g,log.summary(),2,GREEN);
                text(g,"Town buildings",0,21,IVORY);
                right(g,count(0,start[MAIN_GROUPS]),21,MUTED);
                text(g,"Other structures and sites",0,110,IVORY);
                right(g,count(start[MAIN_GROUPS],log.checks.size()),110,MUTED);
            }
            case LIST -> {
                var chapter=log.chapters.get(group);
                text(g,chapter.title(),0,2,GOLD);
                int size=start[group+1]-start[group];
                right(g,count(start[group],start[group+1])+" reviewed",2,GREEN);
                g.textWithWordWrap(font,Component.literal(chapter.tip()),x,y+17,w,IVORY,false);
                text(g,"Tick a box or select a name to write notes.",0,162,MUTED);
                if(size>ROWS)right(g,(offset/ROWS+1)+" / "+((size+ROWS-1)/ROWS),162,IVORY);
            }
            case NOTES -> {
                text(g,log.chapters.get(group).title()+"   /   "+(index+1)+" of "+log.checks.size(),0,2,GOLD);
                right(g,log.passed(index)?"Reviewed":"To review",2,log.passed(index)?GREEN:MUTED);
                text(g,log.key(index),0,19,IVORY);
                g.textWithWordWrap(font,Component.literal(log.checks.get(index).steps()),x,y+33,w,MUTED,false);
                text(g,"My notes",0,71,GOLD);
            }
        }
        String hint=saveDelay>0?"Saving…":"Auto-saved on this PC across worlds.";
        text(g,log.message.isEmpty()?hint:log.message,0,182,log.error?RED:MUTED);
        super.extractRenderState(g,mx,my,partial);
    }
}
