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
    private enum Page { GROUPS, LIST, TAVERNS, NOTES, ACTIVITIES }

    private final Screen parent;
    private final PlaytestLog log;
    // Each group occupies a contiguous range in the same order as the export.
    private final int[] start;
    private Page page=Page.GROUPS;
    private int x,y,w,group,offset,index,saveDelay;
    private TavernPlot plot;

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
        if(target==Page.NOTES||target==Page.TAVERNS||target==Page.ACTIVITIES)
            log.put("lastActivity",target==Page.ACTIVITIES?"yes":"");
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
    private void select(int item){select(item,false);}
    private void select(int item,boolean activities){
        index=item;
        plot=activities&&log.isTavern(item)?TavernPlot.find(log.get("lastPlot")):null;
        group=0;
        while(item>=start[group+1])group++;
        offset=(item-start[group])/ROWS*ROWS;
        log.put("lastName",log.key(item));
        show(activities?Page.ACTIVITIES:log.isTavern(index)?Page.TAVERNS:Page.NOTES);
    }
    private void plotNotes(TavernPlot target){
        plot=target;
        log.put("lastPlot",plot==null?"shared":plot.id());
        show(Page.NOTES);
    }
    private void resume(){
        if(log.get("lastActivity").equals("yes")&&log.checks.get(index).activity()!=null){
            select(index,true);
            return;
        }
        select(index);
        if(!log.isTavern(index))return;
        String id=log.get("lastPlot");
        var saved=TavernPlot.find(id);
        if(saved!=null||id.equals("shared"))plotNotes(saved);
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
            case TAVERNS -> taverns();
            case NOTES, ACTIVITIES -> notes();
        }
        cell("Done",3,4,196,this::onClose);
    }
    private void groups(){
        for(int i=0;i<log.chapters.size();i++){
            int g=i,top=i<MAIN_GROUPS?35+i/2*22:137+(i-MAIN_GROUPS)/2*22;
            var chapter=log.chapters.get(i);
            String label=chapter.title()+"   "+count(start[i],start[i+1]);
            cell(label,i%2,2,top,()->{
                group=g;
                offset=0;
                show(Page.LIST);
            }).setTooltip(Tooltip.create(Component.literal(chapter.tip())));
        }
        int done=0,total=start[MAIN_GROUPS];
        for(int i=0;i<total;i++)if(log.activityReviewed(i))done++;
        button(PlaytestLog.ACTIVITIES+"   "+done+" / "+total,0,101,w,()->{
            int first=0;
            while(first<total&&log.activityReviewed(first))first++;
            select(first==total?0:first,true);
        }).setTooltip(Tooltip.create(Component.literal("Watch one building at a time. Note what you see and what to add.")));
        cell("Back",0,4,196,()->minecraft.gui.setScreen(parent));
        var resume=cell("Resume",1,4,196,this::resume);
        resume.active=!log.get("lastName").isEmpty();
        if(resume.active){
            var saved=log.isTavern(index)?TavernPlot.find(log.get("lastPlot")):null;
            String title=log.get("lastActivity").equals("yes")?log.key(index)+" · Activities"
                :saved==null?log.key(index):saved.label();
            resume.setTooltip(Tooltip.create(Component.literal(title)));
        }
        cell("Save report",2,4,196,log::export)
            .setTooltip(Tooltip.create(Component.literal("Export all checks and notes to crafttheages-playtests.")));
    }
    private void list(){
        int first=start[group]+offset,end=start[group+1];
        for(int i=first;i<Math.min(first+ROWS,end);i++){
            int item=i,top=47+(i-first)*22;
            if(log.isTavern(i)){
                button("Tavern   ·   "+TavernPlot.progress(log)+" plots reviewed",0,top,w,()->select(item));
                continue;
            }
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
    // Styles run down the left side so all three sizes fit on the smallest GUI.
    private int columnWidth(){return (w-96)/3;}
    private int column(int size){return w-(3-size)*columnWidth();}
    private void workshopButton(String label,String target,int top){
        if(minecraft.player==null||!minecraft.player.isCreative())return;
        button(label,0,top,Math.min(w-170,110),()->{
            flush();
            if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages design "+target);
            minecraft.gui.setScreen(null);
        }).setTooltip(Tooltip.create(Component.literal(target.equals("inns")
            ?"Create or revisit three inns in a separate Creative Superflat world."
            :target.equals("workshop")
            ?"Create or revisit 15 working taverns in a Creative Superflat world."
            :"Visit "+target+" in this world's tavern workshop.")));
    }
    private void taverns(){
        workshopButton("Workshop","workshop",157);
        int styles=TavernPlot.STYLES.size();
        for(int i=0;i<TavernPlot.ALL.size();i++){
            var entry=TavernPlot.ALL.get(i);
            int left=column(i/styles),top=42+i%styles*23;
            boolean checked=entry.reviewed(log);
            var check=button(checked?"[x]":"[ ]",left,top,24,()->{
                entry.toggle(log);
                log.put("lastPlot",entry.id());
                flush();
                rebuildWidgets();
            });
            if(checked)check.setMessage(Component.literal("[x]").withColor(GREEN & 0xffffff));
            check.setTooltip(Tooltip.create(Component.literal((checked?"Reopen ":"Mark reviewed · ")+entry.label())));
            var name=button(entry.id(),left+26,top,columnWidth()-30,()->plotNotes(entry));
            String note=log.get("note."+entry.key());
            if(!note.isBlank())name.setMessage(Component.literal(entry.id()).withColor(GOLD & 0xffffff));
            name.setTooltip(Tooltip.create(Component.literal(entry.label()+" · "+entry.footprint()+
                (note.isBlank()?"":"\n"+note.substring(0,Math.min(160,note.length()))))));
        }
        cell("Hospitality",0,4,196,()->show(Page.LIST));
        cell("Groups",1,4,196,()->show(Page.GROUPS));
        cell("Shared notes",2,4,196,()->plotNotes(null));
    }
    private boolean reviewed(){
        if(page==Page.ACTIVITIES)return log.activityReviewed(index);
        return plot==null?log.passed(index):plot.reviewed(log);
    }
    private String noteTitle(){
        if(page==Page.ACTIVITIES)return log.isTavern(index)?"Tavern · All plots":log.key(index);
        if(plot!=null)return plot.label()+" · "+plot.footprint();
        return log.isTavern(index)?"Tavern · Shared notes":log.key(index);
    }
    private void notes(){
        boolean activities=page==Page.ACTIVITIES;
        String key=activities?"activityNote."+log.key(index):"note."+(plot==null?log.key(index):plot.key());
        boolean shared=!activities&&plot==null&&log.isTavern(index);
        int top=65;
        if(log.checks.get(index).activity()!=null){
            button("Layout",0,32,69,()->{
                if(log.isTavern(index))plotNotes(plot);
                else show(Page.NOTES);
            }).active=activities;
            String mark=log.activityReviewed(index)?"[x] ":"[ ] ";
            button(mark+PlaytestLog.ACTIVITIES,73,32,w-73,()->show(Page.ACTIVITIES)).active=!activities;
            top+=22;
        }
        if(!activities&&plot!=null)workshopButton("Visit "+plot.id(),plot.id(),top);
        if(!activities&&log.key(index).equals("Inn"))workshopButton("Inn workshop","inns",top);
        String prompt=activities?"What did you see? What would you add?"
            :shared?"Changes that apply across taverns…":"Changes to make or anything to recheck…";
        var box=addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(y+top+23)
            .setPlaceholder(Component.literal(prompt))
            .build(font,w,155-top,Component.literal("Notes for "+noteTitle())));
        box.setCharacterLimit(4096);
        box.setValue(log.get(key));
        box.setValueListener(value->{log.put(key,value);saveDelay=12;});
        button("Add XYZ",w-(shared?64:166),top,64,()->{
            if(minecraft.player==null)return;
            String current=box.getValue();
            String coords=(current.isEmpty()||current.endsWith("\n")?"":"\n")+minecraft.player.blockPosition().toShortString()+"  ";
            if(current.length()+coords.length()<=4096)box.setValue(current+coords);
        }).setTooltip(Tooltip.create(Component.literal("Append your current block coordinates to this note.")));
        if(!shared)button(reviewed()?"Reopen":"Mark reviewed",w-98,top,98,()->{
            if(activities){log.toggleActivity(index);flush();}
            else if(plot==null)toggle(index);
            else {plot.toggle(log);flush();}
            rebuildWidgets();
        });
        cell("List",0,4,196,()->show(log.isTavern(index)?Page.TAVERNS:Page.LIST));
        if(activities){
            cell("Previous",1,4,196,()->select(index-1,true)).active=index>0;
            cell("Next",2,4,196,()->select(index+1,true)).active=index+1<start[MAIN_GROUPS];
        }else if(plot!=null){
            int n=TavernPlot.ALL.indexOf(plot);
            cell("Previous",1,4,196,()->plotNotes(TavernPlot.ALL.get(n-1))).active=n>0;
            cell("Next",2,4,196,()->plotNotes(TavernPlot.ALL.get(n+1))).active=n+1<TavernPlot.ALL.size();
        }else if(!shared){
            cell("Previous",1,4,196,()->select(index-1)).active=index>0;
            cell("Next",2,4,196,()->select(index+1)).active=index+1<log.checks.size();
        }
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
                text(g,"Other structures and sites",0,125,IVORY);
                right(g,count(start[MAIN_GROUPS],log.checks.size()),125,MUTED);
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
            case TAVERNS -> {
                text(g,"TAVERN WORKSHOP 01",0,2,GOLD);
                right(g,TavernPlot.progress(log)+" reviewed",2,GREEN);
                text(g,"Style",0,23,MUTED);
                for(int i=0;i<3;i++){
                    String size=TavernPlot.ALL.get(i*TavernPlot.STYLES.size()).size();
                    text(g,size,column(i)+(columnWidth()-4-font.width(size))/2,23,IVORY);
                }
                for(int i=0;i<TavernPlot.STYLES.size();i++)
                    text(g,TavernPlot.STYLES.get(i),0,48+i*23,IVORY);
                text(g,"Gold IDs have notes.",minecraft.player!=null&&minecraft.player.isCreative()?117:0,162,MUTED);
            }
            case NOTES, ACTIVITIES -> {
                boolean activities=page==Page.ACTIVITIES;
                String heading=!activities&&log.isTavern(index)?"TAVERN WORKSHOP 01":log.chapters.get(group).title()
                    +"   /   "+(index+1)+" of "+(activities?start[MAIN_GROUPS]:log.checks.size());
                text(g,heading,0,2,GOLD);
                if(!activities&&plot==null&&log.isTavern(index))right(g,TavernPlot.progress(log)+" reviewed",2,GREEN);
                else right(g,reviewed()?"Reviewed":"To review",2,reviewed()?GREEN:MUTED);
                text(g,noteTitle(),0,19,IVORY);
                var check=log.checks.get(index);
                int shift=check.activity()==null?0:22;
                g.textWithWordWrap(font,Component.literal(activities?check.activity():check.steps()),x,y+33+shift,w,MUTED,false);
                if(activities||plot==null||minecraft.player==null||!minecraft.player.isCreative())text(g,"My notes",0,71+shift,GOLD);
            }
        }
        String hint=saveDelay>0?"Saving…":"Auto-saved on this PC across worlds.";
        text(g,log.message.isEmpty()?hint:log.message,0,182,log.error?RED:MUTED);
        super.extractRenderState(g,mx,my,partial);
    }
}
