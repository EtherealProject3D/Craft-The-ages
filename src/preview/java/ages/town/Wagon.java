package ages.town;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;

// Freight is part of this entity's save. Only standard, market-listed stacks
// are loaded. Never reconstruct a lost cart from a second copy of its cargo.
final class Wagon extends Entity {
    static final Identifier ID=Identifier.parse("crafttheages:wagon");
    static final EntityType<Wagon> TYPE=EntityType.Builder.of(Wagon::new,MobCategory.MISC)
        .sized(1.45f,1.5f).clientTrackingRange(10).updateInterval(2).noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,ID));
    String owner="",hitch="",origin="",target="",order="";
    int units,reward;
    final Map<String,Integer> cargo=new LinkedHashMap<>();
    int missing;
    float rolling;
    Wagon(EntityType<? extends Wagon> type,Level level){super(type,level);setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
    @Override protected void readAdditionalSaveData(ValueInput in){
        owner=in.getStringOr("Owner","");hitch=in.getStringOr("Horse","");
        origin=in.getStringOr("Origin","");target=in.getStringOr("Destination","");
        order=in.getStringOr("Order","");units=in.getIntOr("Quantity",0);reward=in.getIntOr("Pay",0);
        cargo.clear();
        for(String key:Market.goods.keySet()){
            int count=in.getIntOr("Goods_"+key,0);
            if(count>0)cargo.put(key,count);
        }
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){
        out.putString("Owner",owner);out.putString("Horse",hitch);
        out.putString("Origin",origin);out.putString("Destination",target);
        out.putString("Order",order);out.putInt("Quantity",units);out.putInt("Pay",reward);
        cargo.forEach((key,n)->out.putInt("Goods_"+key,n));
    }
    @Override public boolean isPickable(){return true;}
    @Override public boolean hurtServer(ServerLevel w,DamageSource source,float damage){return false;}
    @Override public InteractionResult interact(Player user,InteractionHand hand,Vec3 hit){
        if(user instanceof ServerPlayer p&&hand==InteractionHand.MAIN_HAND&&p.isAlive()&&!p.isSpectator()&&!Law.held(p))
            Haul.use(p,this);
        return InteractionResult.SUCCESS;
    }
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel w)){
            rolling=(rolling+(float)Math.hypot(getX()-xo,getZ()-zo)*130)%360;
            return;
        }
        if(hitch.isEmpty())return;
        var puller=w.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(16),e->e.getStringUUID().equals(hitch)&&e.isAlive())
            .stream().findFirst().orElse(null);
        if(puller==null){
            if(++missing>120){
                if(owner.isEmpty())discard();
                else hitch="";
            }
            return;
        }
        missing=0;
        var delta=puller.position().subtract(position());
        double gap=delta.horizontalDistance();
        if(gap<2.55)return;
        double step=Math.min(.75,gap-2.55)/gap;
        Vec3 next=position().add(delta.x*step,0,delta.z*step);
        var ground=BlockPos.containing(next);
        if(!w.hasChunkAt(ground))return;
        for(int rise:new int[]{0,1,-1,-2}){
            var at=ground.above(rise);
            var floor=w.getBlockState(at.below()).getCollisionShape(w,at.below());
            // Let the leading edge climb a step before the axle reaches it.
            if(floor.isEmpty()&&rise!=1)continue;
            double y=floor.isEmpty()?at.getY():at.getY()-1+floor.max(Direction.Axis.Y);
            var stepTo=new Vec3(next.x,y,next.z);
            var box=getBoundingBox().move(stepTo.subtract(position())).deflate(.04);
            if(!w.noCollision(this,box)||w.noCollision(this,box.move(0,-.10,0)))continue;
            setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
            setPos(stepTo);
            return;
        }
    }
}
