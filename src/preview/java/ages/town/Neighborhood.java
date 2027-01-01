package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

// The street population is a projection of a town's daily roster. Shopkeepers
// and their families stay persistent. Extras are rebuilt at the current hour,
// never chunk-loaded or saved as extra permanent workers or witnesses.
final class Neighborhood {
    private static final Map<Town,Neighborhood> cache=new WeakHashMap<>();
    static Neighborhood of(Town town){return cache.computeIfAbsent(town,Neighborhood::new);}
    final int locals,travelers,staff;
    final List<BlockPos> streets=new ArrayList<>(),edge=new ArrayList<>(),homes=new ArrayList<>(),square=new ArrayList<>();
    private Neighborhood(Town t){
        int permanent=0;
        for(var site:t.premises){
            var l=site.lot();
            permanent++;
            if(site.role()==Resident.Trade.INNKEEPER&&l.span()>=4&&l.depth()>=9
                ||site.role()==Resident.Trade.TAVERN&&l.span()==6)permanent++;
            if(site.role()==Resident.Trade.TOWNHOUSE||site.role()==Resident.Trade.MANOR
                    ||site.role()==Resident.Trade.FARMSTEAD)homes.add(t.at(l,0,1,site.front()-2));
        }
        // The grand inn also has a bartender within the inn's own premises.
        staff=t.plan.restaurant()?InnStaff.count(t):permanent+(t.plan.innIndex()==2?1:0);
        int rank=t.rank();
        // Each workshop has one venue. Leave room for players at the tables.
        if(t.plan.innWorkshop()){
            locals=2+t.plan.innIndex();
            travelers=1+t.plan.innIndex();
        }else if(t.plan.tavernWorkshop()){
            locals=t.plan.taverns.getFirst().depth()/3;
            travelers=0;
        }else{
            locals=Math.max(3,new int[]{10,16,29,51,78,108}[rank]-permanent);
            travelers=new int[]{2,3,6,12,19,31}[rank];
        }
        for(var e:t.plan.paving.entrySet()){
            var key=e.getKey();
            int radius=Math.max(Math.abs(key.x()),Math.abs(key.z()));
            if(radius<=2||t.plan.rises.containsKey(key))continue;
            var point=new BlockPos(t.x+key.x(),e.getValue()+1,t.z+key.z());
            if(t.premises.stream().anyMatch(site->point.distSqr(site.exit(t))<2))continue;
            streets.add(point);
            if(radius>=t.plan.radius*.64)edge.add(point);
            if(radius<=6)square.add(point);
        }
        if(edge.isEmpty())edge.addAll(streets);
        if(homes.isEmpty())homes.addAll(edge);
    }
    // Arrive from the roads over the morning. Some travelers break their
    // journey overnight and reappear at the inn the following morning.
    static int arrival(int id,boolean local){return local?Math.floorMod(id*573,1600):350+Math.floorMod(id*1499,4600);}
    static int departure(int id,boolean local){
        return local?12800+Math.floorMod(id*991,6200):13500+Math.floorMod(id*1307,6400);
    }
    static boolean active(int id,boolean local,int time){return time>=arrival(id,local)&&time<departure(id,local);}

    static BlockPos free(ServerLevel w,List<BlockPos> points,int pick,Visitor v,boolean spawn){
        int size=points.size();
        for(int n=0;n<Math.min(size,12);n++){
            var pos=points.get(Math.floorMod(pick+17*n,size));
            if(!w.hasChunkAt(pos)||v!=null&&pos.distSqr(v.blockPosition())>48*48)continue;
            if(spawn&&w.players().stream().anyMatch(p->p.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<64))continue;
            if(FootTraffic.open(w,pos,v))return pos;
        }
        return null;
    }
}
