package ages;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import static ages.PlaytestLog.*;

final class PlaytestScreen extends Screen {
    private enum Page { HOME, LIST, CHECK, WORLD, RECIPES, TRAVEL, PLAYER, AUTOMATED, DESIGN }
    private record Card(String name,String[][] rows){}
    private record Reference(String title,Card[] cards,String[] lines){}
    private static final int GOLD=0xffffcc75, IVORY=0xfff7f2df, MUTED=0xffb6d0c8, GREEN=0xff83e0ac, RED=0xffff9180;
    private static final List<Reference> recipes=readRecipes();
    private static final String buildLabel=version.replaceFirst("^.*-beta\\.", "Beta ").replace("-build.", " Build ");
    private final PlaytestLog log;
    private Page page=Page.HOME,returnPage=Page.HOME;
    private int index,chapter,recipe,delay,x,y,w,automaticPage;
    private boolean evaluating;
    private List<Integer> evaluations(){return indices(i->checks.get(i).evaluation()!=null);}
    private List<Integer> indices(java.util.function.IntPredicate filter){
        return java.util.stream.IntStream.range(0,checks.size()).filter(filter).boxed().toList();
    }
    private String instructions(){
        var t=checks.get(index);
        if(log.session==4&&!"Default".equals(terrainTour))
            return WORD.matcher(t.steps()).replaceAll(m->m.group(1)==null
                ?java.util.regex.Matcher.quoteReplacement(m.group()):"Travel > Locate");
        return evaluating?t.evaluation():t.steps();
    }

    private final List<Chapter> chapters;
    private final List<Check> checks;
    private final String terrainTour;
    PlaytestScreen(){this(towns?0:2);}
    private PlaytestScreen(int session){
        super(Component.literal("Craft the Ages playtest"));
        var server=minecraft.getSingleplayerServer();
        var remote=minecraft.getCurrentServer();
        boolean terrain=server!=null&&TerrainProfile.active(server.overworld().registryAccess());
        if(session==0)session=server!=null&&server.overworld().getChunkSource().getGenerator() instanceof
            net.minecraft.world.level.levelgen.FlatLevelSource?5:terrain?4:3;
        if(session==5)page=Page.DESIGN;
        terrainTour=terrain?TerrainProfile.tour(server):"";
        String world=server!=null?"local/"+server.getWorldPath(LevelResource.ROOT).normalize().getFileName()
            :remote!=null?"server/"+remote.ip:"other";
        log=new PlaytestLog(minecraft.gameDirectory.toPath(),world,session);
        chapters=log.chapters;
        checks=log.checks;
        index=log.last();
        if(session==3)page=Page.PLAYER;
        evaluating=log.get("resume").equals("yes")&&log.get("evaluation").equals("yes")
            &&checks.get(index).evaluation()!=null;
        int resume=resumeIndex();
        if(resume>=0){
            index=resume;
            if(log.get("resume").equals("yes"))page=Page.CHECK;
        }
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
        page=target==Page.HOME&&log.session==5?Page.DESIGN:target;
        if(target!=Page.CHECK&&target!=Page.RECIPES)evaluating=false;
        log.put("evaluation",evaluating?"yes":"no");
        log.put("resume",page==Page.CHECK||page==Page.RECIPES&&returnPage==Page.CHECK?"yes":"no");
        log.save();
        rebuildWidgets();
    }
    private void select(int next){
        index=next;
        log.put("last",Integer.toString(index));
        log.put("lastName",log.key(index));
        show(Page.CHECK);
    }
    private int scan(int start,int direction){
        for(int n=start;n>=0&&n<checks.size();n+=direction)
            if(log.visible(n)&&(!evaluating||checks.get(n).evaluation()!=null))return n;
        return -1;
    }
    private int resumeIndex(){
        if(log.session==4)for(int i=0;i<checks.size();i++)if(log.failed(i))return i;
        int next=scan(index,1);
        return next>=0?next:scan(0,1);
    }
    private void togglePassed(){
        log.put("showPassed",log.showPassed()?"no":"yes");
        show(page);
    }
    private void recordResult(Result value){
        log.mark(index,value);
        log.save();
        if(value==Result.Pass&&!log.showPassed()&&!log.error){
            int next=scan(index+1,1);
            if(next<0)show(evaluating?Page.PLAYER:Page.HOME);
            else select(next);
        }
    }
    private void find(Result target){
        for(int step=log.get("last").isEmpty()?0:1;step<=checks.size();step++){
            int next=(index+step)%checks.size();
            if(target==Result.Fail?log.failed(next):log.needsReview(next)){select(next);return;}
        }
    }
    // Only numeric destinations in bundled instructions become links. Notes and
    // other commands never enter the command handler.
    private static final String NUMBER="-?[0-9]+(?:\\.[0-9]+)?";
    private static final java.util.regex.Pattern WORD=java.util.regex.Pattern.compile(
        "(?:/tp @s )?("+NUMBER+" "+NUMBER+" "+NUMBER+"(?: "+NUMBER+" "+NUMBER+")?)(?=[.,;!?]?(?: |$))|\\S+");
    private record Run(String text,int x,int y){}
    private final java.util.List<Run> steps=new java.util.ArrayList<>();
    private String travelMessage="";
    private void setupSteps(String instructions){
        steps.clear();
        travelMessage="";
        var tokens=WORD.matcher(instructions);
        int left=0,top=37;
        boolean links=false;
        while(tokens.find()){
            String word=tokens.group(),destination=tokens.group(1);
            int size=font.width(word);
            if(left>0&&instructions.charAt(tokens.start()-1)==' ')left+=font.width(" ");
            if(left+size>w){left=0;top+=10;}
            if(destination==null)steps.add(new Run(word,left,top));
            else {
                links=true;
                var label=Component.literal(word).withStyle(net.minecraft.ChatFormatting.AQUA,net.minecraft.ChatFormatting.UNDERLINE);
                var link=addRenderableWidget(new PlainTextButton(x+left,y+top,size,10,label,b->travel(destination),font));
                link.setTooltip(Tooltip.create(Component.literal("Teleport on seed 777777. Use Spectator for elevated stops. Commands required.")));
            }
            left+=size;
        }
        if(!links)steps.clear();
    }
    private void travelDirectory(){
        travelMessage="";
        if(log.session==4){
            String[] sites={"market_town","wayside","outlaw_camp"};
            String[] names={"Locate town","Locate shelter","Locate camp"};
            for(int i=0;i<sites.length;i++){
                String id=sites[i];
                cell(names[i],i,3,133,()->{
                    var connection=minecraft.getConnection();
                    if(connection==null||connection.getCommands().getRoot().getChild("locate")==null){
                        travelMessage="Locate requires commands or server permission.";
                        return;
                    }
                    log.save();
                    if(!log.error){
                        connection.sendCommand("locate structure crafttheages:"+id);
                        onClose();
                    }
                });
            }
        }
        if(log.session==4&&"Medieval Realms".equals(terrainTour)){
            button("Highgate",0,40,(w-4)/2,()->travel("-792 130 -248 0 80"));
            button("Wayside",(w+4)/2,40,(w-4)/2,()->travel("344 150 40 0 80"));
            button("Woodland",(w+4)/2,62,(w-4)/2,()->travel("-850 65 -242 -84 -15"));
            button("Outlaw camp",0,62,(w-4)/2,()->travel("520 150 72 0 80"));
        }
        var destinations=new java.util.HashSet<String>();
        int row=0;
        for(var test:checks){
            if(log.session==4&&!"Default".equals(terrainTour))break;
            var tokens=WORD.matcher(test.steps());
            int stop=0;
            while(tokens.find()){
                String destination=tokens.group(1);
                if(destination==null||!destinations.add(destination))continue;
                String title=test.stops()!=null&&stop<test.stops().size()?test.stops().get(stop):test.name();
                stop++;
                int left=(row%2)*((w+4)/2);
                int top=40+(row/2)*22;
                var button=button(title,left,top,(w-4)/2,()->travel(destination));
                button.setTooltip(Tooltip.create(Component.literal("/tp @s "+destination)));
                row++;
            }
        }
        button("All sections",0,196,w,()->show(Page.HOME));
    }
    private void travel(String destination){
        var connection=minecraft.getConnection();
        if(connection==null||connection.getCommands().getRoot().getChild("tp")==null){
            travelMessage="Teleport requires commands or server permission.";
            return;
        }
        log.save();
        if(log.error)return;
        connection.sendCommand("tp @s "+destination);
        onClose();
    }
    private void editor(String key,String placeholder,int top,int height){
        var notes=addRenderableWidget(MultiLineEditBox.builder().setX(x).setY(y+top)
            .setPlaceholder(Component.literal(placeholder)).build(font,w,height,Component.literal(placeholder)));
        notes.setCharacterLimit(4096);
        notes.setValue(log.get(key));
        notes.setValueListener(value->{log.put(key,value);delay=12;});
    }
    private void betaButton(){
        button("Beta tests",w-176,-2,86,()->{chapter=chapters.size()-1;show(Page.LIST);});
    }
    private void buildingsButton(int left){
        button("Buildings",left,-2,72,()->minecraft.gui.setScreen(new BuildingChecklistScreen(this)))
            .setTooltip(Tooltip.create(Component.literal("Building design checklist and notes across worlds")));
    }
    private void playerPage(){
        betaButton();
        buildingsButton(w-252);
        var tasks=evaluations().stream().filter(log::visible).toList();
        button(log.showPassed()?"Hide passed":"Show passed",w-86,-2,86,this::togglePassed);
        for(int i=0;i<tasks.size();i++){
            int n=tasks.get(i);
            String tag=log.status(n);
            cell((tag.equals("Untested")?"":tag+"  ")+log.key(n),i%2,2,42+i/2*23,()->{
                evaluating=true;
                select(n);
            });
        }
        cell("All sections",0,3,162,()->show(Page.HOME));
        cell("Town design",1,3,162,()->minecraft.gui.setScreen(new PlaytestScreen(5)));
        cell("Automated results",2,3,162,()->{automaticPage=0;show(Page.AUTOMATED);});
        cell("Travel",0,5,196,()->show(Page.TRAVEL));
        cell("Terrain",1,5,196,()->minecraft.gui.setScreen(new PlaytestScreen(4)));
        cell("Save report",2,5,196,log::export);
        cell("Survival",3,5,196,()->minecraft.gui.setScreen(new PlaytestScreen(2)));
        cell("Done",4,5,196,this::onClose);
    }
    private void designPage(){
        buildingsButton(w-72);
        String[] labels={"Block hall","Hamlet","Village","Market","Borough","City","Aerial","Gateway","High street",
            "Courtyard","Bakery","Forge","Inn","Tavern","Game table","Homesteads"};
        String[] commands={"blocks","hamlet","village","market","borough","city","view","gate","street",
            "court","bakery","forge","inn","tavern","games","homes"};
        for(int i=0;i<labels.length;i++){
            String cmd="ages design "+commands[i];
            cell(labels[i],i%4,4,51+i/4*22,()->{
                if(minecraft.getConnection()==null)return;
                log.save();
                if(log.error)return;
                minecraft.getConnection().sendCommand(cmd);
                onClose();
            }).setTooltip(Tooltip.create(Component.literal("/"+cmd)));
        }
        cell("Time controls",0,4,141,()->TavernVolume.clock.accept(this));
        cell("Evening",1,4,141,()->setClock("13000"));
        cell("Daylight",2,4,141,()->setClock("6000"));
        cell("Town tests",3,4,141,()->minecraft.gui.setScreen(new PlaytestScreen(3)));
        if(TavernVolume.slider!=null){
            addRenderableWidget(TavernVolume.slider.create(x,y+165,w/2-2,18));
            addRenderableWidget(TavernVolume.ambience.create(x+w/2+2,y+165,w/2-2,18));
        }
        for(int i=2;i<=3;i++){
            int pub=i;
            cell("Tavern "+i,i-2,5,196,()->{
                if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages design tavern"+pub);
                onClose();
            });
        }
        cell("Checks",2,5,196,()->{chapter=0;show(Page.LIST);});
        cell("Save report",3,5,196,log::export);
        cell("Done",4,5,196,this::onClose);
    }
    private void setClock(String time){
        if(minecraft.getConnection()!=null)minecraft.getConnection().sendCommand("ages clock set "+time);
        onClose();
    }
    private List<Integer> automation(){
        return indices(i->checks.get(i).route()!=null).stream()
            .sorted(java.util.Comparator.comparingInt(i->log.automated(i)==Result.Fail?0:1)).toList();
    }
    private void automaticPage(){
        var rows=automation();
        for(int i=0;i<10&&automaticPage*10+i<rows.size();i++){
            int n=rows.get(automaticPage*10+i);
            var status=log.automated(n);
            String tag=status==Result.Untested?"Pending":status.name();
            cell(tag+"  "+log.key(n),i%2,2,48+i/2*27,()->select(n))
                .setTooltip(Tooltip.create(Component.literal("Test suite · "+checks.get(n).route()+" / "+tag)));
        }
        cell("Player view",0,3,196,()->show(Page.PLAYER));
        cell("Previous",1,3,196,()->{automaticPage--;rebuildWidgets();}).active=automaticPage>0;
        cell("Next",2,3,196,()->{automaticPage++;rebuildWidgets();}).active=(automaticPage+1)*10<rows.size();
    }
    @Override protected void init(){
        w=Math.min(394,width-24);
        x=(width-w)/2;
        y=(height-218)/2;
        switch(page){
            case DESIGN -> designPage();
            case PLAYER -> playerPage();
            case AUTOMATED -> automaticPage();
            case HOME -> {
                if(log.session==3)betaButton();
                if(log.session==4)buildingsButton(w-72);
                if(log.session==4)cell("Survival",2,3,112,()->minecraft.gui.setScreen(new PlaytestScreen(2)));
                if(log.session==3)button("Player view",w-84,-2,84,()->show(Page.PLAYER));
                for(int i=0;i<chapters.size()-(log.session==3?1:0);i++){
                    int n=i;
                    var group=chapters.get(i);
                    long count=group.tests().stream().filter(t->log.visible(checks.indexOf(t))).count();
                    int columns=log.session==4?3:2;
                    cell(group.title()+"  "+count,i%columns,columns,42+i/columns*23,()->{chapter=n;show(Page.LIST);}).active=count>0;
                }
                int tools=log.session!=4&&chapters.size()>7?4:3;
                if(log.session==4)cell("World notes",0,3,112,()->show(Page.WORLD));
                else if(tools==4)cell("World notes",3,4,138,()->show(Page.WORLD));
                else cell("World notes",1,2,111,()->show(Page.WORLD));
                int resume=resumeIndex();
                cell(resume<0?"All passed":"Resume #"+(resume+1),0,tools,138,()->select(resume)).active=resume>=0;
                cell("Next untested",1,tools,138,()->find(Result.Untested)).active=!indices(log::needsReview).isEmpty();
                button(log.showPassed()?"Hide passed":"Show passed",0,161,92,this::togglePassed);
                if(log.session==4)cell("Travel",1,3,112,()->show(Page.TRAVEL));
                else if(log.session==3)button("Travel",w-70,161,70,()->show(Page.TRAVEL));
                cell("Next failure",2,tools,138,()->find(Result.Fail)).active=!indices(log::failed).isEmpty();
                int cols=towns?4:3;
                cell("Recipes",0,cols,196,()->show(Page.RECIPES));
                cell("Save report",1,cols,196,log::export);
                if(towns)cell(log.session==3?"Survival":"Towns",2,cols,196,
                    ()->minecraft.gui.setScreen(new PlaytestScreen(log.session==3?2:3)));
                cell("Done",cols-1,cols,196,this::onClose);
            }
            case LIST -> {
                button(log.showPassed()?"Hide passed":"Show passed",w-88,-2,88,this::togglePassed);
                var tests=chapters.get(chapter).tests().stream().filter(t->log.visible(checks.indexOf(t))).toList();
                for(int i=0;i<tests.size();i++){
                    var test=tests.get(i);
                    int n=checks.indexOf(test);
                    var result=log.result(n);
                    String tag=result==Result.Untested&&!log.prior(n)&&!log.failed(n)&&test.route()==null?"":log.status(n)+"  ";
                    // A sixth row must end above the fixed footer at y=196.
                    int top=tests.size()>10?62+i/2*22:70+i/2*24;
                    cell(tag+(n+1)+". "+test.name(),i%2,2,top,()->select(n));
                }
                cell("All sections",0,3,196,()->show(Page.HOME));
                cell("Recipes",1,3,196,()->show(Page.RECIPES));
                cell("Done",2,3,196,this::onClose);
            }
            case CHECK -> {
                for(int i=0;i<chapters.size();i++)if(chapters.get(i).tests().contains(checks.get(index)))chapter=i;
                setupSteps(instructions());
                int col=0;
                for(var value:Result.values()){
                    cell(value.name(),col++,4,111,()->recordResult(value));
                }
                editor("note."+log.key(index),"Notes or actual result",136,42);
                cell("Sections",0,5,196,()->show(Page.HOME));
                cell(evaluating?"Player view":"List",1,5,196,()->show(evaluating?Page.PLAYER:Page.LIST));
                cell("Recipes",2,5,196,()->show(Page.RECIPES));
                int previous=scan(index-1,-1),next=scan(index+1,1);
                cell("Previous",3,5,196,()->select(previous)).active=previous>=0;
                cell("Next",4,5,196,()->select(next)).active=next>=0;
            }
            case TRAVEL -> travelDirectory();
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
    private void drawPlayer(GuiGraphicsExtractor g){
        int count=(int)evaluations().stream().filter(log::visible).count();
        text(g,w<340?"F7":"EVALUATE   /   "+count,0,3,GOLD);
        int failures=log.automaticCount(Result.Fail);
        String summary="Automated   "+log.automaticCount(Result.Pass)+" passed   "+failures+" failed   "+
            log.automaticCount(Result.Untested)+" pending";
        text(g,summary,0,21,failures>0?RED:log.automaticCount(Result.Untested)>0?GOLD:GREEN);
        if(count==0)wrap(g,"All player evaluations passed. Use Show passed to review them.",55);
        String hint="Add notes before Pass. Use Beta tests for multiplayer.";
        if(!indices(log::failed).isEmpty())hint="Open All sections and choose Next failure to review issues.";
        text(g,log.message.isEmpty()?hint:log.message,0,184,log.error?RED:MUTED);
    }
    private void drawAutomation(GuiGraphicsExtractor g){
        var rows=automation();
        text(g,"AUTOMATED   /   "+(automaticPage+1)+" of "+((rows.size()+9)/10),0,3,GOLD);
        text(g,version,w-font.width(version),3,MUTED);
        wrap(g,"Release checks in separate worlds. Select a test to inspect it or record your own result.",18);
        for(int i=0;i<10&&automaticPage*10+i<rows.size();i++){
            var status=log.automated(rows.get(automaticPage*10+i));
            int left=i%2*((w+4)/2),top=45+i/2*27;
            int color=status==Result.Pass?GREEN:status==Result.Fail?RED:GOLD;
            g.fill(x+left,y+top,x+left+(w-4)/2,y+top+3,color);
        }
        text(g,"Green · Passed       Red · Failed       Gold · Pending",0,182,MUTED);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        g.fill(x-9,y-7,x+w+9,y+225,0xfa112322);
        g.outline(x-9,y-7,w+18,232,0xff92744f);
        switch(page){
            case DESIGN -> {
                text(g,"TOWN DESIGN   /   "+buildLabel,0,3,GOLD);
                wrap(g,log.message.isEmpty()?"Buildings opens your checklist. Tour stops build permanent exhibits in Creative Superflat with commands.":log.message,20);
            }
            case PLAYER -> drawPlayer(g);
            case AUTOMATED -> drawAutomation(g);
            case HOME -> {
                text(g,log.session==4?"FIELD TESTS   /   "+buildLabel:log.session==3?"TOWN TESTS":"CRAFT THE AGES   /   SESSION "+log.session,0,3,GOLD);
                if(log.session!=3&&log.session!=4)text(g,version,w-font.width(version),3,MUTED);
                int earlier=log.priorCount();

                text(g,log.session==4?log.count(Result.Pass)+" passed   "+earlier+" prior   "+indices(log::failed).size()+" retest   "+indices(log::needsReview).size()+" left":
                    log.session==3?log.automaticCount(Result.Pass)+" automated   "+log.count(Result.Pass)+" personal   "+
                    indices(log::failed).size()+" failed   "+log.count(Result.Skip)+" skipped":log.summary(),0,18,IVORY);
                g.fill(x,y+32,x+w,y+35,0xff37504b);
                int start=0;
                for(var r:List.of(Result.Pass,Result.Fail,Result.Skip)){
                    int end=start+indices(i->r==Result.Fail?log.failed(i):!log.failed(i)&&(r==Result.Skip?log.result(i)==Result.Skip:
                        log.result(i)!=Result.Skip&&(log.passed(i)||log.automated(i)==Result.Pass))).size();
                    g.fill(x+w*start/checks.size(),y+32,x+w*end/checks.size(),y+35,r==Result.Pass?GREEN:r==Result.Fail?RED:GOLD);
                    start=end;
                }
                int hidden=checks.size()-indices(log::visible).size();
                text(g,(checks.size()-hidden)+" shown   /   "+hidden+" hidden",102,167,IVORY);
                String hint=earlier>0?"Prior passes are from an earlier world.":"Progress saves locally. Esc returns to the game.";
                text(g,log.message.isEmpty()?hint:log.message,0,183,log.error?RED:GREEN);
            }
            case LIST -> {
                var group=chapters.get(chapter);
                text(g,"SESSION "+log.session+"   /   "+group.title(),0,3,GOLD);
                wrap(g,group.tip(),22);
                if(group.tests().stream().noneMatch(t->log.visible(checks.indexOf(t))))
                    wrap(g,"All passed. Use Show passed to review this section.",70);
            }
            case TRAVEL -> {
                text(g,log.session==4?(terrainTour.isEmpty()?"Locate on this world":terrainTour+"   /   777777"):"TRAVEL   /   Seed 777777",0,3,GOLD);
                wrap(g,log.session==4?"Use Spectator and enable commands. Locate follows this world.":"Commands required. Use Spectator for elevated stops. Hover to see the coordinates.",18);
                if(!travelMessage.isEmpty()||log.error)text(g,log.error?log.message:travelMessage,0,181,RED);
            }
            case WORLD -> {
                text(g,"SESSION "+log.session+"   /   World notes",0,3,GOLD);
                wrap(g,"These notes appear at the top of your report. Include only details you want to share.",22);
            }
            case CHECK -> {
                var test=checks.get(index);
                var result=log.result(index);
                String heading=evaluating?"Player evaluation   /   "+(evaluations().indexOf(index)+1)+" of "+evaluations().size()
                    :chapters.get(chapter).title()+"   /   "+(index+1)+" of "+checks.size();
                text(g,heading,0,3,GOLD);
                String state=log.status(index);
                text(g,state,w-font.width(state),3,log.failed(index)?RED:log.passed(index)||log.automated(index)==Result.Pass?GREEN:MUTED);
                text(g,test.name(),0,20,IVORY);
                if(steps.isEmpty())wrap(g,instructions(),37);
                else for(var run:steps)text(g,run.text,run.x,run.y,IVORY);
                if(!travelMessage.isEmpty())text(g,travelMessage,0,94,RED);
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
