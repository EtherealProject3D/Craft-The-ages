package ages.town;

import ages.TestMouse;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Click all six games through a live connection, including board destinations. */
public final class GameScreenTest implements FabricClientGameTest {
    private void click(ClientGameTestContext c,int x,int y){
        c.waitTicks(4);
        c.runOnClient(mc->{
            var screen=mc.gui.screen();
            if(!(screen instanceof GameScreen))throw new AssertionError("Not at game table "+screen);
        });
        TestMouse.panel(c,394,16,222,x,y);
    }
    private void resize(ClientGameTestContext c,int width,int height){
        c.getInput().resizeWindow(width,height);
        c.runOnClient(mc->{mc.options.guiScale().set(3);mc.resizeGui();});
        c.waitFor(mc->mc.getWindow().getGuiScale()==3&&mc.getWindow().getScreenWidth()==width
            &&mc.getWindow().getScreenHeight()==height,60);
        System.out.println("TABLE mouse input at "+width+"x"+height+", GUI scale 3");
    }
    private void mode(ClientGameTestContext c,String mode){
        c.waitFor(mc->mc.gui.screen() instanceof GameScreen&&mc.player.getAttached(Games.PANEL).get(1).equals(mode),180);
    }
    @Override public void runTest(ClientGameTestContext c){
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var server=world.getServer();
            server.runCommand("gamemode creative @a");
            server.runCommand("time set 13000");
            BlockPos[] table=new BlockPos[1];
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                if(Design.visit(p,"games")!=1)throw new AssertionError("Game table visit");
                var t=Town.find(w,p.blockPosition());
                var l=t.plan.taverns.getFirst();
                table[0]=t.at(l,t.plan.board(l,3),1,3);
            });
            c.waitTicks(110);
            for(int i=0;i<Games.keys.size();i++){
                if(i==0){
                    resize(c,2560,1511);
                    c.getInput().lookAt(table[0]);
                    c.waitFor(mc->mc.hitResult instanceof BlockHitResult hit&&hit.getBlockPos().equals(table[0]),120);
                    c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                }else c.runOnClient(mc->mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table[0]),Direction.UP,table[0],false)));
                mode(c,"menu");c.waitTicks(5);
                if(i==0)c.takeScreenshot("game-picker");
                if(i==1)resize(c,1280,800);
                int width=c.computeOnClient(mc->Math.min(394,mc.gui.screen().width-16));
                int x=(i%2==0?32:84)+(width-14)/2*(i%2),y=65+i/2*47;
                click(c,x,y);
                if(i==0){
                    c.waitTicks(4);
                    c.takeScreenshot("game-stakes");
                    click(c,width/2,205); // Back to games
                    click(c,x,y);
                }
                click(c,25,109);
                mode(c,"play");c.waitTicks(6);
                var view=c.computeOnClient(mc->mc.player.getAttached(Games.PANEL));
                String game=Games.keys.get(i);
                if(!game.equals(view.get(2))||!"Practice".equals(view.get(5)))throw new AssertionError("Wrong game or stake "+view);
                c.takeScreenshot("playing-"+game);
                if(game.equals("cards")){
                    // Knock gives the house a final turn and always leads to a showdown.
                    click(c,20+4*((width-16)/6),144);
                }else if(i<3)click(c,20,144);
                else{
                    int size=i==4?7:8;
                    int cell=Math.min(18,(width-137)/size);
                    String move=view.get(8).split(" ")[0];
                    for(int j=0;j<move.length();j+=2)
                        click(c,15+(move.charAt(j)-'a')*cell,46+('0'+size-move.charAt(j+1))*cell);
                }
                c.waitFor(mc->!mc.player.getAttached(Games.PANEL).getFirst().equals(view.getFirst()),120);
                var next=c.computeOnClient(mc->mc.player.getAttached(Games.PANEL));
                if(game.equals("cards")&&(!next.get(1).equals("result")||!next.get(2).equals("Game over")))
                    throw new AssertionError("Expected a showdown after knocking "+next);
                if(next.get(1).equals("play")){
                    if(view.get(3).equals(next.get(3)))throw new AssertionError("Missed move in "+game);
                    click(c,width-50,205);click(c,width-50,205);
                }
                mode(c,"result");
                click(c,width-48,189);
                c.waitFor(mc->mc.gui.screen()==null,60);
                System.out.println("TABLE network menu, game, free stake, move and exit passed "+game);
            }
        }
    }
}
