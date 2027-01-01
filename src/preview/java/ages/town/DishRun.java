package ages.town;

import ages.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One worker owns a return trip. The displays themselves move from place
 * settings to tray to basin, so an interrupted trip cannot duplicate stock. */
final class DishRun {
    private enum Step { FETCH, COLLECT, UNLOAD, RETURN, WASH, STORE }
    private final BarService service;
    private final ServerLevel level;
    private final BlockPos from;
    private final Deque<ItemDisplay> stops=new ArrayDeque<>();
    private final List<ItemDisplay> dishes=new ArrayList<>();
    private final boolean bar;
    private Step step;
    private BlockPos basin,stand;
    private long pause;
    private boolean tray;

    DishRun(BarService service,ItemDisplay first,BlockPos from,boolean bar){
        this.service=service;
        level=service.level;
        this.from=from;
        this.bar=bar;
        stops.add(first);
        BarService.claim(first);
        step=service.pass!=null?Step.FETCH:Step.COLLECT;
    }

    private static boolean plate(ItemDisplay d){return d.getItemStack().is(Ages.item("empty_plate"));}
    static boolean fits(int plates,int cups){
        return cups+(plates+2)/3<=2;
    }
    private void reserve(BlockPos at){
        dishes.removeIf(d->!d.isAlive());
        stops.removeIf(d->!d.isAlive());
        int plates=0;
        for(var d:dishes)if(plate(d))plates++;
        for(var d:stops)if(plate(d))plates++;
        int cups=dishes.size()+stops.size()-plates;
        if(!fits(plates+1,cups)&&!fits(plates,cups+1))return;
        for(var d:service.nearby(at,bar)){
            if(plate(d)){
                if(!fits(plates+1,cups))continue;
                plates++;
            }else{
                if(!fits(plates,cups+1))continue;
                cups++;
            }
            stops.add(d);
            BarService.claim(d);
        }
    }
    private static void scale(ItemDisplay d,float scale){
        d.setTransformation(new com.mojang.math.Transformation(null,null,new Vector3f(scale),null));
    }
    boolean needsTray(){return step==Step.FETCH||tray;}
    boolean carrying(){return step==Step.UNLOAD&&!dishes.isEmpty();}
    void follow(Vec3 base,float yaw){
        if((step==Step.COLLECT||step==Step.UNLOAD)&&!dishes.isEmpty())
            arrange(base.add(0,tray?.055:.08,0),yaw,false);
    }
    // Plates fill a stack before occupying the next column. Cups always
    // get a column of their own, even when collected between two plates.
    private void arrange(Vec3 base,float yaw,boolean inSink){
        var across=Vec3.directionFromRotation(0,yaw-90);
        int cups=0,plates=0;
        for(var dish:dishes){
            boolean plate=plate(dish);
            int slot=plate?plates/3:1-cups++;
            double height=plate?(plates++%3)*(inSink?.029:.034):
                (BarService.vessel(dish.getItemStack())==Vessel.TANKARD?.116:.134);
            double offset=dishes.size()==1?0:(slot-.5)*(inSink?.315:.33);
            dish.snapTo(base.add(across.scale(offset)).add(0,height,0),yaw,0);
        }
    }
    boolean tick(Resident r){
        long now=level.getGameTime();
        if(now<pause)return false;
        // Keepers clear individual places at the rail by hand. A server
        // helping with a backlog can take a full load, as can a lone keeper.
        if(step==Step.FETCH&&bar&&!r.server()
                &&(service.lot.span()==6||service.nearby(from,true).isEmpty()))
            step=Step.COLLECT;
        if(step==Step.FETCH){
            if(!Dining.walk(level,r,service.pass,.85))return false;
            if(!stops.getFirst().isAlive())return true;
            BarService.face(r,service.station);
            tray=service.takeTray(r);
            if(tray)reserve(from);
            step=Step.COLLECT;
        }
        if(step==Step.COLLECT){
            while(!stops.isEmpty()&&!stops.getFirst().isAlive())stops.removeFirst();
            // Take one last look before heading back, including any orders
            // that became ready during the pickup animation.
            if(tray&&stops.isEmpty())reserve(r.blockPosition());
            if(!stops.isEmpty()){
                var d=stops.getFirst();
                if(!Dining.walk(level,r,d.getAttached(BarService.CUP),1.15))return false;
                r.getLookControl().setLookAt(d,80,60);
                r.wave();
                d.removeAttached(BarService.CHAIR);
                // Recover a borrowed cup even after saving during drink prep.
                if(d.getItemStack().getItem() instanceof Tankards.Drink drink)
                    d.setItemStack(new ItemStack(Ages.item(drink.vessel.emptyId)));
                scale(d,plate(d)?.36f:.55f);
                dishes.add(stops.removeFirst());
                if(tray)reserve(r.blockPosition());
                service.follow(r);
                pause=now+8;
                return false;
            }
            if(dishes.isEmpty())return true;
            basin=service.layout.basin(r.blockPosition());
            if(basin==null&&!tray){
                service.wash(dishes.removeFirst(),null);
                step=Step.STORE;
                return false;
            }
            stand=basin==null?service.pickup():service.layout.approach(basin);
            step=Step.UNLOAD;
        }
        if(step==Step.UNLOAD){
            if(!Dining.walk(level,r,stand,.72))return false;
            if(basin!=null&&(!Decor.id(level.getBlockState(basin)).equals("bar_basin")
                ||!level.getBlockState(basin.above()).isAir())){
                basin=null;
                stand=service.pickup();
                return false;
            }
            r.wave();
            if(basin!=null){
                BarService.face(r,basin);
                // Two workers sharing a basin use opposite halves of the water.
                double row=r.server()?.15:-.15;
                for(var dish:dishes)scale(dish,plate(dish)?.33f:.50f);
                arrange(Vec3.atBottomCenterOf(basin).add(0,.945,row),0,true);
            }else{
                // No sink in this room. Set the load down at the pass for towel service.
                var pass=service.station==null?service.town.at(service.lot,2,2,3):service.station;
                arrange(Vec3.atBottomCenterOf(pass).add(0,service.station==null?.01:.135,0),0,false);
            }
            for(var dish:dishes)dish.setAttached(BarService.CUP,stand);
            step=tray?Step.RETURN:Step.WASH;
            pause=now+12;
            return false;
        }
        if(step==Step.RETURN){
            if(!Dining.walk(level,r,service.pass,.84))return false;
            BarService.face(r,service.station);
            r.wave();
            service.returnTray();
            tray=false;
            if(basin!=null&&service.town.plan.restaurant()){
                for(var dish:dishes)InnService.unload(level,dish);
                dishes.clear();
                return true;
            }
            step=Step.WASH;
            pause=now+8;
            return false;
        }
        if(step==Step.WASH){
            dishes.removeIf(d->!d.isAlive());
            if(dishes.isEmpty())return true;
            if(!Dining.walk(level,r,stand,.65))return false;
            // Pick the top plate first. All the others stay visible in the water.
            service.wash(dishes.removeLast(),basin);
            step=Step.STORE;
        }
        if(service.cleaned(r)){
            service.putAway();
            r.wave();
            step=Step.WASH;
            pause=now+8;
            return dishes.isEmpty();
        }
        return false;
    }
    void cancel(){
        for(var dish:stops)BarService.retry(level,dish);
        for(var dish:dishes)BarService.retry(level,dish);
    }
}
