package ages.town;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static ages.town.Resident.Trade.*;

public final class SocialTest implements FabricClientGameTest {
    private static final BlockPos CENTER=new BlockPos(5512,80,456);
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("SOCIAL "+what);
    }
    private static List<Resident> locals(ServerLevel w){
        var found=new ArrayList<Resident>();
        for(var entity:w.getAllEntities())if(entity instanceof Resident r&&r.getType()==TownPreview.RESIDENT
            &&r.isAlive()&&r.hometown()!=null&&r.hometown().closerThan(CENTER,105))found.add(r);
        return found;
    }
    static Resident baker(ServerLevel w){
        return locals(w).stream().filter(r->r.trade()==BAKER).findFirst().orElseThrow();
    }
    static void click(ServerPlayer p,int slot){
        var menu=p.containerMenu;
        check(menu instanceof TradeMenu&&menu.stillValid(p),"closed menu "+slot);
        menu.clicked(slot,0,ContainerInput.PICKUP,p);
    }
    private static String reply(ServerPlayer p){
        return p.containerMenu.getSlot(1).getItem().get(DataComponents.LORE).lines().get(2).getString();
    }
    private static void approach(ServerPlayer p,Resident r){
        if(p.connection==null)p.setPos(r.getX(),r.getY(),r.getZ());
        else p.teleportTo(r.getX(),r.getY(),r.getZ());
        r.interact(p,InteractionHand.MAIN_HAND,r.position());
        click(p,3);
        check(p.containerMenu.getSlot(1).getItem().is(Items.WRITABLE_BOOK),"conversation");
    }
    static ServerPlayer guest(ServerLevel w){
        return new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Visitor"),
            ClientInformation.createDefault()){
            @Override public OptionalInt openMenu(MenuProvider provider){
                containerMenu=provider.createMenu(42,getInventory(),this);
                return OptionalInt.of(42);
            }
            @Override public void sendOverlayMessage(Component text){}
            @Override public void sendSystemMessage(Component text){}
        };
    }
    private UUID identity;
    private SocialLife.Temper disposition;
    private String household;
    private void conversations(ServerLevel w){
        var r=baker(w);
        var p=w.players().getFirst();
        var t=Town.find(w,CENTER);
        check(t!=null&&t.plan.layout>=14&&r.serving(),"current working town");
        identity=r.getUUID();
        disposition=r.temper();
        household=r.family(t);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        approach(p,r);
        var answers=new HashSet<String>();
        for(int i=10;i<=14;i++){
            click(p,i);
            check(answers.add(reply(p)),"distinct answer "+i);
        }
        click(p,47);
        click(p,3);
        check(Bonds.read(r,p,t).score()==1,"repeat greeting");
        click(p,47);
        click(p,2);
        int buy=-1;
        for(int i=10;i<=34;i++){
            var item=p.containerMenu.getSlot(i).getItem();
            if(item.is(Items.BREAD)&&item.getHoverName().getString().startsWith("Buy"))buy=i;
        }
        check(buy>=0,"bread quote");
        click(p,buy);
        check(Bonds.read(r,p,t).score()==1,"failed payment");
        p.getInventory().setItem(1,new ItemStack(Purse.GOLD,6));
        click(p,buy);
        click(p,buy);
        check(Bonds.read(r,p,t).score()==2,"one deal per day");
        var second=guest(w);
        approach(second,r);
        check(Bonds.read(r,second,t).score()==1&&Bonds.read(r,p,t).score()==2,"independent opinions");
        check(second.getAttached(Bonds.notes).getFirst().contains("(1)")&&p.getAttached(Bonds.notes).getFirst().contains("(2)"),"private journals");
        check(locals(w).stream().anyMatch(other->other.temper()!=disposition),"varied dispositions");
        check(locals(w).stream().filter(other->other!=r).allMatch(other->Bonds.read(other,p,t).score()==0),"no town-wide bond");
        click(p,3);
        click(p,11);
        System.out.println("SOCIAL conversations, six topics, repeat guard, purchase, failed payment and second player OK");
    }
    private void witness(ServerLevel w){
        var r=baker(w);
        var p=w.players().getFirst();
        var t=Town.find(w,CENTER);
        check(identity.equals(r.getUUID())&&r.temper()==disposition&&r.family(t).equals(household),"resident identity and personality");
        check(Bonds.read(r,p,t).score()==2,"reload bond");
        check(p.getAttached(Bonds.notes).getFirst().contains("(2)"),"reload journal");
        var other=locals(w).stream().filter(a->a.distanceToSqr(r)>16*16).findFirst().orElseThrow();
        approach(p,r);
        click(p,47);
        click(p,2);
        click(p,43);
        click(p,43);
        check(Law.local(p,t)!=null,"theft warrant");
        var memory=Bonds.read(r,p,t);
        check(memory.score()<0&&memory.incident().equals("Petty theft"),"shopkeeper saw theft "+memory);
        check(Bonds.read(other,p,t).incident().isEmpty(),"distant bystander");
        p.closeContainer();
        Council.run(p,"fine");
        check(Law.local(p,t)==null&&Bonds.read(r,p,t).score()<0,"fine preserves memory");
        TradeMenu.talk(p,t,r);
        click(p,14);
        check(reply(p).contains("Petty theft"),"crime recalled");
        click(p,15);
        check(Bonds.read(r,p,t).score()==memory.score(),"cannot apologize immediately");
        p.closeContainer();
        System.out.println("SOCIAL saved identity, bond, eyewitness, fine and grudge OK");
    }
    private static Object route(Resident r){
        try{
            var field=Resident.class.getDeclaredField("turns");
            field.setAccessible(true);
            return field.get(r);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private static void outing(TestServerContext test,ClientGameTestContext c){
        test.runCommand("gamemode spectator @a");
        test.runCommand("tp @a 5512 98 456");
        test.runCommand("time set 11550");
        boolean[] visiting={false};
        for(int i=0;i<15&&!visiting[0];i++){
            c.waitTicks(30);
            test.runOnServer(s->visiting[0]=locals(s.overworld()).stream().filter(r->r.life.visiting()).count()>=2);
        }
        test.runOnServer(s->{
            var all=locals(s.overworld());
            long friends=all.stream().filter(r->!r.life.friend().isEmpty()).count();
            System.out.println("SOCIAL friends "+friends+" of "+all.size());
            if(!visiting[0])for(var r:all)System.out.println("SOCIAL visit "+r.trade()+" now "+r.blockPosition()+" door "+r.street()+" work "+r.workplace()+" "+r.schedule(s.overworld()));
            check(friends>=2,"no social contacts");
            long visitors=all.stream().filter(r->r.life.visiting()).count();
            check(visitors>=2,"no visits at the door");
            System.out.println("SOCIAL doorstep visits OK "+visitors);
        });
        int[] supper={0};
        test.runOnServer(s->{
            var w=s.overworld();
            var all=locals(w);
            var t=Town.find(w,CENTER);
            // Prefer an actual commuter household where terrain permits it.
            var lodging=Architecture.lodging(t.plan);
            for(var host:lodging.values()){
                var family=all.stream().filter(r->r.hometown().equals(t.at(host,-2,1,host.depth()-3))
                    ||r.hometown().equals(t.at(host,-1,5,4))).toList();
                if(family.size()<2)continue;
                supper[0]=family.getFirst().schedule(w).supper();
                check(family.getLast().schedule(w).supper()==supper[0],"commuter timetable");
                return;
            }
            check(!t.plan.taverns.isEmpty(),"no shared home");
            var l=t.plan.taverns.stream().filter(venue->venue.span()==6||t.plan.layout<16)
                .findFirst().orElseThrow(()->new AssertionError("No shared household in fixture"));
            var crew=all.stream().filter(r->r.hometown().equals(t.at(l,1-l.span(),5,3))
                ||r.hometown().equals(t.at(l,-2,5,3))).toList();
            check(crew.size()==2,"no shared home");
            supper[0]=crew.getFirst().schedule(w).supper();
            check(crew.getLast().schedule(w).supper()==supper[0]&&supper[0]>21000,"household timetable");
        });
        test.runCommand("time set "+(supper[0]-770));
        c.waitTicks(450);
        test.runOnServer(s->{
            var w=s.overworld();
            var t=Town.find(w,CENTER);
            for(var r:locals(w))if(r.trade()==TAVERN||r.trade()==MUSICIAN||!r.life.kin().isEmpty())
                System.out.println("SOCIAL family "+r.trade()+" "+r.family(t)+" "+r.life.kin()+" "+r.hometown()+" now "+r.blockPosition());
        });
        test.runCommand("time set "+(supper[0]+1));
        c.waitTicks(12);
        test.runOnServer(s->{
            var all=locals(s.overworld());
            long together=all.stream().filter(r->!r.life.kin().isEmpty()&&r.isUsingItem()).count();
            check(together>=2,"family supper "+together);
            System.out.println("SOCIAL family supper OK "+together);
        });
        test.runCommand("time set "+(supper[0]>21000?22600:21000));
        c.waitTicks(400);
        test.runOnServer(s->{
            for(var r:locals(s.overworld()))if(!r.life.kin().isEmpty())check(r.isSleeping(),"bed "+r.getName().getString());
            System.out.println("SOCIAL household beds OK");
        });
        test.runCommand("time set "+(supper[0]>21000?11100:6000));
        boolean[] arrived={false};
        for(int i=0;i<12&&!arrived[0];i++){
            c.waitTicks(50);
            int stage=i;
            test.runOnServer(s->{
                var family=locals(s.overworld()).stream().filter(r->!r.life.kin().isEmpty()).toList();
                arrived[0]=family.size()>=2&&family.stream().allMatch(Resident::serving);
                for(var r:family)if(stage%3==0||stage==11||arrived[0]){
                    var post=r.post();
                    var path=r.getNavigation().getPath();
                    System.out.println("SOCIAL return "+stage+" "+r.trade()+" at "+r.position()+" to "+r.workplace()
                        +" station "+post.get(3)+" "+s.overworld().getBlockState(post.get(3))+" serving "+r.serving()
                        +" sleep "+r.isSleeping()+" turns "+route(r)+" path "+(path==null?"none":path.getTarget()+" reachable "+path.canReach()));
                }
            });
        }
        test.runOnServer(s->{
            var w=s.overworld();
            var family=locals(w).stream().filter(r->!r.life.kin().isEmpty()).toList();
            check(family.size()>=2&&family.stream().allMatch(Resident::serving),"household back at work");
            System.out.println("SOCIAL household back at work OK");
        });
    }
    @Override public void runTest(ClientGameTestContext c){
        TestWorldSave save;
        try(var world=c.worldBuilder().adjustSettings(settings->{
            settings.setWorldType(settings.getNormalPresetList().stream().filter(t->
                t.preset()!=null&&t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            settings.setGenerateStructures(true);
            settings.setSeed("777777");
        }).create()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("time set noon");
            test.runCommand("gamemode spectator @a");
            test.runCommand("tp @a 5512 105 456");
            c.waitTicks(265);
            test.runOnServer(s->conversations(s.overworld()));
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(6);
            c.takeScreenshot("conversation");
            test.runOnServer(s->s.overworld().players().getFirst().closeContainer());
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            c.waitTicks(50);
            test.runOnServer(s->witness(s.overworld()));
            test.runCommand("time add 24000");
            c.waitTicks(25);
            test.runOnServer(s->{
                var w=s.overworld();
                var r=baker(w);
                var p=w.players().getFirst();
                var t=Town.find(w,CENTER);
                approach(p,r);
                click(p,15);
                check(Bonds.read(r,p,t).score()==0,"make amends");
                p.closeContainer();
                System.out.println("SOCIAL apology after dawn OK");
            });
            for(int i=1;i<=5;i++){
                int expected=i;
                test.runCommand("time add 24000");
                test.runOnServer(s->{
                    var w=s.overworld();
                    var p=w.players().getFirst();
                    var r=baker(w);
                    var t=Town.find(w,CENTER);
                    TradeMenu.talk(p,t,r);
                    click(p,10);
                    var memory=Bonds.read(r,p,t);
                    check(memory.score()==expected,"standing "+memory);
                    if(expected==3)check(memory.standing().equals("Friend"),"friendship");
                    if(expected==5)check(memory.standing().equals("Trusted friend")&&reply(p).contains("board still needs"),"trusted tip "+reply(p));
                    p.closeContainer();
                });
            }
            System.out.println("SOCIAL friendship, trust and board tip OK");
            outing(test,c);
        }
    }
}
