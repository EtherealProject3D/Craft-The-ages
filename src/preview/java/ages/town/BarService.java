package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Each borrowed mug is either on a shelf, in a drink stack or on a display.
 * The approach saved on the display lets another shift collect it after a reload. */
final class BarService {
    private static final AttachmentType<BlockPos> CUP=AttachmentRegistry.<BlockPos>builder()
        .persistent(BlockPos.CODEC).buildAndRegister(Identifier.parse("crafttheages:cup_return"));
    private static final Map<Display.ItemDisplay,Long> waiting=new WeakHashMap<>();

    static void register(){
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{
            if(e instanceof Display.ItemDisplay d&&d.getAttached(CUP)!=null)waiting.put(d,w.getGameTime()+40);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e,w)->{
            if(e instanceof Display.ItemDisplay d)waiting.remove(d);
            if(e instanceof Resident r)Dining.release(w,r);
        });
        ServerTickEvents.END_LEVEL_TICK.register(w->{
            if(waiting.isEmpty()||w.getGameTime()%20!=0)return;
            for(var d:List.copyOf(waiting.keySet())){
                if(d.level()!=w||!d.isAlive()||waiting.getOrDefault(d,Long.MAX_VALUE)>w.getGameTime())continue;
                var at=d.getAttached(CUP);
                if(at!=null&&Dining.collect(w,d,at))waiting.remove(d);
            }
        });
    }

    static void retry(ServerLevel w,Display.ItemDisplay item){
        if(item.isAlive())waiting.put(item,w.getGameTime()+80);
    }
    private static Display.ItemDisplay display(ServerLevel w,ItemStack item,Vec3 at,float scale,boolean flat,BlockPos cup){
        var d=cup!=null?new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w):
            new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w){
                @Override public boolean shouldBeSaved(){return false;}
            };
        if(cup!=null)d.setAttached(CUP,cup);
        d.setItemStack(item);
        d.setItemTransform(ItemDisplayContext.NONE);
        d.setPosRotInterpolationDuration(2);
        var rotation=new Quaternionf();
        if(flat)rotation.rotateX((float)Math.PI/2);
        d.setTransformation(new com.mojang.math.Transformation(null,rotation,new Vector3f(scale),null));
        d.snapTo(at);
        return w.addFreshEntity(d)?d:null;
    }

    static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach){
        var edge=Vec3.atLowerCornerOf(chair.subtract(top)).normalize();
        var place=Vec3.atBottomCenterOf(top).add(edge.scale(.346)).add(0,1.18,0);
        // Two glasses fit side by side on a guest's edge. Another one can
        // stay in their inventory until the keeper has cleared the space.
        for(double shift:new double[]{-.155,.155}){
            var pos=place.add(edge.z*shift,0,-edge.x*shift);
            if(!w.getEntitiesOfClass(Display.ItemDisplay.class,AABB.ofSize(pos,.4,.4,.4),
                d->d.getAttached(CUP)!=null&&d.distanceToSqr(pos)<.08).isEmpty())continue;
            return display(w,new ItemStack(Ages.item("empty_tankard")),pos,.72f,false,approach)!=null;
        }
        return false;
    }

    final Town town;
    final Plan.Lot lot;
    final BlockPos station;
    private final ServerLevel level;
    private final List<Display.ItemDisplay> cups=new ArrayList<>(),plates=new ArrayList<>();
    private Display.ItemDisplay tray;
    private int filled;
    private long ready;
    private boolean loading;

    BarService(ServerLevel w,Town town,Plan.Lot lot){
        this.town=town;this.lot=lot;level=w;
        station=Taproom.trayStation(town,lot);
        if(station==null)return;
        var state=w.getBlockState(station);
        // Older footprints have a decorated tray, a mug or an unused pass.
        if(!ServingTray.isStation(state)&&BarCounter.count(w.getBlockState(station.below()))>=0
                &&(state.isAir()||state.getBlock() instanceof ServingTray||Decor.id(state).equals("copper_tankard")))
            w.setBlockAndUpdate(station,Taproom.trayState(town,lot));
    }
    BlockPos aisle(BlockPos bar){
        return town.at(lot,3,1,Hours.v(town,lot,bar));
    }
    BlockPos pickup(){
        if(station==null)return town.at(lot,3,1,3);
        int row=Hours.v(town,lot,station);
        if(Hours.u(town,lot,station)==1)return town.at(lot,2,1,row+(row==2?-1:1));
        return aisle(station);
    }
    private static void face(Resident r,BlockPos at){
        r.getLookControl().setLookAt(at.getX()+.5,at.getY()+.55,at.getZ()+.5,90,60);
    }
    private Vec3 base(Resident r){
        return r.position().add(Vec3.directionFromRotation(0,r.yBodyRot).scale(.56)).add(0,1.02,0);
    }
    private static void arrange(List<Display.ItemDisplay> all,Vec3 origin,float yaw){
        var across=Vec3.directionFromRotation(0,yaw-90);
        var ahead=Vec3.directionFromRotation(0,yaw);
        int columns=Math.min(3,all.size());
        for(int i=0;i<all.size();i++){
            var item=all.get(i);
            boolean mug=item.getAttached(CUP)!=null;
            var point=origin.add(across.scale((i%columns-(columns-1)*.5)*.235))
                .add(ahead.scale((i/columns-(all.size()-1)/columns*.5)*.22));
            item.snapTo(point.add(0,mug?.20:.09,0),yaw,0);
        }
    }
    void follow(Resident r){
        if(loading)return;
        var base=base(r);
        if(tray!=null)tray.snapTo(base.add(0,.41,0),r.yBodyRot,0);
        if(!plates.isEmpty())arrange(plates,base,r.yBodyRot);
        else if(!cups.isEmpty())arrange(cups,base,r.yBodyRot);
    }
    boolean carrying(){return tray!=null||!loading&&!cups.isEmpty();}
    boolean complete(){return cups.stream().allMatch(Entity::isAlive);}
    boolean started(){return loading||carrying();}
    void pickUp(Display.ItemDisplay empty){
        empty.setItemStack(new ItemStack(Ages.item("empty_tankard")));
        cups.add(empty);
    }
    private void discardPlates(){
        for(var d:plates)if(!cups.contains(d))d.discard();
        plates.clear();
    }
    void delivered(){
        discardPlates();
        for(var d:cups)d.discard();
        cups.clear();
    }
    void finish(){
        discardPlates();
        int returned=0;
        for(var cup:cups)if(cup.isAlive()){
            cup.discard();
            returned++;
        }
        cups.clear();
        Tankards.put(level,town,lot,returned);
        if(tray!=null){
            tray.discard();
            var state=level.getBlockState(station);
            if(ServingTray.away(state))level.setBlockAndUpdate(station,ServingTray.station(state,false));
        }
    }

    private BlockPos tap(String drink){
        String id=switch(drink){case "wine"->"wine_cask";case "cider"->"cider_cask";default->"tapped_cask";};
        var planned=Taproom.cask(town,lot,drink);
        if(planned!=null&&Decor.id(level.getBlockState(planned)).equals(id))return planned;
        // Respect hand edits and allow alternate placements along the service aisle.
        for(int v=1;v<lot.depth();v++){
            var pos=town.at(lot,4,1,v);
            if(Decor.id(level.getBlockState(pos)).equals(id))return pos;
        }
        // Legacy taps are unlabeled. Do not replace a barrel with stored items.
        if(planned!=null){
            var old=level.getBlockState(planned);
            if(Decor.id(old).equals("tapped_cask"))return planned;
            if(old.is(Blocks.BARREL))return Taproom.cask(town,lot,"ale");
        }
        return null;
    }
    // null while walking, empty string on successful pickup, otherwise a refusal.
    String prepare(Resident keeper,List<Market.Good> order,int guests){
        if(station==null||!ServingTray.isStation(level.getBlockState(station)))
            return "The tray station needs a serving tray.";
        if(!complete())return "A tankard went missing.";
        var drinks=order.stream().filter(g->g.item() instanceof Tankards.Drink).toList();
        int count=guests*drinks.size();
        if(count>0&&cups.isEmpty()){
            var shelf=Tankards.shelf(level,town,lot);
            if(shelf==null)return "All the tankards are in use.";
            if(!Dining.walk(level,keeper,aisle(shelf),.85))return null;
            face(keeper,shelf);
            if(!Tankards.take(level,town,lot,count))return "Not enough clean tankards for this round.";
            keeper.wave();
            for(int i=0;i<count;i++){
                var d=display(level,new ItemStack(Ages.item("empty_tankard")),base(keeper),.55f,false,aisle(shelf));
                if(d==null){
                    Tankards.put(level,town,lot,count-i);
                    return "I couldn't prepare the drinks.";
                }
                waiting.remove(d);
                cups.add(d);
            }
            return null;
        }
        long now=level.getGameTime();
        if(filled<count){
            var drink=drinks.get(filled%drinks.size());
            var tap=tap(drink.key());
            if(tap==null)return "The "+drink.key()+" tap is missing.";
            if(!Dining.walk(level,keeper,aisle(tap),.7))return null;
            face(keeper,tap);
            if(ready==0){keeper.wave();ready=now+16;}
            if(now>=ready){
                cups.get(filled++).setItemStack(new ItemStack(drink.item()));
                ready=0;
            }
            return null;
        }
        if(!Dining.walk(level,keeper,pickup(),.84))return null;
        face(keeper,station);
        if(!loading){
            keeper.wave();
            int mug=0;
            for(int i=0;i<guests;i++)for(var g:order){
                var d=g.item() instanceof Tankards.Drink?cups.get(mug++):
                    display(level,new ItemStack(g.item()),Vec3.atCenterOf(station),.23f,true,null);
                if(d!=null)plates.add(d);
            }
            arrange(plates,Vec3.atBottomCenterOf(station).add(0,.07,0),keeper.yBodyRot);
            ready=now+24;
            loading=true;
            return null;
        }
        if(now<ready)return null;
        var state=level.getBlockState(station);
        if(ServingTray.away(state)||!level.setBlockAndUpdate(station,ServingTray.station(state,true)))
            return "The serving tray is in use.";
        tray=display(level,new ItemStack(Ages.item("serving_tray")),base(keeper),.82f,false,null);
        if(tray==null){
            level.setBlockAndUpdate(station,state);
            return "I couldn't pick up the tray.";
        }
        loading=false;
        follow(keeper);
        return "";
    }
}
