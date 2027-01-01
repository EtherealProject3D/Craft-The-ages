package ages.town;

import ages.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Restaurant jobs share the tavern's tray, dish and payment mechanics. Each
 * server reserves a distinct tray station and a cook-facing food counter. */
final class InnService {
    private InnService(){}
    private static final String WASH="cta_inn_basin";
    private static final List<List<String>> DRINKS=List.of(
        List.of("cider","water","milk"),
        List.of("cider","wine","water","milk","apple_juice"),
        List.of("cider","wine","mead","water","milk","apple_juice"));
    static List<String> drinks(Plan p){return DRINKS.get(p.innIndex());}

    // Exclude the grand inn's independent evening bar from restaurant service.
    static boolean bar(Town t,Plan.Lot l,BlockPos pos){
        if(!t.plan.restaurant()||t.plan.innIndex()!=2)return false;
        int v=Hours.v(t,l,pos);
        return Hours.u(t,l,pos)>=7&&v>=9&&v<=15;
    }
    static List<Market.Line> menu(ServerLevel w,Town t){
        var choices=new ArrayList<Market.Line>();
        for(var line:Market.offers(t,Resident.Trade.INNKEEPER))
            if(line.buying()&&!(line.good().item() instanceof Tankards.Drink))choices.add(line);
        var layout=new BarLayout(w,t,t.plan.lots.getFirst());
        for(String key:drinks(t.plan))if(layout.tap(key)!=null)
            choices.add(new Market.Line(Market.goods.get(key),true));
        return choices;
    }
    static boolean tick(ServerLevel w,Resident r,Town t){
        return InnStaff.cook(r)&&InnCooking.tick(w,r,t);
    }

    static BarService reserve(ServerLevel w,Town t,Plan.Lot l,Set<BlockPos> trays,
                              Set<BlockPos> passes,int required,BlockPos from){
        var layout=new BarLayout(w,t,l);
        var tray=layout.nearest((pos,s)->!trays.contains(pos)&&ServingTray.isStation(s)&&!ServingTray.away(s),from);
        if(tray==null)return null;
        BlockPos plating=null;
        if(required>=0){
            plating=layout.nearest((pos,s)->!passes.contains(pos)&&Decor.id(s).equals("kitchen_serving_counter")
                &&w.isEmptyBlock(pos.above())&&layout.reachable(pos.relative(s.getValue(HORIZONTAL_FACING)))
                &&layout.reachable(pos.relative(s.getValue(HORIZONTAL_FACING).getOpposite()))
                &&(required==0||InnPlates.plan(w,layout,pos,required)!=null),tray);
            if(plating==null)return null;
        }
        return new BarService(w,t,l,layout,tray,plating);
    }

    // A persistent display is the queue entry. Never assign the same dish twice.
    static boolean inBasin(ItemDisplay d){return d.entityTags().contains(WASH);}
    static void unload(ServerLevel w,ItemDisplay dish){
        dish.addTag(WASH);
        BarService.retry(w,dish);
    }
    static boolean assignWash(ServerLevel w,Town t,Hours.Site site,ItemDisplay dish,BlockPos approach){
        var crew=w.getEntitiesOfClass(Resident.class,new AABB(approach).inflate(26),
            r->InnStaff.worker(r)&&site.covers(t,r.workplace())&&site.covers(t,r.blockPosition()));
        // Prefer the dishwasher. Else alternate the first choice on each trip
        // between cook and server, leaving busy staff to finish their orders.
        boolean cookFirst=(dish.getId()&1)==0;
        Resident worker=null;
        for(var r:crew){
            if(!InnStaff.cleaningDuty(w,r)||!r.canServeTable()||Dining.active(r)||InnCooking.busy(r))continue;
            if(InnStaff.washer(r)){worker=r;break;}
            if(worker==null||InnStaff.cook(r)==cookFirst)worker=r;
        }
        if(worker==null)return false;
        var lot=site.lot();
        var layout=new BarLayout(w,t,lot);
        var basin=layout.basin(approach);
        if(basin!=null&&crew.stream().anyMatch(r->Dining.washingAt(r,basin)))return false;
        var service=new BarService(w,t,lot,layout,null,null);
        BarService.claim(dish);
        service.wash(dish,basin);
        Dining.startInnJob(w,worker,t,site,service);
        return true;
    }
}
