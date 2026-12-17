package ages.town;

import ages.FarmGoods;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import static ages.Ages.item;

final class Husbandry {
    static final AttachmentType<Ledger> CARE=AttachmentRegistry.<Ledger>builder()
        .persistent(Ledger.CODEC).buildAndRegister(Identifier.parse("crafttheages:pasture"));
    static boolean female(Animal a){return (a.getUUID().hashCode()&1)==0;}
    static boolean livestock(Animal a){
        return a.getType()==EntityTypes.COW||a.getType()==EntityTypes.SHEEP||a.getType()==EntityTypes.CHICKEN||a.getType()==EntityTypes.PIG;
    }
    static void supply(ServerPlayer p,BlockPos pos,String station){
        var w=p.level();
        int units=Farm.read(w,pos,"supply");
        var bag=new Purse(p);
        var stack=p.getMainHandItem();
        if(station.equals("nesting_box")){
            if(units>0&&bag.give(Items.EGG,units))units=0;
        }else if(station.equals("water_trough")){
            if(units<=24&&bag.take(Items.WATER_BUCKET,1)&&bag.give(Items.BUCKET,1))units+=8;
            else {Commerce.message(p,"Water · "+units+"/32 · Use a water bucket");return;}
        }else if(units<32&&(stack.is(Items.WHEAT)||stack.is(item("oats"))||stack.is(item("barley"))||stack.is(Items.WHEAT_SEEDS))&&bag.take(stack.getItem(),1)){
            units++;
        }else {Commerce.message(p,"Feed · "+units+"/32 · Hold wheat, seeds, barley or oats");return;}
        bag.commit();
        Farm.write(w,pos,"supply",units);
        Commerce.message(p,station.replace('_',' ')+" · "+units);
    }
    private static boolean take(ServerLevel w,List<BlockPos> bins){
        for(var pos:bins){
            int n=Farm.read(w,pos,"supply");
            if(n>0){Farm.write(w,pos,"supply",n-1);return true;}
        }
        return false;
    }
    static void day(ServerLevel w,Ledger farm){
        if(!farm.claims().containsKey("pasture"))return;
        var pos=BlockPos.of(Long.parseLong(farm.claims().get("pasture")));
        if(!w.hasChunkAt(pos))return;
        var animals=w.getEntitiesOfClass(Animal.class,new AABB(pos).inflate(8),
            a->livestock(a)&&a.isAlive()&&Farm.contains(farm,a.blockPosition(),0)&&Farm.zone(farm,"pasture",a.blockPosition()));
        int today=(int)Law.day(w);
        if(animals.stream().allMatch(a->a.hasAttached(CARE)&&a.getAttached(CARE).day()>=today))return;
        var food=new ArrayList<BlockPos>();var drinks=new ArrayList<BlockPos>();var nests=new ArrayList<BlockPos>();
        boolean stream=false;
        for(var at:BlockPos.betweenClosed(pos.offset(-8,-1,-8),pos.offset(8,2,8))){
            if(!w.hasChunkAt(at)||!Farm.contains(farm,at,0))continue;
            var state=w.getBlockState(at);
            if(state.is(Blocks.WATER))stream=true;
            switch(FarmGoods.STATIONS.getOrDefault(state.getBlock(),"")){
                case "feed_trough"->food.add(at.immutable());
                case "water_trough"->drinks.add(at.immutable());
                case "nesting_box"->nests.add(at.immutable());
            }
        }
        // Apply the day's feed to males before checking mates, regardless of chunk load order.
        animals.sort(Comparator.comparing(Husbandry::female));
        int count=animals.size();
        for(var a:animals){
            var last=a.getAttachedOrElse(CARE,new Ledger(today-1,Map.of(),Map.of()));
            if(last.day()>=today)continue;
            var next=last.copy(today);
            var c=next.counts();
            boolean grazing=Frontier.season(w)!=3&&w.getBlockState(a.blockPosition().below()).is(Blocks.GRASS_BLOCK);
            boolean fed=grazing||take(w,food);
            boolean watered=stream||take(w,drinks);
            int mood=Math.clamp(c.getOrDefault("mood",2)+(fed&&watered?1:-1),0,4);
            c.put("mood",mood);c.put("food",fed?1:0);c.put("water",watered?1:0);
            if(fed&&watered){
                a.heal(1);
                if(a instanceof Sheep sheep&&sheep.isSheared()&&mood>=3)sheep.setSheared(false);
                if(!a.isBaby()&&mood>=3){
                    c.put("manure",1);
                    if(female(a)&&a.getType()==EntityTypes.CHICKEN)for(var nest:nests){
                        int eggs=Farm.read(w,nest,"supply");
                        if(eggs<16){Farm.write(w,nest,"supply",eggs+1);break;}
                    }
                    if(female(a)&&count<16&&today>=c.getOrDefault("rest",0)){
                        var mate=animals.stream().filter(b->b.getType()==a.getType()&&!female(b)&&!b.isBaby()&&
                            b.hasAttached(CARE)&&b.getAttached(CARE).counts().getOrDefault("mood",0)>=3).findFirst().orElse(null);
                        if(!c.containsKey("due")&&mate!=null&&Frontier.season(w)!=3)c.put("due",today+2);
                        else if(c.getOrDefault("due",Integer.MAX_VALUE)<=today){
                            var young=a.getBreedOffspring(w,mate==null?a:mate);
                            if(young!=null){
                                young.setBaby(true);young.snapTo(a.position());young.setPersistenceRequired();
                                if(w.addFreshEntity(young)){count++;c.remove("due");c.put("rest",today+3);}
                            }
                        }
                    }
                }
            }
            a.setAttached(CARE,next);
        }
    }
    static void register(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%600==0)for(var farm:Farm.all(w).values())day(w,farm);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(
            (victim,source,amount)->!(victim instanceof Animal a&&livestock(a)
                &&source.getEntity() instanceof ServerPlayer p&&Farm.restricted(p,a.blockPosition())));
        UseEntityCallback.EVENT.register((user,level,hand,entity,hit)->{
            if(!(user instanceof ServerPlayer p)||!(entity instanceof Animal a)||!livestock(a)||p.isSpectator())return InteractionResult.PASS;
            var farm=Farm.here(p.level(),a.blockPosition());
            if(farm==null)return InteractionResult.PASS;
            if(Farm.restricted(p,a.blockPosition()))return InteractionResult.FAIL;
            if(!Farm.zone(farm,"pasture",a.blockPosition()))return InteractionResult.PASS;
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.FAIL;
            var stack=p.getMainHandItem();
            day(p.level(),farm);
            var care=a.getAttached(CARE);
            if(care==null)return InteractionResult.PASS;
            var n=care.copy(care.day());
            var c=n.counts();
            if(stack.is(Items.BUCKET)&&a.getType()==EntityTypes.COW){
                int today=(int)Law.day(p.level());
                if(a.isBaby()||!female(a)||c.get("mood")<3||c.getOrDefault("milked",-1)>=today){
                    Commerce.message(p,"Milk needs a content adult cow, once daily.");return InteractionResult.FAIL;
                }
                var purse=new Purse(p);
                if(!purse.take(Items.BUCKET,1)||!purse.give(Items.MILK_BUCKET,1))return InteractionResult.FAIL;
                c.put("milked",today);purse.commit();a.setAttached(CARE,n);
                return InteractionResult.SUCCESS;
            }
            if(stack.isEmpty()||a.isFood(stack)||stack.is(item("field_guide"))){
                if(p.isSecondaryUseActive()&&stack.isEmpty()&&c.remove("manure")!=null){
                    Block.popResource(p.level(),a.blockPosition(),new ItemStack(item("manure")));a.setAttached(CARE,n);
                }
                Commerce.message(p,(female(a)?"Female":"Male")+" · "+(a.isBaby()?"Young":"Adult")+" · "+(c.get("food")==1?"Fed":"Hungry")+
                    (c.get("water")==1?" · Watered":" · Thirsty")+" · Mood "+c.get("mood")+"/4"+(c.containsKey("due")?" · Expecting":""));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}
