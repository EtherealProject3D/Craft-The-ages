package ages.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import static ages.town.Resident.Trade.*;

/** The conviction belongs to the town. Recognition belongs to the individual witness. */
final class Exile {
    record History(String place,int strikes,int returns){
        static final Codec<History> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.STRING.fieldOf("place").forGetter(History::place),
            Codec.intRange(0,3).fieldOf("strikes").forGetter(History::strikes),
            Codec.intRange(0,2).fieldOf("returns").forGetter(History::returns)
        ).apply(i,History::new));
        boolean banned(){return strikes==3;}
        String status(){return banned()?"Banished · Captures "+returns+"/3":"Strikes "+strikes+"/3";}
    }
    private record Alert(String town,long until){}
    private static AttachmentType<Map<String,History>> RECORD;
    private static AttachmentType<List<String>> KNOWN;
    private static AttachmentType<Alert> ALARM;
    static void register(){
        RECORD=AttachmentRegistry.<Map<String,History>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,History.CODEC)).copyOnDeath()
            .buildAndRegister(Identifier.parse("crafttheages:convictions"));
        KNOWN=AttachmentRegistry.<List<String>>builder()
            .persistent(Codec.STRING.listOf()).buildAndRegister(Identifier.parse("crafttheages:recognition"));
        ALARM=AttachmentRegistry.<Alert>builder()
            .buildAndRegister(Identifier.parse("crafttheages:watch_alarm"));

    }
    static Map<String,History> history(ServerPlayer p){return p.getAttachedOrElse(RECORD,Map.of());}
    private static void save(ServerPlayer p,String town,History entry){
        var updated=new TreeMap<>(history(p));
        updated.put(town,entry);
        p.setAttached(RECORD,Collections.unmodifiableMap(updated));
    }
    static void meet(Resident r,ServerPlayer p){
        if(!Law.eligible(p)||r.getType()!=TownPreview.RESIDENT||r.isSleeping()||!r.hasLineOfSight(p))return;
        var known=r.getAttachedOrElse(KNOWN,List.of());
        if(known.contains(p.getStringUUID()))return;
        var next=new ArrayList<>(known);
        next.add(p.getStringUUID());
        r.setAttached(KNOWN,List.copyOf(next));
    }
    static void served(ServerLevel w,ServerPlayer p,Warrant a){
        var old=history(p).getOrDefault(a.town(),new History(a.place(),0,0));
        var next=new History(a.place(),Math.min(3,old.strikes+1),old.returns);
        save(p,a.town(),next);
        p.removeAttached(ALARM);
        Law.tell(p,a.place()+" · Sentence served. "+next.status());
        if(next.banned()){
            w.getChunkAt(a.square());
            var t=Town.find(w,a.square());
            if(t!=null&&expel(w,p,t,false))return;
            Law.move(w,p,w.getAttachedOrElse(Law.START,w.getRespawnData().pos()),false);
        }else Law.move(w,p,a.square(),false);
    }
    static boolean watchman(Resident r,Town t){
        return r.trade()==GUARD||r.trade()==BARRACKS||r.trade()==INNKEEPER&&!t.has(GUARD);
    }
    static boolean recognizes(Resident r,ServerPlayer p,Town t){
        if(r.getType()!=TownPreview.RESIDENT||!r.isAlive()||r.isSleeping()||r.hometown()==null)return false;
        boolean officer=watchman(r,t);
        if(!officer&&!r.getAttachedOrElse(KNOWN,List.of()).contains(p.getStringUUID()))return false;
        int range=p.isShiftKeyDown()?4:officer?16:10;
        if(p.isInvisible()||r.distanceToSqr(p)>range*range||!r.hasLineOfSight(p))return false;
        var home=Law.home(p,r);
        return home!=null&&home.id.equals(t.id);
    }
    static void observe(ServerPlayer p){
        if(!p.hasAttached(RECORD)||history(p).values().stream().noneMatch(History::banned))return;
        var w=p.level();
        var t=Town.find(w,p.blockPosition());
        var entry=t==null?null:history(p).get(t.id);
        if(entry==null||!entry.banned()||Law.local(p,t)!=null){
            p.removeAttached(ALARM);
            return;
        }
        if(alerted(p,t))return;
        for(var r:w.getEntitiesOfClass(Resident.class,p.getBoundingBox().inflate(16))){
            if(!recognizes(r,p,t))continue;
            p.setAttached(ALARM,new Alert(t.id,w.getGameTime()+400));
            Law.tell(p,r.getName().getString()+" recognized you. The "+t.name+" watch is looking for you!");
            return;
        }
    }
    private static boolean alerted(ServerPlayer p,Town t){
        var alarm=p.getAttached(ALARM);
        return alarm!=null&&alarm.town.equals(t.id)&&p.level().getGameTime()<alarm.until;
    }
    static boolean pursuit(ServerLevel w,Resident r,ServerPlayer p,Town t){
        if(!alerted(p,t)||!watchman(r,t)||Law.local(p,t)!=null||r.distanceToSqr(p)>80*80)return false;
        var here=Town.find(w,p.blockPosition());
        if(here==null||!here.id.equals(t.id))return false;
        r.getLookControl().setLookAt(p,60,45);
        if(r.distanceToSqr(p)>6.25||!r.hasLineOfSight(p))r.getNavigation().moveTo(p,1.1);
        else{
            r.getNavigation().stop();
            var record=history(p).get(t.id);
            if(record==null||!record.banned())return false;
            boolean remote=record.returns==2;
            if(expel(w,p,t,remote)){
                save(p,t.id,new History(t.name,3,remote?0:record.returns+1));
                Law.tell(p,remote?"You wake up in the wilderness. The ban remains.":t.name+" · Expelled again. Capture "+(record.returns+1)+"/3.");
            }
            p.removeAttached(ALARM);
        }
        return true;
    }
    static boolean alarmed(ServerLevel w){return w.players().stream().anyMatch(p->p.hasAttached(ALARM));}

    // Probe generated heights first. Never load a whole ring of wilderness chunks
    // looking for land or move the player to an unchecked ocean/treetop column.
    private static boolean expel(ServerLevel w,ServerPlayer p,Town t,boolean far){
        var rng=w.getRandom();
        double start=rng.nextDouble()*Math.PI*2;
        var source=w.getChunkSource();
        var generator=source.getGenerator();
        int loaded=0;
        for(int i=0;i<48&&loaded<5;i++){
            double angle=start+i*2.39996323;
            double distance=far?3030+rng.nextInt(1941):(t.plan.radius+14+i)/Math.max(Math.abs(Math.cos(angle)),Math.abs(Math.sin(angle)));
            int x=t.x+(int)Math.round(distance*Math.cos(angle)),z=t.z+(int)Math.round(distance*Math.sin(angle));
            if(!w.getWorldBorder().isWithinBounds(new BlockPos(x,0,z)))continue;
            var ground=Heightmap.Types.OCEAN_FLOOR_WG;
            if(generator.getBaseHeight(x,z,ground,w,source.randomState())<
                generator.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,w,source.randomState()))continue;
            loaded++;
            var chunk=w.getChunk(x>>4,z>>4);
            for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
                if(((x+dx)>>4)!=(x>>4)||((z+dz)>>4)!=(z>>4))continue;
                var at=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x+dx,0,z+dz));
                if(!w.getWorldBorder().isWithinBounds(at)||!w.isInWorldBounds(at.above())||
                    !w.isEmptyBlock(at)||!w.isEmptyBlock(at.above())||Town.find(w,at)!=null)continue;
                var floor=chunk.getBlockState(at.below());
                if(!floor.isSolidRender()||!floor.getFluidState().isEmpty()||floor.is(Blocks.MAGMA_BLOCK)
                    ||floor.is(Blocks.CACTUS)||floor.is(Blocks.POWDER_SNOW))continue;
                p.closeContainer();
                if(!Law.move(w,p,at,true))continue;
                if(far){
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,100));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,80,3));
                }
                return true;
            }
        }
        return false;
    }
    private Exile(){}
}
