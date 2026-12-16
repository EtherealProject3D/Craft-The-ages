package ages.town;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.*;

final class Bandit extends Resident {
    private static final Identifier ID=Identifier.parse("crafttheages:bandit");
    static final EntityType<Bandit> TYPE=EntityType.Builder.of(Bandit::new,MobCategory.MISC)
        .sized(0.6f,1.8f).eyeHeight(1.62f).clientTrackingRange(10).noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,ID));
    static final AttachmentType<String> PROOF=AttachmentRegistry.<String>builder().persistent(Codec.STRING)
        .copyOnDeath().syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:outlaw_capture"));
    static final int REWARD=12;
    private BlockPos camp;
    private java.util.UUID warned;
    private int deadline;
    Bandit(EntityType<? extends Bandit> type,Level level){
        super(type,level);
        uniform(Trade.BANDIT);
    }
    static void register(){
        Registry.register(BuiltInRegistries.ENTITY_TYPE,ID,TYPE);
        FabricDefaultAttributeRegistry.register(TYPE,Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,0.26)
            .add(Attributes.FOLLOW_RANGE,24).add(Attributes.MAX_HEALTH,16).add(Attributes.ATTACK_DAMAGE,2));
    }
    static boolean enabled(ServerLevel w){
        return ages.Ages.monsterRate.applyAsInt(w)>0&&w.getDifficulty()!=Difficulty.PEACEFUL
            &&w.getGameRules().get(GameRules.SPAWN_MOBS)&&w.getGameRules().get(GameRules.SPAWN_MONSTERS);
    }
    void guard(BlockPos pos,boolean highwayman){
        camp=pos;
        uniform(highwayman?Trade.HIGHWAYMAN:Trade.BANDIT);
        setCustomName(Component.literal(highwayman?"Highwayman":"Bandit"));
    }
    @Override protected void addAdditionalSaveData(ValueOutput out){
        super.addAdditionalSaveData(out);
        if(camp!=null)out.store("Camp",BlockPos.CODEC,camp);
        out.putString("Profession",trade().name());
    }
    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        camp=in.read("Camp",BlockPos.CODEC).orElse(null);
    }
    @Override protected void registerGoals(){
        super.registerGoals();
        goalSelector.addGoal(1,new MeleeAttackGoal(this,1.05,false));
    }
    private boolean intruder(ServerPlayer p,int radius){
        return p.isAlive()&&Law.eligible(p)&&!Law.held(p)&&camp.distSqr(p.blockPosition())<=radius*radius;
    }
    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount%10!=0)return;
        if(!enabled(w)){setTarget(null);warned=null;getNavigation().stop();return;}
        if(camp==null)guard(blockPosition(),false);
        var pos=blockPosition();
        if(getTarget() instanceof ServerPlayer target&&intruder(target,16)&&camp.distSqr(pos)<324)return;
        if(getTarget()!=null){
            setTarget(null);
            getNavigation().stop();
        }
        var visitor=w.players().stream().filter(p->intruder(p,12)&&hasLineOfSight(p))
            .min(java.util.Comparator.comparingDouble(p->distanceToSqr(p))).orElse(null);
        if(visitor==null)warned=null;
        else if(!visitor.getUUID().equals(warned)){
            warned=visitor.getUUID();
            deadline=tickCount+80;
            Law.tell(visitor,trade().title+" — Keep away from our fire! Leave now.");
        }else if(tickCount>=deadline&&intruder(visitor,trade()==Trade.HIGHWAYMAN?9:6)&&camp.distSqr(pos)<324){
            setTarget(visitor);
            return;
        }
        if(camp.distSqr(pos)>25||trade()==Trade.HIGHWAYMAN&&tickCount%100==0){
            int side=trade()==Trade.HIGHWAYMAN?(tickCount/100%2==0?4:-4):-2;
            getNavigation().moveTo(camp.getX()+side+0.5,camp.getY(),camp.getZ()+1.5,0.9);
        }
    }
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand==InteractionHand.MAIN_HAND&&player instanceof ServerPlayer p&&Law.eligible(p)&&!Law.held(p)
                &&isAlive()&&enabled(p.level())&&distanceToSqr(p)<=16&&hasLineOfSight(p)){
            if(!p.getMainHandItem().isEmpty())Law.tell(p,"Right-click with an empty hand to detain this outlaw.");
            else if(p.hasAttached(PROOF))Law.tell(p,"Report your last capture to the town watch first.");
            else {
                p.setAttached(PROOF,trade().title);
                discard();
                Law.tell(p,"Captured a "+trade().title+". Report to a town watch for "+REWARD+" nickel.");
            }
        }
        return InteractionResult.SUCCESS;
    }
}
