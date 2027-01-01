package ages.town;

import ages.Vessel;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import static ages.town.Resident.Trade.*;

/** One visit per occupied dining chair. Orders are quotes until the server
 * returns, so leaving, closing or disconnecting cannot strand a payment. */
public final class Dining {
    private Dining(){}
    static final String STAFF="cta_floor_server";
    private static final AttachmentType<Boolean> QUIET=AttachmentRegistry.<Boolean>builder()
        .syncWith(ByteBufCodecs.BOOL,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:quiet_dining"));
    static final AttachmentType<List<String>> PANEL=AttachmentRegistry.<List<String>>builder()
        .syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:dining_menu"));
    private static final AttachmentType<BlockPos> TABLE=AttachmentRegistry.<BlockPos>builder()
        .syncWith(BlockPos.STREAM_CODEC,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:dining_table"));
    private static final AttachmentType<Visit> VISIT=AttachmentRegistry.<Visit>builder()
        .buildAndRegister(Identifier.parse("crafttheages:dining_visit"));

    public static boolean mealSound(Identifier sound){
        return sound.equals(SoundEvents.GENERIC_EAT.value().location())||sound.equals(SoundEvents.GENERIC_DRINK.value().location())
            ||sound.equals(SoundEvents.PLAYER_BURP.location())||sound.equals(SoundEvents.HONEY_DRINK.value().location())
            ||sound.equals(SoundEvents.BOTTLE_EMPTY.location());
    }
    public static boolean quiet(Player p){return p!=null&&p.getAttachedOrElse(QUIET,false);}
    public static boolean quietSource(ServerLevel level,double x,double y,double z){
        // Chairs can put an actor's origin slightly below the floor surface.
        var pos=BlockPos.containing(x,y+.5,z);
        return inside(Town.find(level,pos),pos)!=null;
    }
    // Nearby clients also synthesize chewing from entity use animations. Send
    // room bounds only on change so it stays quiet on either side of the door.
    private static final AttachmentType<List<BlockPos>> ROOMS=AttachmentRegistry.<List<BlockPos>>builder()
        .syncWith(BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:dining_bounds"));
    public static boolean muted(Player listener,double x,double y,double z){
        if(listener==null)return false;
        if(quiet(listener))return true;
        var bounds=listener.getAttachedOrElse(ROOMS,List.of());
        for(int i=1;i<bounds.size();i+=2){
            var a=bounds.get(i-1);var b=bounds.get(i);
            if(x>=a.getX()&&y>=a.getY()&&z>=a.getZ()&&x<b.getX()&&y<b.getY()&&z<b.getZ())return true;
        }
        return false;
    }
    private static void nearby(ServerPlayer p,Town t,BlockPos pos){
        var bounds=new ArrayList<BlockPos>();
        if(t!=null)for(var s:t.premises){
            if(s.role()!=TAVERN&&s.role()!=INNKEEPER)continue;
            var l=s.lot();
            if(t.at(l,0,1,l.depth()/2).distSqr(pos)>40*40)continue;
            var a=t.at(l,-l.span(),0,s.front());var b=t.at(l,l.span(),8,l.depth());
            bounds.add(new BlockPos(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ())));
            bounds.add(new BlockPos(Math.max(a.getX(),b.getX())+1,b.getY()+1,Math.max(a.getZ(),b.getZ())+1));
        }
        if(!bounds.equals(p.getAttachedOrElse(ROOMS,List.of())))p.setAttached(ROOMS,List.copyOf(bounds));
    }
    private static Hours.Site inside(Town t,BlockPos at){
        if(t!=null)for(var s:t.premises){
            var l=s.lot();
            if((s.role()==TAVERN||s.role()==INNKEEPER)&&s.covers(t,at)
                &&at.getY()>l.y()&&at.getY()<l.y()+9)return s;
        }
        return null;
    }
    static void register(){
        BarService.register();
        InnCooking.register();
        TableOrders.register();
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%5==0)for(var p:server.getPlayerList().getPlayers())check(p);
        });
        UseBlockCallback.EVENT.register((p,w,hand,hit)->{
            var table=p.getAttached(TABLE);
            if(table==null||hand!=InteractionHand.MAIN_HAND||p.isShiftKeyDown()||!p.getItemInHand(hand).isEmpty()||
                !hit.getBlockPos().equals(table)&&!hit.getBlockPos().equals(table.above()))return InteractionResult.PASS;
            if(p instanceof ServerPlayer user)call(user);
            return InteractionResult.SUCCESS;
        });
    }

    private enum Stage { WAIT, APPROACH, MENU, PICKUP, SERVE, ON_TABLE, EATING, REST }
    private static final class Visit {
        final Town town;
        final Hours.Site site;
        final Seat seat;
        final BlockPos table;
        final UUID mount;
        final boolean atBar;
        Stage stage;
        long deadline,requestedAt;
        String token;
        List<UUID> guests=List.of();
        final Map<Market.Good,Integer> quotes=new LinkedHashMap<>();
        List<Market.Good> order=List.of();
        int paid,waitingForPlates;
        Display.ItemDisplay serving;
        Visit(LivingEntity p,Town town,Hours.Site site,Seat seat,BlockPos table){
            this.town=town;this.site=site;this.seat=seat;this.table=table;mount=p.getVehicle().getUUID();
            atBar=ages.Decor.id(p.level().getBlockState(seat.pos())).equals("bar_stool");
            set(p,seat.game()?Stage.REST:Stage.WAIT,20);
        }
        void set(LivingEntity p,Stage next,int ticks){
            waitingForPlates=0;
            stage=next;deadline=p.level().getGameTime()+ticks;
            if(next==Stage.APPROACH)requestedAt=p.level().getGameTime();
            if(next!=Stage.MENU&&p.getAttached(PANEL)!=null)p.removeAttached(PANEL);
        }
        boolean place(LivingEntity diner,List<Market.Good> dishes,List<Display.ItemDisplay> staged){
            var approach=physical(town,site)?seat.approach():null;
            return TableOrders.place(diner,table,seat.pos(),approach,dishes,staged);
        }
        boolean valid(LivingEntity p){
            if(!(p.level() instanceof ServerLevel w))return false;
            return p.isAlive()&&!p.isSpectator()&&Seat.mount(p.getVehicle())&&mount.equals(p.getVehicle().getUUID())
                &&seat.pos().equals(p.getVehicle().blockPosition())&&Seat.intact(w,seat.pos())
                &&table.equals(tabletop(p,town,site.lot(),seat))&&open(w,site)
                &&(!(p instanceof ServerPlayer user)||!Law.held(user)&&Law.local(user,town)==null);
        }
        boolean sameTable(ServerLevel w,Visit other){
            if(table.equals(other.table))return true;
            if(!seat.exit().equals(other.seat.exit())||seat.game()||other.seat.game()||site.role()!=TAVERN)return false;
            return joined(w,town,site.lot(),table,other.table);
        }
        List<UUID> party(ServerPlayer p){
            var ids=new ArrayList<UUID>();
            ids.add(p.getUUID());
            for(var other:p.level().players()){
                var guest=other.getAttached(VISIT);
                if(other!=p&&guest!=null&&sameTable(p.level(),guest)&&guest.valid(other))ids.add(other.getUUID());
            }
            return ids;
        }
    }
    private static boolean physical(Town t,Hours.Site site){
        return t.plan.restaurant()||site.role()==TAVERN&&Taproom.trayStation(t,site.lot())!=null;
    }
    private static boolean open(ServerLevel w,Hours.Site site){
        return site.role()==TAVERN?Hours.open(TAVERN,w):Hours.kitchen(w);
    }
    private static boolean diningTop(ServerLevel w,Town t,Plan.Lot l,BlockPos pos){
        if(!w.hasChunkAt(pos)||pos.getY()!=l.y()+1||Math.abs(Hours.u(t,l,pos))>=l.span()
                ||Hours.v(t,l,pos)<=0||Hours.v(t,l,pos)>=l.depth())return false;
        var block=w.getBlockState(pos);
        var id=BuiltInRegistries.BLOCK.getKey(block.getBlock());
        return block.is(Blocks.CRAFTING_TABLE)||block.is(Blocks.SPRUCE_PLANKS)||block.is(Blocks.DARK_OAK_PLANKS)
            ||id.getNamespace().equals("mcwfurnitures")&&id.getPath().endsWith("_table")
            ||ages.Decor.id(block).equals("bedside_table");
    }
    static boolean joined(ServerLevel w,Town t,Plan.Lot l,BlockPos start,BlockPos target){
        var seen=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        queue.add(start);
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            if(!seen.add(pos)||!diningTop(w,t,l,pos))continue;
            if(pos.equals(target))return true;
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL)queue.add(pos.relative(dir));
        }
        return false;
    }
    static List<Seat> seats(ServerLevel w,Town t,Plan.Lot l){
        var layout=new BarLayout(w,t,l);
        var result=new ArrayList<Seat>();
        for(int v=1;v<l.depth();v++)for(int u=1-l.span();u<l.span();u++){
            var seat=seat(w,t,l,t.at(l,u,1,v),layout);
            if(seat!=null)result.add(seat);
        }
        return result;
    }
    private static Seat seat(ServerLevel w,Town t,Plan.Lot l,BlockPos chair,BarLayout layout){
        if(!layout.inside(chair)||!Seat.furniture(w,chair))return null;
        var top=Seat.facing(w,chair);
        if(!layout.inside(top))return null;
        boolean stool=ages.Decor.id(w.getBlockState(chair)).equals("bar_stool");
        if(t.plan.restaurant()&&(stool||ages.Decor.id(w.getBlockState(top)).equals("bedside_table")))return null;
        if(stool?!ages.ServingTray.counter(w.getBlockState(top)):!diningTop(w,t,l,top))return null;
        var path=layout.seatApproach(chair,top);
        return path==null?null:new Seat(chair,path,t.at(l,0,1,1),true);
    }
    private static Seat guestSeat(ServerPlayer p,Town t,Hours.Site site,BlockPos chair){
        if(t.plan.restaurant())return seat(p.level(),t,site.lot(),chair,new BarLayout(p.level(),t,site.lot()));
        if(site.role()!=TAVERN)
            return t.seats().stream().filter(s->s.tavern()&&s.pos().equals(chair)).findFirst().orElse(null);
        var w=p.level();
        var board=GameTable.at(p,null);
        if(board!=null)return board.host();
        return seat(w,t,site.lot(),chair,new BarLayout(w,t,site.lot()));
    }
    private static BlockPos tabletop(LivingEntity p,Town t,Plan.Lot lot,Seat seat){
        if(!(p.level() instanceof ServerLevel w))return null;
        if(seat.game()){
            var board=p instanceof ServerPlayer user?GameTable.at(user,null):null;
            return board==null?null:board.pos();
        }
        if(t.plan.restaurant()||t.plan.taverns.contains(lot)){
            if(!Seat.furniture(w,seat.pos()))return null;
            var pos=Seat.facing(w,seat.pos());
            if(p instanceof Resident&&ages.Decor.id(w.getBlockState(seat.pos())).equals("bar_stool"))
                return w.hasChunkAt(pos)&&ages.ServingTray.counter(w.getBlockState(pos))?pos:null;
            return diningTop(w,t,lot,pos)?pos:null;
        }
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var pos=seat.pos().relative(dir);
            var block=w.getBlockState(pos);
            var id=BuiltInRegistries.BLOCK.getKey(block.getBlock());
            if(block.is(Blocks.CRAFTING_TABLE)||(block.is(Blocks.SPRUCE_PLANKS)||block.is(Blocks.DARK_OAK_PLANKS))&&Hours.v(t,lot,pos)>0&&
                Hours.v(t,lot,pos)<lot.depth()&&Math.abs(Hours.u(t,lot,pos))<lot.span()
                ||id.getNamespace().equals("mcwfurnitures")&&id.getPath().endsWith("_table")
                ||ages.Decor.id(block).equals("bedside_table"))return pos;
        }
        return null;
    }
    private static void check(ServerPlayer p){
        var w=p.level();
        // A seated player's feet can be below floor level. The chair never is.
        var pos=Seat.mount(p.getVehicle())?p.getVehicle().blockPosition():p.blockPosition();
        var t=Town.find(w,pos);var s=inside(t,pos);
        BuilderSlots.updatePlot(p,t);
        nearby(p,t,pos);
        if((s!=null)!=quiet(p))p.setAttached(QUIET,s!=null);
        var visit=p.getAttached(VISIT);
        if(visit!=null&&!visit.valid(p)){
            p.removeAttached(VISIT);p.removeAttached(PANEL);p.removeAttached(TABLE);
            if(visit.paid>0)Law.tell(p,"Table settled · "+visit.paid+" nickel paid.");
            if(visit.stage==Stage.PICKUP||visit.stage==Stage.SERVE)Law.tell(p,"Order cancelled. No charge.");
            visit=null;
        }
        if(s==null||!Seat.mount(p.getVehicle())||!open(w,s))return;
        if(visit==null){
            var chair=p.getVehicle().blockPosition();
            if(ages.Decor.id(w.getBlockState(chair)).equals("bar_stool"))return;
            var seat=guestSeat(p,t,s,chair);
            if(seat==null)return;
            var top=tabletop(p,t,s.lot(),seat);
            if(top==null)return;
            visit=new Visit(p,t,s,seat,top);
            if(!visit.valid(p))return;
            p.setAttached(VISIT,visit);
            if(!seat.game())p.setAttached(TABLE,top);
            else Council.links(p,"Call server=dine");
        }
        if(visit==null||visit.stage==Stage.REST)return;
        if((visit.stage==Stage.APPROACH||visit.waitingForPlates>0)&&p.tickCount%20<5)dispatch(p,visit);
        if(w.getGameTime()<visit.deadline)return;
        if(visit.stage==Stage.WAIT){
            visit.set(p,Stage.APPROACH,1800);
            dispatch(p,visit);
            Commerce.message(p,"A server will be with you shortly.");
        }else{
            visit.set(p,Stage.REST,0);
            Law.tell(p,"No charge. Ask again when you're ready.");
            Council.links(p,"Call server=dine");
        }
    }

    private static final class Room {
        final BlockPos entrance,counter;
        final BarService service;
        UUID guest;
        boolean tableOrder;
        long until;
        boolean needsTray(){return tableOrder||service!=null&&service.needsTray();}
        Room(ServerLevel w,Town t,Hours.Site site){
            this(w,t,site,null);
        }
        Room(ServerLevel w,Town t,Hours.Site site,BarService kitchen){
            var l=site.lot();
            entrance=t.at(l,0,1,1);
            service=kitchen!=null?kitchen:site.role()==TAVERN&&Taproom.trayStation(t,l)!=null?new BarService(w,t,l):null;
            counter=service!=null?service.pickup():t.at(l,site.role()==TAVERN?3:0,1,3);
            until=w.getGameTime()+360;
        }
    }
    private static final AttachmentType<Room> ROOM=AttachmentRegistry.<Room>builder()
        .buildAndRegister(Identifier.parse("crafttheages:dining_room"));
    private static final AttachmentType<Boolean> CARRY=AttachmentRegistry.<Boolean>builder()
        .syncWith(ByteBufCodecs.BOOL,AttachmentSyncPredicate.all())
        .buildAndRegister(Identifier.parse("crafttheages:carrying_tray"));
    static boolean carrying(Resident r){return r.getAttachedOrElse(CARRY,false);}
    static boolean washingAt(Resident r,BlockPos basin){
        var room=r.getAttached(ROOM);
        return room!=null&&room.service!=null&&room.service.washingAt(basin);
    }
    static boolean active(Resident r){return r.hasAttached(ROOM)||r.hasAttached(VISIT);}
    static boolean idle(Resident r){
        var room=r.getAttached(ROOM);
        return room!=null&&room.service!=null&&room.service.idle();
    }
    static void interruptPolish(Resident r){
        if(r.level() instanceof ServerLevel w&&idle(r))release(w,r);
    }
    // A coworker's towel work may borrow the last clean vessel for a round.
    static boolean returnPolished(ServerLevel w,Town t,Plan.Lot lot,Vessel kind){
        var entrance=t.at(lot,0,1,1);
        for(var r:w.getEntitiesOfClass(Resident.class,new AABB(entrance).inflate(24))){
            if(idle(r)&&entrance.equals(r.getAttached(ROOM).entrance)&&kind.emptyId.equals(r.wipingVessel())){
                interruptPolish(r);
                return true;
            }
        }
        return false;
    }
    static boolean polish(ServerLevel w,Resident r){
        if(r.tickCount<r.nextPolish)return false;
        r.nextPolish=r.tickCount+80+r.getRandom().nextInt(81);
        var t=Town.find(w,r.workplace());
        var site=inside(t,r.workplace());
        if(site==null||site.role()!=TAVERN||!open(w,site))return false;
        var busy=new HashSet<BlockPos>();
        for(var other:w.getEntitiesOfClass(Resident.class,new AABB(r.workplace()).inflate(16))){
            if(other==r||other.trade()!=TAVERN||!site.covers(t,other.blockPosition()))continue;
            var job=other.getAttached(ROOM);
            busy.add(other.blockPosition());
            if(job!=null&&job.service!=null)job.service.reserveWorkSpots(busy);
        }
        var room=new Room(w,t,site);
        if(room.service==null)return false;
        var shelf=room.service.startPolish(r,r.lastPolish,busy);
        if(shelf==null)return false;
        r.lastPolish=shelf;
        r.changeService();
        r.setAttached(ROOM,room);
        return true;
    }

    static boolean empty(ServerPlayer p,String emptyId){
        var w=p.level();
        var pos=Seat.mount(p.getVehicle())?p.getVehicle().blockPosition():p.blockPosition();
        var t=Town.find(w,pos);
        var site=inside(t,pos);
        if(site==null)return false;
        var v=p.getAttached(VISIT);
        boolean plate=emptyId.equals("empty_plate");
        var vessel=Vessel.forEmpty(emptyId);
        if(!plate&&vessel==null)return false;
        if(v!=null&&v.seat.pos().equals(pos)&&v.table.equals(tabletop(p,t,site.lot(),v.seat))){
            if(!physical(t,site))
                return BarService.clearInn(w,v.table,pos,emptyId);
            return plate?BarService.leavePlate(w,v.table,pos,v.seat.approach()):
                BarService.leave(w,v.table,pos,v.seat.approach(),vessel);
        }
        if(site.role()!=TAVERN||Taproom.trayStation(t,site.lot())==null)return false;
        var l=site.lot();
        if(Seat.mount(p.getVehicle())){
            if(!ages.Decor.id(w.getBlockState(pos)).equals("bar_stool"))return false;
            var layout=new BarLayout(w,t,l);
            var top=Seat.facing(w,pos);
            if(!layout.inside(top)||!ages.ServingTray.counter(w.getBlockState(top)))return false;
            var path=layout.approach(top);
            if(path==null)path=layout.approach(pos);
            if(path==null)return false;
            return plate?BarService.leavePlate(w,top,pos,path):BarService.leave(w,top,pos,path,vessel);
        }
        // Standing customers have no chair direction. Retain the original bar rail.
        int row=Hours.v(t,l,pos);
        if(row<2||row>=l.depth()||Hours.u(t,l,pos)<0||Hours.u(t,l,pos)>2||pos.getY()>l.y()+1)return false;
        var bar=t.at(l,2,1,row);
        if(!w.hasChunkAt(bar)||!ages.ServingTray.counter(w.getBlockState(bar)))return false;
        var path=new BarLayout(w,t,l).approach(bar);
        if(path==null)return false;
        return plate?BarService.leavePlate(w,bar,t.at(l,1,1,row),path):
            BarService.leave(w,bar,t.at(l,1,1,row),path,vessel);
    }
    static boolean collect(ServerLevel w,Display.ItemDisplay d,BlockPos approach,boolean atBar){
        var t=Town.find(w,approach);
        var site=inside(t,approach);
        if(site==null||!physical(t,site))return false;
        if(t.plan.restaurant()&&InnService.inBasin(d))return InnService.assignWash(w,t,site,d,approach);
        var r=assign(w,t,site,atBar,null);
        if(r==null)return false;
        var room=r.getAttached(ROOM);
        room.service.startCleanup(d,approach,atBar);
        room.until=w.getGameTime()+2400;
        return true;
    }
    private static void dispatch(LivingEntity p,Visit v){
        var waiter=assign((ServerLevel)p.level(),v.town,v.site,v.atBar,p);
        if(waiter!=null){
            var room=waiter.getAttached(ROOM);
            v.waitingForPlates=0;
            room.guest=p.getUUID();
            room.tableOrder=!v.atBar;
        }
    }
    private static boolean playerWaiting(ServerLevel w,BlockPos entrance){
        for(var player:w.players()){
            var visit=player.getAttached(VISIT);
            if(visit!=null&&visit.seat.exit().equals(entrance)
                    &&(visit.stage==Stage.WAIT||visit.stage==Stage.APPROACH))return true;
        }
        return false;
    }
    private static boolean available(Resident r){
        return r!=null&&r.canServeTable()&&(!r.hasAttached(ROOM)||idle(r));
    }
    private static boolean waitingAtBar(List<Resident> people,BlockPos entrance){
        for(var person:people){
            var visit=person.getAttached(VISIT);
            if(visit!=null&&visit.atBar&&visit.seat.exit().equals(entrance)
                    &&(visit.stage==Stage.WAIT||visit.stage==Stage.APPROACH))return true;
        }
        return false;
    }
    // A null guest means a return trip. A player at a table has priority
    // over a patron only when they need the same worker.
    private static Resident assign(ServerLevel w,Town t,Hours.Site site,boolean atBar,LivingEntity guest){
        var lot=site.lot();
        var origin=t.at(lot,0,1,1);
        var staff=w.getEntitiesOfClass(Resident.class,new AABB(origin).inflate(24));
        if(t.plan.restaurant()){
            if(guest instanceof Resident&&playerWaiting(w,origin))return null;
            var trays=new HashSet<BlockPos>();
            var counters=new HashSet<BlockPos>();
            Resident free=null;
            for(var r:staff){
                if(!InnStaff.server(r)||!site.covers(t,r.workplace()))continue;
                var room=r.getAttached(ROOM);
                if(room!=null){
                    if(guest!=null&&guest.getUUID().equals(room.guest))return null;
                    if(room.service!=null){
                        trays.add(room.service.station);
                        counters.add(room.service.plating);
                    }
                }else if(free==null&&(guest==null?InnStaff.cleaningDuty(w,r):InnStaff.onDuty(w,r))
                        &&r.canServeTable()&&site.covers(t,r.blockPosition()))free=r;
            }
            if(free==null)return null;
            int required=guest==null?-1:guest.getAttached(VISIT).waitingForPlates;
            var service=InnService.reserve(w,t,lot,trays,counters,required,free.blockPosition());
            if(service==null)return null;
            startInnJob(w,free,t,site,service);
            return free;
        }
        Resident keeper=null,server=null;
        for(var r:staff){
            var room=r.getAttached(ROOM);
            if(room!=null&&origin.equals(room.entrance)&&(site.role()!=TAVERN
                    ||guest!=null&&guest.getUUID().equals(room.guest)))return null;
            if(r.trade()!=TAVERN||r.workplace()==null||!site.covers(t,r.workplace())
                    ||!r.isAlive()||!site.covers(t,r.blockPosition()))continue;
            if(r.server())server=r;
            else keeper=r;
        }
        if(guest instanceof Resident&&(!atBar||server==null)&&playerWaiting(w,origin))return null;
        if(site.role()==TAVERN){
            var r=atBar||server==null?keeper:server;
            if(atBar&&guest==null&&!available(keeper)&&available(server)&&BarService.backlog(w,t,lot,true,3))r=server;
            boolean helpingTables=!atBar&&server!=null&&!available(server);
            if(helpingTables){
                // Let the server handle ordinary traffic. Cover a slow table
                // or a pile of returns once the bar itself is caught up.
                if(!available(keeper)||!server.hasAttached(ROOM)||waitingAtBar(staff,origin)
                        ||BarService.backlog(w,t,lot,true,1))return null;
                if(guest==null){
                    if(playerWaiting(w,origin)||!BarService.backlog(w,t,lot,false,3))return null;
                }else if(w.getGameTime()-guest.getAttached(VISIT).requestedAt<100)return null;
                r=keeper;
            }
            if(!available(r))return null;
            // Reserve the shared tray from assignment through its return.
            // The keeper can serve stools by hand throughout a table run.
            var other=r==keeper?server:keeper;
            var job=other==null?null:other.getAttached(ROOM);
            if((!atBar||r==server)&&job!=null&&job.needsTray())return null;
            var room=new Room(w,t,site);
            if((helpingTables||atBar&&r==server)&&(room.service==null||room.service.pass==null))return null;
            interruptPolish(r);
            r.changeService();
            r.addTag(STAFF);
            r.setAttached(ROOM,room);
            return r;
        }
        var waiter=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
        if(waiter==null)return null;
        var room=new Room(w,t,site);
        for(var point:List.of(room.counter,origin,t.at(lot,0,1,2))){
            waiter.snapTo(Vec3.atBottomCenterOf(point).add(0,.08,0));
            if(!w.noCollision(waiter)||!w.getEntitiesOfClass(LivingEntity.class,waiter.getBoundingBox()).isEmpty())continue;
            waiter.setAttached(ROOM,room);
            waiter.addTag(STAFF);
            waiter.dress(site.role(),origin.asLong(),staff);
            String name=List.of("Mira","Hugh","Isla","Kit","Alma","Leon").get(Math.floorMod(origin.hashCode(),6));
            waiter.setCustomName(Component.literal(name+" · Server"));
            return w.addFreshEntity(waiter)?waiter:null;
        }
        return null;
    }
    static void startInnJob(ServerLevel w,Resident worker,Town t,Hours.Site site,BarService service){
        worker.changeService();
        var room=new Room(w,t,site,service);
        room.until=w.getGameTime()+1800;
        worker.setAttached(ROOM,room);
    }
    static boolean walk(ServerLevel w,Resident waiter,BlockPos target,double reach){
        if(waiter.distanceToSqr(Vec3.atBottomCenterOf(target))<reach*reach){
            waiter.getNavigation().stop();
            return true;
        }
        waiter.traffic.navigate(w,waiter,target,1);
        return false;
    }
    static void release(ServerLevel w,Resident r){
        var room=r.getAttached(ROOM);
        if(room==null)return;
        r.removeAttached(ROOM);
        r.removeTag(STAFF);
        r.stopWiping();
        if(r.trade()==TAVERN)r.nextPolish=r.tickCount+60+r.getRandom().nextInt(81);
        if(carrying(r))r.removeAttached(CARRY);
        if(room.service!=null)room.service.finish();
        r.changeService();
    }
    static boolean attend(ServerLevel w,Resident waiter){
        var room=waiter.getAttached(ROOM);
        if(room==null)return false;
        var bar=room.service;
        if(bar!=null){
            if(bar.carrying()!=carrying(waiter))waiter.setAttached(CARRY,bar.carrying());
            bar.follow(waiter);
        }
        if(waiter.tickCount%4!=0)return true;
        var now=w.getGameTime();
        if(bar!=null&&bar.clearing()){
            if(bar.clearStep(waiter)||now>=room.until)release(w,waiter);
            return true;
        }
        if(bar!=null&&bar.cleaning()){
            if(now>=room.until||bar.idle()&&!waiter.canServeTable()||bar.cleaned(waiter))release(w,waiter);
            return true;
        }
        var id=room.guest;
        var p=id!=null&&w.getEntity(id) instanceof LivingEntity guest?guest:null;
        var v=p==null?null:p.getAttached(VISIT);
        if(v==null||!v.valid(p)||!v.seat.exit().equals(room.entrance)
                ||v.stage==Stage.REST||v.stage==Stage.WAIT||v.stage==Stage.ON_TABLE||v.stage==Stage.EATING){
            if(id!=null){
                room.guest=null;
                waiter.getNavigation().stop();
                if(waiter instanceof Visitor)waiter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                room.until=now+240;
            }
            if(walk(w,waiter,room.counter,.9)||now>=room.until){
                release(w,waiter);
                if(waiter instanceof Visitor)waiter.discard();
            }
            return true;
        }
        switch(v.stage){
            case APPROACH,SERVE -> {
                if(!walk(w,waiter,v.seat.approach(),1.22))break;
                waiter.getLookControl().setLookAt(p,70,50);
                waiter.wave();
                if(v.stage==Stage.APPROACH){
                    if(p instanceof ServerPlayer user)menu(user,v,waiter);
                    else choose(w,(Resident)p,v);
                }
                else{
                    if(bar!=null&&!bar.complete()){
                        if(p instanceof ServerPlayer user)Law.tell(user,"Order cancelled. No charge.");
                        v.set(p,Stage.REST,0);
                    }else{
                        boolean delivered=p instanceof ServerPlayer user?deliver(user,v):deliver(w,(Resident)p,v);
                        if(delivered&&bar!=null)bar.delivered();
                    }
                    room.guest=null;
                    room.until=now+240;
                    if(v.atBar)release(w,waiter);
                    if(waiter instanceof Visitor)waiter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                }
            }
            case MENU -> waiter.getLookControl().setLookAt(p,70,50);
            case PICKUP -> {
                if(bar!=null){
                    // A small inn has just one server. Free that worker for dirty
                    // returns rather than waiting at an empty plate shelf.
                    int shortfall=bar.waitForStock(v.order,v.guests.size());
                    if(shortfall>0){
                        v.waitingForPlates=shortfall;
                        release(w,waiter);
                        break;
                    }
                    String error=bar.prepare(waiter,v.order,v.guests.size(),v.atBar);
                    if(error==null)break;
                    if(!error.isEmpty()){
                        v.set(p,Stage.REST,0);
                        if(p instanceof ServerPlayer user)Law.tell(user,error+" No charge.");
                        break;
                    }
                }else{
                    if(!walk(w,waiter,room.counter,1.1))break;
                    if(waiter instanceof Visitor)waiter.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(v.order.getFirst().item()));
                    waiter.wave();
                }
                v.set(p,Stage.SERVE,v.town.plan.restaurant()?700:340);
            }
        }
        return true;
    }

    // Patrons choose from the same stock as players. Only table orders need a tray.
    static void request(ServerLevel w,Resident patron,Seat seat){
        if(!seat.tavern()||seat.game()||!Seat.mount(patron.getVehicle())||patron.hasAttached(VISIT))return;
        var t=Town.find(w,seat.pos());
        var site=inside(t,seat.pos());
        if(site==null||!open(w,site))return;
        var top=tabletop(patron,t,site.lot(),seat);
        if(top==null)return;
        if(ages.Decor.id(w.getBlockState(seat.pos())).equals("bar_stool")){
            // The customer approached from the public side. The keeper
            // takes their order from the service side of the counter.
            var layout=new BarLayout(w,t,site.lot());
            var stand=layout.approach(top);
            if(stand!=null)seat=new Seat(seat.pos(),stand,seat.exit(),true);
        }
        patron.setAttached(VISIT,new Visit(patron,t,site,seat,top));
    }
    static boolean ordering(Resident patron){return patron.hasAttached(VISIT);}
    static void patronTick(ServerLevel w,Resident patron){
        var v=patron.getAttached(VISIT);
        if(v==null)return;
        if(!v.valid(patron)||v.stage==Stage.REST||Games.playing(patron)){
            leave(w,patron);
            return;
        }
        long now=w.getGameTime();
        if((v.stage==Stage.APPROACH||v.waitingForPlates>0)&&patron.tickCount%20==0)dispatch(patron,v);
        if(v.stage==Stage.EATING&&!patron.isUsingItem()){leave(w,patron);return;}
        if(now<v.deadline)return;
        if(v.stage==Stage.WAIT){
            v.set(patron,Stage.APPROACH,900);
            dispatch(patron,v);
        }else if(v.stage==Stage.ON_TABLE&&v.serving.isAlive()){
            var item=v.order.getFirst().item();
            TableOrders.taken(w,v.serving);
            v.serving=null;
            patron.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));
            patron.startUsingItem(InteractionHand.MAIN_HAND);
            v.set(patron,Stage.EATING,80);
        }else leave(w,patron);
    }
    static void leave(ServerLevel w,Resident patron){
        var v=patron.getAttached(VISIT);
        if(v==null)return;
        patron.removeAttached(VISIT);
        if(v.stage!=Stage.ON_TABLE&&v.stage!=Stage.EATING)return;
        if(v.serving!=null)v.serving.discard();
        if(v.stage==Stage.EATING){
            patron.stopUsingItem();
            patron.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
        if(v.order.getFirst().item() instanceof Tankards.Drink drink)
            clearSetting(w,v,drink.vessel.emptyId);
        else if(v.stage==Stage.ON_TABLE)clearSetting(w,v,"empty_plate");
    }
    private static void clearSetting(ServerLevel w,Visit v,String id){
        boolean bar=physical(v.town,v.site);
        boolean plate=id.equals("empty_plate");
        var vessel=Vessel.forEmpty(id);
        if(w.hasChunkAt(v.table)&&!w.isEmptyBlock(v.table)){
            if(!bar){BarService.clearInn(w,v.table,v.seat.pos(),id);return;}
            if(plate){BarService.leavePlate(w,v.table,v.seat.pos(),v.seat.approach());return;}
            if(BarService.leave(w,v.table,v.seat.pos(),v.seat.approach(),vessel))return;
        }
        if(bar&&!plate)Tankards.put(w,v.town,v.site.lot(),1,vessel);
    }
    private static List<Market.Line> offers(ServerLevel w,Visit v){
        if(v.town.plan.restaurant())return InnService.menu(w,v.town);
        return v.site.role()==TAVERN?Market.menu(w,v.town,v.site.lot()):Market.offers(v.town,v.site.role());
    }
    private static void choose(ServerLevel w,Resident patron,Visit v){
        var book=Ledger.read(w,v.town);
        var menu=offers(w,v);
        var options=new ArrayList<Market.Line>();
        // Preserve the last few portions for players, as in Visitor.browse.
        var stock=new EnumMap<Vessel,Boolean>(Vessel.class);
        for(var line:menu)if(line.buying()&&(line.good().key().equals("water")||book.stock(line.good())>4)){
            if(line.good().item() instanceof Tankards.Drink d&&physical(v.town,v.site)
                    &&!stock.computeIfAbsent(d.vessel,vessel->Tankards.shelf(w,v.town,v.site.lot(),vessel)!=null))continue;
            options.add(line);
        }
        if(options.isEmpty()){v.set(patron,Stage.REST,0);return;}
        var choice=options.get(patron.getRandom().nextInt(options.size()));
        v.order=List.of(choice.good());
        v.quotes.put(choice.good(),choice.price(v.town,book));
        v.guests=List.of(patron.getUUID());
        v.set(patron,Stage.PICKUP,v.town.plan.restaurant()?2000:760);
    }
    private static boolean deliver(ServerLevel w,Resident patron,Visit v){
        var book=Ledger.read(w,v.town);
        var dish=v.order.getFirst();
        var staged=new ArrayList<Display.ItemDisplay>();
        if(!dish.key().equals("water")&&book.stock(dish)<=4
                ||!v.place(patron,v.order,staged)){
            staged.forEach(Entity::discard);
            v.set(patron,Stage.REST,0);
            return false;
        }
        v.serving=staged.getFirst();
        v.set(patron,Stage.ON_TABLE,30+patron.getRandom().nextInt(25));
        charge(w,v,book);
        return true;
    }
    private static void charge(ServerLevel w,Visit v,Ledger book){
        var next=book.copy(book.day());
        for(var g:v.order)if(!g.key().equals("water"))next.change(g,-v.guests.size());
        var role=v.site.role();
        next.counts().put("till."+role,book.till(v.town,role)+cost(v));
        next.save(w,v.town);
    }
    private static void menu(ServerPlayer p,Visit v,Resident server){
        v.set(p,Stage.MENU,600);
        v.token=UUID.randomUUID().toString();
        v.guests=v.party(p);
        v.quotes.clear();
        var book=Ledger.read(p.level(),v.town);
        var lines=new ArrayList<String>();
        lines.add(v.token);
        lines.add(Establishments.name(v.town.plan,v.site.lot(),v.site.role()));
        lines.add(server.getName().getString().split(" · ")[0]);
        lines.add(""+new Purse(p).balance());
        lines.add(""+v.guests.size());
        lines.add(""+v.paid);
        var offers=offers(p.level(),v);
        for(var line:offers)if(line.buying()&&line.good().unlocked(p)){
            var g=line.good();
            int price=line.price(v.town,book);
            v.quotes.put(g,price);
            lines.add(g.key()+" "+price+" "+book.stock(g));
        }
        p.setAttached(PANEL,List.copyOf(lines));
    }
    static int call(ServerPlayer p){
        check(p);
        var v=p.getAttached(VISIT);
        if(v==null){
            Law.tell(p,"Sit at a dining table during service. At the bar, ask the keeper directly.");
            return 0;
        }
        if(v.stage==Stage.REST)v.set(p,Stage.WAIT,1);
        else if(v.stage==Stage.PICKUP||v.stage==Stage.SERVE)Commerce.message(p,"Your order is on its way.");
        else Commerce.message(p,"Your server is coming.");
        return 1;
    }
    static int command(ServerPlayer p,String[] args){
        if(args.length==1)return call(p);
        var v=p.getAttached(VISIT);
        if(v==null||v.stage!=Stage.MENU||args.length<3||!args[2].equals(v.token)||!v.valid(p))return 0;
        if(args[1].equals("done")){
            v.set(p,Stage.REST,0);
            if(v.paid>0){Law.tell(p,"Table settled · "+v.paid+" nickel paid.");v.paid=0;}
            Council.links(p,"Call server=dine");
            return 1;
        }
        boolean round=args[1].equals("round");
        if(!round&&!args[1].equals("order")||args.length<4||args.length>5)return 0;
        var order=new ArrayList<Market.Good>();
        for(int i=3;i<args.length;i++){
            var g=Market.goods.get(args[i]);
            if(!v.quotes.containsKey(g)||order.contains(g))return 0;
            order.add(g);
        }
        v.order=List.copyOf(order);
        if(!round)v.guests=List.of(p.getUUID());
        String error=transaction(p,v,false);
        if(error!=null){
            v.set(p,Stage.REST,0);
            Law.tell(p,error);
            Council.links(p,"Call server=dine");
            return 0;
        }
        v.set(p,Stage.PICKUP,v.town.plan.restaurant()?2000:760);
        Commerce.message(p,"Coming right up! Pay on delivery · "+cost(v)+" nickel.");
        return 1;
    }
    private static int cost(Visit v){return v.order.stream().mapToInt(v.quotes::get).sum()*v.guests.size();}
    private static boolean deliver(ServerPlayer p,Visit v){
        String error=transaction(p,v,true);
        v.set(p,Stage.REST,0);
        if(error!=null)Law.tell(p,error+" No charge.");
        else{
            v.paid+=cost(v);
            Law.tell(p,"Enjoy! Paid "+cost(v)+" nickel · Table total "+v.paid+" nickel.");
        }
        Council.links(p,"Another order=dine");
        return error==null;
    }
    // Stage every place setting before collecting payment for the round.
    // Use the exact quoted price and recipients even if a new guest has arrived.
    private static String transaction(ServerPlayer p,Visit v,boolean commit){
        var w=p.level();
        var book=Ledger.read(w,v.town);
        int count=v.guests.size(),amount=cost(v);
        for(var g:v.order)if(!g.key().equals("water")&&book.stock(g)<count)return "Sold out of "+g.title()+".";
        var diners=new LinkedHashMap<ServerPlayer,Visit>();
        var purse=new Purse(p);
        String payment=purse.pay(amount);
        if(payment!=null)return payment;
        for(var id:v.guests){
            if(!(w.getPlayerByUUID(id) instanceof ServerPlayer guest))return "A guest has left.";
            var visit=guest.getAttached(VISIT);
            if(visit==null||!visit.valid(guest)||!v.sameTable(w,visit))return "A guest has left the table.";
            if(TableOrders.waiting(guest,visit.table))return "Pick up the last order before ordering again.";
            diners.put(guest,visit);
        }
        if(commit){
            var staged=new ArrayList<Display.ItemDisplay>();
            for(var entry:diners.entrySet()){
                var seat=entry.getValue();
                if(!seat.place(entry.getKey(),v.order,staged)){
                    staged.forEach(Entity::discard);
                    return "I couldn't set the order down.";
                }
            }
            charge(w,v,book);
            purse.commit();
            for(var guest:diners.keySet()){
                if(guest!=p)Law.tell(guest,p.getScoreboardName()+" bought a round for the table.");
                Commerce.message(guest,"Right-click your place at the table to pick up each item.");
            }
        }
        return null;
    }
}
