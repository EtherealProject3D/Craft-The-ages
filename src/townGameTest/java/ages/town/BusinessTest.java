package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static ages.town.Resident.Trade.*;
import static ages.town.SocialTest.*;

public final class BusinessTest implements FabricClientGameTest {
    private static final BlockPos CENTER=new BlockPos(5512,80,456);
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("BUSINESS "+what);
    }
    private static Item flour(){return Market.goods.get("flour").item();}
    private static int balance(ServerPlayer p){return new Purse(p).balance();}
    private static int count(ServerPlayer p,Item i){return new Purse(p).count(i);}
    private static Enterprise account(ServerLevel w){
        var t=Town.find(w,CENTER);
        return new Enterprise(t,BAKER,Ledger.read(w,t));
    }
    private static void visit(ServerPlayer p,Resident r){
        if(p.connection==null)p.setPos(r.getX(),r.getY(),r.getZ());
        else p.teleportTo(r.getX(),r.getY(),r.getZ());
        r.interact(p,InteractionHand.MAIN_HAND,r.position());
        check(p.containerMenu instanceof TradeMenu&&p.containerMenu.getSlot(48).getItem().is(Items.LECTERN),"counter");
    }
    private static void open(ServerPlayer p,Resident r){
        visit(p,r);
        click(p,48);
        check(p.containerMenu.getSlot(1).getItem().is(Items.LECTERN),"employment");
    }
    private static void board(ServerLevel w){
        var t=Town.find(w,CENTER);
        var p=w.players().getFirst();
        p.setGameMode(GameType.SURVIVAL);
        var sign=new BlockPos(t.x-4,t.plan.base+2,t.z+4);
        p.teleportTo(sign.getX(),sign.getY(),sign.getZ()+1);
        TradeMenu.open(p,t,null,sign,-1);
        click(p,17);
        check(p.containerMenu.getSlot(1).getItem().is(Items.BELL),"employment board");
        var b=Ledger.read(w,t);
        for(var plan:Enterprise.RECIPES){
            var e=new Enterprise(t,plan.role(),b.copy(b.day()));
            for(var m:plan.inputs())e.book.counts().put(m.key(),m.units());
            e.book.counts().put(plan.product().key(),0);
            e.book.counts().put(plan.first().key(),0);
            plan.publicBatch(e.book);
            check(e.book.stock(plan.product().good())==0,"public shortage "+plan.role());
            e.book.counts().put(plan.first().key(),plan.first().units());
            plan.publicBatch(e.book);
            check(e.book.stock(plan.product().good())==plan.product().units(),"public product "+plan.role());
            for(var m:plan.inputs())check(e.book.stock(m.good())==0,"material usage "+m.key());
            check(e.make()!=null,"empty supplies");
            int i=0;
            for(var m:plan.inputs())e.put("raw"+i++,m.units());
            check(e.make()==null&&e.num("finished")==plan.product().units(),"private batch "+plan.role());
        }
        System.out.println("BUSINESS employment board and all 11 recipes OK");
    }
    private static void shift(ServerLevel w,int day){
        var p=w.players().getFirst();
        var r=baker(w);
        var e=account(w);
        String id=p.getStringUUID();
        if(day==1){
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.getInventory().setItem(0,new ItemStack(Purse.GOLD,30));
            open(p,r);
            click(p,12);click(p,12);click(p,10);
            check(!account(w).active()&&balance(p)==300&&account(w).skill(id)==0,"locked contract and missing inputs");
            p.getInventory().setItem(2,new ItemStack(flour(),33));
            p.getInventory().setItem(3,new ItemStack(Items.CHARCOAL,12));
            click(p,47);
        }else visit(p,r);
        click(p,3);
        click(p,47);
        click(p,48);
        int cash=balance(p),materials=count(p,flour());
        click(p,10);click(p,10);
        check(balance(p)==cash+e.pay(id)&&count(p,flour())==materials-3&&account(w).skill(id)==day,"one paid shift "+day);
        check(Bonds.read(r,p,e.town).score()==2*day,"trust from work");
        if(day==2){
            click(p,12);
            check(!account(w).active(),"confirm lease");
            click(p,12);
            check(account(w).owned(id)&&account(w).days()==7&&balance(p)==cash+e.pay(id)-24,"signed lease");
            click(p,10);click(p,11);click(p,12);
            check(account(w).num("finished")==5,"first batch");
            click(p,15);
            check(account(w).num("markup")==10,"price adjustment");
            System.out.println("BUSINESS apprenticeship, daily pay, relationship, lease and batch OK");
            return;
        }
        if(day==3){
            click(p,13);click(p,13);
            check(account(w).days()==-1&&account(w).owned(id)&&balance(p)==cash+e.pay(id)-120,"succession");
            click(p,4);
            click(p,10);
            for(int i=0;i<4;i++)click(p,11);
            for(int i=0;i<5;i++)click(p,13);
            check(account(w).get("staff").equals(r.getStringUUID())&&account(w).cash()>=40&&account(w).num("budget")==25,"payroll");
            System.out.println("BUSINESS permanent succession, staff and budget OK");
        }
        p.closeContainer();
    }
    private static void sale(ServerLevel w){
        var r=baker(w);
        var p=w.players().getFirst();
        var guest=guest(w);
        var e=account(w);
        int price=e.ask();
        guest.getInventory().setItem(0,new ItemStack(Purse.GOLD,10));
        visit(guest,r);
        click(guest,2);
        click(guest,10);
        check(count(guest,Items.BREAD)==1&&balance(guest)==100-price&&account(w).cash()==price&&account(w).num("finished")==4,"sale");
        int before=balance(p);
        click(p,13);
        check(count(p,Items.BREAD)==0&&account(w).num("finished")==4,"stale quote");
        click(p,5);
        click(p,11);click(p,11);
        check(balance(p)==before+price&&account(w).cash()==0,"single withdrawal");
        click(guest,48);
        click(guest,48);
        check(guest.containerMenu.getSlot(4).getItem().isEmpty(),"private controls");
        p.closeContainer();
        System.out.println("BUSINESS second customer, stale sale, private accounts and withdrawal OK");
    }
    private static void reload(ServerLevel w){
        var e=account(w);
        var p=w.players().getFirst();
        check(e.owned(p.getStringUUID())&&e.days()==-1&&e.cash()==40&&e.num("budget")==25&&e.num("markup")==10
            &&e.num("finished")==4&&e.get("staff").equals(baker(w).getStringUUID()),"saved shop");
        open(p,baker(w));click(p,4);
        System.out.println("BUSINESS reload OK");
    }
    private static void morning(ServerLevel w){
        var e=account(w);
        check(e.num("finished")==9&&e.cash()<37&&e.cash()>=12&&e.book.counts().getOrDefault("wages."+e.get("staff"),0)==3,"automatic batch "+e.get("last"));
        var p=w.players().getFirst();
        open(p,baker(w));
        click(p,5);
        var empty=new Enterprise(e.town,BAKER,e.book.copy(e.book.day()));
        empty.put("cash",0);
        empty.put("markup",50);
        Enterprise.dawn(e.town,empty.book);
        check(empty.num("finished")==9&&empty.cash()==0&&empty.get("last").equals("Short of funds"),"no unpaid production");
        empty.put("cash",100);
        empty.put("budget",0);
        Enterprise.dawn(e.town,empty.book);
        check(empty.num("finished")==9&&empty.cash()==100&&empty.get("last").contains("budget"),"no over-budget production");
        empty.put("budget",50);
        Enterprise.dawn(e.town,empty.book);
        Enterprise.dawn(e.town,empty.book);
        check(empty.book.counts().getOrDefault("local.spent",0)>0,"employee meals");
        System.out.println("BUSINESS paid batch, budget, wholesale price limit, wages and meals OK");
    }
    private static void partnership(ServerLevel w){
        var p=w.players().getFirst();
        p.closeContainer();
        var guest=guest(w);
        var r=baker(w);
        var e=account(w);
        // Seed a second owner in this disposable town to exercise selection of the connected partner.
        var fresh=new Enterprise(e.town,BAKER,e.book.copy(e.book.day()));
        fresh.close();
        fresh.begin(guest.getStringUUID(),"Visitor",false);
        fresh.put("markup",50);
        fresh.book.save(w,e.town);
        open(guest,r);
        click(guest,4);click(guest,14);click(guest,15);
        check(account(w).manager(p.getStringUUID()),"partner appointment");
        open(p,r);click(p,3);
        check(p.containerMenu.getSlot(13).getItem().isEmpty(),"partner cannot collect");
        click(p,10);click(p,11);click(p,12);
        check(account(w).num("finished")==5,"partner batch");
        click(guest,15);click(guest,15);
        int raw=count(p,flour());
        click(p,10);
        check(!account(w).manager(p.getStringUUID())&&count(p,flour())==raw,"live revocation");
        click(p,15);
        check(count(p,Items.BREAD)==9&&account(w).cash()==0,"former owner returns");
        click(p,15);
        check(count(p,Items.BREAD)==9,"single recovery");
        p.closeContainer();
        System.out.println("BUSINESS partner assignment, production, live revocation and returns OK");
    }
    private static void expiry(ServerLevel w){
        var b=account(w);
        check(!b.active(),"expired lease");
        check(b.book.counts().entrySet().stream().anyMatch(e->e.getKey().startsWith("return.BAKER.")&&e.getKey().endsWith("finished")&&e.getValue()==5),"expiry assets");
        // At the normal price the town can purchase the batch. Both cases
        // must conserve the old owner's assets after the contract ends.
        var sale=new Enterprise(b.town,BAKER,b.book.copy(b.book.day()));
        sale.begin("seller","Seller",false);
        sale.put("finished",5);
        sale.book.counts().put("bread",0);
        sale.book.counts().put("till."+BAKER,100);
        int value=sale.ask();
        Enterprise.dawn(b.town,sale.book);
        check(sale.num("finished")==0&&sale.cash()==5*value,"wholesale balance");
        sale.close();
        check(sale.book.counts().get(sale.reserve("seller")+"cash")==5*value,"wholesale proceeds retained");
        System.out.println("BUSINESS unattended expiry and inventory return OK");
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
            test.runOnServer(s->board(s.overworld()));
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(6);
            c.takeScreenshot("employment");
            test.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                click(p,47);p.closeContainer();
                shift(s.overworld(),1);
            });
            test.runCommand("time add 24000");
            test.runOnServer(s->shift(s.overworld(),2));
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(6);
            c.takeScreenshot("stores");
            test.runOnServer(s->sale(s.overworld()));
            test.runCommand("time add 24000");
            test.runOnServer(s->shift(s.overworld(),3));
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            c.waitTicks(50);
            test.runOnServer(s->reload(s.overworld()));
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(6);
            c.takeScreenshot("staff");
            test.runOnServer(s->s.overworld().players().getFirst().closeContainer());
            test.runCommand("time add 24000");
            test.runOnServer(s->morning(s.overworld()));
            c.waitForScreen(TradeScreen.class);
            c.waitTicks(6);
            c.takeScreenshot("accounts");
            test.runOnServer(s->partnership(s.overworld()));
            test.runCommand("time add 240000");
            test.runOnServer(s->expiry(s.overworld()));
        }
    }
}
