package ages.town;

import ages.Decor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

public final class DesignTest implements FabricClientGameTest {
    private static void check(boolean ok,String detail){if(!ok)throw new AssertionError("DESIGN "+detail);}
    private static void visit(TestServerContext test,String where){
        test.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            check(Council.run(p,"design "+where)==1,"visit "+where);
            System.out.println("DESIGN "+where+" "+p.blockPosition());
        });
    }
    private void capture(ClientGameTestContext c,TestServerContext test,String where){
        visit(test,where);c.waitTicks(36);c.takeScreenshot("design-"+where);
    }
    public static TestSingleplayerContext create(ClientGameTestContext c){
        c.runOnClient(mc->net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc,()->{}));
        c.waitTicks(25);
        c.waitFor(mc->mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen,1200);
        var dir=c.computeOnClient(mc->{
            var screen=(net.minecraft.client.gui.screens.worldselection.CreateWorldScreen)mc.gui.screen();
            var ui=screen.getUiState();
            ui.setWorldType(ui.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            ui.setSeed("777777");
            ui.setAllowCommands(true);
            ui.setGenerateStructures(false);
            return mc.getLevelSource().getBaseDir().resolve(ui.getTargetFolder());
        });
        c.clickScreenButton("selectWorld.create");
        c.waitTicks(20);
        c.waitFor(mc->mc.gui.screen() instanceof net.minecraft.client.gui.screens.ConfirmScreen
            ||mc.getSingleplayerServer()!=null,800);
        c.tryClickScreenButton("selectWorld.experimentalsettings.proceed");
        c.tryClickScreenButton("gui.proceed");
        net.fabricmc.fabric.impl.client.gametest.util.ClientGameTestImpl.waitForWorldLoad(c);
        return new net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl(c,
            new net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl(c,dir),
            c.computeOnClient(mc->mc.getSingleplayerServer()));
    }

    @Override public void runTest(ClientGameTestContext c){
        TestWorldSave save;
        try(var world=create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("gamemode creative @a");test.runCommand("time set 11000");
            c.getInput().pressKey(InputConstants.KEY_F7);c.waitTicks(6);c.takeScreenshot("design-menu");
            c.getInput().pressKey(InputConstants.KEY_ESCAPE);c.waitTicks(5);
            c.getInput().pressKey(InputConstants.KEY_F1);
            visit(test,"city");c.waitTicks(100);
            capture(c,test,"street");capture(c,test,"tavern");
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();var t=Town.find(w,p.blockPosition());
                check(t!=null&&t.plan.layout==Plan.CURRENT,"city missing");
                ArchitectureTest.check(w,t);
                check(w.getBlockState(new BlockPos(t.x+t.plan.wall(),w.getMinY(),t.z+15)).is(Blocks.BEDROCK),"base layer");
                DesignLifeTest.check(c,t,p);
                check(Taverns.music(p)>0,"music zone");
            });
            c.runOnClient(mc->{
                System.out.println("DESIGN audio playlist "+TavernMusic.size()+" active "+TavernMusic.playing());
                check(mc.player.getAttachedOrElse(Taverns.MUSIC,0)>0,"volume not synced");
            });
            test.runCommand("time set 12700");capture(c,test,"games");
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(Council.run(p,"games npc chess 0")==0,"standing host");
                var t=Town.find(w,p.blockPosition());var l=t.plan.taverns.getFirst();
                check(Seat.sit(w,t.at(l,-2,1,3),p,true),"host seat");
                var table=GameTable.at(p,null);
                check(table!=null,"host at board");
                int otherRow=t.plan.boards(l)[1];
                check(Council.run(p,"games npc chess 0 "+t.at(l,t.plan.board(l,otherRow),1,otherRow).asLong())==0,"wrong table");
                p.getInventory().clearContent();
                check(Council.run(p,"games npc chess 1")==0,"unfunded");
                p.getInventory().setItem(0,new ItemStack(Purse.NICKEL,6));
                var guest=SocialTest.guest(w);
                guest.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(s,
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),guest,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(guest.getGameProfile(),false));
                guest.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(t.at(l,-3,1,2)),0,0);
                w.addNewPlayer(guest);
                guest.getInventory().setItem(0,new ItemStack(Purse.NICKEL,2));
                var prompt="games invite chess 2 "+table.pos().asLong();
                var invite=prompt+" "+guest.getStringUUID();
                check(Council.run(p,prompt)==1&&p.getAttached(Games.PANEL).contains(guest.getStringUUID()),"roster");
                check(Council.run(p,invite)==1,"invite");
                var refused=Games.invitation(p,guest);
                check(refused!=null&&Council.run(guest,"games decline "+refused)==1&&new Purse(p).balance()==6,"decline");
                check(Council.run(p,invite)==1,"invite again");
                var key=Games.invitation(p,guest);
                check(key!=null&&Council.run(guest,"games join "+key)==0,"standing guest");
                check(Seat.sit(w,table.other().pos(),guest,true)&&guest.getAttached(Games.PANEL).get(7).equals("ready"),"opposite chair");
                check(Council.run(guest,"games join "+key)==1,"join");
                check(new Purse(p).balance()==4&&new Purse(guest).balance()==0,"escrow");
                check(Council.run(guest,"games move "+key+".0 e2e4")==0,"out of turn");
                check(Council.run(p,"games move "+key+".0 e2e4")==1,"pawn");
                check(Council.run(guest,"games resign "+key+".1")==1,"resign");
                check(Council.run(guest,"games join "+key)==0&&new Purse(p).balance()==8,"one payout");
                check(Council.run(p,"games invite chess 0 "+table.pos().asLong()+" "+guest.getStringUUID())==1,"rematch");
                var replay=Games.invitation(p,guest);
                check(replay!=null&&Council.run(guest,"games join "+replay)==1,"rematch after lost stake");
                check(Council.run(guest,"games resign "+replay+".0")==1,"finish rematch");
                guest.stopRiding();
                w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                System.out.println("DESIGN two inventories, consent, matched pot, out-of-turn and stale replay checks passed");
                check(Council.run(p,"games npc chess 1")==1&&new Purse(p).balance()==7,"stake");
                check(Council.run(p,"games move stale a2a3")==0,"stale action");
            });
            test.runCommand("time set 20020");c.waitTicks(20);
            test.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                check(new Purse(p).balance()==8&&Taverns.music(p)==0&&Council.run(p,"games npc chess 1")==0,"closing refunds");
                p.stopRiding();
                System.out.println("DESIGN table charge, stale move, refund, quiet hours passed");
            });
            // Close the result screen before the next visual stop.
            c.waitTicks(5);
            if(c.computeOnClient(mc->mc.gui.screen() instanceof GameScreen))
                c.getInput().pressKey(InputConstants.KEY_ESCAPE);
            c.waitTicks(5);
            c.waitFor(mc->mc.gui.screen()==null,100);
            test.runCommand("time set noon");
            for(String name:new String[]{"tavern2","tavern3","view","gate","homes","court","forge","inn","bakery","blocks"})capture(c,test,name);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                int y=p.blockPosition().getY()+1;
                for(int i=0;i<72;i++){
                    int col=i%12;
                    var pos=new BlockPos(384+(col-6)*3+(col<6?-1:2),y,-15+i/12*7);
                    check(Decor.id(w.getBlockState(pos)).equals(Decor.ids().get(i)),"gallery "+i);
                }
                int boards=0;
                for(int a=-24;a<=24;a++)for(int b=-24;b<=24;b++){
                    var q=new BlockPos(384+a,y+1,b);
                    if(w.getBlockEntity(q) instanceof Signboard sign){
                        check(!sign.first.isBlank()&&!sign.second.isBlank(),"empty hanging board at "+q);
                        boards++;
                    }
                }
                check(boards==35,"trade gallery "+boards);
                p.setGameMode(GameType.SURVIVAL);
                check(Design.visit(p,"city")==0,"survival tour");
                p.setGameMode(GameType.CREATIVE);
                var sample=new BlockPos(576,y,0);
                w.setBlock(sample,Blocks.DIAMOND_BLOCK.defaultBlockState(),2);
                check(Design.visit(p,"hamlet")==0&&w.getBlockState(sample).is(Blocks.DIAMOND_BLOCK),"occupied bay");
                w.setBlock(sample,Blocks.AIR.defaultBlockState(),2);
                System.out.println("DESIGN 72 pieces, survival and overwrite protection passed");
            });
            for(String settlement:new String[]{"hamlet","village","market","borough"}){
                visit(test,settlement);c.waitTicks(12);
                test.runOnServer(s->{
                    var w=s.overworld();
                    var t=Town.find(w,w.players().getFirst().blockPosition());
                    check(t!=null&&t.plan.size.name().equalsIgnoreCase(settlement),"settlement "+settlement);
                    ArchitectureTest.check(w,t);
                });
            }
            visit(test,"city");c.waitTicks(30);
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            visit(world.getServer(),"tavern");
            world.getServer().runOnServer(s->{
                var w=s.overworld();
                var t=Town.find(w,w.players().getFirst().blockPosition());
                check(t!=null&&t.plan.taverns.size()==3&&t.plan.layout==Plan.CURRENT,"reload");
                for(var lot:t.plan.taverns){
                    var q=t.at(lot,-lot.span(),4,-2);
                    check(w.getBlockEntity(q) instanceof Signboard board&&board.first.equals(
                        Establishments.name(t.plan,lot,Resident.Trade.TAVERN)),"reloaded sign "+q);
                }
                System.out.println("DESIGN flat exhibition reload passed");
            });
        }
    }
}
