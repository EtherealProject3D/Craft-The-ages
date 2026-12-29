package ages.town;

import ages.Decor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Exercise networked seat use, clock controls and saved shop lettering in a disposable flat world. */
public final class FurnitureTest implements FabricClientGameTest {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError("FURNITURE "+message);
    }
    private static void button(ClientGameTestContext c,String name){
        c.runOnClient(mc->mc.gui.screen().children().stream().filter(Button.class::isInstance)
            .map(Button.class::cast).filter(b->b.getMessage().getString().equals(name)).findFirst()
            .orElseThrow(()->new AssertionError("Missing button "+name)).onPress(new KeyEvent(InputConstants.KEY_RETURN,0,0)));
        c.waitTicks(4);
    }
    private static void clock(ClientGameTestContext c,TestServerContext test){
        long[] frozen=new long[2];
        test.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            p.setGameMode(GameType.SURVIVAL);
            check(Council.run(p,"clock speed 0")==0&&Council.run(p,"clock set 9000")==0,"Survival clock access");
            p.setGameMode(GameType.CREATIVE);
            for(String input:List.of("speed -1","speed 3","step 30","set 24000","set -10","step NaN"))
                check(Council.run(p,"clock "+input)==0,"invalid clock command "+input);
            check(Council.run(p,"clock speed 0")==1&&Council.run(p,"clock set 6000")==1,"freeze");
            long base=w.getOverworldClockTime();
            check(Math.floorMod(base,24000)==6000,"noon");
            for(int delta:new int[]{250,-250,1000,-1000}){
                base+=delta;
                check(Council.run(p,"clock step "+delta)==1&&w.getOverworldClockTime()==base,"step "+delta);
            }
            frozen[0]=base;frozen[1]=w.getGameTime();
        });
        c.waitTicks(18);
        test.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            check(w.getOverworldClockTime()==frozen[0]&&w.getGameTime()>frozen[1],"frozen daylight with server still ticking");
            var key=w.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
            check(Council.run(p,"clock speed 1")==1,"resume");
            float base=w.clockManager().getInstance(key).rate();
            check(base>0,"resumed rate");
            for(int speed:new int[]{2,5,10}){
                check(Council.run(p,"clock speed "+speed)==1,"speed "+speed);
                check(Math.abs(w.clockManager().getInstance(key).rate()-speed*base)<.001,"rate "+speed);
            }
        });
        c.waitTicks(12);
        test.runOnServer(s->check(s.overworld().getOverworldClockTime()>frozen[0],"accelerated time"));
        c.getInput().pressKey(InputConstants.KEY_F7);
        c.waitFor(mc->mc.gui.screen()!=null,120);
        button(c,"Time controls");
        c.waitForScreen(ClockScreen.class);
        button(c,"Freeze");button(c,"16:00");
        c.waitFor(mc->mc.level.getAttachedOrElse(DesignClock.SPEED,1)==0,120);
        c.takeScreenshot("clock-controls");
        test.runOnServer(s->check(Math.floorMod(s.overworld().getOverworldClockTime(),24000)==10000,"F7 opening preset"));
        button(c,"12:00");button(c,"Resume");button(c,"Return to town");
        c.waitFor(mc->mc.gui.screen()==null&&mc.level.getAttachedOrElse(DesignClock.SPEED,0)==1,120);
        System.out.println("FURNITURE creative permission, validation, freeze, four steps, all rates and F7 presets passed");
    }

    private static void seats(ClientGameTestContext c,TestServerContext test){
        var ids=List.of("bar_stool","street_bench","armchair");
        var center=new BlockPos(50,-60,0);
        test.runOnServer(s->{
            var w=s.overworld();
            for(int x=-5;x<=5;x++){
                for(int z=-5;z<=2;z++)w.setBlock(center.offset(x,-1,z),Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
                for(int y=0;y<4;y++)w.setBlock(center.offset(x,y,2),
                    (x%3==0?Blocks.DARK_OAK_LOG:Blocks.CALCITE).defaultBlockState(),2);
            }
            for(int x:new int[]{-4,4}){
                w.setBlock(center.offset(x,0,0),Decor.state("tree_planter",Direction.NORTH),2);
                w.setBlock(center.offset(x,2,1),Decor.state("heron_banner",Direction.NORTH),2);
            }
            for(int i=0;i<ids.size();i++)w.setBlock(center.offset(2*i-2,0,0),Decor.state(ids.get(i),Direction.NORTH),2);
        });
        for(int i=0;i<ids.size();i++){
            var pos=center.offset(2*i-2,0,0);
            String id=ids.get(i);
            boolean broken=id.equals("armchair");
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                p.setGameMode(id.equals("street_bench")?GameType.SURVIVAL:GameType.CREATIVE);
                p.teleportTo(w,pos.getX()+.5,pos.getY(),pos.getZ()-1.5,Set.of(),0,28,false);
            });
            c.waitFor(mc->mc.level.hasChunkAt(pos)&&Decor.id(mc.level.getBlockState(pos)).equals(id)
                &&mc.player.blockPosition().equals(pos.north(2)),240);
            c.waitTicks(5);
            c.runOnClient(mc->mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atBottomCenterOf(pos).add(0,.5,0),Direction.UP,pos,false)));
            c.waitFor(mc->mc.player.getVehicle() instanceof BenchSeat,120);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(p.getVehicle() instanceof BenchSeat seat&&seat.blockPosition().equals(pos),id+" server mount");
                var guest=SocialTest.guest(w);
                guest.setPos(Vec3.atBottomCenterOf(pos.east()));
                check(!Seat.sit(w,pos,guest,false)&&!guest.isPassenger(),id+" duplicate rider");
            });
            c.runOnClient(mc->{
                mc.player.setYRot(180);mc.player.setXRot(0);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });
            c.waitTicks(10);c.takeScreenshot("seated-"+id);
            c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                if(broken)w.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                else p.stopRiding();
            });
            c.waitFor(mc->!mc.player.isPassenger(),120);
            c.waitTicks(8);
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                check(!p.isPassenger()&&p.isAlive()&&!p.isInWall(),id+" safe dismount");
                check(w.getEntitiesOfClass(BenchSeat.class,new AABB(pos)).isEmpty(),id+" empty mount cleanup");
            });
        }
        System.out.println("FURNITURE three client seat interactions, occupied refusal, dismount and block removal passed");
    }

    // The two reported flicker cases. Keep the lighting fixed while the
    // camera crosses the planter inlays and the brass ends of the banner.
    private static void angles(ClientGameTestContext c,TestServerContext test){
        test.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            p.setGameMode(GameType.CREATIVE);
            check(Council.run(p,"clock set 6000")==1&&Council.run(p,"clock speed 0")==1,"noon light");
            for(int x=-3;x<=4;x++)for(int y=-60;y<-56;y++)
                w.setBlockAndUpdate(new BlockPos(x,y,9),(x==0?Blocks.DARK_OAK_LOG:Blocks.CALCITE).defaultBlockState());
            w.setBlockAndUpdate(new BlockPos(0,-59,8),Decor.state("heron_banner",Direction.NORTH));
            w.setBlockAndUpdate(new BlockPos(1,-60,8),Decor.state("tree_planter",Direction.NORTH));
        });
        for(int i=-1;i<=1;i++){
            int side=i;
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                p.teleportTo(w,1+side*.95,-60,6.85,Set.of(),side*28,12,false);
            });
            c.waitFor(mc->Decor.id(mc.level.getBlockState(new BlockPos(0,-59,8))).equals("heron_banner")
                &&Decor.id(mc.level.getBlockState(new BlockPos(1,-60,8))).equals("tree_planter"),120);
            c.waitTicks(20);
            c.takeScreenshot("fabric-and-foliage-"+(i+1));
        }
        test.runOnServer(s->check(Council.run(s.overworld().players().getFirst(),"clock speed 1")==1,"resume daylight"));
    }

    private record Label(BlockPos pos,String name,String detail){}
    private static List<Label> labels(TestServerContext test){
        var shops=new ArrayList<Label>();
        test.runOnServer(s->{
            var w=s.overworld();var p=w.players().getFirst();
            check(Council.run(p,"design tavern")==1,"city");
            var t=Town.find(w,p.blockPosition());
            check(t!=null&&t.plan.taverns.size()==3,"three taverns");
            for(var lot:t.plan.taverns){
                var expected=Establishments.name(t.plan,lot,Resident.Trade.TAVERN);
                var hours=t.at(lot,-1,2,-1);
                check(w.getBlockEntity(hours) instanceof Signboard board
                    &&board.first.equals("Tavern Hours")&&board.second.equals("16:00 - 02:00"),"posted hours "+hours);
                int found=0;
                for(int u=-lot.span();u<=lot.span();u++){
                    var pos=t.at(lot,u,4,-2);
                    if(!Decor.id(w.getBlockState(pos)).equals("guild_tavern"))continue;
                    var board=(Signboard)w.getBlockEntity(pos);
                    check(board!=null&&board.first.equals(expected)&&board.second.equals("Tavern"),"saved trade/name "+pos);
                    shops.add(new Label(pos,board.first,board.second));found++;
                }
                check(found==1,"one projecting sign for "+expected);
            }
            check(shops.stream().map(Label::name).distinct().count()==3,"unique tavern names");
        });
        return List.copyOf(shops);
    }
    private static void inspect(ClientGameTestContext c,TestServerContext test,List<Label> shops,boolean reload){
        for(int i=0;i<shops.size();i++){
            var item=shops.get(i);
            int index=i;
            test.runOnServer(s->{
                var w=s.overworld();var p=w.players().getFirst();
                var t=Town.find(w,item.pos);
                var lot=t.plan.taverns.get(index);
                var hours=t.at(lot,-1,2,-1);
                check(w.getBlockEntity(hours) instanceof Signboard plaque&&plaque.first.equals("Tavern Hours"),"hours "+hours);
                var eye=t.at(lot,-1,3,-3);
                double dx=item.pos.getX()-eye.getX(),dz=item.pos.getZ()-eye.getZ();
                p.getAbilities().flying=true;p.onUpdateAbilities();
                p.teleportTo(w,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),(float)Math.toDegrees(Math.atan2(-dx,dz)),0,false);
            });
            c.waitFor(mc->mc.level.hasChunkAt(item.pos)&&mc.level.getBlockEntity(item.pos) instanceof Signboard b
                &&b.first.equals(item.name)&&b.second.equals(item.detail),600);
            if(!reload){
                c.waitTicks(22);c.takeScreenshot("hanging-sign-"+(i+1));
            }
        }
    }
    @Override public void runTest(ClientGameTestContext c){
        TestWorldSave save;
        List<Label> shops;
        try(var world=DesignTest.create(c)){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            clock(c,test);
            c.getInput().pressKey(InputConstants.KEY_F1);
            seats(c,test);
            angles(c,test);
            shops=labels(test);
            inspect(c,test,shops,false);
            // Recreate a Build 1.1 plaque and check it reads correctly when the world reopens.
            test.runOnServer(s->{
                var w=s.overworld();
                var t=Town.find(w,shops.getFirst().pos);
                var hours=t.at(t.plan.taverns.getFirst(),-1,2,-1);
                ((Signboard)w.getBlockEntity(hours)).write("Publican","16:00 - 02:00");
            });
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            check(shops.equals(labels(test)),"names and positions after reload");
            inspect(c,test,shops,true);
            System.out.println("FURNITURE unique names and client/server sign reload passed "+shops);
        }
    }
}
