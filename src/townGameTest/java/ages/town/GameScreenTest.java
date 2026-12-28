package ages.town;

import java.util.*;
import net.minecraft.client.input.*;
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
            int w=Math.min(394,screen.width-16);
            screen.mouseClicked(new MouseButtonEvent((screen.width-w)/2+x,(screen.height-222)/2+y,new MouseButtonInfo(0,0)),false);
        });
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
            for(int i=0;i<6;i++){
                c.runOnClient(mc->mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table[0]),Direction.UP,table[0],false)));
                mode(c,"menu");c.waitTicks(5);
                if(i==0)c.takeScreenshot("game-picker");
                int width=c.computeOnClient(mc->Math.min(394,mc.gui.screen().width-16));
                click(c,32+(width-14)/2*(i%2),65+i/2*47);
                click(c,25,109);
                mode(c,"play");c.waitTicks(6);
                var view=c.computeOnClient(mc->mc.player.getAttached(Games.PANEL));
                String game=Games.keys.get(i);
                if(!game.equals(view.get(2)))throw new AssertionError("Wrong game "+view);
                c.takeScreenshot("playing-"+game);
                if(i<3)click(c,20,144);
                else{
                    int size=i==4?7:8;
                    int cell=Math.min(18,(width-137)/size);
                    String move=view.get(8).split(" ")[0];
                    for(int j=0;j<move.length();j+=2)
                        click(c,15+(move.charAt(j)-'a')*cell,46+('0'+size-move.charAt(j+1))*cell);
                }
                c.waitFor(mc->!mc.player.getAttached(Games.PANEL).getFirst().equals(view.getFirst()),120);
                var next=c.computeOnClient(mc->mc.player.getAttached(Games.PANEL));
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
