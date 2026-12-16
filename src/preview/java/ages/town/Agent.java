package ages.town;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

// Transient actors. Only the warrant and the accepted contract are saved.
// Losing an actor on chunk unload never creates a second payable contract.
final class Agent extends Resident {
    private ServerPlayer owner;
    private Warrant warrant;
    Bounties.Job job;

    Agent(EntityType<? extends Agent> type,Level w){super(type,w);}

    static void ensure(ServerPlayer p,Warrant a,Bounties.Job j){
        var w=p.level();
        var key=a!=null?Bounties.PURSUER:Bounties.QUARRY;
        var old=p.getAttached(key);
        if(old!=null&&old.isAlive()&&old.warrant==a&&old.job==j&&old.distanceToSqr(p)<64*64)return;
        if(old!=null)old.discard();
        var actor=TownPreview.AGENT.create(w,EntitySpawnReason.EVENT);
        if(actor==null)return;
        actor.owner=p;
        actor.warrant=a;
        actor.job=j;
        actor.uniform(a!=null?Trade.BARRACKS:Trade.TANNERY);
        actor.setCustomName(Component.literal(a!=null?"Bounty hunter · "+a.place():j.name()+" · Fugitive"));
        actor.setCustomNameVisible(true);
        var center=a!=null?p.blockPosition():j.board();
        for(int i=0;i<32;i++){
            double angle=w.getRandom().nextDouble()*Math.PI*2;
            int radius=(a!=null?14:6)+w.getRandom().nextInt(6);
            var pos=center.offset((int)(radius*Math.cos(angle)),0,(int)(radius*Math.sin(angle)));
            if(!w.hasChunkAt(pos))continue;
            BlockPos floor=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
            if(Math.abs(floor.getY()-center.getY())>4||!w.getFluidState(floor.below()).isEmpty()
                ||!w.getBlockState(floor.below()).isSolidRender())continue;
            actor.snapTo(floor,0,0);
            if(!w.noCollision(actor))continue;
            if(w.addFreshEntity(actor)){
                p.setAttached(key,actor);
                Law.tell(p,a==null?j.name()+" was seen near the notice board. Right-click empty-handed.":
                    "A bounty hunter from "+a.place()+" is close by.");
            }
            return;
        }
    }

    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(tickCount%10!=0)return;
        if(owner==null||owner.isRemoved()||!Law.eligible(owner)||owner.level()!=w||Law.held(owner)
            ||!owner.isAlive()||distanceToSqr(owner)>64*64){
            discard();
            return;
        }
        if(warrant!=null){
            if(owner.getAttached(Bounties.PURSUER)!=this||Law.cases(w).get(warrant.key())!=warrant)discard();
            else Law.chase(this,owner,warrant);
        }else if(owner.getAttached(Bounties.QUARRY)!=this||Bounties.active(owner)!=job)discard();
        else if(tickCount%40==0){
            var board=job.board();
            int dx=w.getRandom().nextInt(17)-8,dz=w.getRandom().nextInt(17)-8;
            getNavigation().moveTo(board.getX()+dx,board.getY()-1,board.getZ()+dz,0.85);
        }
    }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand==InteractionHand.MAIN_HAND&&player instanceof ServerPlayer p){
            if(warrant!=null)Commerce.message(p,"Bounty hunter · "+warrant.place());
            else if(Bounties.capture(p,this)==InteractionResult.PASS)Commerce.message(p,"Only the assigned hunter can capture me, empty-handed.");
        }
        return InteractionResult.SUCCESS;
    }
}
