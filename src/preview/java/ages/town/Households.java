package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.*;

// Vacant posts retain the original survey, never a live entity reference.
final class Households {
    private static final AttachmentType<Map<String,List<BlockPos>>> JOBS=AttachmentRegistry.<Map<String,List<BlockPos>>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,BlockPos.CODEC.listOf())).buildAndRegister(Identifier.parse("crafttheages:vacancies"));
    private static final AttachmentType<String> WARNING=AttachmentRegistry.<String>builder()
        .buildAndRegister(Identifier.parse("crafttheages:warning"));
    static void register(){
        Bonds.register();
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source)->{
            if(!(entity instanceof Resident r)||r.getType()!=TownPreview.RESIDENT||r.hometown()==null||!(r.level() instanceof ServerLevel w))return;
            Enterprise.death(w,r);
            var map=new HashMap<>(w.getAttachedOrElse(JOBS,Map.of()));
            map.put((Law.day(w)+1)+":"+r.trade()+":"+r.hometown().asLong(),r.post());
            w.setAttached(JOBS,Map.copyOf(map));
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%200!=0||!w.hasAttached(JOBS))return;
            var map=new HashMap<>(w.getAttached(JOBS));
            for(var e:map.entrySet()){
                var data=e.getKey().split(":");
                var a=e.getValue();
                if(Long.parseLong(data[0])>Law.day(w)||!w.hasChunkAt(a.getFirst()))continue;
                var successor=TownPreview.RESIDENT.create(w,EntitySpawnReason.EVENT);
                if(successor==null)continue;
                successor.moveIn(Resident.Trade.valueOf(data[1]),w.getRandom().nextLong(),a.get(0),a.get(1),a.get(2),a.get(3),a.get(4),a.size()>5?a.get(5):null);
                if(!w.noCollision(successor)||!w.addFreshEntity(successor))continue;
                map.remove(e.getKey());
                if(map.isEmpty())w.removeAttached(JOBS);else w.setAttached(JOBS,Map.copyOf(map));
                break;
            }
        });
    }
    static void warning(ServerPlayer p,Town town,boolean damage){
        if(!Law.eligible(p)||Law.local(p,town)!=null)return;
        var witness=p.level().getEntitiesOfClass(Resident.class,p.getBoundingBox().inflate(14),
            r->Bonds.witness(r,p,town)).stream().findFirst().orElse(null);
        if(witness==null)return;
        String prefix=town.id+"."+damage+".";
        long now=p.level().getGameTime();
        var last=p.getAttachedOrElse(WARNING,"");
        if(last.startsWith(prefix)){
            long elapsed=now-Long.parseLong(last.substring(prefix.length()));
            if(elapsed<20)return;
            if(elapsed<300){
                p.removeAttached(WARNING);
                var b=Ledger.read(p.level(),town);
                var next=b.copy(b.day());
                next.claims().put("evidence."+p.getStringUUID(),"Witness · "+witness.getName().getString());
                next.save(p.level(),town);
                Law.charge(p,town,damage?Warrant.Crime.DAMAGE:Warrant.Crime.TRESPASS);
                return;
            }
        }
        p.setAttached(WARNING,prefix+now);
        Law.tell(p,"A witness warns you. Repeat this attempt within 15 seconds and the watch will be called.");
    }
    static void tend(ServerLevel w,BlockPos work){
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            var pos=work.offset(x,0,z);
            if(!w.hasChunkAt(pos))continue;
            var state=w.getBlockState(pos);
            if(state.getBlock() instanceof CropBlock crop&&!crop.isMaxAge(state)){
                w.setBlock(pos,crop.getStateForAge(crop.getAge(state)+1),2);
                return;
            }
        }
    }
}
