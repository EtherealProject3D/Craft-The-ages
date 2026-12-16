package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

// Visitors belong to the loaded streets. Permanent residents still retain
// their own bed, employment, supper and seats when the town unloads.
final class Visitor extends Resident {
    private Town town;
    private BlockPos target;
    private int stop,leaveAt,identity;
    private boolean finished;
    private Trade shop;
    private String errand="Looking for a place to stay.";
    private static final Trade[] CLOTHES={Trade.TOWNHOUSE,Trade.MANOR,Trade.FARMSTEAD,Trade.CARPENTER,Trade.TAILOR,Trade.BOOKSHOP};
    private static final String[] NAMES={"Beck","Alys","Willem","Anja","Rowan","Petra"};
    Visitor(EntityType<? extends Visitor> type,Level level){super(type,level);}
    @Override BlockPos hometown(){return town==null?null:town.shops.get(Trade.INNKEEPER);}

    static void register(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%80!=0)return;
            int time=Math.floorMod(w.getOverworldClockTime(),24000);
            if(time<500||time>=11500)return;
            var checked=new HashSet<String>();
            for(var p:w.players()){
                var t=Town.find(w,p.blockPosition());
                if(t==null||!checked.add(t.id))continue;
                var center=new BlockPos(t.x,t.plan.base+1,t.z);
                if(!w.hasChunkAt(center))continue;
                var crowd=w.getEntitiesOfClass(Visitor.class,new AABB(center).inflate(t.plan.radius+8),v->v.town==t||v.town!=null&&v.town.id.equals(t.id));
                int count=1+t.rank();
                for(int i=0;i<Math.min(count,NAMES.length);i++){
                    int id=i;
                    if(crowd.stream().anyMatch(v->v.entityTags().contains("cta_guest_"+id)))continue;
                    var pos=center.offset((i%3-1)*2,0,i<3?-2:2);
                    if(!w.hasChunkAt(pos))continue;
                    var v=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
                    if(v==null)break;
                    v.town=t;
                    v.identity=i;
                    v.stop=i;
                    v.addTag("cta_guest_"+i);
                    v.uniform(CLOTHES[i]);
                    v.setCustomName(Component.literal(NAMES[i]+(i%3==0?" · Traveler":" · Shopper")));
                    v.snapTo(pos,0,0);
                    if(w.noCollision(v)){w.addFreshEntity(v);break;}
                }
            }
        });
    }

    private void choose(ServerLevel w,int time){
        var shops=new ArrayList<>(town.shops.keySet());
        shops.removeIf(role->Market.offers(town,role).isEmpty());
        shop=null;
        stop++;
        if(time>=10000||stop%3==0||shops.isEmpty()){
            target=new BlockPos(town.x+(stop%3-1)*2,town.plan.base+1,town.z+(stop%2==0?2:-2));
            errand="I'm meeting friends by the well.";
        }else{
            shop=shops.get(Math.floorMod(stop*7+tickCount/120,shops.size()));
            if(finished)shop=Trade.INNKEEPER;
            target=town.shops.get(shop);
            errand="I'm visiting the "+shop.title.toLowerCase(Locale.ROOT)+".";
        }
        leaveAt=tickCount+240;
    }

    private void browse(ServerLevel w){
        // One sale per visitor per town day, even if the street unloads.
        // A browser only takes common goods and leaves the last units for players.
        if(shop==null||finished)return;
        String key="visitor."+identity;
        var book=Ledger.read(w,town);
        if(book.claims().containsKey(key)){finished=true;return;}
        for(var offer:Market.offers(town,shop)){
            var g=offer.good();
            if(!offer.buying()||g.tier()!=0||book.stock(g)<=4)continue;
            var next=book.copy(book.day());
            next.change(g,-1);
            next.claims().put(key,g.key());
            next.counts().put("till."+shop,book.till(town,shop)+offer.price(town,book));
            next.save(w,town);
            finished=true;
            setItemSlot(EquipmentSlot.MAINHAND,new net.minecraft.world.item.ItemStack(g.item()));
            errand="I found "+g.title().toLowerCase(Locale.ROOT)+" at the "+shop.title.toLowerCase(Locale.ROOT)+".";
            return;
        }
    }

    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount%10!=0)return;
        int time=Math.floorMod(w.getOverworldClockTime(),24000);
        if(town==null||time<500||time>=12500){discard();return;}
        if(target==null||tickCount>=leaveAt)choose(w,time);
        if(!w.hasChunkAt(target)){target=null;return;}
        if(distanceToSqr(Vec3.atBottomCenterOf(target))>3){
            if(getNavigation().isDone()||tickCount%60==0)getNavigation().moveTo(target.getX()+0.5,target.getY(),target.getZ()+0.5,0,0.86);
            return;
        }
        getNavigation().stop();
        if(time<10000)browse(w);
        if(tickCount%20==0)converse(w);
    }
    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(hand==InteractionHand.MAIN_HAND&&!level().isClientSide()){
            getLookControl().setLookAt(p,60,45);
            p.sendSystemMessage(getName().copy().append(" — "+errand));
        }
        return InteractionResult.SUCCESS;
    }
}
