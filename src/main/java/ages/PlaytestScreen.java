package ages;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import static ages.PlaytestLog.*;

final class PlaytestScreen extends Screen {
    private enum Page { HOME, LIST, CHECK, WORLD, RECIPES }
    private record Card(String name,String[][] rows){}
    private record Reference(String title,Card[] cards,String[] lines){}
    private static final int GOLD=0xffffcc75, IVORY=0xfff7f2df, MUTED=0xffb6d0c8, GREEN=0xff83e0ac, RED=0xffff9180;
    private static final List<Reference> recipes=readRecipes();
    private final PlaytestLog log;
    private Page page=Page.HOME,returnPage=Page.HOME;
    private int index,chapter,recipe,delay,x,y,w;

    private final List<Chapter> chapters;
    private final List<Check> checks;
    PlaytestScreen(){this(towns?3:2);}
    private PlaytestScreen(int session){
        super(Component.literal("Craft the Ages playtest"));
        var server=minecraft.getSingleplayerServer();
        var remote=minecraft.getCurrentServer();
        String world=server!=null?"local/"+server.getWorldPath(LevelResource.ROOT).normalize().getFileName()
            :remote!=null?"server/"+remote.ip:"other";
        log=new PlaytestLog(minecraft.gameDirectory.toPath(),world,session);
        chapters=log.chapters;
        checks=log.checks;
        index=log.last();
        if(log.get("resume").equals("yes"))page=Page.CHECK;
    }
    private static List<Reference> readRecipes(){
        try(var in=PlaytestScreen.class.getResourceAsStream("/ages-reference.json");
            var reader=new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)){
            return List.of(new Gson().fromJson(reader,Reference[].class));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private Button button(String name,int left,int top,int width,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(name),b->action.run())
            .bounds(x+left,y+top,width,19).build());
    }
    private Button cell(String name,int col,int columns,int top,Runnable action){
        int unit=(w+4)/columns;
        return button(name,col*unit,top,col==columns-1?w-col*unit:unit-4,action);
    }
    private void show(Page target){
        if(target==Page.RECIPES&&page!=Page.RECIPES)returnPage=page;
        page=target;
        log.put("resume",page==Page.CHECK||page==Page.RECIPES&&returnPage==Page.CHECK?"yes":"no");
        log.save();
        rebuildWidgets();
    }
    private void select(int next){
        index=next;
        log.put("last",Integer.toString(index));
        show(Page.CHECK);
    }
    private void find(Result target){
        for(int step=log.get("last").isEmpty()?0:1;step<=checks.size();step++){
            int next=(index+step)%checks.size();
            if(log.result(next)==target){select(next);return;}
        }
    }
    private void editor(String key,String placeholder,int top,int height){
        var notes=addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(y+top)
            .setPlaceholder(Component.literal(placeholder)).build(font,w,height,Component.literal(placeholder)));
        notes.setCharacterLimit(4096);
        notes.setValue(log.get(key));
        notes.setValueListener(value->{log.put(key,value);delay=12;});
    }
    @Override protected void init(){
        w=Math.min(394,width-24);
        x=(width-w)/2;
        y=(height-218)/2;
        switch(page){
            case HOME -> {
                for(int i=0;i<chapters.size();i++){
                    int n=i;
                    var group=chapters.get(i);
                    long done=group.tests().stream().filter(t->log.result(checks.indexOf(t))!=Result.Untested).count();
                    cell(group.title()+"  "+done+"/"+group.tests().size(),i%2,2,42+i/2*23,()->{chapter=n;show(Page.LIST);});
                }
                int tools=chapters.size()>7?4:3;
                if(tools==4)cell("World notes",3,4,138,()->show(Page.WORLD));
                else cell("World notes",1,2,111,()->show(Page.WORLD));
                cell("Resume #"+(index+1),0,tools,138,()->select(index));
                cell("Next untested",1,tools,138,()->find(Result.Untested)).active=log.count(Result.Untested)>0;
                cell("Next failure",2,tools,138,()->find(Result.Fail)).active=log.count(Result.Fail)>0;
                int cols=towns?4:3;
                cell("Recipes",0,cols,196,()->show(Page.RECIPES));
                cell("Save report",1,cols,196,log::export);
                if(towns)cell(log.session==3?"Survival":"Towns",2,cols,196,
                    ()->minecraft.gui.setScreen(new PlaytestScreen(log.session==3?2:3)));
                cell("Done",cols-1,cols,196,this::onClose);
            }
            case LIST -> {
                var tests=chapters.get(chapter).tests();
                for(int i=0;i<tests.size();i++){
                    var test=tests.get(i);
                    int n=checks.indexOf(test);
                    var result=log.result(n);
                    String tag=result==Result.Untested?"":result+"  ";
                    cell(tag+(n+1)+". "+test.name(),i%2,2,70+i/2*24,()->select(n));
                }
                cell("All sections",0,3,196,()->show(Page.HOME));
                cell("Recipes",1,3,196,()->show(Page.RECIPES));
                cell("Done",2,3,196,this::onClose);
            }
            case CHECK -> {
                for(int i=0;i<chapters.size();i++)if(chapters.get(i).tests().contains(checks.get(index)))chapter=i;
                int col=0;
                for(var value:Result.values()){
                    cell(value==Result.Untested?"Untested":value.name(),col++,4,111,()->{
                        log.mark(index,value);
                        log.save();
                    });
                }
                editor("note."+log.key(index),"Notes or actual result",136,42);
                cell("Sections",0,5,196,()->show(Page.HOME));
                cell("List",1,5,196,()->show(Page.LIST));
                cell("Recipes",2,5,196,()->show(Page.RECIPES));
                cell("Previous",3,5,196,()->select(index-1)).active=index>0;
                cell("Next",4,5,196,()->select(index+1)).active=index<checks.size()-1;
            }
            case WORLD -> {
                editor("world","Seed, biome, difficulty, other mods and timing",62,116);
                button("All sections",0,196,w,()->show(Page.HOME));
            }
            case RECIPES -> {
                cell("Back",0,3,196,()->show(returnPage));
                cell("Previous",1,3,196,()->{recipe=Math.floorMod(recipe-1,recipes.size());});
                cell("Next",2,3,196,()->{recipe=(recipe+1)%recipes.size();});
            }
        }
    }
    @Override public void tick(){
        if(delay>0&&--delay==0)log.save();
    }
    @Override public void removed(){log.save();super.removed();}
    @Override public boolean isPauseScreen(){return true;}
    private void text(GuiGraphicsExtractor g,String s,int left,int top,int color){
        g.text(font,s,x+left,y+top,color,false);
    }
    private void wrap(GuiGraphicsExtractor g,String s,int top){
        g.textWithWordWrap(font,Component.literal(s),x,y+top,w,IVORY,false);
    }
    private void reference(GuiGraphicsExtractor g){
        var ref=recipes.get(recipe);
        text(g,"REFERENCE   /   "+(recipe+1)+" of "+recipes.size(),0,3,GOLD);
        text(g,ref.title,0,20,IVORY);
        if(ref.lines!=null){
            for(int i=0;i<ref.lines.length;i++)text(g,ref.lines[i],0,40+12*i,i==0?GOLD:IVORY);
            return;
        }
        for(int i=0;i<ref.cards.length;i++){
            var card=ref.cards[i];
            int left=x+i%2*(w+6)/2, top=y+37+i/2*77;
            g.text(font,card.name,left,top,GOLD,false);
            for(int r=0;r<card.rows.length;r++){
                var row=card.rows[r];
                int size=(w-6)/2/row.length;
                for(int c=0;c<row.length;c++){
                    int l=left+size*c,t=top+12+r*20;
                    g.fill(l,t,l+size-2,t+18,row[c].isEmpty()?0xff213332:0xff37504b);
                    var lines=font.split(Component.literal(row[c]),size-4);
                    for(int a=0;a<lines.size();a++)g.centeredText(font,lines.get(a),l+size/2-1,t+(lines.size()==1?5:1)+a*9,IVORY);
                }
            }
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(x-9,y-7,x+w+9,y+225,0xfa112322);
        g.outline(x-9,y-7,w+18,232,0xff92744f);
        switch(page){
            case HOME -> {
                text(g,"CRAFT THE AGES   /   SESSION "+log.session,0,3,GOLD);
                text(g,version,w-font.width(version),3,MUTED);
                text(g,log.summary(),0,18,IVORY);
                g.fill(x,y+32,x+w,y+35,0xff37504b);
                int start=0;
                for(var r:List.of(Result.Pass,Result.Fail,Result.Skip)){
                    int end=start+log.count(r);
                    g.fill(x+w*start/checks.size(),y+32,x+w*end/checks.size(),y+35,r==Result.Pass?GREEN:r==Result.Fail?RED:GOLD);
                    start=end;
                }
                text(g,log.message.isEmpty()?"Progress saves locally. Esc returns to the game.":log.message,0,166,log.error?RED:GREEN);
                text(g,"Reports in the profile folder / crafttheages-playtests",0,180,MUTED);
            }
            case LIST -> {
                var group=chapters.get(chapter);
                text(g,"SESSION "+log.session+"   /   "+group.title(),0,3,GOLD);
                wrap(g,group.tip(),22);
            }
            case WORLD -> {
                text(g,"SESSION "+log.session+"   /   World notes",0,3,GOLD);
                wrap(g,"These notes appear at the top of your report. Include only details you want to share.",22);
            }
            case CHECK -> {
                var test=checks.get(index);
                var result=log.result(index);
                text(g,chapters.get(chapter).title()+"   /   "+(index+1)+" of "+checks.size(),0,3,GOLD);
                text(g,result.name(),w-font.width(result.name()),3,result==Result.Fail?RED:result==Result.Pass?GREEN:MUTED);
                text(g,test.name(),0,20,IVORY);
                wrap(g,test.steps(),37);
                int unit=(w+4)/4;
                g.fill(x+result.ordinal()*unit,y+107,x+(result.ordinal()+1)*unit-4,y+110,result==Result.Fail?RED:result==Result.Pass?GREEN:GOLD);
            }
            case RECIPES -> reference(g);
        }
        if(page==Page.WORLD||page==Page.CHECK)
            text(g,log.error?log.message:"Auto-save   /   Esc to return to the game",0,183,log.error?RED:MUTED);
        super.extractRenderState(g,mx,my,partial);
    }
}
