package ages.town;

import java.util.Comparator;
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
    private long forageAt;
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
    }
    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        forageAt=in.getLongOr("ForageAt",0);
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount%10!=0)return;
        boolean deer=getType()==Wildlife.DEER,bear=getType()==Wildlife.BEAR;
        var attacker=getLastHurtByMob();
        if(!deer&&attacker!=null&&getLastHurtByMobTimestamp()!=lastHit){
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
        if(deer&&danger==null)danger=w.players().stream().filter(p->!p.isSpectator()&&!p.isCreative()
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
