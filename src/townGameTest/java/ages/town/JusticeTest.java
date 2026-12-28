package ages.town;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static ages.town.Warrant.Crime.*;

// Use the production survey here, not the fixed-address legacy trade fixture.
public final class JusticeTest implements FabricClientGameTest {
    private static final BlockPos WEST=new BlockPos(-6856,66,72);
    private static void check(boolean ok,String title){
        if(!ok)throw new AssertionError("JUSTICE "+title);
    }
    private static Town town(ServerLevel w,BlockPos center){
        w.getChunkAt(center);
        var t=Town.find(w,center);
        check(t!=null&&t.plan.layout==Plan.CURRENT,"current survey "+center);
        return t;
    }
    private static void travel(ClientGameTestContext c,TestServerContext test,BlockPos pos){
        test.runCommand("gamemode spectator @a");
        test.runCommand("tp @a "+pos.getX()+" 110 "+pos.getZ());
        c.waitTicks(90);
        test.runOnServer(s->{
            var w=s.overworld();
            var t=town(w,pos);
            var p=w.players().getFirst();
            Law.move(w,p,Warrant.issue(p,t,THEFT).square(),false);
            p.setGameMode(GameType.SURVIVAL);
        });
    }
    private static void scene(ClientGameTestContext c,TestServerContext test,BlockPos center,boolean axe){
        test.runOnServer(s->{
            var w=s.overworld();
            var p=w.players().getFirst();
            var t=town(w,center);
            w.setAttached(Council.SCENES,true);
            check(t.plan.hasHeadsman()==axe,"platform type "+t.name);
            p.getInventory().setItem(6,new ItemStack(Items.EMERALD,4));
            Law.charge(p,t,MURDER);
            check(Law.arrest(p,Law.local(p,t))&&Law.held(p),"staged in "+t.name);
            check(p.getAttachedOrElse(Law.SCENE,0)==(axe?60:-60),"method "+t.name);
        });
        c.waitTicks(30);
        c.runOnClient(mc->check(mc.player.hasAttached(Law.SCENE),"synchronized public sentence"));
        c.waitTicks(55);
        test.runOnServer(s->{
            var w=s.overworld();
            var p=w.players().getFirst();
            check(!p.hasAttached(Law.SCENE)&&!Law.held(p)&&p.blockPosition().closerThan(w.getAttached(Law.START),8),"spawn");
            check(p.getInventory().getItem(6).getCount()==4&&Exile.history(p).isEmpty(),"capital exemption");
            System.out.println("JUSTICE "+(axe?"headsman":"gallows")+" release, inventory and strikes OK");
        });
    }
    private static Resident resident(ServerLevel w,Town t,Resident.Trade role,BlockPos at){
        var r=TownPreview.RESIDENT.create(w,EntitySpawnReason.EVENT);
        r.moveIn(role,11,at,at,at,at,at,null);
        return r;
    }
    private static void capture(ServerLevel w,ServerPlayer p,Town t,int n){
        var square=Warrant.issue(p,t,THEFT).square();
        var at=square.above(20);
        p.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
        var stranger=resident(w,t,Resident.Trade.BAKER,at.east(6));
        check(!Exile.recognizes(stranger,p,t),"unknown bystander");
        var visitor=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
        visitor.snapTo(at.east(),0,0);
        Exile.meet(visitor,p);
        check(!Exile.recognizes(visitor,p,t),"visitor");
        Exile.meet(stranger,p);
        check(Exile.recognizes(stranger,p,t),"acquaintance");
        p.setShiftKeyDown(true);
        check(!Exile.recognizes(stranger,p,t),"sneaking");
        p.setShiftKeyDown(false);
        w.addFreshEntity(stranger);
        Exile.observe(p);
        stranger.discard();
        var guard=resident(w,t,Resident.Trade.GUARD,at.east(8));
        check(Exile.pursuit(w,guard,p,t)&&Exile.history(p).get(t.id).returns()==n-1,"alert without capture");
        guard.snapTo(at.east(),0,0);
        check(Exile.pursuit(w,guard,p,t),"contact");
        check(!Exile.pursuit(w,guard,p,t),"no duplicate capture");
        var record=Exile.history(p).get(t.id);
        check(record.banned()&&record.returns()==n%3,"count "+n);
        check(Town.find(w,p.blockPosition())==null&&w.getBlockState(p.blockPosition().below()).isSolidRender(),"safe ground");
        double distance=Math.hypot(p.getX()-t.x,p.getZ()-t.z);
        check(n<3?distance<300:distance>=3000&&distance<=5000&&p.hasEffect(MobEffects.BLINDNESS),"distance "+distance);
        System.out.println("JUSTICE capture "+n+" at "+Math.round(distance)+" blocks OK");
    }
    @Override public void runTest(ClientGameTestContext c){
        TestWorldSave save;
        try(var world=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setGenerateStructures(true);
            settings.setSeed("777777");
        }).create()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,800);
            var test=world.getServer();
            test.runCommand("time set noon");
            var east=test.computeOnServer(s->{
                var w=s.overworld();
                var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,TownPreview.ID);
                var set=net.minecraft.core.HolderSet.direct(w.registryAccess().get(key).orElseThrow());
                for(int i=0;i<12;i++){
                    var hit=w.findNearestMapStructure(set,new BlockPos(5500+i*1100,80,0),96,false);
                    if(hit==null)continue;
                    var pos=new BlockPos((hit.getX()>>4)*16+8,80,(hit.getZ()>>4)*16+8);
                    var t=town(w,pos);
                    System.out.println("JUSTICE survey "+t.id+" "+t.name+" "+t.plan.size);
                    if(t.plan.hasHeadsman())return pos;
                }
                throw new AssertionError("Missing headsman's block");
            });
            travel(c,test,east);
            scene(c,test,east,true);
            travel(c,test,WEST);
            scene(c,test,WEST,false);
            travel(c,test,WEST);
            for(int i=1;i<=3;i++){
                test.runOnServer(s->{
                    var w=s.overworld();
                    var t=town(w,WEST);
                    var p=w.players().getFirst();
                    Law.charge(p,t,THEFT);
                    check(Law.arrest(p,Law.local(p,t)),"custody");
                });
                test.runCommand("time add 24000");
                c.waitTicks(25);
                int strikes=i;
                test.runOnServer(s->{
                    var w=s.overworld();
                    var p=w.players().getFirst();
                    var record=Exile.history(p).get(town(w,WEST).id);
                    check(record!=null&&record.strikes()==strikes&&record.returns()==0,"strike "+strikes);
                    check((Town.find(w,p.blockPosition())==null)==(strikes==3),"third sentence ejection");
                });
            }
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,800);
            c.waitTicks(40);
            world.getServer().runOnServer(s->{
                var w=s.overworld();
                var p=w.players().getFirst();
                var t=town(w,WEST);
                check(Exile.history(p).size()==1&&Exile.history(p).get(t.id).banned(),"persistent local ban");
                check(p.getAttached(Law.NOTICES).stream().anyMatch(line->line.contains("Banished")),"journal");
                for(int i=1;i<=3;i++)capture(w,p,t,i);
                System.out.println("JUSTICE three strikes, reload, recognition, arrest and exile OK");
            });
        }
    }
}
