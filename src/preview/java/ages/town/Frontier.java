package ages.town;

import ages.*;
import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import static ages.town.Law.tell;

public final class Frontier {
    static final AttachmentType<Ledger> STATUS=AttachmentRegistry.<Ledger>builder().persistent(Ledger.CODEC)
        .buildAndRegister(Identifier.parse("crafttheages:outdoors"));
    public static final AttachmentType<Integer> SEASON=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:season"));
    static final String[] NAMES={"Spring","Summer","Autumn","Winter"};
    record Track(BlockPos pos,String kind,long tick,String heading){}
    private static final Map<ServerLevel,Deque<Track>> tracks=new WeakHashMap<>();
    static void track(ServerLevel w,Beast b){
        var queue=tracks.computeIfAbsent(w,key->new ArrayDeque<>());
        var velocity=b.getDeltaMovement();
        var direction=velocity.horizontalDistanceSqr()<.001?"resting":Region.bearing((int)(velocity.x*1000),(int)(velocity.z*1000));
        queue.addFirst(new Track(b.blockPosition(),b.species(),w.getGameTime(),direction));
        while(queue.size()>512)queue.removeLast();
    }
    static int period(long day,int days){
        if(days==0)return -1;
        return Math.floorMod(Math.floorDiv(day,days),4);
    }
    public static int season(ServerLevel w){return period(Law.day(w),Ages.CONFIG.seasonDays());}
    static boolean drought(ServerLevel w){return season(w)==1&&!w.isRaining()&&Math.floorMod(Law.day(w),4)==2;}
    static String calendar(ServerLevel w){
        int s=season(w);
        if(s<0)return "Seasons disabled";
        return NAMES[s]+" · Day "+(1+Math.floorMod(Law.day(w),Ages.CONFIG.seasonDays()))+
            " of "+Ages.CONFIG.seasonDays()+(drought(w)?" · Drought":"");
    }
    static Track nearest(ServerLevel w,BlockPos pos){
        Track best=null;double dist=64*64;
        for(var mark:tracks.getOrDefault(w,new ArrayDeque<>())){
            if(w.getGameTime()-mark.tick>2400)break;
            double d=pos.distSqr(mark.pos);
            if(d<dist){best=mark;dist=d;}
        }
        return best;
    }
    static int command(ServerPlayer p,String[] args){
        var w=p.level();
        var pos=p.blockPosition();
        int cold=p.getAttachedOrElse(STATUS,new Ledger(0,Map.of(),Map.of())).counts().getOrDefault("cold",0);
        tell(p,calendar(w)+" · Exposure "+cold+"/10");
        if(p.getInventory().getNonEquipmentItems().stream().anyMatch(s->s.is(Ages.item("field_guide")))){
            var mark=nearest(w,pos);
            if(mark!=null)tell(p,mark.kind+" tracks · "+Region.bearing(mark.pos.getX()-pos.getX(),mark.pos.getZ()-pos.getZ())
                +" "+Math.round(Math.sqrt(pos.distSqr(mark.pos)))+" m · "+(w.getGameTime()-mark.tick)/20+" seconds ago · "+mark.heading);
            else tell(p,"No fresh tracks within 64 blocks.");
        }else tell(p,"Carry a field guide to read nearby tracks.");
        tell(p,"Crouch near deer. Keep clear of bears and boars. Seek cover or a lit campfire when chilled.");
        Council.links(p,"Home=farm","Freight=freight","Roads=map");
        return 1;
    }
    static boolean covered(ServerLevel w,BlockPos pos){
        // Motion-blocking height includes glass greenhouse roofs and updates synchronously.
        return w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
            pos.getX(),pos.getZ())>pos.getY()+1;
    }
    static boolean sheltered(ServerLevel w,BlockPos pos){
        if(covered(w,pos.above()))return true;
        for(var at:BlockPos.betweenClosed(pos.offset(-4,-2,-4),pos.offset(4,2,4))){
            if(!w.hasChunkAt(at))continue;
            var state=w.getBlockState(at);
            if(state.getBlock() instanceof CampfireBlock&&state.getValue(CampfireBlock.LIT))return true;
        }
        return false;
    }
    static void update(ServerPlayer p){
        var w=p.level();
        int s=season(w);
        if(p.getAttachedOrElse(SEASON,-2)!=s)p.setAttached(SEASON,s);
        if(!p.isAlive()||p.isCreative()||p.isSpectator())return;
        var pos=p.blockPosition();
        var old=p.getAttachedOrElse(STATUS,new Ledger(-1,Map.of(),Map.of()));
        var next=old.copy(Law.day(w));
        var counts=next.counts();
        int chill=counts.getOrDefault("cold",0);
        boolean cold=s==3||w.getBiome(pos).value().getBaseTemperature()<.2f;
        if(Ages.CONFIG.exposure()&&cold&&Town.find(w,pos)==null&&!sheltered(w,pos)
                &&!p.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE)
                &&!p.getInventory().getNonEquipmentItems().stream().anyMatch(stack->stack.is(Ages.item("wool_blanket"))))
            chill=Math.min(10,chill+(p.isInWaterOrRain()?2:1));
        else chill=Math.max(0,chill-3);
        if(chill>0)counts.put("cold",chill);else counts.remove("cold");
        if(chill>=6)Commerce.message(p,"Chilled · Seek shelter, a blanket or a fire");
        if(chill==10)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,240));
        if(Ages.CONFIG.spoilDays()>0)ageMeals(p,next,Ages.CONFIG.spoilDays());
        if(!old.equals(next))p.setAttached(STATUS,next);
    }
    // Age provisions by time spent in an active backpack. Removing a type completely resets its timer on the next check.
    static void ageMeals(ServerPlayer p,Ledger data,int limit){
        if(limit<=0)return;
        int today=(int)Law.day(p.level());
        for(Item food:FarmGoods.FRESH){
            String key="fresh."+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(food).getPath();
            var stacks=p.getInventory().getNonEquipmentItems();
            if(stacks.stream().noneMatch(s->s.is(food))){data.counts().remove(key);continue;}
            int start=data.counts().computeIfAbsent(key,k->today);
            if(today-start<limit)continue;
            for(int i=0;i<stacks.size();i++){
                var stack=stacks.get(i);
                if(stack.is(food)&&ItemStack.isSameItemSameComponents(stack,new ItemStack(food)))
                    p.getInventory().setItem(i,new ItemStack(Ages.item("compost"),stack.getCount()));
            }
            data.counts().remove(key);
            Commerce.message(p,"Stale provisions turned into compost");
        }
    }
    static void register(){
        UseItemCallback.EVENT.register((user,level,hand)->{
            if(!user.getItemInHand(hand).is(Ages.item("field_guide")))return InteractionResult.PASS;
            if(user instanceof ServerPlayer p&&p.level()==p.level().getServer().overworld())command(p,new String[0]);
            return InteractionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%200==0)for(var p:w.players())update(p);
        });
    }
}
