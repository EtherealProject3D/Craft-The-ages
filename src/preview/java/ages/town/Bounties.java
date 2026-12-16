package ages.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;

final class Bounties {
    static final int FEE=8;
    record Job(BlockPos board,long day,String target,long issued,String name){
        static final Codec<Job> CODEC=RecordCodecBuilder.create(i->i.group(
            BlockPos.CODEC.fieldOf("board").forGetter(Job::board),
            Codec.LONG.fieldOf("day").forGetter(Job::day),
            Codec.STRING.fieldOf("target").forGetter(Job::target),
            Codec.LONG.fieldOf("issued").forGetter(Job::issued),
            Codec.STRING.fieldOf("name").forGetter(Job::name)
        ).apply(i,Job::new));
        boolean fugitive(){return target.isEmpty();}
    }
    private static AttachmentType<Job> CONTRACT;
    static AttachmentType<Agent> PURSUER,QUARRY;
    static void register(){
        CONTRACT=AttachmentRegistry.<Job>builder().persistent(Job.CODEC).copyOnDeath()
            .buildAndRegister(Identifier.parse("crafttheages:bounty"));
        PURSUER=AttachmentRegistry.<Agent>builder().buildAndRegister(Identifier.parse("crafttheages:pursuer"));
        QUARRY=AttachmentRegistry.<Agent>builder().buildAndRegister(Identifier.parse("crafttheages:quarry"));
    }
    static Job active(ServerPlayer p){
        var j=p.getAttached(CONTRACT);
        if(j==null)return null;
        var a=Law.cases(p.level()).get(j.target);
        if(j.day!=Law.day(p.level())||!j.fugitive()&&(a==null||a.held()||a.issued()!=j.issued)){
            p.removeAttached(CONTRACT);
            return null;
        }
        return j;
    }
    static String name(Town t,long day){
        String[] names={"Corin Ash","Kit Barrow","Dara Holt","Wren Finch","Ned Crow","Ida Frost","Ben Pike","Mae Bell"};
        return names[Math.floorMod(t.plan.seed+day,names.length)];
    }
    static String paid(ServerPlayer p){return "bounty."+p.getStringUUID();}
    static String take(ServerPlayer p,Town t,Warrant a){
        if(!Law.eligible(p)||Law.local(p,t)!=null)return "Only free survival players in good standing.";
        if(active(p)!=null)return "Finish or abandon your current bounty.";
        if(Ledger.read(p.level(),t).claims().containsKey(paid(p)))return "Already paid here today.";
        if(a!=null&&(a.held()||Law.cases(p.level()).get(a.key())!=a||!a.town().equals(t.id)))return "Warrant expired.";
        long day=Law.day(p.level());
        var j=new Job(new BlockPos(t.x-4,t.plan.base+2,t.z+3),day,a==null?"":a.key(),
            a==null?0:a.issued(),a==null?name(t,day):a.name());
        p.setAttached(CONTRACT,j);
        return j.name+" · "+(a==null?"Search the square":"Find this player")+" before dawn.";
    }
    static String cancel(ServerPlayer p){
        p.removeAttached(CONTRACT);
        return "Bounty abandoned.";
    }
    static void tick(ServerPlayer p,Warrant hunt){
        var j=active(p);
        if(p.level().getGameTime()%40!=0)return;
        if(hunt!=null)Agent.ensure(p,hunt,null);
        if(j!=null&&j.fugitive()&&p.blockPosition().closerThan(j.board,52))Agent.ensure(p,null,j);
    }
    static InteractionResult capture(ServerPlayer p,Entity e){
        var j=active(p);
        if(j==null||!Law.eligible(p)||Law.held(p)||!p.getMainHandItem().isEmpty()
            ||!e.isAlive()||p==e||e.level()!=p.level()||p.distanceToSqr(e)>12.25||!p.hasLineOfSight(e))
            return InteractionResult.PASS;
        var a=Law.cases(p.level()).get(j.target);
        if(j.fugitive()){
            if(e!=p.getAttached(QUARRY)||!(e instanceof Agent agent)||agent.job!=j)return InteractionResult.PASS;
        }else if(!(e instanceof ServerPlayer)||!e.getStringUUID().equals(a.user()))return InteractionResult.PASS;

        var w=p.level();
        w.getChunkAt(j.board);
        var t=Town.find(w,j.board);
        if(t==null||Law.local(p,t)!=null){
            Commerce.message(p,"Clear your local warrant first.");
            return InteractionResult.FAIL;
        }
        var book=Ledger.read(w,t);
        if(book.claims().containsKey(paid(p)))return InteractionResult.FAIL;
        int reward=j.fugitive()?FEE:a.reward();
        var purse=new Purse(p);
        if(!purse.earn(reward)){
            Commerce.message(p,Purse.FULL);
            return InteractionResult.FAIL;
        }
        if(j.fugitive())e.discard();
        else if(!Law.arrest((ServerPlayer)e,a))return InteractionResult.FAIL;
        var next=book.copy(book.day());
        next.claims().put(paid(p),j.name);
        next.save(w,t);
        purse.commit();
        p.removeAttached(CONTRACT);
        Law.tell(p,t.name+" · Captured "+j.name+" · Paid "+reward+" nickel.");
        return InteractionResult.SUCCESS;
    }
}
