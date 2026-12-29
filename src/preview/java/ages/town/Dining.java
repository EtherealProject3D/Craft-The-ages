package ages.town;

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
    private static Hours.Site inside(Town t,BlockPos at){
        if(t!=null)for(var s:t.premises){
            var l=s.lot();
            if((s.role()==TAVERN||s.role()==INNKEEPER)&&s.covers(t,at)
                &&at.getY()>l.y()&&at.getY()<l.y()+9)return s;
        }
        return null;
    }
    static void register(){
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

    private enum Stage { WAIT, APPROACH, MENU, PICKUP, SERVE, REST }
    private static final class Visit {
        final Town town;
        final Hours.Site site;
        final Seat seat;
        final BlockPos table;
        final UUID mount;
        Stage stage;
        long deadline;
        String token;
        List<UUID> guests=List.of();
        final Map<Market.Good,Integer> quotes=new LinkedHashMap<>();
        List<Market.Good> order=List.of();
        int paid;
        Visit(ServerPlayer p,Town town,Hours.Site site,Seat seat,BlockPos table){
            this.town=town;this.site=site;this.seat=seat;this.table=table;mount=p.getVehicle().getUUID();
            set(p,seat.game()?Stage.REST:Stage.WAIT,20);
        }
        void set(ServerPlayer p,Stage next,int ticks){
            stage=next;deadline=p.level().getGameTime()+ticks;
            if(next!=Stage.MENU&&p.getAttached(PANEL)!=null)p.removeAttached(PANEL);
        }
        boolean valid(ServerPlayer p){
            var w=p.level();
            return p.isAlive()&&!p.isSpectator()&&Seat.mount(p.getVehicle())&&mount.equals(p.getVehicle().getUUID())
                &&seat.pos().equals(p.getVehicle().blockPosition())&&Seat.intact(w,seat.pos())
                &&table.equals(tabletop(p,town,site.lot(),seat))&&open(w,site)&&!Law.held(p)&&Law.local(p,town)==null;
        }
        boolean sameTable(Visit other){
            if(table.equals(other.table))return true;
            if(!seat.exit().equals(other.seat.exit())||seat.game()||other.seat.game()||site.role()!=TAVERN)return false;
            // A long trestle occupies two or three joined table blocks.
            var l=site.lot();
            if(Hours.u(town,l,table)==-3&&Hours.u(town,l,other.table)==-3){
                int a=Hours.v(town,l,table),b=Hours.v(town,l,other.table);
                int first=Math.min(a,b);
                return Math.abs(a-b)==1&&(first==7&&town.plan.longTrestle(l)||first==12&&town.plan.grandStone(l));
            }
            return Hours.v(town,l,table)==Hours.v(town,l,other.table)
                &&Math.abs(Hours.u(town,l,table)-Hours.u(town,l,other.table))<=2;
        }
        List<UUID> party(ServerPlayer p){
            var ids=new ArrayList<UUID>();
            ids.add(p.getUUID());
            for(var other:p.level().players()){
                var guest=other.getAttached(VISIT);
                if(other!=p&&guest!=null&&sameTable(guest)&&guest.valid(other))ids.add(other.getUUID());
            }
            return ids;
        }
    }
    private static boolean open(ServerLevel w,Hours.Site site){
        return site.role()==TAVERN?Hours.open(TAVERN,w):Hours.kitchen(w);
    }
    private static BlockPos tabletop(ServerPlayer p,Town t,Plan.Lot lot,Seat seat){
        var w=p.level();
        if(seat.game()){
            var board=GameTable.at(p,null);
            return board==null?null:board.pos();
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
            for(var seat:t.seats())if(seat.tavern()&&seat.pos().equals(chair)){
                if(ages.Decor.id(w.getBlockState(chair)).equals("bar_stool"))return;
                var top=tabletop(p,t,s.lot(),seat);
                if(top==null)return;
                visit=new Visit(p,t,s,seat,top);
                if(!visit.valid(p))return;
                p.setAttached(VISIT,visit);
                if(!seat.game())p.setAttached(TABLE,top);
                else Council.links(p,"Call server=dine");
                break;
            }
        }
        if(visit==null||visit.stage==Stage.REST)return;
        if(visit.stage==Stage.APPROACH&&p.tickCount%20<5)dispatch(p,visit);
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

    // Servers are shift visitors. Like ordinary visitors they are not saved.
    // Keep a single server per dining room, leaving reception and the bar staffed.
    private record Room(BlockPos entrance,BlockPos counter){}
    private static final AttachmentType<Room> ROOM=AttachmentRegistry.<Room>builder()
        .buildAndRegister(Identifier.parse("crafttheages:dining_room"));
    private static final AttachmentType<UUID> GUEST=AttachmentRegistry.<UUID>builder()
        .buildAndRegister(Identifier.parse("crafttheages:dining_guest"));
    private static void dispatch(ServerPlayer p,Visit v){
        var w=p.level();
        var origin=v.seat.exit();
        if(!w.getEntitiesOfClass(Visitor.class,new AABB(origin).inflate(24),
            npc->npc.getAttached(ROOM)!=null&&origin.equals(npc.getAttached(ROOM).entrance)).isEmpty())return;
        var waiter=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
        if(waiter==null)return;
        var lot=v.site.lot();
        var counter=v.town.at(lot,v.site.role()==TAVERN?1:0,1,v.site.role()==TAVERN?4:3);
        for(var point:List.of(counter,origin,v.town.at(lot,0,1,2))){
            var start=Vec3.atBottomCenterOf(point).add(0,.08,0);
            waiter.snapTo(start);
            if(!w.noCollision(waiter)||!w.getEntitiesOfClass(LivingEntity.class,waiter.getBoundingBox()).isEmpty())continue;
            waiter.setAttached(ROOM,new Room(origin,counter));
            waiter.addTag(STAFF);
            waiter.dress(v.site.role(),origin.asLong(),w.getEntitiesOfClass(Resident.class,new AABB(origin).inflate(16)));
            String name=List.of("Mira","Hugh","Isla","Kit","Alma","Leon").get(Math.floorMod(origin.hashCode(),6));
            waiter.setCustomName(Component.literal(name+" · Server"));
            w.addFreshEntity(waiter);
            return;
        }
    }
    private static boolean walk(ServerLevel w,Visitor waiter,BlockPos target,double reach){
        if(waiter.distanceToSqr(Vec3.atBottomCenterOf(target))<reach*reach){
            waiter.getNavigation().stop();
            return true;
        }
        waiter.traffic.navigate(w,waiter,target,1);
        return false;
    }
    static boolean attend(ServerLevel w,Visitor waiter){
        var room=waiter.getAttached(ROOM);
        if(room==null)return false;
        if(waiter.tickCount%4!=0)return true;
        var id=waiter.getAttached(GUEST);
        ServerPlayer p=id==null?null:w.getPlayerByUUID(id) instanceof ServerPlayer user?user:null;
        var v=p==null?null:p.getAttached(VISIT);
        if(v==null||!v.valid(p)||!v.seat.exit().equals(room.entrance)||v.stage==Stage.REST||v.stage==Stage.WAIT){
            if(id!=null){
                waiter.removeAttached(GUEST);waiter.getNavigation().stop();
                waiter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            }
            for(var guest:w.players()){
                var request=guest.getAttached(VISIT);
                if(request!=null&&request.stage==Stage.APPROACH&&request.seat.exit().equals(room.entrance)){
                    waiter.setAttached(GUEST,guest.getUUID());waiter.getNavigation().stop();return true;
                }
            }
            if(walk(w,waiter,room.counter,1)||waiter.tickCount>1200)waiter.discard();
            return true;
        }
        switch(v.stage){
            case APPROACH,SERVE -> {
                if(!walk(w,waiter,v.seat.approach(),1.4))break;
                waiter.getLookControl().setLookAt(p,70,50);
                waiter.wave();
                if(v.stage==Stage.APPROACH)menu(p,v,waiter);
                else deliver(p,v);
            }
            case MENU -> waiter.getLookControl().setLookAt(p,70,50);
            case PICKUP -> {
                if(!walk(w,waiter,room.counter,1.1))break;
                waiter.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(v.order.getFirst().item()));
                waiter.wave();
                v.set(p,Stage.SERVE,360);
            }
        }
        return true;
    }

    private static void menu(ServerPlayer p,Visit v,Visitor server){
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
        for(var line:Market.offers(v.town,v.site.role()))if(line.buying()&&line.good().unlocked(p)){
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
        v.set(p,Stage.PICKUP,380);
        Commerce.message(p,"Coming right up! Pay on delivery · "+cost(v)+" nickel.");
        return 1;
    }
    private static int cost(Visit v){return v.order.stream().mapToInt(v.quotes::get).sum()*v.guests.size();}
    private static void deliver(ServerPlayer p,Visit v){
        String error=transaction(p,v,true);
        v.set(p,Stage.REST,0);
        if(error!=null)Law.tell(p,error+" No charge.");
        else{
            v.paid+=cost(v);
            Law.tell(p,"Enjoy! Paid "+cost(v)+" nickel · Table total "+v.paid+" nickel.");
        }
        Council.links(p,"Another order=dine");
    }
    // Dry-run each purse, including the host's change, before committing any.
    // Use the exact quoted price and recipients even if a new guest has arrived.
    private static String transaction(ServerPlayer p,Visit v,boolean commit){
        var w=p.level();
        var book=Ledger.read(w,v.town);
        int count=v.guests.size(),amount=cost(v);
        for(var g:v.order)if(book.stock(g)<count)return "Sold out of "+g.title()+".";
        var purses=new LinkedHashMap<ServerPlayer,Purse>();
        for(var id:v.guests){
            if(!(w.getPlayerByUUID(id) instanceof ServerPlayer guest))return "A guest has left.";
            var visit=guest.getAttached(VISIT);
            if(visit==null||!visit.valid(guest)||!v.sameTable(visit))return "A guest has left the table.";
            var purse=new Purse(guest);
            if(guest==p){
                var error=purse.pay(amount);
                if(error!=null)return error;
            }
            for(var dish:v.order)if(!purse.give(dish.item(),1))return guest==p?Purse.FULL:"A guest has no inventory space.";
            purses.put(guest,purse);
        }
        if(commit){
            var next=book.copy(book.day());
            for(var g:v.order)next.change(g,-count);
            var role=v.site.role();
            next.counts().put("till."+role,book.till(v.town,role)+amount);
            next.save(w,v.town);
            purses.values().forEach(Purse::commit);
            for(var guest:purses.keySet()){
                if(guest!=p)Law.tell(guest,p.getScoreboardName()+" bought a round for the table.");
                showOrder(w,guest.getAttached(VISIT),v.order);
            }
        }
        return null;
    }

    // A short, non-pickable presentation on the table. Actual items are already
    // in each guest's inventory. Never save displays or replace a furnished block.
    private static void showOrder(ServerLevel w,Visit visit,List<Market.Good> dishes){
        var table=visit.table;
        var toward=Vec3.atLowerCornerOf(visit.seat.pos().subtract(table)).normalize();
        var edge=Vec3.atCenterOf(table).add(toward.scale(.34));
        for(int i=0;i<dishes.size();i++){
            var dish=dishes.get(i);
            var plate=new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w){
                @Override public boolean shouldBeSaved(){return false;}
                @Override public void tick(){super.tick();if(tickCount>60)discard();}
            };
            boolean mug=ages.FarmGoods.DRINKS.contains(dish.key());
            plate.setItemStack(new ItemStack(dish.item()));
            plate.setItemTransform(ItemDisplayContext.NONE);
            var scale=new org.joml.Vector3f(mug?.72f:.3f);
            var pose=new org.joml.Quaternionf();
            if(!mug)pose.rotateX((float)Math.PI/2);
            plate.setTransformation(new com.mojang.math.Transformation(null,pose,scale,null));
            double shift=dishes.size()==1?0:(i==0?-.18:.18);
            plate.snapTo(edge.add(toward.z*shift,mug?.70:.57,-toward.x*shift));
            w.addFreshEntity(plate);
        }
    }
}
