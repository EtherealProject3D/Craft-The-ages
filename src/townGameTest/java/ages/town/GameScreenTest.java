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
            BlockPos[] table=new BlockPos[2];
            server.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                if(Design.visit(p,"games")!=1)throw new AssertionError("Game table visit");
                var t=Town.find(w,p.blockPosition());
                var l=t.plan.taverns.getFirst();
                table[0]=t.at(l,t.plan.board(l,3),1,3);
                table[1]=t.at(l,-2,1,3);
            });
            c.waitTicks(110);
            for(int i=0;i<Games.keys.size();i++){
                if(i==0){
                    resize(c,2560,1511);
                    c.getInput().lookAt(table[0]);
                    c.waitFor(mc->mc.hitResult instanceof BlockHitResult hit&&hit.getBlockPos().equals(table[0]),120);
                    c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                    mode(c,"result");c.waitTicks(4);
                    c.takeScreenshot("need-chair");
                    c.getInput().pressKey(InputConstants.KEY_ESCAPE);
                    c.waitFor(mc->mc.gui.screen()==null,50);
                    c.getInput().lookAt(table[1]);
                    c.waitFor(mc->mc.hitResult instanceof BlockHitResult hit&&hit.getBlockPos().equals(table[1]),120);
                    c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                    c.waitFor(mc->Seat.mount(mc.player.getVehicle()),100);c.waitTicks(6);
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
                    if(i==5){
                        c.getInput().pressKey(InputConstants.KEY_ESCAPE);c.waitTicks(6);
                        mode(c,"play");c.takeScreenshot("confirm-resign");
                        click(c,60,205);mode(c,"play");
                        click(c,width-14,10);mode(c,"play");
                        click(c,60,205);mode(c,"play");
                    }
                    click(c,width-50,205);click(c,width-50,205);
                }
                mode(c,"result");
                click(c,width-48,189);
                c.waitFor(mc->mc.gui.screen()==null,60);
                System.out.println("TABLE network menu, game, free stake, move and exit passed "+game);
            }
            patron(c,server);
        }
    }

    // Choose a real NPC and drive its usual RNG down both reply paths.
    private static void reply(Resident npc,boolean decline){
        var random=npc.getRandom();
        for(long seed=0;seed<100000;seed++){
            random.setSeed(seed);
            if((random.nextInt(4)==0)==decline){random.setSeed(seed);return;}
        }
        throw new AssertionError("Could not seed patron reply");
    }
    private void patron(ClientGameTestContext c,net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server){
        server.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            var table=GameTable.at(p,null);
            var npc=TownPreview.RESIDENT.create(w,net.minecraft.world.entity.EntitySpawnReason.EVENT);
            npc.uniform(Resident.Trade.BAKER);
            npc.setCustomName(net.minecraft.network.chat.Component.literal("Wren · Patron"));
            npc.snapTo(Vec3.atBottomCenterOf(table.town().at(table.lot(),-2,1,2)),0,0);
            if(!w.addFreshEntity(npc))throw new AssertionError("Missing patron");
            var command="games invite chess 0 "+table.pos().asLong();
            var guest=command+" "+npc.getStringUUID();
            reply(npc,true);
            if(Council.run(p,guest)!=1||!p.getAttached(Games.PANEL).get(2).equals("Invitation declined"))
                throw new AssertionError("Patron didn't decline");
            if(Council.run(p,command)!=1||p.getAttached(Games.PANEL).contains(npc.getStringUUID())
                    ||Council.run(p,guest)!=0||!Games.coolingDown(npc,w.getGameTime()+1199)
                    ||Games.coolingDown(npc,w.getGameTime()+1200))throw new AssertionError("Patron cooldown bypass");
            npc.discard();
            var walker=TownPreview.RESIDENT.create(w,net.minecraft.world.entity.EntitySpawnReason.EVENT);
            walker.uniform(Resident.Trade.BAKER);
            walker.setCustomName(net.minecraft.network.chat.Component.literal("Marlowe · Patron"));
            walker.snapTo(Vec3.atBottomCenterOf(table.town().at(table.lot(),-2,1,2)),0,0);
            if(!w.addFreshEntity(walker)||Council.run(p,command)!=1||!p.getAttached(Games.PANEL).contains(walker.getStringUUID()))
                throw new AssertionError("Missing invitee");
        });
        mode(c,"roster");c.waitTicks(6);c.takeScreenshot("invite-list");
        server.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            var table=GameTable.at(p,null);
            var walker=w.getEntitiesOfClass(Resident.class,new AABB(table.pos()).inflate(6),
                r->r.getName().getString().equals("Marlowe · Patron")).getFirst();
            reply(walker,false);
            if(Council.run(p,"games invite chess 0 "+table.pos().asLong()+" "+walker.getStringUUID())!=1
                    ||!Games.playing(walker))throw new AssertionError("Invite failed");
        });
        c.waitFor(mc->mc.player.getAttached(Games.PANEL).get(1).equals("play"),420);
        server.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();var table=GameTable.at(p,null);
            var walker=w.getEntitiesOfClass(Resident.class,new AABB(table.pos()).inflate(6),
                r->r.getName().getString().equals("Marlowe · Patron")).getFirst();
            if(!table.ready(w,walker,table.other()))throw new AssertionError("NPC not in opposite chair");
            p.stopRiding();Games.heartbeat(s);
            if(Games.playing(p)||Games.playing(walker)||walker.isPassenger()||
                    !p.getAttached(Games.PANEL).get(2).contains("Resigned"))throw new AssertionError("Departure");
            walker.discard();
            System.out.println("TABLE NPC roster, rejection, cooldown, walk, seat and departure passed");
        });
    }
}
