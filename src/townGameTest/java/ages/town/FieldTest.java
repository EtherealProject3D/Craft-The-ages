package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;

public final class FieldTest implements FabricClientGameTest {
    private static final BlockPos SITE=new BlockPos(300,200,300);
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError("FIELD "+what);
    }
    private static void use(ServerPlayer p,BlockPos pos,Item item){
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
        UseBlockCallback.EVENT.invoker().interact(p,p.level(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
    }
    static void exercise(ServerLevel w){
        var p=w.players().getFirst();
        for(var at:BlockPos.betweenClosed(SITE.offset(-12,-1,-12),SITE.offset(12,-1,12)))
            w.setBlock(at,Blocks.GRASS_BLOCK.defaultBlockState(),2);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(300.5,200,300.5);
        Farm.command(p,new String[]{"farm","claim"});
        Farm.command(p,new String[]{"farm","pasture"});
        var water=SITE.west(3);
        w.setBlock(water,Blocks.WATER.defaultBlockState(),3);
        use(p,water,Ages.item("watering_can"));
        check(p.getMainHandItem().is(Ages.item("filled_watering_can")),"fill");
        var middle=SITE.south(4).below();
        for(var soil:BlockPos.betweenClosed(middle.offset(-2,0,-2),middle.offset(2,0,2)))
            w.setBlock(soil,Blocks.FARMLAND.defaultBlockState(),2);
        use(p,middle,Ages.item("filled_watering_can"));
        for(var soil:BlockPos.betweenClosed(middle.offset(-2,0,-2),middle.offset(2,0,2)))
            check(w.getBlockState(soil).getValue(BlockStateProperties.MOISTURE)==7,"moisture");
        check(p.getMainHandItem().is(Ages.item("watering_can")),"empty can");
        int i=0;
        for(var crop:FarmGoods.FIELDS.values()){
            var at=middle.offset(i%4-2,1,i/4-1);
            i++;
            for(int age:new int[]{0,7}){
                var state=crop.getStateForAge(age);
                w.setBlock(at,state,2);
                var drops=Block.getDrops(state,w,at,null);
                check(drops.stream().filter(s->s.is(Ages.item(crop.species+"_seeds"))).count()==1,"seed "+crop.species);
                check(drops.stream().filter(s->s.is(Ages.item(crop.species))).mapToInt(ItemStack::getCount).sum()==(age==7?2:0),"ripe "+crop.species);
            }
        }
        var trough=SITE.west(5);
        i=0;
        var stations=new TreeMap<String,Block>();
        FarmGoods.STATIONS.forEach((block,name)->stations.put(name,block));
        for(var e:stations.entrySet()){
            var block=e.getValue();
            var at=e.getKey().equals("water_trough")?trough:SITE.offset(i++-5,0,9);
            w.setBlock(at,block.defaultBlockState(),3);
            check(Block.getDrops(w.getBlockState(at),w,at,null).stream().anyMatch(s->s.is(block.asItem())),"station "+e.getKey());
        }
        use(p,trough,Items.WATER_BUCKET);
        check(Farm.read(w,trough,"supply")==8&&new Purse(p).count(Items.BUCKET)==1,"trough");
        var cow=EntityTypes.COW.create(w,EntitySpawnReason.EVENT);
        cow.setUUID(new UUID(0,2));cow.setNoAi(true);cow.snapTo(SITE.east(3),0,0);
        check(w.addFreshEntity(cow),"cow");
        var guest=SocialTest.guest(w);
        check(!cow.hurtServer(w,guest.damageSources().playerAttack(guest),1),"protected animal");
        var deer=Wildlife.DEER.create(w,EntitySpawnReason.EVENT);
        deer.snapTo(SITE.east(8),0,0);
        Frontier.track(w,deer);
        check(Frontier.nearest(w,SITE).pos().equals(deer.blockPosition())&&Frontier.nearest(w,SITE.west(70))==null,"tracks");
        var provisions=new Ledger(0,new HashMap<>(),new HashMap<>());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ages.item("cheese"),3));
        provisions.counts().put("fresh.cheese",(int)Law.day(w)-3);
        Frontier.ageMeals(p,provisions,0);
        check(p.getMainHandItem().is(Ages.item("cheese")),"spoil disabled");
        Frontier.ageMeals(p,provisions,3);
        check(new Purse(p).count(Ages.item("compost"))==3,"compost");
        System.out.println("FIELD water, 16 crop drops, 12 stations, trough, pasture safety, tracks and spoilage OK");
        var trader=Peddler.TYPE.create(w,EntitySpawnReason.EVENT);
        trader.snapTo(SITE.north(3),0,0);
        check(w.addFreshEntity(trader),"trader");
        int coins=new Purse(p).balance();
        Haul.command(p,new String[]{"freight","escort"});
        for(int j=0;j<6;j++)trader.advanceEscort(w);
        trader.escort(p);
        check(new Purse(p).balance()==coins,"no idle pay");
        for(int j=0;j<6;j++){
            trader.snapTo(SITE.north(3).east(j%2==0?4:0),0,0);
            trader.advanceEscort(w);
        }
        trader.escort(p);
        trader.escort(p);
        check(new Purse(p).balance()==coins+12,"escort payout");
        trader.discard();
        var horse=EntityTypes.HORSE.create(w,EntitySpawnReason.EVENT);
        horse.snapTo(SITE.north(5),90,0);
        horse.setTamed(true);horse.setOwner(p);horse.setNoAi(true);
        check(w.addFreshEntity(horse),"horse");
        var cart=Haul.attach(w,horse,p.getStringUUID());
        check(cart!=null,"attach");
        var start=cart.position();
        horse.snapTo(SITE.north(5).west(5),90,0);
        for(int j=0;j<12;j++)cart.tick();
        check(cart.position().distanceTo(start)>4&&cart.distanceTo(horse)<3,"cart follows");
        System.out.println("FIELD escort checkpoints, single payout and horse movement OK");
    }
    @Override public void runTest(ClientGameTestContext c){
        try(var world=c.worldBuilder().create()){
            c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.gui.screen()==null,900);
            var test=world.getServer();
            test.runCommand("time set noon");
            test.runCommand("gamemode spectator @a");
            test.runCommand("tp @a 300 202 300");
            c.waitTicks(115);
            test.runOnServer(s->exercise(s.overworld()));
            test.runCommand("gamemode spectator @a");
            test.runCommand("tp @a 305 203 301 131 23");
            c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
            c.waitTicks(20);
            c.takeScreenshot("freight");
            test.runCommand("tp @a 306 203 299 43 21");
            c.waitTicks(20);
            c.takeScreenshot("farm");
        }
    }
}
