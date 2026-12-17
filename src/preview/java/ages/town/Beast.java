package ages.town;

import java.util.Comparator;
import net.minecraft.network.syncher.*;
import net.minecraft.world.*;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;

final class Beast extends PathfinderMob implements ages.Ages.GameAnimal {
    private int lastHit,chase;
    private long forageAt,readyAt,fedUntil,grownAt;
    private static final EntityDataAccessor<Boolean> YOUNG=SynchedEntityData.defineId(Beast.class,EntityDataSerializers.BOOLEAN);
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(YOUNG,false);
    }
    @Override public boolean isBaby(){return getEntityData().get(YOUNG);}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key.equals(YOUNG))refreshDimensions();
    }
    @Override protected InteractionResult mobInteract(Player user,InteractionHand hand){
        var food=getType()==Wildlife.DEER?Items.WHEAT:Items.CARROT;
        if(getType()==Wildlife.BEAR||!user.getItemInHand(hand).is(food))return super.mobInteract(user,hand);
        if(!(level() instanceof ServerLevel w))return InteractionResult.SUCCESS;
        long now=w.getGameTime();
        if(isBaby()||readyAt>now||fedUntil>now||getTarget()!=null)return InteractionResult.FAIL;
        if(w.getEntitiesOfClass(Beast.class,getBoundingBox().inflate(24)).size()>=w.getAttachedOrElse(Council.HERDS,8))return InteractionResult.FAIL;
        if(!user.isCreative())user.getItemInHand(hand).shrink(1);
        fedUntil=now+600;
        w.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,getX(),getY()+1,getZ(),3,.2,.2,.2,0);
        for(var mate:w.getEntitiesOfClass(Beast.class,getBoundingBox().inflate(6),
            b->b!=this&&b.getType()==getType()&&b.fedUntil>now&&b.isAlive()&&hasLineOfSight(b))){
            var child=(Beast)getType().create(w,EntitySpawnReason.BREEDING);
            if(child==null)break;
            child.setPersistenceRequired();
            child.grownAt=now+24000;
            child.getEntityData().set(YOUNG,true);
            child.snapTo(position());
            if(w.noCollision(child)&&w.addFreshEntity(child)){
                readyAt=mate.readyAt=now+12000;
                fedUntil=mate.fedUntil=0;
            }
            break;
        }
        return InteractionResult.SUCCESS;
    }
    Beast(EntityType<? extends Beast> type,Level level){super(type,level);}
    public String species(){return getType()==Wildlife.DEER?"deer":getType()==Wildlife.BOAR?"boar":"bear";}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        if(getType()!=Wildlife.DEER)goalSelector.addGoal(1,new MeleeAttackGoal(this,1.28,false));
        goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,0.82));
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,8));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){
        super.addAdditionalSaveData(out);
        out.putLong("ForageAt",forageAt);
        out.putLong("ReadyAt",readyAt);
        out.putLong("GrownAt",grownAt);
    }
    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        forageAt=in.getLongOr("ForageAt",0);
        readyAt=in.getLongOr("ReadyAt",0);
        grownAt=in.getLongOr("GrownAt",0);
        getEntityData().set(YOUNG,grownAt>0);
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount%80==0)Frontier.track(w,this);
        if(tickCount%10!=0)return;
        if(isBaby()&&w.getGameTime()>=grownAt){grownAt=0;getEntityData().set(YOUNG,false);}
        boolean deer=getType()==Wildlife.DEER,bear=getType()==Wildlife.BEAR;
        var attacker=getLastHurtByMob();
        if(!isBaby()&&!deer&&attacker!=null&&getLastHurtByMobTimestamp()!=lastHit){
            lastHit=getLastHurtByMobTimestamp();
            if(canAttack(attacker)&&!(attacker instanceof Player&&w.getDifficulty()==Difficulty.PEACEFUL)){
                setTarget(attacker);
                chase=tickCount+160;
            }
        }
        var target=getTarget();
        if(target!=null){
            if(tickCount<chase&&canAttack(target)&&distanceToSqr(target)<576
                &&!(target instanceof Player&&w.getDifficulty()==Difficulty.PEACEFUL))return;
            setTarget(null);
            getNavigation().stop();
        }
        if(bear&&forageAt>w.getGameTime())return;
        var herd=w.getEntitiesOfClass(Beast.class,getBoundingBox().inflate(18),b->b!=this&&b.isAlive());
        if(bear){
            var prey=herd.stream().filter(b->b.getType()!=Wildlife.BEAR&&!b.hasCustomName()&&!b.isLeashed()
                &&hasLineOfSight(b)&&Town.find(w,b.blockPosition())==null)
                .min(Comparator.comparingDouble(b->distanceToSqr(b))).orElse(null);
            if(prey!=null){
                setTarget(prey);
                chase=tickCount+240;
                forageAt=w.getGameTime()+6000;
            }
            return;
        }
        LivingEntity danger=herd.stream().filter(b->b.getType()==Wildlife.BEAR&&distanceToSqr(b)<100)
            .findFirst().orElse(null);
        if(deer&&danger==null)danger=w.getEntitiesOfClass(Mob.class,getBoundingBox().inflate(10),
            m->(m.getType()==EntityTypes.WOLF||isBaby()&&m.getType()==EntityTypes.FOX)&&hasLineOfSight(m))
            .stream().findFirst().orElse(null);
        if(deer&&danger==null&&fedUntil<w.getGameTime())danger=w.players().stream().filter(p->!p.isSpectator()&&!p.isCreative()&&!p.getMainHandItem().is(Items.WHEAT)
            &&distanceToSqr(p)<(p.isShiftKeyDown()?16:144)&&hasLineOfSight(p))
            .min(Comparator.comparingDouble(p->distanceToSqr(p))).orElse(null);
        if(danger!=null){
            var path=DefaultRandomPos.getPosAway(this,12,5,danger.position());
            if(path!=null)getNavigation().moveTo(path.x,path.y,path.z,1.46);
        }else if(tickCount%40==0&&getNavigation().isDone()){
            herd.stream().filter(b->b.getType()==getType()&&b.getId()<getId())
                .min(Comparator.comparingInt(Entity::getId)).filter(b->distanceToSqr(b)>49)
                .ifPresent(b->getNavigation().moveTo(b,0.96));
        }
    }
}
