package ages;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import static ages.PlaytestLog.Result.*;
import static ages.JournalTest.press;

final class ChecklistTest {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError("Checklist "+message);
    }
    static void filters(){
        try{
            Path root=Files.createTempDirectory("cta-checks");
            var tour=new PlaytestLog(root,"local/tour",4);
            tour.mark(0,Pass);
            tour.put("note."+tour.key(0),"Private note");
            tour.save();
            var survival=new PlaytestLog(root,"local/survival",4);
            survival.mark(survival.checks.size()-1,Fail);
            survival.save();
            var nextTour=new PlaytestLog(root,"local/second",4);
            check(!nextTour.visible(0)&&nextTour.failed(nextTour.checks.size()-1)
                &&nextTour.get("note."+tour.key(0)).isEmpty(),"terrain retest");
            var old=new PlaytestLog(root,"local/previous",3);
            for(int i=0;i<7;i++)old.mark(i,Pass);
            old.mark(7,Fail);
            old.mark(8,Skip);
            old.put("note."+old.key(1),"Retain this note");
            old.save();
            var same=new PlaytestLog(root,"local/previous",3);
            check(same.checks.stream().filter(t->t.evaluation()!=null).count()==9,"nine player evaluations");
            check(same.checks.stream().filter(t->t.route()!=null).count()==32,"32 assigned tests");
            if(same.automaticCount(Pass)>0){
                var baseline=new PlaytestLog(root,"local/reference",3);
                check(baseline.automaticCount(Pass)==32&&baseline.checks.size()==58,"all release suites passed");
                int i=baseline.checks.indexOf(baseline.checks.stream().filter(t->t.name().equals("First coins")).findFirst().orElseThrow());
                check(!baseline.visible(i)&&baseline.result(i)==Untested,"automatic results separate");
                baseline.mark(i,Fail);
                check(baseline.failed(i)&&baseline.visible(i),"personal failure takes priority");
                System.out.println("CHECKLIST release results verified");
            }
            check(!same.visible(2)&&same.visible(7)&&same.visible(8)&&same.count(Pass)==7,"existing results");
            same.export();
            try(var reports=Files.newDirectoryStream(root.resolve("crafttheages-playtests"),"*.txt")){
                String report=Files.readString(reports.iterator().next());
                check(report.contains("Retain this note")&&report.contains("[Pass] 2."),"complete export");
            }
            var fresh=new PlaytestLog(root,"local/fresh",3);
            check(fresh.priorCount()==7&&fresh.count(Pass)==0&&!fresh.visible(0)&&!fresh.prior(7)&&fresh.result(7)==Untested
                &&fresh.get("note."+old.key(1)).isEmpty(),"prior filter only");
            fresh.mark(0,Untested);
            fresh.save();
            var again=new PlaytestLog(root,"local/fresh",3);
            check(again.visible(0)&&again.priorCount()==6,"clear prior");
            check(new PlaytestLog(root,"local/fresh",2).priorCount()==0,"session isolation");
            check(new PlaytestLog(root,"server/test",3).priorCount()==0,"remote isolation");
            System.out.println("CHECKLIST old results, export, new world and isolation OK");
        }catch(java.io.IOException e){throw new AssertionError(e);}
    }
    private static List<Button> buttons(Screen screen){
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }
    private static boolean has(Screen screen,String name){
        return buttons(screen).stream().anyMatch(b->b.getMessage().getString().contains(name));
    }
    private static void clickLink(ClientGameTestContext c,String name,int count){
        c.runOnClient(mc->{
            var screen=mc.gui.screen();
            var links=buttons(screen).stream().filter(PlainTextButton.class::isInstance).toList();
            check(links.size()==count,"destination count for "+name+" got "+links.size());
            var link=links.stream().filter(b->b.getMessage().getString().contains(name)).findFirst().orElseThrow();
            boolean permitted=mc.getConnection().getCommands().getRoot().getChild("tp")!=null;
            boolean clicked=screen.mouseClicked(new MouseButtonEvent(link.getX()+3,link.getY()+4,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            check(clicked&&permitted,"click enabled");
        });
        c.waitTicks(30);
        c.runOnClient(mc->check(!(mc.gui.screen() instanceof PlaytestScreen),"close and travel "+mc.gui.screen()));
    }
    private static void open(ClientGameTestContext c){
        c.getInput().pressKey(InputConstants.KEY_F7);
        c.waitForScreen(PlaytestScreen.class);
        c.waitTicks(3);
    }
    private static void shot(ClientGameTestContext c,String name){
        c.waitTicks(3);
        c.takeScreenshot(TestScreenshotOptions.of(name));
    }
    static void run(ClientGameTestContext c,TestServerContext server){
        filters();
        c.waitTicks(12);
        open(c);
        if(c.computeOnClient(mc->has(mc.gui.screen(),"Sections"))){
            press(c,"Sections");
            press(c,"Player view");
        }
        press(c,"Beta tests");
        c.runOnClient(mc->check(has(mc.gui.screen(),"Land rush")&&has(mc.gui.screen(),"Balance"),"multiplayer checklist"));
        press(c,"All sections");
        press(c,"Player view");
        shot(c,"playerEvaluation");
        c.runOnClient(mc->{
            var screen=mc.gui.screen();
            check(has(screen,"Automated results")&&has(screen,"Trade routes")&&has(screen,"Bedtime"),"player tasks");
            check(!has(screen,"First coins")&&!has(screen,"Theft"),"hide automated");
        });
        press(c,"Automated results");
        shot(c,"automatedResults");
        press(c,"Next");
        press(c,"Previous");
        press(c,"Player view");
        press(c,"All sections");
        if(!showingAll(c))press(c,"Show passed");
        press(c,"Towns and wilderness");
        press(c,"City arrival");
        c.runOnClient(mc->mc.gui.screen().children().stream().filter(MultiLineEditBox.class::isInstance)
            .map(MultiLineEditBox.class::cast).findFirst().orElseThrow().setValue("Check both stops"));
        shot(c,"checklistLinks");
        clickLink(c,"-6787",2);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(p.blockPosition().equals(new net.minecraft.core.BlockPos(-6787,64,77)),"plain coordinates "+p.position());
        });
        open(c);
        c.runOnClient(mc->check(mc.gui.screen().children().stream().anyMatch(e->
            e instanceof MultiLineEditBox b&&b.getValue().equals("Check both stops")),"notes after travel"));
        press(c,"Pass");
        press(c,"List");
        press(c,"Smaller towns");
        press(c,"Fail");
        press(c,"List");
        press(c,"Upper floors");
        press(c,"Skip");
        press(c,"List");
        press(c,"Public spaces");
        press(c,"Untested");
        press(c,"List");
        press(c,"Hide passed");
        c.runOnClient(mc->{
            var screen=mc.gui.screen();
            check(!has(screen,"City arrival")&&has(screen,"Smaller towns")&&has(screen,"Upper floors"),"filtered list");
        });
        shot(c,"checklistFiltered");
        press(c,"Smaller towns");
        c.runOnClient(mc->check(buttons(mc.gui.screen()).stream().noneMatch(b->
            b.getMessage().getString().equals("Previous")&&b.active),"previous skips hidden"));
        press(c,"Next");
        press(c,"Next");
        clickLink(c,"-6845",1);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(p.blockPosition().equals(new net.minecraft.core.BlockPos(-6845,74,131))&&
                Math.abs(p.getYRot()-90)<1&&Math.abs(p.getXRot()-9)<1,"facing and coordinates "+p.position());
        });
        open(c);
        press(c,"Pass");
        press(c,"Sections");
        shot(c,"checklistHome");
        press(c,"Travel");
        shot(c,"checklistTravel");
        press(c,"East gate");
        c.waitTicks(30);
        server.runOnServer(s->check(s.overworld().players().getFirst().blockPosition().equals(
            new net.minecraft.core.BlockPos(-6787,64,77)),"travel to hidden check"));
        open(c);
        if(!showingAll(c))press(c,"Show passed");
        press(c,"Outlaw camp");
        clickLink(c,"-1399.5",1);
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(p.distanceToSqr(-1399.5,66,957.25)<0.05,"decimal coordinates "+p.position());
        });
        open(c);
        c.runOnClient(mc->check(has(mc.gui.screen(),"Player view"),"resume player evaluation"));
        press(c,"Next");
        press(c,"Player view");
        press(c,"Wildlife");
        press(c,"Untested");
        press(c,"Player view");
        press(c,"Hide passed");
        press(c,"Wildlife");
        press(c,"Pass");
        c.runOnClient(mc->check(has(mc.gui.screen(),"-1399.5"),"advance inside player list"));
        press(c,"Player view");
        c.runOnClient(mc->check(!has(mc.gui.screen(),"Wildlife"),"passed evaluation hidden"));
        press(c,"Save report");
        press(c,"Done");
        System.out.println("CHECKLIST passed link clicks, resume, filtering, notes, yaw, pitch and decimals");
    }
    private static boolean showingAll(ClientGameTestContext c){
        return c.computeOnClient(mc->has(mc.gui.screen(),"Hide passed"));
    }
}
