package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;

public final class LivingTest implements FabricClientGameTest {
    static final BlockPos HOME=new BlockPos(300,200,300),WEST=new BlockPos(-6856,70,72),EAST=new BlockPos(5512,120,456);
    private UUID wagon;
    private String destination;
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("LIVING "+what);
    }
    private static void slot(ServerPlayer p,Item i,int count){
        p.getInventory().setItem(0,new ItemStack(i,count));
        p.getInventory().setSelectedSlot(0);
    }
    private static void home(ServerLevel w){
        var p=w.players().getFirst();
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        for(var at:BlockPos.betweenClosed(HOME.offset(-12,-1,-12),HOME.offset(12,-1,12)))
            w.setBlock(at,Blocks.GRASS_BLOCK.defaultBlockState(),2);
        p.teleportTo(300.5,200,300.5);
        check(Farm.command(p,new String[]{"farm","claim"})==1,"claim");
        check(Farm.command(p,new String[]{"farm","expand"})==0,"unfunded expansion");
        slot(p,Items.OAK_PLANKS,32);
        check(Farm.command(p,new String[]{"farm","expand"})==1&&p.getMainHandItem().isEmpty(),"expansion");
        for(var type:List.of("pasture","field","orchard"))
            check(Farm.command(p,new String[]{"farm",type})==1,"zone "+type);
        var b=Farm.here(w,HOME);
        var other=SocialTest.guest(w);
        check(Commerce.denied(other,HOME)&&!Commerce.denied(p,HOME)&&Commerce.blastProtected(w,HOME),"private");
        check(!Farm.clear(w,other.getStringUUID(),HOME.east(22),16),"overlap");
        var shared=b.copy(b.day());
        shared.claims().put("guest."+other.getStringUUID(),"Visitor");
        Farm.save(w,p.getStringUUID(),shared);
        check(!Commerce.denied(other,HOME),"access");
        Farm.command(p,new String[]{"farm","revoke","Visitor"});
        check(Commerce.denied(other,HOME),"revoke");
        for(var dish:Kitchen.menu){
            p.getInventory().clearContent();
            slot(p,dish.lookup(dish.input()),dish.count());
            if(!dish.side().isEmpty()){
                check(!Kitchen.cook(p,dish)&&p.getMainHandItem().getCount()==dish.count(),"rollback "+dish);
                p.getInventory().setItem(1,new ItemStack(dish.lookup(dish.side())));
            }
            check(Kitchen.cook(p,dish)&&new Purse(p).count(dish.lookup(dish.result()))==dish.amount(),"cook "+dish);
            if(dish.input().equals("milk_bucket"))check(new Purse(p).count(Items.BUCKET)==1,"returned bucket");
        }
        p.getInventory().clearContent();
        System.out.println("LIVING claim, access, overlap and "+Kitchen.menu.size()+" kitchen batches OK");
        for(int i=0;i<8;i++){
            var at=HOME.offset(i-4,0,3);
            var crop=FarmGoods.FIELDS.get(FarmGoods.CROPS.get(i));
            w.setBlock(at.below(),Blocks.FARMLAND.defaultBlockState(),3);
            Farm.write(w,at.below(),"fertile",3);
            Farm.write(w,at.below(),"last",i==0?2:1);
            w.setBlock(at,crop.getStateForAge(7),3);
        }
        var hired=b.copy(Law.day(w)-1);
        hired.counts().put("labour",3);
        Farm.tend(w,p.getStringUUID(),hired);
        b=Farm.here(w,HOME);
        check(b.counts().get("labour")==2,"one shift");
        for(String crop:FarmGoods.CROPS)check(b.counts().get(crop)==4,"rotation "+crop);
        w.setBlock(HOME.east(6),Blocks.WATER.defaultBlockState(),3);
        for(int i=1;i<=2;i++){
            var cow=EntityTypes.COW.create(w,EntitySpawnReason.COMMAND);
            cow.setUUID(new UUID(1,i+2));cow.setNoAi(true);cow.setPersistenceRequired();
            cow.snapTo(HOME.west(i*2),0,0);
            check(w.addFreshEntity(cow),"spawn cow");
        }
        Husbandry.day(w,b);
        for(var cow:herd(w))check(cow.getAttached(Husbandry.CARE).counts().get("mood")==3,"daily care");
        check(herd(w).size()==2,"pair");
        System.out.println("LIVING all eight crops, rotation, compost, farmhand and grazing OK");
    }
    static List<Animal> herd(ServerLevel w){
        return w.getEntitiesOfClass(Animal.class,new AABB(HOME).inflate(8),Husbandry::livestock);
    }
    private void hitch(ServerLevel w){
        var p=w.players().getFirst();
        Husbandry.day(w,Farm.here(w,HOME));
        check(herd(w).stream().anyMatch(a->a.getAttached(Husbandry.CARE).counts().containsKey("due")),"expecting");
        var horse=EntityTypes.HORSE.create(w,EntitySpawnReason.COMMAND);
        horse.setTamed(true);horse.setOwner(p);horse.setNoAi(true);
        horse.snapTo(HOME.north(4),90,0);
        check(w.addFreshEntity(horse),"horse");
        slot(p,Ages.item("wagon_kit"),1);
        UseEntityCallback.EVENT.invoker().interact(p,w,InteractionHand.MAIN_HAND,horse,null);
        var cart=w.getEntitiesOfClass(Wagon.class,new AABB(HOME).inflate(10)).getFirst();
        check(p.getMainHandItem().isEmpty(),"kit");
        wagon=cart.getUUID();
        slot(p,Items.BREAD,10);
        Haul.use(p,cart);
        check(p.getMainHandItem().isEmpty(),"load");
        var guest=SocialTest.guest(w);
        slot(guest,Items.BREAD,1);
        Haul.use(guest,cart);
        check(guest.getMainHandItem().getCount()==1&&cart.cargo.get("bread")==10,"wagon owner");
    }
    private Wagon cart(ServerLevel w){
        return w.getEntitiesOfClass(Wagon.class,new AABB(HOME).inflate(12),v->v.getUUID().equals(wagon)).getFirst();
    }
    private void reload(ServerLevel w){
        var p=w.players().getFirst();
        var b=Farm.here(w,HOME);
        check(b!=null&&b.counts().get("radius")==24&&b.counts().get("barley")==4,"save");
        check(Farm.read(w,HOME.offset(-4,-1,3),"fertile")==2,"soil");
        check(cart(w).cargo.get("bread")==10&&!cart(w).hitch.isBlank(),"hitch save");
        Husbandry.day(w,b);
        check(herd(w).stream().anyMatch(Animal::isBaby),"calf");
        Farm.command(p,new String[]{"farm","collect"});
        Farm.command(p,new String[]{"farm","collect"});
        check(new Purse(p).count(Ages.item("barley"))==4,"collect once");
        check(Frontier.period(0,0)==-1&&Frontier.period(48,12)==0,"calendar");
        System.out.println("LIVING save, soil, delivery bin, calf, hitch, owner and cargo OK");
    }
    private void winter(ServerLevel w){
        var p=w.players().getFirst();
        var pos=HOME.offset(-4,0,3);
        check(Frontier.season(w)==3&&Farm.growth(w,pos,"barley")==0,"winter");
        w.setBlock(pos.above(2),Blocks.GLASS.defaultBlockState(),3);
        check(Farm.growth(w,pos,"barley")>0,"shelter");
        for(int i=0;i<10;i++)Frontier.update(p);
        check(p.getAttached(Frontier.STATUS).counts().get("cold")==10,"exposure");
        slot(p,Ages.item("wool_blanket"),1);
        Frontier.update(p);
        check(p.getAttached(Frontier.STATUS).counts().get("cold")==7,"insulation");
        p.setGameMode(GameType.SPECTATOR);
        System.out.println("LIVING seasons, covered crops, chill and insulation OK");
    }
    private void freight(ServerLevel w,boolean delivery){
        var p=w.players().getFirst();
        p.setGameMode(GameType.SURVIVAL);
        var town=Town.find(w,p.blockPosition());
        check(town!=null,"town "+p.blockPosition());
        var book=Ledger.read(w,town);
        var cart=cart(w);
        var original=cart.position();
        // Move the actual saved wagon to each preloaded endpoint for the transaction.
        cart.snapTo(p.position());
        if(!delivery){
            check(Haul.command(p,new String[]{"freight",destination})==1&&cart.target.equals(destination),"contract");
            var good=Market.goods.get(cart.order);
            slot(p,good.item(),8);
            Haul.use(p,cart);
            check(cart.cargo.get(cart.order)==8,"export "+cart.order);
            slot(p,Purse.GOLD,1);
            check(Farm.command(p,new String[]{"farm","hire"})==1&&p.getMainHandItem().isEmpty(),"hire");
        }else{
            int coins=new Purse(p).balance();
            var good=Market.goods.get(cart.order);
            int stock=book.stock(good);
            check(Haul.command(p,new String[]{"freight","deliver"})==1&&cart.target.isEmpty(),"delivery");
            check(Ledger.read(w,town).stock(good)==stock+8,"warehouse");
            check(cart.cargo.size()==1&&cart.cargo.get("bread")==10,"unrelated freight");
            Haul.command(p,new String[]{"freight","deliver"});
            check(new Purse(p).balance()==coins+cart.reward,"paid once");
            System.out.println("LIVING regional contract, warehouse, cargo and single payment OK");
        }
        cart.snapTo(original);
        p.setGameMode(GameType.SPECTATOR);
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
            test.runCommand("tp @a 300 201 300");
            test.runCommand("forceload add 288 288 319 319");
            c.waitTicks(150);
            test.runOnServer(s->home(s.overworld()));
            test.runCommand("time add 24000");
            test.runOnServer(s->hitch(s.overworld()));
            c.waitTicks(30);
            c.takeScreenshot("homestead");
            save=world.getWorldSave();
        }
        try(var world=save.open()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            c.waitTicks(50);
            test.runCommand("time add 48000");
            test.runOnServer(s->reload(s.overworld()));
            test.runCommand("time add 792000");
            test.runOnServer(s->winter(s.overworld()));
            test.runCommand("tp @a -6856 108 72");
            c.waitTicks(220);
            test.runOnServer(s->{
                var w=s.overworld();
                var t=Town.find(w,WEST);
                check(t!=null,"west");
                destination=t.id;
                Ledger.read(w,t);
            });
            test.runCommand("tp @a 5512 145 456");
            c.waitTicks(260);
            test.runOnServer(s->freight(s.overworld(),false));
            test.runCommand("tp @a -6856 108 72");
            c.waitTicks(115);
            test.runOnServer(s->freight(s.overworld(),true));
        }
    }
}
