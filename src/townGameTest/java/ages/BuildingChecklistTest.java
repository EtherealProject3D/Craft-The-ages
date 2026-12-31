package ages;

import ages.town.DesignTest;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Run in a disposable test profile. FreshVisit is an optional copy of Tavern Workshop 01. */
public final class BuildingChecklistTest implements FabricClientGameTest {
    private static final String NOTE="B3 · Widen the bar";
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError("BUILDINGS "+message);
    }
    private static void workshop(ClientGameTestContext c,Path root,Path dir)throws IOException{
        var copy=c.computeOnClient(mc->mc.getLevelSource().getBaseDir().resolve("FreshVisit"));
        check(Files.isRegularFile(copy.resolve("level.dat")),"missing workshop test copy");
        var seed=PlaytestLog.buildings(root);
        String shared="Check the doors in every style";
        seed.put("note.Tavern",shared);
        var reviewed=Set.of("A4","B2","C1");
        for(String id:reviewed)seed.put("result.Tavern."+id,"Pass");
        seed.save();
        try(var world=new net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl(c,copy).open()){
            open(c);
            click(c,"Hospitality");
            click(c,"Tavern");
            c.takeScreenshot("workshop-variations");
            click(c,"Shared notes");
            check(editorText(c).equals(shared),"existing tavern notes");
            click(c,"List");
            click(c,"B3");
            check(editorText(c).isEmpty(),"plot inherited shared notes");
            click(c,"");
            c.getInput().typeChars(NOTE);
            String position=c.computeOnClient(mc->mc.player.blockPosition().toShortString());
            click(c,"Add XYZ");
            String note=NOTE+"\n"+position;
            check(editorText(c).strip().equals(note),"plot coordinates");
            click(c,"Previous");
            check(editorText(c).isEmpty(),"plot note leaked into B2");
            click(c,"Next");
            click(c,"Mark reviewed");
            c.getInput().pressKey(InputConstants.KEY_ESCAPE);
            c.waitFor(mc->mc.gui.screen()==null,100);
            open(c);
            click(c,"Resume");
            check(editorText(c).strip().equals(note),"resume plot after Escape");
            c.takeScreenshot("workshop-resume");
            click(c,"List");
            check(!PlaytestLog.buildings(root).passed(0),"partial grid completed Tavern");
            for(String row:List.of("A","B","C"))for(int i=1;i<=5;i++){
                String id=row+i;
                if(!reviewed.contains(id)&&!id.equals("B3"))click(c,id,true);
            }
            check(PlaytestLog.buildings(root).passed(0),"all 15 plots should complete Tavern");
            click(c,"B3",true);
            var log=PlaytestLog.buildings(root);
            check(!log.passed(0)&&log.get("note.Tavern.B3").strip().equals(note)
                &&log.get("note.Tavern").equals(shared),"untick reopens Tavern and retains both notes");
            click(c,"Groups");
            String report=export(c,dir);
            check(report.contains(shared)&&report.contains(note)&&report.contains("[ ] 1. Tavern"),
                "report includes shared and plot notes");
            for(String row:List.of("A","B","C"))for(int i=1;i<=5;i++){
                String id=row+i;
                check(report.contains((id.equals("B3")?"[ ] ":"[x] ")+id),"plot report "+id);
            }
            click(c,"Done");
            c.waitFor(mc->mc.gui.screen()==null,100);
            world.getServer().runOnServer(s->{
                var w=s.overworld();
                w.players().getFirst().teleportTo(w,-38.7,-60,5.2,Set.of(),-45,34,false);
            });
            c.waitTicks(35);
            c.takeScreenshot("a2-bar-corner");
        }
        System.out.println("BUILDINGS 15 tavern plots, shared notes, coordinates, Resume, completion and report passed");
    }
    private static void open(ClientGameTestContext c){
        c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,1200);
        c.waitTicks(8);
        c.getInput().pressKey(InputConstants.KEY_F7);
        c.waitForScreen(PlaytestScreen.class);
        c.waitTicks(3);
        if("1".equals(System.getenv("CTA_WORKSHOP_TEST")))c.takeScreenshot("workshop-menu");
        click(c,"Buildings");
        c.waitForScreen(BuildingChecklistScreen.class);
    }
    private static MultiLineEditBox editor(Screen s){
        return s.children().stream().filter(MultiLineEditBox.class::isInstance)
            .map(MultiLineEditBox.class::cast).findFirst().orElseThrow();
    }
    private static void click(ClientGameTestContext c,String label){
        click(c,label,false);
    }
    private static void click(ClientGameTestContext c,String label,boolean checkbox){
        var target=c.computeOnClient(mc->{
            var s=mc.gui.screen();
            var widgets=s.children().stream().filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast).filter(w->w.visible).toList();
            for(int i=0;i<widgets.size();i++){
                var a=widgets.get(i);
                check(a.getX()>=0&&a.getY()>=0&&a.getRight()<=s.width&&a.getBottom()<=s.height,
                    "off screen "+a.getMessage().getString());
                for(int j=0;j<i;j++){
                    var b=widgets.get(j);
                    check(a.getX()>=b.getRight()||a.getRight()<=b.getX()||
                        a.getY()>=b.getBottom()||a.getBottom()<=b.getY(),
                        "overlap "+a.getMessage().getString()+" / "+b.getMessage().getString());
                }
            }
            var w=label.isEmpty()?editor(s):widgets.stream().filter(b->b instanceof Button&&b.active
                &&b.getMessage().getString().contains(label)).findFirst()
                .orElseThrow(()->new AssertionError("Missing "+label+" on "+
                    widgets.stream().map(b->b.getMessage().getString()).toList()));
            var targetWidget=checkbox?widgets.stream().filter(b->b instanceof Button&&b.active
                &&b.getY()==w.getY()&&b.getRight()<=w.getX())
                .max(Comparator.comparingInt(AbstractWidget::getRight))
                .orElseThrow(()->new AssertionError("Missing checkbox for "+label)):w;
            return new int[]{s.height,targetWidget.getX()+targetWidget.getWidth()/2,
                targetWidget.getY()+targetWidget.getHeight()/2};
        });
        TestMouse.panel(c,Integer.MAX_VALUE,0,target[0],target[1],target[2]);
        c.waitTicks(4);
    }
    private static Set<Path> reports(Path dir)throws IOException{
        var files=new HashSet<Path>();
        try(var paths=Files.newDirectoryStream(dir,"buildings-*.txt")){paths.forEach(files::add);}
        return files;
    }
    private static String export(ClientGameTestContext c,Path dir)throws IOException{
        var before=reports(dir);
        click(c,"Save report");
        var after=reports(dir);
        after.removeAll(before);
        check(after.size()==1,"one new report");
        return Files.readString(after.iterator().next());
    }
    private static void review(ClientGameTestContext c,Path root,Path dir)throws IOException{
        var log=PlaytestLog.buildings(root);
        check(log.chapters.size()==10&&log.chapters.stream().limit(6).mapToInt(g->g.tests().size()).sum()==37
            &&log.checks.size()==63&&log.checks.stream().map(PlaytestLog.Check::name).distinct().count()==63,
            "building inventory");
        TestWorldSave save;
        try(var world=DesignTest.create(c)){
            open(c);
            c.takeScreenshot("building-groups");
            click(c,"Hospitality");
            click(c,"Tavern");
            click(c,"B3");
            click(c,"");
            c.getInput().typeChars(NOTE);
            c.waitTicks(16);
            check(editorText(c).equals(NOTE),"typed note");
            click(c,"Mark reviewed");
            c.takeScreenshot("building-note");
            click(c,"Next");
            check(editorText(c).isEmpty(),"note leaked to B4");
            click(c,"Previous");
            check(editorText(c).equals(NOTE),"note lost on navigation");
            click(c,"Done");
            c.waitFor(mc->mc.gui.screen()==null,100);
            save=world.getWorldSave();
        }
        var saved=PlaytestLog.buildings(root);
        check(saved.get("result.Tavern.B3").equals("Pass")&&saved.get("note.Tavern.B3").equals(NOTE)
            &&!saved.passed(0)&&!saved.passed(1),"saved plot review");
        try(var world=save.open()){
            open(c);
            click(c,"Hospitality");
            c.takeScreenshot("building-list");
            click(c,"Tavern");
            click(c,"B3");
            check(editorText(c).equals(NOTE),"note after world reload");
            click(c,"Reopen");
            check(!PlaytestLog.buildings(root).get("result.Tavern.B3").equals("Pass")
                &&editorText(c).equals(NOTE),"reopen retains note");
            click(c,"Mark reviewed");
            click(c,"List");
            click(c,"Groups");
            click(c,"Beyond town");
            click(c,"Next");
            c.takeScreenshot("building-last-page");
            click(c,"Outlaw camp");
            click(c,"Mark reviewed");
            click(c,"List");
            click(c,"Groups");
            String text=export(c,dir);
            check(text.contains(NOTE)&&text.contains("[ ] 1. Tavern")&&text.contains("[x] B3")&&text.contains("[ ] 2. Inn")
                &&text.contains("[x] 63. Outlaw camp")&&PlaytestLog.buildings(root).passed(62),
                "export and last check");
            click(c,"Back");
            c.waitForScreen(PlaytestScreen.class);
            c.getInput().pressKey(InputConstants.KEY_ESCAPE);
            c.waitFor(mc->mc.gui.screen()==null,100);
        }
        System.out.println("BUILDINGS F7, 37 buildings, 26 sites, notes, marks, world reload, last page and report passed");
    }
    private static String editorText(ClientGameTestContext c){
        return c.computeOnClient(mc->editor(mc.gui.screen()).getValue());
    }
    /** Focused route for an already open town, without rebuilding the workshop. */
    public static void activities(ClientGameTestContext c){
        isolated(c,BuildingChecklistTest::reviewActivities);
    }
    private static void reviewActivities(ClientGameTestContext c,Path root,Path dir)throws IOException{
        var seed=PlaytestLog.buildings(root);
        check(seed.checks.size()==63&&seed.checks.stream().skip(37).noneMatch(item->item.activity()!=null),
            "keep the 26 other sites separate");
        c.runOnClient(mc->{
            check(mc.font.width("[x] "+PlaytestLog.ACTIVITIES)<=213,"activity tab fits smallest GUI");
            for(var item:seed.checks.subList(0,37)){
                check(item.activity()!=null&&!item.activity().isBlank(),"missing prompt for "+item.name());
                check(mc.font.split(Component.literal(item.activity()),296).size()<=3,"prompt too tall for "+item.name());
            }
        });
        seed.put("result.Tavern.B3","Pass");
        seed.put("note.Tavern.B3",NOTE);
        seed.put("note.Tavern.B4","B4 game tables");
        seed.put("lastName","Tavern");
        seed.put("lastPlot","B3");
        seed.save();
        open(c);
        click(c,"Resume");
        check(editorText(c).equals(NOTE),"old plot note");
        click(c,PlaytestLog.ACTIVITIES);
        check(editorText(c).isEmpty(),"old layout note leaked into activities");
        String observation="Watch the tray at the wash basin";
        click(c,"");
        c.getInput().typeChars(observation);
        click(c,"Mark reviewed");
        c.takeScreenshot("workplace-activities");
        click(c,"Layout");
        check(editorText(c).equals(NOTE),"layout tab retains plot");
        click(c,"Next");
        click(c,PlaytestLog.ACTIVITIES);
        check(editorText(c).equals(observation),"shared activity across plots");
        click(c,"Done");
        open(c);
        click(c,"Resume");
        check(editorText(c).equals(observation),"activity resume");
        click(c,"Layout");
        check(editorText(c).equals("B4 game tables"),"resume preserves previous layout tab");
        click(c,PlaytestLog.ACTIVITIES);
        click(c,"Reopen");
        check(!PlaytestLog.buildings(root).activityReviewed(0)&&editorText(c).equals(observation),"reopen activity");
        click(c,"Mark reviewed");
        click(c,"Next");
        check(editorText(c).isEmpty(),"separate inn notes");
        click(c,"List");
        click(c,"Groups");
        click(c,PlaytestLog.ACTIVITIES+"   1 / 37");
        var log=PlaytestLog.buildings(root);
        check(log.last()==1&&log.activityReviewed(0)&&!log.activityReviewed(1)&&!log.passed(0)
            &&log.get("result.Tavern.B3").equals("Pass")&&log.get("note.Tavern.B3").equals(NOTE),
            "next unreviewed activity and preserved plot");
        click(c,"List");
        click(c,"Groups");
        String report=export(c,dir);
        check(report.contains("[x] "+PlaytestLog.ACTIVITIES+" · Tavern")&&report.contains(observation)
            &&report.contains("[ ] "+PlaytestLog.ACTIVITIES+" · Inn")&&report.contains(NOTE)
            &&report.lines().filter(line->line.contains(PlaytestLog.ACTIVITIES)).count()==37,"activity report");
        click(c,"Done");
        c.waitFor(mc->mc.gui.screen()==null,100);
        System.out.println("BUILDINGS workplace prompts, shared notes, separate progress, Resume and report passed");
    }
    @Override public void runTest(ClientGameTestContext c){
        if("1".equals(System.getenv("CTA_WORKSHOP_TEST")))isolated(c,BuildingChecklistTest::workshop);
        else isolated(c,BuildingChecklistTest::review);
    }
    private interface Review {void run(ClientGameTestContext c,Path root,Path dir)throws IOException;}
    private static void isolated(ClientGameTestContext c,Review test){
        Path root=c.computeOnClient(mc->mc.gameDirectory.toPath());
        Path dir=root.resolve("crafttheages-playtests"),file=dir.resolve("building-checklist.properties");
        try{
            Files.createDirectories(dir);
            Path backup=dir.resolve("before-test-"+UUID.randomUUID()+".properties");
            if(Files.exists(file))Files.move(file,backup);
            try{test.run(c,root,dir);}
            finally{
                if(Files.exists(backup))Files.move(backup,file,StandardCopyOption.REPLACE_EXISTING);
                else Files.deleteIfExists(file);
            }
        }catch(IOException e){throw new AssertionError(e);}
    }
}
