package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static ages.town.Warrant.Crime.*;

final class Law {
    static AttachmentType<Map<String,Warrant>> CASES;
    static AttachmentType<BlockPos> START,STOCK;
    static AttachmentType<Integer> SCENE;
    static AttachmentType<List<String>> NOTICES;
    private static AttachmentType<Mob> LEAD;
    static void register(){
        CASES=AttachmentRegistry.<Map<String,Warrant>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,Warrant.CODEC))
            .buildAndRegister(Identifier.parse("crafttheages:warrants"));
        START=AttachmentRegistry.<BlockPos>builder().persistent(BlockPos.CODEC)
            .buildAndRegister(Identifier.parse("crafttheages:original_spawn"));
        STOCK=AttachmentRegistry.<BlockPos>builder().persistent(BlockPos.CODEC)
            .buildAndRegister(Identifier.parse("crafttheages:livestock"));
        LEAD=AttachmentRegistry.<Mob>builder().buildAndRegister(Identifier.parse("crafttheages:leading"));
        NOTICES=AttachmentRegistry.<List<String>>builder().syncWith(
            net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.apply(net.minecraft.network.codec.ByteBufCodecs.list()),
            AttachmentSyncPredicate.targetOnly()).buildAndRegister(Identifier.parse("crafttheages:law_notes"));
        SCENE=AttachmentRegistry.<Integer>builder()
            .syncWith(net.minecraft.network.codec.ByteBufCodecs.INT,AttachmentSyncPredicate.all())
            .buildAndRegister(Identifier.parse("crafttheages:sentence_scene"));
        Exile.register();
        Bounties.register();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,before,amount,blocked)->{
            if(victim instanceof Resident r&&!(r instanceof Agent)&&r.isAlive()&&!blocked&&amount>0
                &&source.getEntity() instanceof ServerPlayer p)charge(p,home(p,r),attack(r.trade(),amount));
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim,source)->{
            if(!(source.getEntity() instanceof ServerPlayer p)||!eligible(p))return;
            if(victim instanceof Agent)return;
            if(victim instanceof Resident r)charge(p,home(p,r),MURDER);
            else if(victim instanceof Mob m)charge(p,stock(p.level(),m),LIVESTOCK);
        });
        PlayerBlockBreakEvents.BEFORE.register((w,p,pos,state,be)->!held(p));
        UseBlockCallback.EVENT.register((p,w,h,hit)->held(p)?InteractionResult.FAIL:InteractionResult.PASS);
        UseItemCallback.EVENT.register((p,w,h)->held(p)&&!p.getItemInHand(h).has(net.minecraft.core.component.DataComponents.FOOD)
            ?InteractionResult.FAIL:InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((p,w,h,e,hit)->held(p)?InteractionResult.FAIL:InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player,w,hand,e,hit)->{
            if(held(player))return InteractionResult.FAIL;
            if(!(player instanceof ServerPlayer p)||!eligible(p))return InteractionResult.PASS;
            if(e instanceof Mob m&&p.getItemInHand(hand).is(Items.LEAD))p.setAttached(LEAD,m);
            if(hand==InteractionHand.MAIN_HAND&&p.getMainHandItem().isEmpty()&&e instanceof ServerPlayer wanted)
                return Bounties.capture(p,wanted);
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(!w.hasAttached(START))w.setAttached(START,w.getRespawnData().pos());
            for(var p:server.getPlayerList().getPlayers()){
                var m=p.getAttached(LEAD);
                if(m!=null){
                    p.removeAttached(LEAD);
                    if(m.level()==w&&m.getLeashHolder()==p)charge(p,stock(w,m),LIVESTOCK);
                }
                if(w.getGameTime()%10==0&&p.isAlive())tick(w,p);
            }
        });
    }

    static Warrant.Crime attack(Resident.Trade role,float damage){
        if(role==Resident.Trade.GUARD||role==Resident.Trade.BARRACKS)return GUARD_ATTACK;
        return damage>=6?AGGRAVATED:ASSAULT;
    }
    static boolean eligible(ServerPlayer p){
        return !p.isCreative()&&!p.isSpectator()&&p.level()==p.level().getServer().overworld();
    }
    static long day(ServerLevel w){return Math.floorDiv(w.getOverworldClockTime(),24000);}
    static void tell(ServerPlayer p,String msg){p.sendSystemMessage(Component.literal(msg));}
    static boolean officer(Resident r){
        return r!=null&&switch(r.trade()){
            case GUARD,BARRACKS,COURT,BOUNTY->true;
            default->false;
        };
    }
    static Town home(ServerPlayer p,Resident r){
        return r.hometown()==null?null:Town.find(p.level(),r.hometown());
    }
    // Pre-13 stock has no origin. Only adopt the expected species inside a town pen.
    private static Town stock(ServerLevel w,Mob m){
        var origin=m.getAttached(STOCK);
        if(origin!=null)return Town.find(w,origin);
        boolean horse=m.getType()==EntityTypes.HORSE;
        if(!horse&&m.getType()!=EntityTypes.COW&&m.getType()!=EntityTypes.SHEEP)return null;
        var town=Town.find(w,m.blockPosition());
        var role=horse?Resident.Trade.GROOM:Resident.Trade.HERDER;
        if(town==null||!town.has(role))return null;
        var lot=town.plan.lots.get(role.ordinal());
        for(int side:new int[]{1,-1})for(int u=2;u<=lot.span();u++)for(int v=0;v<=1;v++){
            if(!town.at(lot,u*side,1,v).equals(m.blockPosition()))continue;
            m.setAttached(STOCK,m.blockPosition());
            return town;
        }
        return null;
    }
    static Map<String,Warrant> cases(ServerLevel w){return w.getAttachedOrElse(CASES,Map.of());}
    static Warrant local(ServerPlayer p,Town t){return cases(p.level()).get(p.getStringUUID()+"@"+t.id);}
    static void save(ServerLevel w,Warrant a,boolean remove){
        var next=new HashMap<>(cases(w));
        if(remove)next.remove(a.key());else next.put(a.key(),a);
        w.setAttached(CASES,Map.copyOf(next));
    }
    static void charge(ServerPlayer p,Town t,Warrant.Crime crime){
        if(t==null||!eligible(p)||held(p))return;
        var old=local(p,t);
        if(old!=null&&old.crime().severity()>=crime.severity())return;
        Bonds.witnesses(p,t,crime);
        var a=Warrant.issue(p,t,crime);
        save(p.level(),a,false);
        tell(p,"Wanted in "+t.name+" — "+crime.title+" · "+crime.sentence()+". Surrender at the notice board.");
    }
    static boolean held(net.minecraft.world.entity.player.Player player){
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return false;
        var cases=cases(p.level().getServer().overworld());
        if(cases.isEmpty())return false;
        for(var a:cases.values())if(a.held()&&a.user().equals(p.getStringUUID()))return true;
        return false;
    }
    static boolean patrol(ServerLevel w,Resident guard){
        if(guard.tickCount%10!=0)return guard.pursuing;
        guard.pursuing=false;
        if(guard.isSleeping()||cases(w).isEmpty()&&!Exile.alarmed(w))return false;
        var town=Town.find(w,guard.hometown());
        if(town==null||!Exile.watchman(guard,town))return false;
        for(var p:w.players()){
            if(!eligible(p)||!p.isAlive()||held(p))continue;
            if(Exile.pursuit(w,guard,p,town)){guard.pursuing=true;return true;}
            var a=local(p,town);
            if(a==null||a.held()||p.distanceToSqr(guard)>32*32
                    ||!p.blockPosition().closerThan(a.square(),town.plan.radius+12))continue;
            guard.pursuing=true;
            chase(guard,p,a);
            return true;
        }
        return false;
    }
    static void chase(Resident guard,ServerPlayer p,Warrant a){
        guard.getLookControl().setLookAt(p,60,45);
        if(guard.distanceToSqr(p)<=6.25&&guard.hasLineOfSight(p)){
            if(p.level().getGameTime()-a.issued()>=100)arrest(p,a);
            else Commerce.message(p,"Halt! You are wanted in "+a.place());
        }else guard.getNavigation().moveTo(p,1.1);
    }
    private static void journal(ServerLevel w,ServerPlayer p){
        var notes=new ArrayList<String>();
        for(var a:cases(w).values())if(a.user().equals(p.getStringUUID())){
            String status=a.held()&&a.crime()==MURDER?"Public sentence":a.held()?"Dawns left "+Math.max(0,a.release()-day(w)):"Wanted · "+a.crime().sentence();
            notes.add(a.place()+" · Town watch\n"+a.crime().title+"\n"+status+
                "\nBoard "+a.square().getX()+", "+(a.square().getZ()+2));
        }
        Exile.history(p).forEach((id,entry)->notes.add(entry.place()+" · "+id+"\n"+entry.status()+
            (entry.banned()?"\nThe watch and familiar faces can recognize you. Three captures mean exile.":"\nThree sentences bring banishment.")));
        if(p.level()==w){
            var j=Bounties.active(p);
            if(j!=null)notes.add("Bounty · "+j.name()+"\n"+(j.fugitive()?"Search the market":"Wanted player")+
                "\nBoard "+j.board().getX()+", "+j.board().getZ()+"\nRight-click empty-handed before dawn.");
        }
        if(!notes.equals(p.getAttachedOrElse(NOTICES,List.of())))p.setAttached(NOTICES,List.copyOf(notes));
    }

    private static void tick(ServerLevel w,ServerPlayer p){
        if(w.getGameTime()%20==0)journal(w,p);
        if(p.isCreative()||p.isSpectator())return;
        Warrant hunt=null;
        for(var a:cases(w).values()){
            if(!a.user().equals(p.getStringUUID()))continue;
            if(a.held()){
                if(a.crime()==MURDER){
                    if(w.getGameTime()>=a.deadline()||!Council.scenes(w)||!stage(w,p,a))finish(w,p,a);
                    return;
                }
                if(day(w)>=a.release()||w.getGameTime()>=a.deadline()){
                    save(w,a,true);
                    Exile.served(w,p,a);
                }else{
                    if(p.level()!=w||!p.blockPosition().closerThan(a.cell(),a.cell().equals(a.square())?5:1.8))
                        confine(w,p,a);
                    Commerce.message(p,"In custody · "+a.place()+" · "+a.crime().title+" · Dawns left "+(a.release()-day(w)));
                }
                return;
            }
            if(w.getGameTime()-a.issued()>=1200&&(hunt==null||a.issued()<hunt.issued()))hunt=a;
        }
        if(p.level()==w){
            Exile.observe(p);
            Bounties.tick(p,hunt);
        }
    }

    static boolean arrest(ServerPlayer p,Warrant a){
        var w=p.level();
        if(!eligible(p)||!p.isAlive()||held(p)||a.held()||cases(w).get(a.key())!=a||!a.user().equals(p.getStringUUID()))return false;
        p.closeContainer();
        if(a.crime()==MURDER){
            var at=a.square().offset(8,1,-4);
            var scene=new Warrant(a.user(),a.name(),a.town(),a.place(),a.square(),at,MURDER,
                a.issued(),Long.MAX_VALUE,w.getGameTime()+60);
            if(Council.scenes(w)&&stage(w,p,scene))save(w,scene,false);
            else finish(w,p,a);
        }else{
            var sentence=a.sentence(w);
            save(w,sentence,false);
            confine(w,p,sentence);
            tell(p,a.place()+" · "+a.crime().title+" · "+a.crime().sentence()+". Release at dawn.");
        }
        return true;
    }
    private static boolean stage(ServerLevel w,ServerPlayer p,Warrant a){
        var at=a.cell();
        w.getChunkAt(at);
        var t=Town.find(w,at);
        if(t==null||!t.id.equals(a.town())||t.plan.layout<14)return false;
        boolean axe=t.plan.hasHeadsman();
        var prop=at.north().above(axe?0:1);
        if(!w.getBlockState(prop).is(axe?net.minecraft.world.level.block.Blocks.STRIPPED_DARK_OAK_LOG:
            net.minecraft.world.level.block.Blocks.IRON_CHAIN))return false;
        if(!move(w,p,at,true,axe?180:0))return false;
        p.setYHeadRot(axe?180:0);
        if(!p.hasAttached(SCENE))tell(p,t.name+(axe?" · The headsman's block":" · The gallows"));
        // A signed countdown also lets a late observer join the right scene.
        p.setAttached(SCENE,(axe?1:-1)*(int)(a.deadline()-w.getGameTime()));
        return true;
    }
    private static void finish(ServerLevel w,ServerPlayer p,Warrant a){
        p.removeAttached(SCENE);
        move(w,p,w.getAttachedOrElse(START,w.getRespawnData().pos()),false);
        save(w,a,true);
        tell(p,a.place()+" · Capital sentence carried out. Returned to the world starting point.");
    }
    private static void confine(ServerLevel w,ServerPlayer p,Warrant sentence){
        if(!move(w,p,sentence.cell(),true)){
            save(w,sentence.atSquare(),false);
            move(w,p,sentence.square(),false);
            tell(p,"Cell unavailable. Remain in the market square.");
        }
    }
    static boolean move(ServerLevel w,ServerPlayer p,BlockPos pos,boolean jail){
        return move(w,p,pos,jail,p.getYRot());
    }
    private static boolean move(ServerLevel w,ServerPlayer p,BlockPos pos,boolean jail,float yaw){
        w.getChunkAt(pos);
        p.stopRiding();
        p.resetFallDistance();
        for(int dy=0;dy<=(jail?0:2);dy++){
            var at=pos.above(dy);
            var point=Vec3.atBottomCenterOf(at);
            if(w.getBlockState(at).getBlock() instanceof AbstractBedBlock)point=point.add(0,0.58,0);
            else if(w.getBlockState(at.below()).isAir())continue;
            if(w.noCollision(p,p.getBoundingBox().move(point.subtract(p.position())))){
                p.teleportTo(w,point.x,point.y,point.z,Set.of(),yaw,0,false);
                return true;
            }
        }
        if(jail)return false;
        // A player may have rebuilt the cell or the market since sentencing.
        var top=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
        p.teleportTo(w,top.getX()+0.5,top.getY(),top.getZ()+0.5,Set.of(),p.getYRot(),0,false);
        return true;
    }
}
