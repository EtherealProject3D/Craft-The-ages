package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;

// Visitors belong to the loaded streets. Permanent residents still retain
// their own bed, employment, supper and seats when the town unloads.
final class Visitor extends Resident {
    private Town town;
    private boolean carrier;
    private BlockPos target;
    private int stop,leaveAt,identity;
    private boolean finished,local,leaving,arrived;
    private Seat seat;
    private int retrySeat,restUntil;
    private long lastMeal=Long.MIN_VALUE;
    // Stagger the visitors at each sitting. Daytime restaurant traffic is
    // independent of the grand inn bar's evening opening hours.
    private long sitting(ServerLevel w){
        int time=Hours.time(w);
        int start;
        if(time<4000)start=0;                               // 06:00-10:00
        else if(time>=5000&&time<9000)start=5000;          // 11:00-15:00
        else if(time>=11000&&time<15500)start=11000;      // 17:00-21:30
        else return Long.MIN_VALUE;
        if(time-start<Math.floorMod(identity*370,2300))return Long.MIN_VALUE;
        return Law.day(w)*24000+start;
    }
    private ItemStack basket=ItemStack.EMPTY;
    private boolean far;
    private Trade shop;
    private String errand="Looking for a place to stay.";
    private static final Trade[] CLOTHES={Trade.TOWNHOUSE,Trade.MANOR,Trade.FARMSTEAD,Trade.CARPENTER,Trade.TAILOR,Trade.BOOKSHOP,Trade.FARMER,Trade.WEAVER,Trade.STORE,Trade.GROCER};
    private static final String[] NAMES={"Beck","Alys","Willem","Anja","Rowan","Petra","Ewan","Maia","Reynard","Kit"};
    private static final String[] LAST={"Ash","Birch","Moor","Vale","Bell","Stone","Marsh","Hill","Fox","Brook","Wright","Clay","Reed","Swan","Ford"};
    private static final String[] JOBS={"Neighbor","Merchant","Smallholder","Laborer","Apprentice","Scholar","Farmhand","Weaver","Shopper","Porter"};
    Visitor(EntityType<? extends Visitor> type,Level level){super(type,level);}
    @Override BlockPos hometown(){return town==null?null:town.shops.get(Trade.INNKEEPER);}

    // Temporary visitors get new UUIDs when a street reloads. Pick their
    // clothes by town and slot, then share the choice with every client.
    private static final EntityDataAccessor<Integer> LOOK=SynchedEntityData.defineId(Visitor.class,EntityDataSerializers.INT);
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(LOOK,-1);
    }
    static int skinCount(Trade role){return Arrays.asList(CLOTHES).contains(role)?16:4;}
    @Override int appearance(){
        int look=getEntityData().get(LOOK);
        return look<0?super.appearance():look;
    }
    void dress(Trade job,long seed,List<? extends Resident> crowd){
        uniform(job);
        int count=skinCount(job);
        int first=Math.floorMod(seed+job.ordinal()*7L,count);
        int used=0;
        for(var other:crowd)if(other.trade()==job)used|=1<<Math.floorMod(other.appearance(),count);
        int look=first;
        while((used&(1<<look))!=0){
            look=(look+1)%count;
            if(look==first)break;
        }
        getEntityData().set(LOOK,look);
    }

    static void register(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%4==0)FootTraffic.closeDoors(w);
            if(w.getGameTime()%20!=0)return;
            int time=Math.floorMod(w.getOverworldClockTime(),24000);
            if(time>=19900)return;
            var checked=new HashSet<String>();
            for(var p:w.players()){
                var t=Town.find(w,p.blockPosition());
                if(t==null||!checked.add(t.id))continue;
                if(t.plan.layout<16&&(w.getGameTime()%80!=0||time<500||time>=18800||time>=11500&&t.plan.layout<15))continue;
                var center=new BlockPos(t.x,t.plan.base+1,t.z);
                if(!w.hasChunkAt(center))continue;
                // Include permanent workers when choosing unused looks, but
                // only count this town's temporary guests toward its quota.
                var crowd=w.getEntitiesOfClass(Resident.class,new AABB(center).inflate(t.plan.radius+8),
                    r->!(r instanceof Visitor v)||v.town==t||v.town!=null&&v.town.id.equals(t.id));
                var book=Ledger.read(w,t);
                int count=1+t.rank()+Math.min(4,book.counts().getOrDefault("settlers",0));
                if(time<11500&&book.claims().containsKey("cargo")&&crowd.stream().noneMatch(r->r instanceof Visitor v&&v.carrier)){
                    var origin=t.gates.isEmpty()?center.offset(2,0,-3):t.gates.values().iterator().next();
                    if(w.hasChunkAt(origin)){
                        var courier=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
                        if(courier!=null){
                            courier.town=t;
                            courier.carrier=true;
                            courier.uniform(Trade.PEDDLER);
                            courier.setCustomName(Component.literal("Caravan merchant · "+book.claims().get("caravan")));
                            courier.setCustomNameVisible(true);
                            courier.snapTo(origin,0,0);
                            if(w.noCollision(courier))w.addFreshEntity(courier);
                        }
                    }
                }
                if(t.plan.layout>=16){
                    populate(w,t,time,crowd,book);
                    continue;
                }
                for(int i=0;i<Math.min(count,NAMES.length);i++){
                    int id=i;
                    if(crowd.stream().anyMatch(v->v.entityTags().contains("cta_guest_"+id)))continue;
                    var pos=center.offset((i%3-1)*2,0,i<3?-2:i<6?2:i<9?-4:4);
                    if(!w.hasChunkAt(pos))continue;
                    var v=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
                    if(v==null)break;
                    v.town=t;
                    v.identity=i;
                    v.stop=i;
                    v.addTag("cta_guest_"+i);
                    v.dress(CLOTHES[i],t.plan.seed+i,crowd);
                    v.setCustomName(Component.literal(NAMES[i]+(i>t.rank()?" · Settler":i%3==0?" · Traveler":" · Shopper")));
                    v.snapTo(pos,0,0);
                    if(w.noCollision(v)){w.addFreshEntity(v);break;}
                }
            }
        });
    }

    static void populate(ServerLevel w,Town t,int time,List<Resident> crowd,Ledger book){
        var area=Neighborhood.of(t);
        var present=new BitSet();
        for(var actor:crowd)if(actor instanceof Visitor v&&!v.carrier)present.set(v.identity);
        int count=area.locals+area.travelers+Math.min(4,book.counts().getOrDefault("settlers",0));
        int budget=4;
        for(int slot=0;slot<count&&budget>0;slot++){
            int i=Math.floorMod(slot+w.getGameTime()/20*7,count);
            boolean local=i>=area.travelers;
            if(present.get(i)||!Neighborhood.active(i,local,time))continue;
            boolean lodger=!local&&i%4==0;
            int seed=Math.floorMod(t.plan.seed+31L*i+(local?0:Law.day(w)/(lodger?3:1)*59),150);
            int pick=seed*37+slot+(int)(w.getGameTime()/20);
            boolean early=time-Neighborhood.arrival(i,local)<350;
            var pool=!local&&!lodger?area.edge:early&&local?area.homes:area.streets;
            var pos=Neighborhood.free(w,pool,pick,null,true);
            if(pos==null)pos=Neighborhood.free(w,area.streets,pick,null,true);
            if(pos==null)continue;
            var v=TownPreview.VISITOR.create(w,EntitySpawnReason.EVENT);
            if(v==null)break;
            v.joinTown(t,i,local);
            v.stop=seed;
            v.addTag("cta_guest_"+i);
            v.addTag(local?"crafttheages_local":"crafttheages_traveler");
            int job=seed%CLOTHES.length;
            v.dress(CLOTHES[job],t.plan.seed+i/CLOTHES.length,crowd);
            String title=local?JOBS[job]:switch(i%5){
                case 0 -> "Traveling merchant";
                case 1 -> "Wayfarer";
                case 2 -> "Pilgrim";
                case 3 -> "Visiting farmer";
                default -> "Traveler";
            };
            v.setCustomName(Component.literal(NAMES[job]+" "+LAST[seed/NAMES.length]+" · "+title));
            v.snapTo(pos,0,0);
            if(w.noCollision(v)&&w.addFreshEntity(v)){
                crowd.add(v);
                budget--;
            }
        }
    }

    // Street crowds can use public premises during business hours and always
    // walk back out. Private rooms and player doors are never a shortcut.
    boolean permitted(BlockPos door){
        if(town==null||town.plan.layout<16)return true;
        if(!(level() instanceof ServerLevel w))return false;
        for(var site:town.premises){
            var lot=site.lot();
            if(!site.covers(town,door))continue;
            int u=Hours.u(town,lot,door),v=Hours.v(town,lot,door);
            int h=door.getY()-lot.y();
            if(h>3||site.home(u,h,v))return false;
            return Hours.open(site.role(),w)||site.covers(town,blockPosition());
        }
        return false;
    }

    @Override boolean claims(BlockPos pos){return seat!=null&&seat.pos().equals(pos)&&tickCount<leaveAt;}
    @Override void prepareForGame(ServerLevel level){
        PatronGames.release(level,this);
        super.prepareForGame(level);
        if(seat!=null&&restUntil!=0)leaveChair(level);
        target=null;
        seat=null;
    }

    void joinTown(Town town,int identity,boolean local){
        this.town=town;
        this.identity=identity;
        this.local=local;
    }
    boolean freeForGame(Town t,int time){
        return town!=null&&town.id.equals(t.id)&&!carrier&&!leaving&&!isPassenger()
            &&restUntil==0&&(seat==null||!seat.game())
            &&!isUsingItem()&&Neighborhood.active(identity,local,time)&&!pursuing&&!serving()
            &&trade()!=Trade.TAVERN&&trade()!=Trade.INNKEEPER&&!entityTags().contains(Dining.STAFF)
            &&isAlive()&&!isSleeping()&&!Games.playing(this);
    }
    void joinTable(ServerLevel w,Seat chair){
        getNavigation().stop();
        target=null;
        shop=null;
        seat=chair;
        leaveAt=Integer.MAX_VALUE;
        chair.reserve(w,this);
        basket=getMainHandItem().copy();
        setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        errand="I'm meeting a friend for a game of cards.";
    }
    void leaveTable(ServerLevel w,Seat chair){
        if(seat!=chair||!isAlive()||level()!=w)return;
        var mount=getVehicle();
        if(Seat.mount(mount)&&mount.blockPosition().equals(chair.pos())){
            stopRiding();
            if(!mount.isVehicle())mount.discard();
        }
        getNavigation().stop();
        leaveChair(w);
        retrySeat=tickCount+200;
        leaveAt=tickCount+140;
        target=chair.exit();
        arrived=false;
        errand="That was a good hand.";
    }

    private boolean rest(ServerLevel w,boolean indoor){
        if(tickCount<retrySeat)return false;
        retrySeat=tickCount+150+getRandom().nextInt(120);
        var seats=indoor?town.restSeats(w):town.seats();
        int size=seats.size();
        int offset=getRandom().nextInt(Math.max(1,size));
        for(int i=0;i<size;i++){
            var s=seats.get((i+offset)%size);
            if(s.tavern()!=indoor||s.pos().distSqr(blockPosition())>36*36
                    ||indoor&&town.innRoom(s.pos())<0&&!Hours.open(Trade.TAVERN,w)
                    ||!s.available(w,this))continue;
            seat=s;
            seat.reserve(w,this);
            target=s.approach();
            errand=indoor?"I could use a bite to eat.":"Just resting my feet.";
            leaveAt=tickCount+275;
            return true;
        }
        return false;
    }

    private void outing(ServerLevel w,int time){
        var area=Neighborhood.of(town);
        shop=null;
        seat=null;
        target=null;
        arrived=false;
        getNavigation().stop();
        int pick=identity*97+(++stop)*41;
        leaveAt=tickCount+250+getRandom().nextInt(120);
        leaving=!Neighborhood.active(identity,local,time);
        if(leaving){
            // A customer returns by the same door. Travelers who booked an
            // overnight stop head for the lobby instead of taking a road.
            if(!local&&identity%4==0){
                target=town.at(town.roomLots.getFirst(),0,1,2);
                errand="I'm spending the night at the inn.";
            }else{
                target=Neighborhood.free(w,local?area.homes:area.edge,pick,this,false);
                errand=local?"I'm off home.":"I need to reach the next village before dawn.";
            }
            return;
        }
        if(town.plan.restaurant()){
            var meal=sitting(w);
            if(meal!=Long.MIN_VALUE&&meal!=lastMeal&&rest(w,true))return;
            target=Neighborhood.free(w,area.streets,pick,this,false);
            errand="I'm taking a walk before my next stop.";
            return;
        }
        boolean rainy=w.isRaining();
        boolean evening=Hours.open(Trade.TAVERN,w);
        if((rainy||evening&&stop%3!=0||stop%5==0)&&rest(w,rainy||evening))return;
        if(rainy||evening&&stop%3!=0){
            // If there is no free table, move toward the neighborhood pub
            // or a covered market lane. Leave actual doorways unoccupied.
            var halls=evening?town.plan.taverns:town.roomLots;
            if(!halls.isEmpty()){
                var l=halls.get(Math.floorMod(identity+Law.day(w),halls.size()));
                var porch=town.at(l,identity%2==0?1:-1,1,-2);
                if(porch.distSqr(blockPosition())<44*44&&FootTraffic.open(w,porch,this)){
                    target=porch;
                    errand=rainy?"I'm looking for shelter.":"I'm meeting friends for supper.";
                }
            }
        }
        if(target==null&&!evening&&stop%3!=0){
            var shops=new ArrayList<>(town.shops.keySet());
            for(int i=0;i<shops.size();i++){
                var role=shops.get(Math.floorMod(i+pick,shops.size()));
                if(!Hours.open(role,w)||Market.offers(town,role).isEmpty())continue;
                var counter=town.shops.get(role);
                if(counter.distSqr(blockPosition())>36*36)continue;
                var venue=town.premises.stream().filter(s->s.role()==role).findFirst().orElse(null);
                if(venue==null)continue;
                var l=venue.lot();
                // Shop customers browse in front of the counter. Open-air
                // trades are approached from the sides of the street.
                var pos=Architecture.residence(role)&&role!=Trade.TAVERN&&l.depth()>=7
                    ?town.at(l,-1,1,l.depth()-4):town.at(l,stop%2==0?1:-1,1,venue.front()-2);
                if(!FootTraffic.open(w,pos,this))continue;
                shop=role;
                target=pos;
                errand="I'm calling at the "+role.title.toLowerCase(Locale.ROOT)+".";
                break;
            }
        }
        if(target==null){
            boolean meeting=stop%4==0;
            if(meeting)target=Neighborhood.free(w,area.square,pick,this,false);
            errand=target==null?"Taking the long way around.":"I'm meeting friends by the well.";
            if(target==null)target=Neighborhood.free(w,area.streets,pick,this,false);
        }
    }

    private void choose(ServerLevel w,int time){
        var shops=new ArrayList<>(town.shops.keySet());
        shops.removeIf(role->Market.offers(town,role).isEmpty()||town.plan.layout>=15&&!Hours.open(role,w));
        shop=null;
        stop++;
        if(!carrier&&time>=10000&&town.plan.layout>=15&&!town.plan.taverns.isEmpty()&&stop%4!=0){
            var venues=town.plan.taverns;
            var venue=venues.get(Math.floorMod(identity+Law.day(w),venues.size()));
            target=town.at(venue,0,1,2+(identity*3+stop)%6);
            errand="I'm meeting friends at the tavern.";
        }else if(carrier||time>=10000||stop%3==0||shops.isEmpty()){
            target=new BlockPos(town.x+(stop%3-1)*3,town.plan.base+1,town.z+(stop%2==0?2:-2));
            errand="I'm meeting friends by the well.";
        }else{
            shop=shops.get(Math.floorMod(stop*7+tickCount/120,shops.size()));
            if(finished)shop=Trade.INNKEEPER;
            target=town.shops.get(shop);
            errand="I'm visiting the "+shop.title.toLowerCase(Locale.ROOT)+".";
        }
        leaveAt=tickCount+240;
    }

    private void browse(ServerLevel w){
        // One sale per visitor per town day, even if the street unloads.
        // A browser only takes common goods and leaves the last units for players.
        if(shop==null||shop==Trade.TAVERN||shop==Trade.INNKEEPER||finished||town.plan.layout>=15&&!Hours.open(shop,w))return;
        // A larger street crowd must not empty the shops before players arrive.
        // Rotate purchasing slots each day, preserving the old daily budget.
        if(town.plan.layout>=16){
            var n=Neighborhood.of(town);
            if(Math.floorMod(identity+Law.day(w),n.locals+n.travelers)>town.rank()+2)return;
        }
        String key="visitor."+identity;
        var book=Ledger.read(w,town);
        if(book.claims().containsKey(key)){finished=true;return;}
        for(var offer:Market.offers(town,shop)){
            var g=offer.good();
            if(!offer.buying()||g.tier()!=0||book.stock(g)<=4)continue;
            var next=book.copy(book.day());
            next.change(g,-1);
            next.claims().put(key,g.key());
            next.counts().put("till."+shop,book.till(town,shop)+offer.price(town,book));
            next.save(w,town);
            finished=true;
            setItemSlot(EquipmentSlot.MAINHAND,new net.minecraft.world.item.ItemStack(g.item()));
            errand="I found "+g.title().toLowerCase(Locale.ROOT)+" at the "+shop.title.toLowerCase(Locale.ROOT)+".";
            return;
        }
    }

    @Override public void rideTick(){
        super.rideTick();
        if(level() instanceof ServerLevel&&Games.playing(this))return;
        if(!(level() instanceof ServerLevel w)||seat==null||seat.game())return;
        var mount=getVehicle();
        if(mount!=null&&(tickCount<restUntil||Dining.ordering(this))&&Seat.intact(w,seat.pos())
                &&Neighborhood.active(identity,local,Hours.time(w))
                &&(!seat.tavern()||town.innRoom(seat.pos())>=0||Hours.open(Trade.TAVERN,w))){
            setYBodyRot(mount.getYRot());
            if(tickCount%20==0)converse(w);
            if(Dining.ordering(this))restUntil=Math.max(restUntil,tickCount+80);
            else if(seat.tavern()&&tickCount%110==0)wave();
            return;
        }
        if(mount!=null){
            stopRiding();
            if(!mount.isVehicle())mount.discard();
        }
        leaveChair(w);
    }
    private void leaveChair(ServerLevel w){
        Dining.leave(w,this);
        restUntil=0;
        stopUsingItem();
        setItemSlot(EquipmentSlot.MAINHAND,basket);
        basket=ItemStack.EMPTY;
        var point=Vec3.atBottomCenterOf(seat.approach()).add(0,.09,0);
        if(position().distanceToSqr(point)<6&&w.noCollision(this,getBoundingBox().move(point.subtract(position()))))snapTo(point);
        seat=null;
        target=null;
    }
    private void walk(ServerLevel w,int time){
        // Breaking the chair may have ejected the patron before rideTick.
        if(restUntil!=0&&seat!=null)leaveChair(w);
        if(tickCount%60<10)far=w.players().stream().noneMatch(p->distanceToSqr(p)<48*48);
        if(far&&tickCount%30!=0)return;
        if(leaving&&(tickCount>=leaveAt||target==null)){discard();return;}
        if(target==null||tickCount>=leaveAt||!leaving&&!Neighborhood.active(identity,local,time)
                ||seat!=null&&!seat.available(w,this)||shop!=null&&!Hours.open(shop,w))outing(w,time);
        if(target==null||!w.hasChunkAt(target)){target=null;return;}
        if(distanceToSqr(Vec3.atBottomCenterOf(target))>(seat!=null?.55:.85)
                ||!arrived&&seat==null&&FootTraffic.approach(w,blockPosition())&&!FootTraffic.approach(w,target)){
            traffic.navigate(w,this,target,leaving?1.0:.86);
            return;
        }
        getNavigation().stop();
        if(leaving){discard();return;}
        if(seat!=null){
            if(seat.sit(w,this)){
                basket=getMainHandItem().copy();
                restUntil=tickCount+180+getRandom().nextInt(320);
                if(seat.tavern()){
                    setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                    Dining.request(w,this,seat);
                    if(town.plan.restaurant()&&Dining.ordering(this))lastMeal=sitting(w);
                    errand="Come, have a seat with us.";
                }
            }else target=null;
            return;
        }
        if(!arrived){
            arrived=true;
            leaveAt=tickCount+65+getRandom().nextInt(120);
            browse(w);
        }
        converse(w);
    }

    @Override protected void customServerAiStep(ServerLevel w){
        super.customServerAiStep(w);
        if(!isPassenger()&&traffic.yieldDoor(w,this))return;
        if(seat!=null&&seat.game())return;
        if(Games.playing(this)||Dining.attend(w,this)||isPassenger()||tickCount%10!=0)return;
        int time=Math.floorMod(w.getOverworldClockTime(),24000);
        if(town!=null&&town.plan.layout>=16&&!carrier){
            walk(w,time);
            return;
        }
        int curfew=town==null||town.plan.layout<15||carrier?12500:18800+Math.floorMod(identity*719+Law.day(w)*137,1150);
        if(town==null||time<500||time>=curfew){discard();return;}
        if(target==null||tickCount>=leaveAt)choose(w,time);
        if(!w.hasChunkAt(target)){target=null;return;}
        if(distanceToSqr(Vec3.atBottomCenterOf(target))>3){
            traffic.navigate(w,this,target,.86);
            return;
        }
        getNavigation().stop();
        if(time<10000&&!carrier)browse(w);
        if(tickCount%20==0)converse(w);
    }
    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(entityTags().contains(Dining.STAFF)){
            if(hand==InteractionHand.MAIN_HAND&&p instanceof ServerPlayer user)Dining.call(user);
            return InteractionResult.SUCCESS;
        }
        if(hand==InteractionHand.MAIN_HAND&&!level().isClientSide()){
            getLookControl().setLookAt(p,60,45);
            if(seat!=null&&seat.game()&&Seat.mount(getVehicle())&&getVehicle().blockPosition().equals(seat.pos())
                    &&p instanceof ServerPlayer user&&!user.isPassenger()
                    &&Commerce.mayUseFurniture(user,seat.pos())&&Seat.sit(user.level(),seat.pos(),user,true))
                return InteractionResult.SUCCESS;
            if(carrier&&p instanceof ServerPlayer player){
                var book=Ledger.read(player.level(),town);
                var g=Market.goods.get(book.claims().get("cargo"));
                if(g==null||book.stock(g)==0){Law.tell(player,"No cargo left.");return InteractionResult.SUCCESS;}
                int cost=g.price(town,book);
                if(!p.isSecondaryUseActive()){
                    Law.tell(player,"Today's shipment · "+g.title()+" · "+cost+" nickel each. Sneak and interact to buy one.");
                }else if(!Law.held(player)&&Law.local(player,town)==null&&!player.isSpectator()){
                    var purse=new Purse(player);
                    String error=purse.pay(cost);
                    if(error!=null||!purse.give(g.item(),1))Law.tell(player,error==null?Purse.FULL:error);
                    else{
                        var next=book.copy(book.day());
                        next.change(g,-1);
                        purse.commit();
                        next.save(player.level(),town);
                        Law.tell(player,"Bought "+g.title()+" for "+cost+" nickel.");
                    }
                }
            }else p.sendSystemMessage(getName().copy().append(" — "+errand));
        }
        return InteractionResult.SUCCESS;
    }
}
