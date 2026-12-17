package ages.town;

import ages.Ages;
import java.util.*;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import static ages.town.Law.tell;

final class Haul {
    static void register(){
        Registry.register(BuiltInRegistries.ENTITY_TYPE,Wagon.ID,Wagon.TYPE);
        UseEntityCallback.EVENT.register((user,level,hand,entity,hit)->{
            if(!(user instanceof ServerPlayer p)||hand!=InteractionHand.MAIN_HAND||p.isSpectator()||Law.held(p))return InteractionResult.PASS;
            if(!(entity instanceof AbstractHorse horse))return InteractionResult.PASS;
            if(!p.getMainHandItem().is(Ages.item("wagon_kit")))return InteractionResult.PASS;
            if(!horse.isTamed()||horse.isBaby()||horse.getOwnerReference()==null||!horse.getOwnerReference().matches(p)){
                tell(p,"Use the kit on your own adult horse.");return InteractionResult.FAIL;
            }
            var w=p.level();
            if(w!=w.getServer().overworld()||Commerce.denied(p,horse.blockPosition()))return InteractionResult.FAIL;
            if(!w.getEntitiesOfClass(Wagon.class,horse.getBoundingBox().inflate(16),a->a.hitch.equals(horse.getStringUUID())).isEmpty()){
                tell(p,"Already hitched.");return InteractionResult.FAIL;
            }
            var wagon=attach(w,horse,p.getStringUUID());
            if(wagon==null){tell(p,"Leave three clear blocks behind the horse.");return InteractionResult.FAIL;}
            if(!p.isCreative())p.getMainHandItem().shrink(1);
            tell(p,"Wagon hitched. Use cargo on the wagon or try /ages freight.");return InteractionResult.SUCCESS;
        });
    }
    static Wagon attach(ServerLevel w,LivingEntity horse,String owner){
        var cart=Wagon.TYPE.create(w,EntitySpawnReason.EVENT);
        if(cart==null)return null;
        var behind=horse.position().subtract(Vec3.directionFromRotation(0,horse.getYRot()).scale(2.7));
        cart.snapTo(behind,horse.getYRot(),0);
        cart.owner=owner;
        cart.hitch=horse.getStringUUID();
        if(!w.hasChunkAt(cart.blockPosition())||!w.noCollision(cart)||!w.addFreshEntity(cart))return null;
        return cart;
    }
    static void use(ServerPlayer p,Wagon cart){
        if(!cart.isAlive()||!p.isAlive()||p.isSpectator()||Law.held(p))return;
        if(cart.owner.isEmpty()){tell(p,"Merchant freight. Ask the trader for an escort job with /ages freight escort.");return;}
        if(!cart.owner.equals(p.getStringUUID())){tell(p,"Another player's wagon.");return;}
        var hand=p.getMainHandItem();
        var purse=new Purse(p);
        if(hand.isEmpty()){
            if(!p.isSecondaryUseActive()){status(p,cart);return;}
            if(cart.cargo.isEmpty()&&cart.target.isEmpty()){
                if(!purse.give(Ages.item("wagon_kit"),1)){tell(p,Purse.FULL);return;}
                cart.discard();purse.commit();tell(p,"Wagon packed.");return;
            }
            for(var entry:cart.cargo.entrySet()){
                var g=Market.goods.get(entry.getKey());
                if(!purse.give(g.item(),entry.getValue())){tell(p,Purse.FULL);return;}
            }
            cart.cargo.clear();purse.commit();tell(p,"Unloaded.");return;
        }
        var good=Market.goods.values().stream().filter(g->g.item()==hand.getItem()&&g.tier()==0).findFirst().orElse(null);
        if(good==null||!ItemStack.isSameItemSameComponents(hand,new ItemStack(good.item()))){
            tell(p,"Load unmodified market goods. No equipment or coins.");return;
        }
        int limit=good.item().getDefaultMaxStackSize();
        int units=Math.min(hand.getCount(),limit-cart.cargo.getOrDefault(good.key(),0));
        if(units<=0||cart.cargo.size()>=9&&!cart.cargo.containsKey(good.key())){tell(p,"Wagon full.");return;}
        if(!purse.take(good.item(),units))return;
        cart.cargo.merge(good.key(),units,Integer::sum);purse.commit();status(p,cart);
    }
    static void status(ServerPlayer p,Wagon cart){
        tell(p,"Cargo · "+cart.cargo+" · Sneak with an empty hand to unload or pack.");
        if(!cart.target.isEmpty())tell(p,"To "+cart.target+" · "+cart.units+" "+cart.order+" for "+cart.reward+" nickel.");
    }
    static int command(ServerPlayer p,String[] args){
        if(p.isSpectator()||Law.held(p))return 0;
        String op=args.length>1?args[1]:"";
        var w=p.level();
        if(op.equals("escort")){
            var merchant=w.getEntitiesOfClass(Peddler.class,p.getBoundingBox().inflate(9)).stream().findFirst().orElse(null);
            if(merchant==null){tell(p,"Meet a traveling merchant on the road first.");return 0;}
            return merchant.escort(p);
        }
        var cart=w.getEntitiesOfClass(Wagon.class,p.getBoundingBox().inflate(10),a->a.owner.equals(p.getStringUUID())).stream()
            .min(Comparator.comparingDouble(a->a.distanceToSqr(p))).orElse(null);
        if(cart==null){
            tell(p,"Stand within 10 blocks of your wagon. Use a wagon kit on a tamed horse.");
            Council.links(p,"Escort merchant=freight escort","Road atlas=map");return 0;
        }
        if(op.equals("cancel")){cart.target="";cart.order="";tell(p,"Order cancelled. Cargo retained.");return 1;}
        var t=Town.find(w,p.blockPosition());
        if(t==null||!Bonds.clear(p,t)){status(p,cart);return 0;}
        var book=Ledger.read(w,t);
        if(cart.target.isEmpty()){
            var books=w.getAttachedOrElse(Commerce.BOOKS,Map.of());
            int n=0;
            for(var entry:new TreeMap<>(books).entrySet()){
                if(entry.getKey().equals(t.id)||!entry.getValue().claims().containsKey("place"))continue;
                var dest=entry.getValue();
                int distance=(int)Math.hypot(t.x-dest.counts().get("x"),t.z-dest.counts().get("z"));
                var good=Market.goods.get(Region.industry(book).export);
                int reward=8*good.value()+Math.clamp(distance/100,8,80);
                n++;
                if(op.equals(entry.getKey())){
                    cart.origin=t.id;cart.target=entry.getKey();cart.order=good.key();cart.units=8;cart.reward=reward;
                    status(p,cart);return 1;
                }
                Council.links(p,Region.directions(dest,t.x,t.z)+" · 8 "+good.title()+" · "+reward+" n=freight "+entry.getKey());
            }
            if(n==0)tell(p,"Visit a second market first. Both towns must have a trading record.");
            return 0;
        }else if(op.equals("deliver")&&cart.target.equals(t.id)){
            var good=Market.goods.get(cart.order);
            String key="today.freight."+p.getStringUUID();
            if(book.claims().containsKey(key)){tell(p,"One delivery per destination per day.");return 0;}
            if(cart.cargo.getOrDefault(cart.order,0)<cart.units){tell(p,"Load the order into the wagon first.");return 0;}
            if(book.stock(good)+cart.units>good.capacity()){tell(p,"Warehouse full. Return when demand rises.");return 0;}
            var purse=new Purse(p);
            if(!purse.earn(cart.reward)){tell(p,Purse.FULL);return 0;}
            var next=book.copy(book.day());
            next.change(good,cart.units);next.claims().put(key,cart.origin);
            next.counts().merge("delivered."+p.getStringUUID(),1,Integer::sum);
            next.claims().put("caravan",cart.units+" "+good.title()+" by wagon");
            cart.cargo.merge(cart.order,-cart.units,Integer::sum);cart.cargo.values().removeIf(i->i==0);
            cart.target="";cart.order="";
            next.save(w,t);purse.commit();tell(p,"Delivery accepted · "+cart.reward+" nickel.");return 1;
        }
        status(p,cart);
        Council.links(p,"Deliver=freight deliver","Cancel order=freight cancel","Escort=freight escort");return 1;
    }
}
