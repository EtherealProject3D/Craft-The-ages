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

/** Run in a disposable test profile. FreshVisit is an optional copy of Tavern Workshop 01. */
public final class BuildingChecklistTest implements FabricClientGameTest {
    private static final String NOTE="B3 · Widen the bar";
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError("BUILDINGS "+message);
    }
    private static void workshop(ClientGameTestContext c,Path root){
        var copy=c.computeOnClient(mc->mc.getLevelSource().getBaseDir().resolve("FreshVisit"));
        check(Files.isRegularFile(copy.resolve("level.dat")),"missing workshop test copy");
        try(var world=new net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl(c,copy).open()){
            open(c);
            click(c,"Hospitality");
            click(c,"[ ]");
            check(PlaytestLog.buildings(root).passed(0),"workshop checkbox");
            click(c,"Tavern");
            String position=c.computeOnClient(mc->mc.player.blockPosition().toShortString());
            click(c,"Add XYZ");
            check(editorText(c).strip().equals(position),"workshop coordinates");
            c.getInput().pressKey(InputConstants.KEY_ESCAPE);
            c.waitFor(mc->mc.gui.screen()==null,100);
            open(c);
            click(c,"Resume");
            check(editorText(c).strip().equals(position),"resume after Escape");
            c.takeScreenshot("workshop-resume");
            click(c,"List");
            click(c,"[x]");
            var log=PlaytestLog.buildings(root);
            check(!log.passed(0)&&log.get("note.Tavern").strip().equals(position),"untick retains coordinates");
            click(c,"Done");
        }
        System.out.println("BUILDINGS workshop, checkbox, Add XYZ, Escape and Resume passed");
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
            return new int[]{s.height,w.getX()+w.getWidth()/2,w.getY()+w.getHeight()/2};
        });
        TestMouse.panel(c,Integer.MAX_VALUE,0,target[0],target[1],target[2]);
        c.waitTicks(4);
    }
    private static Set<Path> reports(Path dir)throws IOException{
        var files=new HashSet<Path>();
        try(var paths=Files.newDirectoryStream(dir,"buildings-*.txt")){paths.forEach(files::add);}
        return files;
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
            click(c,"");
            c.getInput().typeChars(NOTE);
            c.waitTicks(16);
            check(editorText(c).equals(NOTE),"typed note");
            click(c,"Mark reviewed");
            c.takeScreenshot("building-note");
            click(c,"Next");
            check(editorText(c).isEmpty(),"note leaked to inn");
            click(c,"Previous");
            check(editorText(c).equals(NOTE),"note lost on navigation");
            click(c,"Done");
            c.waitFor(mc->mc.gui.screen()==null,100);
            save=world.getWorldSave();
        }
        var saved=PlaytestLog.buildings(root);
        check(saved.passed(0)&&saved.get("note.Tavern").equals(NOTE)&&!saved.passed(1),"saved review");
        try(var world=save.open()){
            open(c);
            click(c,"Hospitality");
            c.takeScreenshot("building-list");
            click(c,"Tavern");
            check(editorText(c).equals(NOTE),"note after world reload");
            click(c,"Reopen");
            check(!PlaytestLog.buildings(root).passed(0)&&editorText(c).equals(NOTE),"reopen retains note");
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
            var before=reports(dir);
            click(c,"Save report");
            var after=reports(dir);
            after.removeAll(before);
            check(after.size()==1,"one new report");
            String text=Files.readString(after.iterator().next());
            check(text.contains(NOTE)&&text.contains("[x] 1. Tavern")&&text.contains("[ ] 2. Inn")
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
    @Override public void runTest(ClientGameTestContext c){
        Path root=c.computeOnClient(mc->mc.gameDirectory.toPath());
        Path dir=root.resolve("crafttheages-playtests"),file=dir.resolve("building-checklist.properties");
        try{
            Files.createDirectories(dir);
            Path backup=dir.resolve("before-test-"+UUID.randomUUID()+".properties");
            if(Files.exists(file))Files.move(file,backup);
            try{
                if("1".equals(System.getenv("CTA_WORKSHOP_TEST")))workshop(c,root);
                else review(c,root,dir);
            }
            finally{
                if(Files.exists(backup))Files.move(backup,file,StandardCopyOption.REPLACE_EXISTING);
                else Files.deleteIfExists(file);
            }
        }catch(IOException e){throw new AssertionError(e);}
    }
}
