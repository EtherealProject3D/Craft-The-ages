package ages.town;

import ages.*;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Each borrowed vessel is either on a shelf, in a drink stack or on a display.
 * The approach saved on the display lets another shift collect it after a reload. */
final class BarService {
    static final AttachmentType<BlockPos> CUP=AttachmentRegistry.<BlockPos>builder()
        .persistent(BlockPos.CODEC).buildAndRegister(Identifier.parse("crafttheages:cup_return"));
    static final AttachmentType<BlockPos> CHAIR=AttachmentRegistry.<BlockPos>builder()
        .persistent(BlockPos.CODEC).buildAndRegister(Identifier.parse("crafttheages:place_setting"));
    private static final String BAR="cta_bar_return";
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
            // Untracking can iterate the very list holding the tray and cups.
            // Only add or discard displays after that iteration finishes.
            if(e instanceof Resident r&&Dining.active(r))
                w.getServer().schedule(new TickTask(w.getServer().getTickCount(),()->endShift(w,r)));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            // There may be no further tick. Return borrowed stock before
            // saving, while both the shelf and its worker are still loaded.
            for(var w:server.getAllLevels())
                for(var r:w.getEntities(EntityTypeTest.forClass(Resident.class),Dining::active))endShift(w,r);
        });
        ServerTickEvents.END_LEVEL_TICK.register(w->{
            if(waiting.isEmpty()||w.getGameTime()%20!=0)return;
            for(var d:List.copyOf(waiting.keySet())){
                if(d.level()!=w||!d.isAlive()||waiting.getOrDefault(d,Long.MAX_VALUE)>w.getGameTime())continue;
                var at=d.getAttached(CUP);
                // A dining room without bar stock clears its temporary display on a timer.
                if(at==null){waiting.remove(d);d.discard();}
                else if(Dining.collect(w,d,at,d.entityTags().contains(BAR)))waiting.remove(d);
            }
        });
    }

    private static void endShift(ServerLevel w,Resident r){
        Dining.leave(w,r);
        Dining.release(w,r);
    }
    static void setting(ServerLevel w,Display.ItemDisplay d,BlockPos top,BlockPos chair){
        d.setAttached(CHAIR,chair.immutable());
        if(ServingTray.counter(w.getBlockState(top)))d.addTag(BAR);
    }
    static boolean dirty(ServerLevel w,BlockPos seat){
        return !w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(seat).inflate(2),
            d->d.isAlive()&&seat.equals(d.getAttached(CHAIR))&&!TableOrders.occupies(d)).isEmpty();
    }
    private static boolean pending(ServerLevel w,Display.ItemDisplay d,boolean bar){
        // Returns from older saves and interrupted trips still have a pickup
        // position even when there is no longer an occupied place setting.
        return d.level()==w&&d.isAlive()&&d.hasAttached(CUP)&&!InnService.inBasin(d)
            &&d.entityTags().contains(BAR)==bar&&waiting.get(d)<=w.getGameTime();
    }
    static boolean backlog(ServerLevel w,Town t,Plan.Lot l,boolean bar,int minimum){
        int backlog=0;
        for(var item:waiting.keySet())if(pending(w,item,bar)){
            var at=item.getAttached(CUP);
            int row=Hours.v(t,l,at);
            if(at.getY()==l.y()+1&&row>0&&row<l.depth()&&Math.abs(Hours.u(t,l,at))<l.span()
                    &&++backlog>=minimum)return true;
        }
        return false;
    }
    List<Display.ItemDisplay> nearby(BlockPos from,boolean bar){
        return waiting.keySet().stream().filter(d->pending(level,d,bar)&&layout.inside(d.getAttached(CUP)))
            .sorted(Comparator.comparingDouble(d->from.distSqr(d.getAttached(CUP)))).toList();
    }
    static void claim(Display.ItemDisplay item){waiting.remove(item);}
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
        return leave(w,top,chair,approach,Vessel.TANKARD);
    }
    static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach,Vessel vessel){
        return leave(w,top,chair,approach,empty(vessel),false);
    }
    static boolean leavePlate(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach){
        return leave(w,top,chair,approach,new ItemStack(Ages.item("empty_plate")),true);
    }
    static boolean clearInn(ServerLevel w,BlockPos table,BlockPos chair,String emptyId){
        return leave(w,table,chair,null,new ItemStack(Ages.item(emptyId)),emptyId.equals("empty_plate"));
    }
    private static boolean leave(ServerLevel w,BlockPos top,BlockPos chair,BlockPos approach,ItemStack item,boolean plate){
        var edge=Vec3.atLowerCornerOf(chair.subtract(top)).normalize();
        var place=Vec3.atBottomCenterOf(top).add(edge.scale(plate?.28:.346)).add(0,plate?1.005:vessel(item)==Vessel.TANKARD?1.16:1.182,0);
        // Reserve the same two positions for plates and cups at this guest's edge.
        for(double shift:new double[]{-.21,.21}){
            var pos=place.add(edge.z*shift,0,-edge.x*shift);
            if(!w.getEntitiesOfClass(Display.ItemDisplay.class,AABB.ofSize(pos,.4,.4,.4),
                d->(TableOrders.occupies(d)||d.getAttached(CUP)!=null||waiting.containsKey(d))&&d.distanceToSqr(pos)<.08).isEmpty())continue;
            float scale=plate?.48f:.72f;
            var result=display(w,item,pos,scale,approach);
            if(result==null)return false;
            setting(w,result,top,chair);
            var offset=TableOrders.offset(w,top);
            if(offset!=null)result.setTransformation(new com.mojang.math.Transformation(offset,null,new Vector3f(scale),null));
            if(approach==null)waiting.put(result,w.getGameTime()+200);
            return true;
        }
        return false;
    }

    final Town town;
    final Plan.Lot lot;
    final BarLayout layout;
    final BlockPos station,pass,plating;
    private InnCooking.Ticket ticket;
    private int borrowedPlates;
    private BlockPos shelf,tap;
    private Cleaning cleaning;
    final ServerLevel level;
    private DishRun cleanup;
    private final List<Display.ItemDisplay> cups=new ArrayList<>(),plates=new ArrayList<>();
    private Display.ItemDisplay tray;
    private int filled;
    private long ready;
    private boolean loading;

    BarService(ServerLevel w,Town town,Plan.Lot lot){
        this(w,town,lot,new BarLayout(w,town,lot),null,null);
    }
    BarService(ServerLevel w,Town town,Plan.Lot lot,BarLayout layout,BlockPos station,BlockPos plating){
        this.town=town;this.lot=lot;level=w;
        this.layout=layout;this.plating=plating;
        this.station=town.plan.restaurant()?station:layout.station();
        pass=layout.approach(this.station);
    }
    BlockPos pickup(){
        return pass!=null?pass:town.at(lot,3,1,3);
    }
    private static ItemStack empty(Vessel vessel){
        return new ItemStack(Ages.item(vessel.emptyId));
    }
    static Vessel vessel(ItemStack stack){
        if(stack.getItem() instanceof Tankards.Drink drink)return drink.vessel;
        for(var kind:Vessel.values())if(stack.is(Ages.item(kind.emptyId)))return kind;
        return null;
    }
    static void face(Resident r,BlockPos at){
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
        if(loading||cleaning!=null&&(r.wipingGlassware()||cleaning.rinsing||town.plan.restaurant()&&!cleaning.clean))return;
        var base=base(r);
        if(tray!=null)tray.snapTo(base.add(0,.41,0),r.yBodyRot,0);
        if(cleanup!=null)cleanup.follow(base,r.yBodyRot);
        if(!plates.isEmpty())arrange(plates,base,r.yBodyRot);
        else if(!cups.isEmpty())arrange(cups,base,r.yBodyRot);
    }
    boolean carrying(){return tray!=null||cleanup!=null&&cleanup.carrying()||!loading&&!cups.isEmpty()&&(cleaning==null||!cleaning.drying);}
    boolean complete(){return cups.stream().allMatch(Entity::isAlive);}
    boolean started(){return loading||carrying();}
    boolean takeTray(Resident keeper){
        var state=level.getBlockState(station);
        if(!ServingTray.isStation(state)||ServingTray.away(state)
                ||!level.setBlockAndUpdate(station,ServingTray.station(state,true)))return false;
        tray=display(level,new ItemStack(Ages.item("serving_tray")),base(keeper),.82f,null);
        if(tray!=null){
            tray.addTag(ServingTray.loanTag(station));
            return true;
        }
        level.setBlockAndUpdate(station,state);
        return false;
    }
    void returnTray(){
        if(tray==null)return;
        tray.discard();
        tray=null;
        if(!level.hasChunkAt(station))return;
        var state=level.getBlockState(station);
        if(ServingTray.away(state))level.setBlockAndUpdate(station,ServingTray.station(state,false));
    }
    void startCleanup(Display.ItemDisplay first,BlockPos from,boolean bar){
        cleanup=new DishRun(this,first,from,bar);
    }
    boolean clearing(){return cleanup!=null;}
    boolean needsTray(){return cleanup!=null&&cleanup.needsTray();}
    boolean clearStep(Resident worker){return cleanup.tick(worker);}
    void wash(Display.ItemDisplay dish,BlockPos basin){
        var kind=vessel(dish.getItemStack());
        var target=kind==null?layout.cabinet(pickup()):Tankards.returnShelf(level,town,lot,kind);
        if(kind==null&&town.plan.restaurant())target=layout.nearest(s->
            Decor.id(s).equals("kitchen_serving_counter")&&KitchenBlocks.plates(s)<6,basin);
        cleaning=new Cleaning(target,kind,false);
        cleaning.basin=basin;
        cups.add(dish);
    }
    void putAway(){
        cleaning.finish();
        cleaning=null;
    }
    boolean idle(){return cleaning!=null&&cleaning.idle;}
    BlockPos workAt(){
        if(cleaning==null)return null;
        if(town.plan.restaurant()&&cleaning.kind==null&&cleaning.target!=null){
            var state=level.getBlockState(cleaning.target);
            if(Decor.id(state).equals("kitchen_serving_counter")){
                var cook=cleaning.target.relative(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING));
                if(layout.reachable(cook))return cook;
            }
        }
        return layout.approach(cleaning.target);
    }
    void reserveWorkSpots(Set<BlockPos> busy){
        if(cleaning!=null){
            busy.add(workAt());
            if(cleaning.basin!=null)busy.add(layout.approach(cleaning.basin));
        }
        if(shelf!=null)busy.add(layout.approach(shelf));
        if(tap!=null)busy.add(layout.approach(tap));
        if(!idle()&&pass!=null)busy.add(pass);
    }
    BlockPos startPolish(Resident r,BlockPos previous,Set<BlockPos> busy){
        var counter=layout.polishShelf(r,previous,busy);
        if(counter!=null)cleaning=new Cleaning(counter,BarCounter.vessel(level.getBlockState(counter)),true);
        return counter;
    }
    boolean washingAt(BlockPos basin){return cleaning!=null&&basin.equals(cleaning.basin);}
    boolean cleaning(){return cleaning!=null&&cleanup==null;}
    boolean cleaned(Resident r){return cleaning.tick(r);}

    /** A single dish goes from the shelf or the basin to the towel and back.
     * Its persistent display stays with the job, hidden only while the hand
     * renderer draws that same cup. A new shift can recover it after a save. */
    private final class Cleaning {
        final BlockPos target;
        final Vessel kind;
        final boolean idle;
        BlockPos basin;
        boolean rinsing,drying,clean;
        long until;

        Cleaning(BlockPos target,Vessel kind,boolean idle){
            this.target=target;
            this.kind=kind;
            this.idle=idle;
        }
        private void look(Resident r,BlockPos pos){
            if(pos==null)return;
            float yaw=(float)Math.toDegrees(Math.atan2(r.getX()-pos.getX()-.5,pos.getZ()+.5-r.getZ()));
            r.setYRot(yaw);
            r.setYBodyRot(yaw);
            face(r,pos);
        }
        boolean tick(Resident r){
            long now=level.getGameTime();
            if(!complete())return true;
            var stand=workAt();
            if(stand==null)stand=pickup();
            if(basin!=null&&(!level.hasChunkAt(basin)||!Decor.id(level.getBlockState(basin)).equals("bar_basin")
                    ||!level.getBlockState(basin.above()).isAir())){
                basin=null;
                rinsing=false;
            }
            if(!clean&&basin!=null){
                if(!Dining.walk(level,r,layout.approach(basin),.55))return false;
                look(r,basin);
                if(!rinsing&&!drying){
                    rinsing=true;
                    until=now+32;
                }
                if(rinsing){
                    var water=Vec3.atBottomCenterOf(basin).add(0,.96,0);
                    cups.getFirst().snapTo(water.add(0,.085+.06*Math.sin((until-now)*.4),0));
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH,water.x,water.y,water.z,3,.13,.025,.13,.025);
                    if(now<until)return false;
                    rinsing=false;
                }
            }else{
                if(!Dining.walk(level,r,stand,.55))return false;
                look(r,target);
            }
            if(clean)return true;
            if(!drying){
                if(idle){
                    if(!BarCounter.change(level,target,-1,kind))return true;
                    var loan=display(level,empty(kind),base(r),0,stand);
                    if(loan==null){
                        BarCounter.change(level,target,1,kind);
                        return true;
                    }
                    waiting.remove(loan);
                    cups.add(loan);
                }else scaleCup(0);
                drying=true;
                r.startWiping(kind);
                until=now+Resident.WIPE_TICKS;
            }
            if(now<until)return false;
            r.stopWiping();
            drying=false;
            clean=true;
            if(basin==null)return true;
            scaleCup(kind==null?.42f:.72f);
            follow(r);
            return false;
        }
        private void scaleCup(float scale){
            cups.getFirst().setTransformation(new com.mojang.math.Transformation(null,null,new Vector3f(scale),null));
        }
        void finish(){
            if(cups.isEmpty()||!complete())return;
            if(!idle&&!clean){
                // Interrupted en route. Keep the return leg pending, never
                // replenish a shelf with an unwashed drink.
                scaleCup(kind==null?.42f:.72f);
                retry(level,cups.removeFirst());
                return;
            }
            if(kind==null&&town.plan.restaurant()){
                if(!storePlate(target)){
                    retry(level,cups.removeFirst());
                    return;
                }
            }
            if(kind!=null&&(target==null||!level.hasChunkAt(target)||!BarCounter.change(level,target,1,kind)))
                Tankards.put(level,town,lot,1,kind);
            cups.removeFirst().discard();
        }
    }
    private boolean storePlate(BlockPos pos){
        if(pos!=null&&level.hasChunkAt(pos)&&KitchenBlocks.returnPlate(level,pos))return true;
        var other=layout.nearest(s->Decor.id(s).equals("kitchen_serving_counter")&&KitchenBlocks.plates(s)<6,pos);
        return other!=null&&KitchenBlocks.returnPlate(level,other);
    }
    private void discardPlates(){
        for(var d:plates)if(!cups.contains(d))d.discard();
        plates.clear();
    }
    void delivered(){
        borrowedPlates=0;
        discardPlates();
        for(var d:cups)d.discard();
        cups.clear();
    }
    void finish(){
        if(ticket!=null)InnCooking.cancel(level,ticket);
        while(borrowedPlates>0){
            if(!storePlate(plating))net.minecraft.world.level.block.Block.popResource(level,plating,new ItemStack(Ages.item("empty_plate")));
            borrowedPlates--;
        }
        discardPlates();
        if(cleanup!=null)cleanup.cancel();
        if(cleaning!=null)cleaning.finish();
        var returns=new EnumMap<Vessel,Integer>(Vessel.class);
        for(var cup:cups)if(cup.isAlive()){
            var vessel=vessel(cup.getItemStack());
            if(vessel!=null)returns.merge(vessel,1,Integer::sum);
            cup.discard();
        }
        cups.clear();
        returns.forEach((vessel,n)->Tankards.put(level,town,lot,n,vessel));
        returnTray();
    }

    // Borrow and fill in batches by drink, then lay out each guest's order together.
    private String borrow(Resident keeper,Market.Good drink,int guests){
        var vessel=((Tankards.Drink)drink.item()).vessel;
        String name=vessel.plural;
        if(shelf==null||BarCounter.count(level.getBlockState(shelf),vessel)<=0)
            shelf=Tankards.shelf(level,town,lot,vessel);
        var stand=layout.approach(shelf);
        if(stand==null)return "Not enough clean "+name+" within reach.";
        if(!Dining.walk(level,keeper,stand,.85))return null;
        face(keeper,shelf);
        int needed=guests-cups.size()%guests;
        int n=Math.min(needed,BarCounter.count(level.getBlockState(shelf),vessel));
        if(n<=0||!BarCounter.change(level,shelf,-n,vessel))return "I couldn't collect the "+name+".";
        keeper.wave();
        for(int i=0;i<n;i++){
            var d=display(level,empty(vessel),base(keeper),.55f,stand);
            if(d==null){
                Tankards.put(level,town,lot,n-i,vessel);
                return "I couldn't prepare the drinks.";
            }
            waiting.remove(d);
            cups.add(d);
        }
        shelf=null;
        return null;
    }
    int waitForStock(List<Market.Good> order,int guests){
        if(plating==null||ticket!=null||loading||borrowedPlates>0)return 0;
        int required=0;
        for(var good:order)if(!(good.item() instanceof Tankards.Drink))required+=guests;
        int available=KitchenBlocks.plates(level.getBlockState(plating));
        return available>=0&&available<required&&required<=4?required:0;
    }
    // null while walking, empty string on successful pickup, otherwise a refusal.
    String prepare(Resident keeper,List<Market.Good> order,int guests,boolean atBar){
        if(!atBar&&(station==null||!ServingTray.isStation(level.getBlockState(station))))
            return "I need a reachable serving tray station.";
        if(!complete())return "A drink went missing.";
        // Submit the food before fetching the drinks. The cook and server
        // work in parallel and the plate changes hands only at the pass.
        if(plating!=null&&!loading&&borrowedPlates==0){
            if(ticket!=null&&!InnCooking.active(level,ticket))return "The kitchen could not finish that order.";
            if(ticket==null){
                var keys=new ArrayList<String>();
                for(int i=0;i<guests;i++)for(var g:order)if(!(g.item() instanceof Tankards.Drink))keys.add(g.key());
                if(keys.size()>4)return "Please order up to four plates at a time.";
                if(!keys.isEmpty()){
                    ticket=InnCooking.request(level,town,plating,keys);
                    if(ticket==null)return null;
                }
            }
        }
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
        // A stool order goes straight from the tap to the customer, even
        // while a server is carrying the room's tray to a table.
        if(atBar)return "";
        if(ticket!=null){
            var state=level.getBlockState(plating);
            if(!Decor.id(state).equals("kitchen_serving_counter"))return "The serving counter moved.";
            var stand=plating.relative(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getOpposite());
            if(!Dining.walk(level,keeper,stand,.88))return null;
            face(keeper,plating);
            if(!InnCooking.ready(level,ticket))return null;
            InnCooking.collect(level,ticket);
            ticket=null;
            borrowedPlates=(order.size()-drinks.size())*guests;
            keeper.wave();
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
        if(!takeTray(keeper))return "The serving tray is in use.";
        loading=false;
        follow(keeper);
        return "";
    }
}
