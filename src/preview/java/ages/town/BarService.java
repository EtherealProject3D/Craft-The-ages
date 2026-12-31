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
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Each borrowed vessel is either on a shelf, in a drink stack or on a display.
 * The approach saved on the display lets another shift collect it after a reload. */
final class BarService {
    private static final AttachmentType<BlockPos> CUP=AttachmentRegistry.<BlockPos>builder()
        .persistent(BlockPos.CODEC).buildAndRegister(Identifier.parse("crafttheages:cup_return"));
    private static final Map<Display.ItemDisplay,Long> waiting=new WeakHashMap<>();
    private static final String INN_PLATE="cta_inn_plate";

    static void register(){
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{
            if(e instanceof Display.ItemDisplay d){
                if(d.getAttached(CUP)!=null)waiting.put(d,w.getGameTime()+40);
                else if(d.entityTags().contains(INN_PLATE))waiting.put(d,w.getGameTime()+200);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e,w)->{
            if(e instanceof Display.ItemDisplay d)waiting.remove(d);
            if(e instanceof Resident r){
                Dining.leave(w,r);
                Dining.release(w,r);
            }
        });
        ServerTickEvents.END_LEVEL_TICK.register(w->{
            if(waiting.isEmpty()||w.getGameTime()%20!=0)return;
            for(var d:List.copyOf(waiting.keySet())){
                if(d.level()!=w||!d.isAlive()||waiting.getOrDefault(d,Long.MAX_VALUE)>w.getGameTime())continue;
                var at=d.getAttached(CUP);
                // A dining room without bar stock clears its temporary display on a timer.
                if(at==null){waiting.remove(d);d.discard();}
                else if(Dining.collect(w,d,at))waiting.remove(d);
            }
        });
    }

    static void retry(ServerLevel w,Display.ItemDisplay item){
        if(item.isAlive())waiting.put(item,w.getGameTime()+80);
    }
    // A paid meal becomes an empty plate in place, after ENTITY_LOAD.
    static void plateLeft(ServerLevel w,Display.ItemDisplay d,BlockPos approach){
        if(approach==null)d.addTag(INN_PLATE);
        else d.setAttached(CUP,approach);
        waiting.put(d,w.getGameTime()+(approach==null?200:40));
    }
    private static Display.ItemDisplay display(ServerLevel w,ItemStack item,Vec3 at,float scale,BlockPos cup){
        var d=cup!=null?new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w):
            new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w){
                @Override public boolean shouldBeSaved(){return false;}
            };
        if(cup!=null)d.setAttached(CUP,cup);
        d.setItemStack(item);
        d.setItemTransform(ItemDisplayContext.NONE);
        d.setPosRotInterpolationDuration(2);
        d.setTransformation(new com.mojang.math.Transformation(null,null,new Vector3f(scale),null));
        d.snapTo(at);
        return w.addFreshEntity(d)?d:null;
    }

    static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach){
        return leave(w,top,chair,approach,false);
    }
    static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach,boolean glass){
        return leave(w,top,chair,approach,empty(glass),false);
    }
    static boolean leavePlate(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach){
        return leave(w,top,chair,approach,new ItemStack(Ages.item("empty_plate")),true);
    }
    static boolean clearInn(ServerLevel w,BlockPos table,BlockPos chair,String emptyId){
        return leave(w,table,chair,null,new ItemStack(Ages.item(emptyId)),emptyId.equals("empty_plate"));
    }
    private static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach,ItemStack item,boolean plate){
        var edge=Vec3.atLowerCornerOf(chair.subtract(top)).normalize();
        var place=Vec3.atBottomCenterOf(top).add(edge.scale(plate?.28:.346)).add(0,plate?1.005:glass(item)?1.182:1.16,0);
        // Reserve the same two positions for plates and cups at this guest's edge.
        for(double shift:new double[]{-.21,.21}){
            var pos=place.add(edge.z*shift,0,-edge.x*shift);
            if(!w.getEntitiesOfClass(Display.ItemDisplay.class,AABB.ofSize(pos,.4,.4,.4),
                d->(TableOrders.occupies(d)||d.getAttached(CUP)!=null||waiting.containsKey(d))&&d.distanceToSqr(pos)<.08).isEmpty())continue;
            float scale=plate?.48f:.72f;
            var result=display(w,item,pos,scale,approach);
            if(result==null)return false;
            var offset=TableOrders.offset(w,top);
            if(offset!=null)result.setTransformation(new com.mojang.math.Transformation(offset,null,new Vector3f(scale),null));
            if(approach==null)waiting.put(result,w.getGameTime()+200);
            return true;
        }
        return false;
    }

    final Town town;
    final Plan.Lot lot;
    private final BarLayout layout;
    private final BlockPos station,pass;
    private BlockPos shelf,tap,returnPoint;
    private final ServerLevel level;
    private final List<Display.ItemDisplay> cups=new ArrayList<>(),plates=new ArrayList<>();
    private Display.ItemDisplay tray;
    private int filled;
    private long ready;
    private boolean loading;

    BarService(ServerLevel w,Town town,Plan.Lot lot){
        this.town=town;this.lot=lot;level=w;
        layout=new BarLayout(w,town,lot);
        station=layout.station();
        pass=layout.approach(station);
    }
    BlockPos pickup(){
        return pass!=null?pass:town.at(lot,3,1,3);
    }
    BlockPos returnTo(){
        return returnPoint!=null?returnPoint:pickup();
    }
    private static ItemStack empty(boolean glass){
        return new ItemStack(Ages.item(glass?"empty_glass":"empty_tankard"));
    }
    private static boolean glass(ItemStack stack){
        return stack.is(Ages.item("empty_glass"))||stack.getItem() instanceof Tankards.Drink d&&d.glass();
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
            boolean drink=item.getAttached(CUP)!=null&&!item.getItemStack().is(Ages.item("empty_plate"));
            var point=origin.add(across.scale((i%columns-(columns-1)*.5)*.25))
                .add(ahead.scale((i/columns-(all.size()-1)/columns*.5)*.25));
            item.snapTo(point.add(0,drink?.20:.09,0),yaw,0);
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
    void pickUp(Display.ItemDisplay dish){
        if(!dish.getItemStack().is(Ages.item("empty_plate"))){
            boolean glass=glass(dish.getItemStack());
            returnPoint=layout.approach(Tankards.returnShelf(level,town,lot,glass));
            dish.setItemStack(empty(glass));
        }
        dish.setTransformation(new com.mojang.math.Transformation(null,null,
            new Vector3f(dish.getItemStack().is(Ages.item("empty_plate"))?.48f:.72f),null));
        cups.add(dish);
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
        int mugs=0,glasses=0;
        for(var cup:cups)if(cup.isAlive()){
            if(glass(cup.getItemStack()))glasses++;
            else if(!cup.getItemStack().is(Ages.item("empty_plate")))mugs++;
            cup.discard();
        }
        cups.clear();
        Tankards.put(level,town,lot,mugs,false);
        Tankards.put(level,town,lot,glasses,true);
        if(tray!=null){
            tray.discard();
            var state=level.getBlockState(station);
            if(ServingTray.away(state))level.setBlockAndUpdate(station,ServingTray.station(state,false));
        }
    }

    // Borrow and fill in batches by drink, then lay out each guest's order together.
    private String borrow(Resident keeper,Market.Good drink,int guests){
        boolean glass=((Tankards.Drink)drink.item()).glass();
        String name=glass?"glasses":"tankards";
        if(shelf==null||BarCounter.count(level.getBlockState(shelf),glass)<=0)
            shelf=Tankards.shelf(level,town,lot,glass);
        var stand=layout.approach(shelf);
        if(stand==null)return "Not enough clean "+name+" within reach.";
        if(!Dining.walk(level,keeper,stand,.85))return null;
        face(keeper,shelf);
        int needed=guests-cups.size()%guests;
        int n=Math.min(needed,BarCounter.count(level.getBlockState(shelf),glass));
        if(n<=0||!BarCounter.change(level,shelf,-n,glass))return "I couldn't collect the "+name+".";
        keeper.wave();
        for(int i=0;i<n;i++){
            var d=display(level,empty(glass),base(keeper),.55f,stand);
            if(d==null){
                Tankards.put(level,town,lot,n-i,glass);
                return "I couldn't prepare the drinks.";
            }
            waiting.remove(d);
            cups.add(d);
        }
        shelf=null;
        return null;
    }
    // null while walking, empty string on successful pickup, otherwise a refusal.
    String prepare(Resident keeper,List<Market.Good> order,int guests){
        if(station==null||!ServingTray.isStation(level.getBlockState(station)))
            return "I need a reachable serving tray station.";
        if(!complete())return "A drink went missing.";
        var drinks=order.stream().filter(g->g.item() instanceof Tankards.Drink).toList();
        int count=guests*drinks.size();
        if(cups.size()<count)return borrow(keeper,drinks.get(cups.size()/guests),guests);
        long now=level.getGameTime();
        if(filled<count){
            var drink=drinks.get(filled/guests);
            if(tap==null||!Beverages.matches(drink.key(),Decor.id(level.getBlockState(tap)))){
                tap=layout.tap(drink.key());
                ready=0;
            }
            if(tap==null)return "I can't reach a tap for "+drink.title()+".";
            if(!Dining.walk(level,keeper,layout.approach(tap),.7))return null;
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
            for(int i=0;i<guests;i++){
                int drink=0;
                for(var g:order){
                    var d=g.item() instanceof Tankards.Drink?cups.get(drink++*guests+i):
                        display(level,new ItemStack(Ages.item("plated_"+g.key())),Vec3.atCenterOf(station),.3f,null);
                    if(d!=null)plates.add(d);
                }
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
        tray=display(level,new ItemStack(Ages.item("serving_tray")),base(keeper),.82f,null);
        if(tray==null){
            level.setBlockAndUpdate(station,state);
            return "I couldn't pick up the tray.";
        }
        loading=false;
        follow(keeper);
        return "";
    }
}
