package ages.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;

public class Resident extends PathfinderMob {
    enum Trade {
        INNKEEPER("Innkeeper","Marta","Edith",()->ages.Ages.item("cider"),"There's room at the long table. Come in and warm up."),
        SMITH("Blacksmith","Aldric","Bram",Items.IRON_INGOT,"The forge is hot. I'll be here until the evening bell."),
        GROCER("Greengrocer","Hugh","Piers",Items.APPLE,"The apples came in this morning. Look for the red stall."),
        WEAVER("Weaver","Elin","Tilda",Items.STRING,"I'm finishing a bolt of cloth in the side room."),
        FLORIST("Florist","Ada","Rose",Items.POPPY,"I keep fresh flowers under the blue awning."),
        BAKER("Baker","Owen","Finn",Items.BREAD,"The first loaves are out of the oven."),
        BUTCHER("Butcher","Ansel","Giles",Items.PORKCHOP,"The smokehouse is just behind the counter."),
        CLERK("Town clerk","Alice","Maud",Items.PAPER,"I keep the town records here in the hall."),
        SEXTON("Sexton","Edwin","Simon",Items.BOOK,"Take the ladder up to the chapel bell."),
        MILLER("Miller","Agnes","Isabel",Items.WHEAT,"Bring the grain in before it rains."),
        FARMER("Farmer","Hilda","Nell",Items.WHEAT_SEEDS,"The wheat is nearly ready to cut."),
        GUARD("Town guard","Osric","Martin",Items.LANTERN,"The watch changes at dusk."),
        HERDER("Herder","Ellis","Robin",Items.WHEAT,"Help me keep the gates closed."),
        GROOM("Stable hand","Clara","Joan",Items.SADDLE,"The horses like a dry stall and fresh hay."),
        STORE("Shopkeeper","Lina","Joan",Items.BOWL,"The shelves are stocked for the morning market."),
        CARPENTER("Carpenter","Godwin","Nolan",Items.OAK_PLANKS,"The sawmill sends me its straightest boards."),
        TANNERY("Tanner","Greta","Sabine",Items.LEATHER,"I keep the soaking vats beside the drying rack."),
        TAILOR("Tailor","Elsie","Aline",Items.SHEARS,"The weaver brought me this cloth."),
        APOTHECARY("Apothecary","Beatrice","Eve",Items.GLASS_BOTTLE,"The herbs on the sill need the morning sun."),
        JEWELER("Jeweler","Ida","Alma",Items.AMETHYST_SHARD,"See how the crystal catches the light?"),
        BOOKSHOP("Bookseller","Roland","Bertram",Items.BOOK,"There is a quiet corner by the shelves."),
        WAREHOUSE("Storekeeper","Walter","Miles",Items.CHEST,"Another load of barrels is due today."),
        COOP("Poultry keeper","Joyce","Iris",Items.EGG,"Mind the gate when you visit the hens."),
        GRANARY("Grain keeper","Peter","Luke",Items.WHEAT,"Keep the grain high and dry."),
        BREWERY("Brewer","Emma","Ines",Items.HONEY_BOTTLE,"The tavern has reserved the next batch."),
        FISHERY("Fisher","Tom","Arthur",Items.COD,"The fish bite just before sunrise."),
        WATERMILL("Water miller","Cora","Anna",Items.WHEAT,"Listen to the water under the wheel."),
        SAWMILL("Sawyer","Will","Perry",Items.OAK_PLANKS,"The green logs go under the shed."),
        COURT("Magistrate","Eleanor","Adele",Items.BOOK,"The court records are kept by the bench."),
        BOUNTY("Bounty clerk","Gerard","Bruno",Items.PAPER,"Local notices hang by the door."),
        TREASURY("Treasurer","Felix","Hugo",Items.GOLD_NUGGET,"Every payment goes in the ledger."),
        BARRACKS("Watch captain","Hector","Duncan",Items.LANTERN,"Our watch keeps the gate lanterns lit."),
        LIBRARY("Librarian","Lydia","Anne",Items.FEATHER,"Please return the books to their shelves."),
        TOWNHOUSE("Householder","Emil","Grace",Items.BOWL,"I like living close to the market."),
        MANOR("Merchant","Bartholomew","Isolde",Items.COMPASS,"Our wagons are due back tomorrow."),
        FARMSTEAD("Smallholder","Marion","Helen",Items.WHEAT_SEEDS,"The garden feeds our household."),
        BANDIT("Bandit","Rook","Corin",Items.PAPER,"Leave our camp."),
        HIGHWAYMAN("Highwayman","Crow","Reed",Items.PAPER,"Turn back."),
        TRACKER("Bounty hunter","Rowan","Hugh",Items.PAPER,"I have a commission."),
        FUGITIVE("Fugitive","Hal","Gideon",Items.PAPER,"I should be going."),
        PEDDLER("Peddler","Perry","Morgan",Items.BREAD,"Fresh bread."),
        TAVERN("Tavern keeper","Rowan","Iris",()->ages.Ages.item("ale"),"Pull up a stool. Last orders at two."),
        MUSICIAN("Minstrel","Alys","Thomas",Items.FEATHER,"There is a tune for every road into town."),
        COOK("Cook","Ida","Giles",Items.BREAD,"The ovens are hot. Ask a server for today's menu."),
        INN_SERVER("Server","Mira","Hugh",Items.BOWL,"Choose a dining chair and I'll bring you a menu."),
        DISHWASHER("Dishwasher","Alma","Kit",Items.BOWL,"Clean plates go back on the serving counter.");

        final String title,first,second,greeting;
        // Professions can load before farm items have been registered.
        private final ItemLike sample;
        Item sample(){return sample.asItem();}
        Trade(String title,String first,String second,ItemLike sample,String greeting){
            this.title=title;this.first=first;this.second=second;this.sample=sample;this.greeting=greeting;
        }
    }
    private static final EntityDataAccessor<Integer> TRADE=SynchedEntityData.defineId(Resident.class,EntityDataSerializers.INT);
    // Sync the start tick and vessel together, so late observers join mid-stroke.
    // Dining owns the borrowed vessel and decides when to put it down.
    private static final ages.Vessel[] VESSELS=ages.Vessel.values();
    private static final int WIPE_TYPES=VESSELS.length+1; // Last index is the dinner plate.
    private static final EntityDataAccessor<Long> WIPE=SynchedEntityData.defineId(Resident.class,EntityDataSerializers.LONG);
    static final int WIPE_TICKS=70;
    private BlockPos home,bed,work,station,square,destination,aisle;
    InnStaff.Shift innShift;
    InnStaff.Station innStandby;
    int nextPrep=60;
    private final java.util.ArrayDeque<BlockPos> turns=new java.util.ArrayDeque<>();
    boolean pursuing;
    final SocialLife life=new SocialLife(this);
    final FootTraffic traffic=new FootTraffic();
    SocialLife.Temper temper(){return life.temper();}
    String family(Town t){return life.family(t);}
    BlockPos street(){
        if(trade().ordinal()>=6)return square;
        var t=Town.find((ServerLevel)level(),home);
        return t==null?null:t.shops.get(trade());
    }
    void wave(){swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);}
    private BlockPos stroll;
    private int moveAt;
    private Resident companion;
    private int chattingUntil;
    void converse(ServerLevel w){
        if(tickCount>=chattingUntil){
            companion=null;
            if(tickCount<chattingUntil+60)return;
            for(var other:w.getEntitiesOfClass(Resident.class,getBoundingBox().inflate(3),r->
                    r!=this&&!(r instanceof Agent)&&!r.isSleeping()&&(!r.isPassenger()||isPassenger())&&!r.pursuing
                    &&r.getNavigation().isDone()&&r.companion==null&&r.talking==0&&r.hasLineOfSight(this))){
                companion=other;
                other.companion=this;
                life.meet(other);
                other.life.meet(this);
                chattingUntil=tickCount+70;
                other.chattingUntil=other.tickCount+70;
                break;
            }
        }
        if(companion!=null){
            if(!companion.isAlive()||distanceToSqr(companion)>16){companion=null;return;}
            getLookControl().setLookAt(companion,60,45);
            if(tickCount%60<5)swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
        }
    }
    private BlockPos promenade(ServerLevel w){
        if(stroll==null||tickCount>=moveAt){
            var t=Town.find(w,home);
            if(t==null)return square;
            int dx=square.getX()-t.x,dz=square.getZ()-t.z;
            var choices=new java.util.ArrayList<BlockPos>();
            for(int u=-4;u<=4;u++)for(int v=-4;v<=4;v++){
                var y=t.plan.paving.get(new Plan.Point(dx+u,dz+v));
                if(y!=null&&Math.abs(u)+Math.abs(v)>=2&&(trade().ordinal()>=6||Math.max(Math.abs(dx+u),Math.abs(dz+v))<=5))choices.add(new BlockPos(square.getX()+u,y+1,square.getZ()+v));
            }
            stroll=square;
            moveAt=tickCount+120+getRandom().nextInt(120);
            for(int attempt=0;attempt<4&&!choices.isEmpty();attempt++){
                var pick=choices.get(getRandom().nextInt(choices.size()));
                if(FootTraffic.onWell(t,pick)||!FootTraffic.open(w,pick,this))continue;
                var path=getNavigation().createPath(pick,0);
                if(path!=null&&path.canReach()){stroll=pick;break;}
            }
        }
        return stroll;
    }
    private int talking,listenUntil;
    int nextPolish=30;
    BlockPos lastPolish;
    void listen(){
        Dining.interruptPolish(this);
        listenUntil=tickCount+600;
        talking=10;
        getNavigation().stop();
    }
    private Seat claim;
    private int arriveBy;
    private boolean triedSeat;
    private BlockPos stepOff,seatExit;
    private int leaveBy;
    private long lastSupper=Long.MIN_VALUE;
    private boolean dining;
    private int finishBy;

    public Resident(EntityType<? extends Resident> type,Level level){
        super(type,level);
        getNavigation().setCanOpenDoors(true);
        getNavigation().setCanFloat(true);
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND,0f);
    }

    // The collision box of a chair back extends into the block above.
    // A resident cannot step onto a seat like an ordinary stair. Mark both
    // levels as unjumpable only in the resident's own path search.
    private static final class StreetNodes extends WalkNodeEvaluator {
        private static boolean furniture(BlockState state){
            if(state.isAir())return false;
            if(ages.ServingTray.counter(state)
                    ||state.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
                    ||state.is(net.minecraft.world.level.block.Blocks.BARREL))return true;
            var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if(id.getNamespace().equals("mcwfurnitures"))return id.getPath().endsWith("_chair")||id.getPath().endsWith("_table");
            if(ages.Decor.id(state).endsWith("_cask"))return true;
            return switch(ages.Decor.id(state)){
                case "bar_basin","corner_counter","sales_counter","reception_desk",
                    "games_table","stone_plinth","village_well","oak_post","stone_trough",
                    "pastry_case","produce_stand","tree_planter","kitchen_serving_counter",
                    "stone_hearth_oven","kitchen_prep_counter" -> true;
                default -> Seat.customSeat(state);
            };
        }
        @Override public PathType getPathTypeOfMob(PathfindingContext context,int x,int y,int z,Mob mob){
            var pos=new BlockPos(x,y,z);
            var state=context.getBlockState(pos);
            if(mob instanceof Resident r&&r.traffic!=null&&r.traffic.avoid(r,pos)
                    ||state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock&&mob instanceof Visitor v&&!v.permitted(pos)
                    ||furniture(state)||furniture(context.getBlockState(pos.below())))return PathType.FENCE;
            return super.getPathTypeOfMob(context,x,y,z,mob);
        }
    }

    @Override protected PathNavigation createNavigation(Level level){
        return new GroundPathNavigation(this,level){
            @Override protected PathFinder createPathFinder(int limit){
                nodeEvaluator=new StreetNodes();
                return new PathFinder(nodeEvaluator,limit);
            }
        };
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(TRADE,0);
        builder.define(WIPE,0L);
    }

    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        // Townsfolk share a threshold queue. Bounty agents follow their own pursuit routes.
        if(this instanceof Agent)goalSelector.addGoal(1,new OpenDoorGoal(this,true));
        goalSelector.addGoal(2,new LookAtPlayerGoal(this,Player.class,5f,0.12f));
        goalSelector.addGoal(3,new LookAtPlayerGoal(this,Resident.class,4f,0.06f));
        goalSelector.addGoal(4,new RandomLookAroundGoal(this));
    }

    BlockPos hometown(){return home;}
    BlockPos workplace(){return work;}
    java.util.List<BlockPos> post(){
        return aisle==null?java.util.List.of(home,bed,work,station,square):java.util.List.of(home,bed,work,station,square,aisle);
    }
    void uniform(Trade role){getEntityData().set(TRADE,role.ordinal());}
    Trade trade(){return Trade.values()[getEntityData().get(TRADE)];}
    int appearance(){return getUUID().hashCode();}

    // The second server works the far half of the long counter in a large taproom.
    boolean server(){return trade()==Trade.TAVERN&&innShift==null&&work!=null&&square!=null&&work.distSqr(square)>64;}
    private String surname(){
        String[] families={"Field","Hale","Briar","Marsh","Oak","Vale","Brooke","Wood","Moss","Stone","Reed","Hill"};
        return families[Math.floorMod(home.getX()*31+home.getZ(),families.length)];
    }
    void moveIn(Trade trade,long seed,BlockPos home,BlockPos bed,BlockPos work,BlockPos station,BlockPos square,BlockPos aisle){
        getEntityData().set(TRADE,trade.ordinal());
        this.home=home;this.bed=bed;this.work=work;this.station=station;this.square=square;this.aisle=aisle;
        innShift=InnStaff.shift(trade,aisle,square);
        String name=((seed>>>trade.ordinal())&1)==0?trade.first:trade.second;
        if(trade==Trade.INNKEEPER&&bed.getY()>work.getY()||trade==Trade.TAVERN||trade==Trade.MUSICIAN){
            int variant=Math.floorMod(home.getX()*31+home.getZ(),2);
            name=variant==0?trade.first:trade.second;
        }
        if(server()){
            name=(seed&1)==0?"Greta":"Simon";
            addTag("crafttheages_server");
        }
        if(trade.ordinal()>=Plan.BUILDINGS){
            addTag("crafttheages_outer");
            addTag("crafttheages_"+trade.name().toLowerCase(java.util.Locale.ROOT));
            name+=" "+surname();
        }
        if(innShift!=null)name=(innShift.late()?trade.second:trade.first)+" "+surname();
        setCustomName(Component.literal(name+" · "+(server()?"Tavern server":trade.title)));
        snapTo(home,0,0);
    }

    @Override protected void addAdditionalSaveData(ValueOutput out){
        super.addAdditionalSaveData(out);
        if(home==null)return;
        out.putString("Profession",trade().name());
        life.save(out);
        out.store("House",BlockPos.CODEC,home);
        out.store("Bed",BlockPos.CODEC,bed);
        out.store("Workplace",BlockPos.CODEC,work);
        out.store("Station",BlockPos.CODEC,station);
        out.store("Square",BlockPos.CODEC,square);
        out.putLong("LastSupper",lastSupper);
        out.putBoolean("Dining",dining);
        out.storeNullable("SeatExit",BlockPos.CODEC,seatExit);
        out.storeNullable("StepOff",BlockPos.CODEC,stepOff);
        out.storeNullable("Aisle",BlockPos.CODEC,aisle);
    }

    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        String name=in.getStringOr("Profession","");
        for(var role:Trade.values())if(role.name().equals(name))getEntityData().set(TRADE,role.ordinal());
        life.read(in);
        home=in.read("House",BlockPos.CODEC).orElse(null);
        bed=in.read("Bed",BlockPos.CODEC).orElse(home);
        work=in.read("Workplace",BlockPos.CODEC).orElse(home);
        station=in.read("Station",BlockPos.CODEC).orElse(work);
        square=in.read("Square",BlockPos.CODEC).orElse(home);
        lastSupper=in.getLongOr("LastSupper",Long.MIN_VALUE);
        dining=in.getBooleanOr("Dining",false);
        seatExit=in.read("SeatExit",BlockPos.CODEC).orElse(null);
        stepOff=in.read("StepOff",BlockPos.CODEC).orElse(null);
        aisle=in.read("Aisle",BlockPos.CODEC).orElse(null);
        innShift=InnStaff.shift(trade(),aisle,square);
        if(InnStaff.cook(this)&&getMainHandItem().is(ages.KitchenBlocks.panItem().getItem())){
            setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
        }
        if(trade()==Trade.INNKEEPER&&!dining&&getMainHandItem().is(Items.GLASS_BOTTLE))
            setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(trade().sample()));
        if(trade()==Trade.TAVERN&&home!=null){
            // Upgrade only the old generated label, preserving player renames.
            String first=Math.floorMod(home.getX()*31+home.getZ(),2)==0?trade().first:trade().second;
            String title=first+" "+surname()+" · ";
            if(!server()&&Component.literal(title+"Publican").equals(getCustomName()))
                setCustomName(Component.literal(title+trade().title));
            // Retire the old persistent drink sample from existing workers.
            if(!dining&&(getMainHandItem().is(Items.HONEY_BOTTLE)||getMainHandItem().is(trade().sample())))
                setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
    }

    public boolean wipingGlassware(){return getEntityData().get(WIPE)!=0;}
    void startWiping(ages.Vessel vessel){
        int type=vessel==null?VESSELS.length:vessel.ordinal();
        getEntityData().set(WIPE,1+level().getGameTime()*WIPE_TYPES+type);
    }
    void stopWiping(){getEntityData().set(WIPE,0L);}
    String wipingVessel(){
        long value=getEntityData().get(WIPE);
        if(value==0)return "";
        int type=(int)((value-1)%WIPE_TYPES);
        return type==VESSELS.length?"empty_plate":VESSELS[type].emptyId;
    }
    float wipeAge(float partialTick){
        long value=getEntityData().get(WIPE);
        return value==0?0:level().getGameTime()-(value-1)/WIPE_TYPES+partialTick;
    }
    private void sample(boolean onDuty){
        if(trade()==Trade.TAVERN||innShift!=null)return;
        if(onDuty){
            if(getMainHandItem().isEmpty())setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(trade().sample()));
        }else if(getMainHandItem().is(trade().sample()))setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
    }

    private void beginTrip(BlockPos target){
        getNavigation().stop();
        destination=target;
        sample(false);
        turns.clear();
        boolean returning=target.equals(work)||stocking&&target.equals(shelf);
        if((trade()==Trade.MUSICIAN||trade()==Trade.TAVERN)&&returning&&getY()>=home.getY()-1){
            // Sleeping moves a resident to a bed edge. Start in the open gallery,
            // take the exterior flight to the street, then use the public door.
            var town=Town.find((ServerLevel)level(),home);
            if(town!=null)for(var l:town.plan.taverns){
                if(!town.at(l,trade()==Trade.TAVERN&&!server()?1-l.span():-2,5,3).equals(home))continue;
                int side=Architecture.stairSide(l);
                turns.add(town.at(l,side*(l.span()-1),5,4));
                turns.add(town.at(l,side*(l.span()+1),5,5));
                turns.add(town.at(l,side*(l.span()+1),1,0));
                turns.add(town.at(l,0,1,-2));
                if(trade()==Trade.MUSICIAN){
                    turns.add(town.at(l,0,1,7));
                    turns.add(town.at(l,-3,1,7));
                }
                break;
            }
        }
        if(trade()==Trade.TAVERN&&!innBar){
            // Reach the bar opening before crossing the rail in either direction.
            var lateral=work.subtract(station);
            int end=server()?-2:2;
            var corner=work.offset(end*lateral.getZ(),0,-end*lateral.getX());
            var entry=corner.offset(lateral.multiply(-3));
            boolean atBar=Math.abs(getY()-work.getY())<.4
                &&(distanceToSqr(Vec3.atBottomCenterOf(work))<9||inStaffAisle());
            if(atBar&&!target.equals(work)&&!stocking){
                turns.add(corner);
                turns.add(entry);
            }else if(!atBar&&returning){
                turns.add(entry);
                turns.add(corner);
            }
            return;
        }
        // Guide the innkeeper around the end of the bar instead of cutting
        // diagonally across stools, which have different collision shapes in modpacks.
        if(aisle==null)return;
        // Waking up can place us on either side of the bed, including the
        // guest side of the counter. Enter the clear lane at its bedside end.
        if(!target.equals(home)&&distanceToSqr(Vec3.atCenterOf(bed))<9)turns.add(home);
        var service=work.offset(home.subtract(bed).multiply(2));
        if(target.equals(square)){
            if(distanceToSqr(Vec3.atCenterOf(work))<64){
                turns.add(service);
                turns.add(aisle);
            }
        }else if(distanceToSqr(Vec3.atCenterOf(aisle))<distanceToSqr(Vec3.atCenterOf(work))||
                 distanceToSqr(Vec3.atCenterOf(work))>64){
            turns.add(aisle);
            turns.add(service);
        }
    }

    private boolean reachedTurn(BlockPos point){
        // Vanilla navigation stops on the lower half tread when the next
        // node is the landing. Accept that half-step, but keep sharp turns
        // along the flat counter precise so nobody cuts through a bar stool.
        boolean stair=(trade()==Trade.TAVERN||trade()==Trade.MUSICIAN)
            &&Math.abs(getY()-point.getY()-0.5)<0.05;
        return distanceToSqr(Vec3.atBottomCenterOf(point))<(stair?0.82:0.14);
    }

    boolean walkAisle(ServerLevel level,BlockPos target){
        if(aisle==null&&trade()!=Trade.TAVERN&&trade()!=Trade.MUSICIAN||Math.abs(target.getY()-getY())>0.15)return false;
        Vec3 step=Vec3.atBottomCenterOf(target).subtract(position());
        if(step.horizontalDistanceSqr()>64)return false;
        // Check the entire swept area above the runner. Use normal collision and
        // movement controls in the clear lane so the pathfinder cannot skip a corner.
        var space=getBoundingBox().move(0,0.09,0).expandTowards(step.x,0,step.z);
        if(!level.noCollision(this,space))return false;
        // Even a wide-open door must be reserved through normal navigation.
        for(var pos:BlockPos.betweenClosed(blockPosition(),target))
            if(level.getBlockState(pos).getBlock() instanceof DoorBlock)return false;
        getNavigation().stop();
        getMoveControl().setWantedPosition(target.getX()+0.5,target.getY(),target.getZ()+0.5,0.85);
        return true;
    }

    private Boolean modern;
    private boolean second,single,innBar;
    private long plannedDay=Long.MIN_VALUE;
    private Hours.Day routine;
    Hours.Day schedule(ServerLevel level){
        if(home==null)return null;
        if(innShift!=null)return innShift.hours();
        if(modern==null){
            var t=Town.find(level,home);
            if(t==null)return null;
            modern=t.plan.layout>=15;
            innBar=t.plan.innWorkshop()&&trade()==Trade.TAVERN;
            if(modern&&trade()==Trade.INNKEEPER){
                int room=t.innRoom(work);
                single=room<0;
                if(!single){
                    var l=t.roomLots.get(room);
                    single=l.span()<=3||l.depth()<9;
                    int bedU=Hours.u(t,l,bed);
                    second=!single&&(t.plan.innWorkshop()?bedU>0:Math.abs(bedU)==3);
                }
            }
        }
        if(!modern)return null;
        long today=Law.day(level);
        if(today!=plannedDay){
            plannedDay=today;
            routine=Hours.routine(trade(),getUUID().getLeastSignificantBits(),today,second,single,life.meetsAtInn(today));
            var town=Town.find(level,home);
            if(town!=null)routine=life.household(town,routine,today);
        }
        return routine;
    }
    private boolean breakTime(int time){return routine==null?time>=11000&&time<12500:routine.social(time);}
    private BlockPos shelf,supplies;
    private boolean stocking;
    private int surveyBarAt;
    private boolean inStaffAisle(){
        if(Math.abs(getY()-work.getY())>=.4||!(level() instanceof ServerLevel w))return false;
        var town=Town.find(w,work);
        if(town==null)return false;
        // The second lane and rear shelves are still behind the bar.
        // A worker returning from them should not detour via the front door.
        for(var site:town.premises)if(site.role()==Trade.TAVERN&&site.covers(town,work))
            return site.covers(town,blockPosition())&&Hours.u(town,site.lot(),blockPosition())>2;
        return false;
    }
    // The saved workplace identifies the member of staff for orders. Only
    // move their resting spot, keeping both feet on the connected staff aisle.
    private BlockPos barWindow(ServerLevel w,int time){
        var town=Town.find(w,work);
        if(town==null)return work;
        for(var site:town.premises)if(site.role()==Trade.TAVERN&&site.covers(town,work)){
            var layout=new BarLayout(w,town,site.lot());
            var side=work.subtract(station);
            int patrol=server()?Math.floorMod(time/230+getId(),3)-1:0;
            var preferred=work.offset(patrol*side.getZ(),0,-patrol*side.getX());
            BlockPos nearest=null;
            for(int row=1;row<site.lot().depth();row++){
                var rail=town.at(site.lot(),2,1,row);
                if(!layout.clearWindow(rail)||!ages.ServingTray.counter(w.getBlockState(rail)))continue;
                var stand=rail.offset(side);
                if(!stand.equals(layout.approach(rail)))continue;
                if(stand.equals(preferred))return stand;
                if(nearest==null||stand.distSqr(work)<nearest.distSqr(work))nearest=stand;
            }
            return nearest==null?work:nearest;
        }
        return work;
    }
    private BlockPos counter(ServerLevel w,int time){
        stocking=false;
        if(trade()==Trade.TAVERN){
            if(shelf==null||tickCount>=surveyBarAt){
                surveyBarAt=tickCount+40;
                shelf=barWindow(w,time);
                supplies=station.offset(shelf.subtract(work));
            }
            stocking=!shelf.equals(work);
            return shelf;
        }
        if(routine==null||!routine.stocking(time)||!Architecture.residence(trade())||Law.officer(this))return work;
        if(shelf==null){
            // Move along the staff side of the counter, never into the customers' queue.
            shelf=work;
            supplies=station;
            int dx=Integer.signum(work.getZ()-station.getZ()),dz=Integer.signum(station.getX()-work.getX());
            if(Math.abs(dx)+Math.abs(dz)!=1)return work;
            for(int side:new int[]{1,-1}){
                var spot=work.offset(dx*side,0,dz*side);
                if(!w.hasChunkAt(spot)||w.getBlockState(spot.below()).isAir()
                    ||!w.noCollision(this,getBoundingBox().move(Vec3.atBottomCenterOf(spot).subtract(position()))))continue;
                for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    var block=spot.relative(facing);
                    var item=w.getBlockState(block);
                    if(item.isAir()||item.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)continue;
                    var key=BuiltInRegistries.BLOCK.getKey(item.getBlock()).getPath();
                    if(!key.contains("shelf")&&!key.contains("shelve")&&!key.contains("cabinet")
                        &&!key.contains("barrel")&&!key.contains("crate")&&!key.contains("counter")&&!key.contains("chest"))continue;
                    shelf=spot;
                    supplies=block;
                    break;
                }
                if(!shelf.equals(work))break;
            }
        }
        stocking=!shelf.equals(work);
        return shelf;
    }
    boolean claims(BlockPos pos){return claim!=null&&claim.pos().equals(pos)&&tickCount<arriveBy;}
    void prepareForGame(ServerLevel level){
        if(stepOff!=null||dining)leaveSeat(level);
        claim=null;
        destination=null;
        seatExit=null;
        turns.clear();
        getNavigation().stop();
    }

    private void findSeat(ServerLevel level){
        triedSeat=true;
        // Rotate who walks to the tavern each evening. Keep the innkeeper's
        // service route free, and let the other households rest near their street.
        long day=Math.floorDiv(level.getOverworldClockTime(),24000);
        boolean visitInn=(routine!=null||trade().ordinal()<6)&&life.meetsAtInn(day);
        for(var seat:Seat.nearby(level,square,visitInn)){
            if(!seat.available(level,this))continue;
            var path=getNavigation().createPath(seat.approach(),0);
            if(path==null||!path.canReach())continue;
            claim=seat;
            claim.reserve(level,this);
            arriveBy=tickCount+(routine!=null?550:320);
            getNavigation().moveTo(path,1.0);
            return;
        }
    }

    private boolean approachSeat(ServerLevel level){
        if(tickCount>=arriveBy||!claim.available(level,this)){
            claim=null;
            getNavigation().stop();
            return false;
        }
        var target=claim.approach();
        if(distanceToSqr(Vec3.atBottomCenterOf(target))<0.55){
            getNavigation().stop();
            if(claim.sit(level,this)){
                stepOff=target;
                seatExit=claim.exit();
            }
            claim=null;
            return isPassenger();
        }
        traffic.navigate(level,this,target,1.0);
        return true;
    }

    // A humanoid's hips are above its origin. Match the wood surface on
    // both clients and the server without changing minecart or boat offsets.
    @Override public Vec3 getVehicleAttachmentPoint(Entity vehicle){
        return Seat.mount(vehicle)?new Vec3(0,0.84,0):super.getVehicleAttachmentPoint(vehicle);
    }

    void supper(ServerLevel level){
        if(dining){
            if(!isUsingItem()||tickCount>=finishBy)clearMeal();
            return;
        }
        long now=level.getOverworldClockTime(),day=Math.floorDiv(now,24000);
        if(Math.floorMod(now,24000)<(routine==null?11800:routine.supper())||day<=lastSupper||!getMainHandItem().isEmpty())return;
        lastSupper=day;
        if(Seat.mount(getVehicle())){
            if(stepOff!=null&&seatExit!=null)Dining.request(level,this,new Seat(getVehicle().blockPosition(),stepOff,seatExit,true));
            return;
        }
        // Household suppers at home have no serving staff.
        var town=Town.find(level,blockPosition());
        if(town==null)return;
        boolean inn=town.innRoom(blockPosition())>=0;
        if(routine!=null&&!Hours.kitchen(level)&&inn)return;
        var meal=Ledger.serve(level,town,trade().ordinal(),!inn);
        if(meal==null)return;
        dining=true;
        finishBy=tickCount+60;
        setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(meal));
        startUsingItem(InteractionHand.MAIN_HAND);
    }
    private void clearMeal(){
        if(!dining)return;
        dining=false;
        stopUsingItem();
        setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
    }

    @Override public void rideTick(){
        super.rideTick();
        if(level() instanceof ServerLevel w&&Dining.ordering(this))Dining.patronTick(w,this);
        if(level() instanceof ServerLevel&&Games.playing(this))return;
        var mount=getVehicle();
        if(this instanceof Visitor||!(level() instanceof ServerLevel level)||mount==null||!mount.entityTags().contains(Seat.TAG))return;
        triedSeat=true;
        schedule(level);
        if(breakTime(Math.floorMod(level.getOverworldClockTime(),24000))&&Seat.intact(level,mount.blockPosition())){
            setYBodyRot(mount.getYRot());
            if(mount.entityTags().contains("crafttheages_tavern"))supper(level);
            if(tickCount%10==0)converse(level);
            return;
        }
        stopRiding();
        if(!mount.isVehicle())mount.discard();
        leaveSeat(level);
    }

    private void leaveSeat(ServerLevel level){
        Dining.leave(level,this);
        clearMeal();
        // A removed chair may eject us before rideTick. Only step sideways
        // when still next to the seat and the original approach is clear.
        if(stepOff!=null&&level.hasChunkAt(stepOff)&&distanceToSqr(Vec3.atCenterOf(stepOff))<5){
            var exit=Vec3.atBottomCenterOf(stepOff).add(0,0.08,0);
            if(level.noCollision(this,getBoundingBox().move(exit.subtract(position()))))snapTo(exit);
        }
        stepOff=null;
        leaveBy=tickCount+100;
        destination=null;
    }

    boolean canServeTable(){
        return talking==0&&!isPassenger()&&!isSleeping()&&isAlive()&&!Games.playing(this);
    }
    void changeService(){
        turns.clear();
        destination=null;
        getNavigation().stop();
        sample(false);
    }

    @Override protected void customServerAiStep(ServerLevel level){
        super.customServerAiStep(level);
        if(home==null||isPassenger())return;
        if(stepOff!=null)leaveSeat(level);
        if(traffic.yieldDoor(level,this)||Games.playing(this)||Dining.attend(level,this))return;
        if((trade()==Trade.GUARD||trade()==Trade.BARRACKS||trade()==Trade.INNKEEPER)&&Law.patrol(level,this)){
            claim=null;
            turns.clear();
            destination=null;
            seatExit=null;
            talking=0;
            return;
        }
        if(talking>0){
            // Allow time to read each reply, but don't hold a resident indefinitely.
            if(--talking==0&&tickCount<listenUntil){
                for(var player:level.players())if(player.containerMenu instanceof TradeMenu menu&&menu.talkingTo(this)){
                    talking=10;
                    getLookControl().setLookAt(player,60,45);
                    break;
                }
            }
            return;
        }
        if(innShift!=null){
            InnStaff.tick(level,this,innShift,home,bed,work,station);
            return;
        }
        if(aisle==null&&trade()!=Trade.TAVERN&&trade()!=Trade.MUSICIAN&&tickCount%5!=0)return;
        int time=Math.floorMod(level.getOverworldClockTime(),24000);
        var day=schedule(level);
        boolean night=day!=null?day.asleep(time):time>=12500&&time<23000;
        if(dining&&(!breakTime(time)||!isUsingItem()||tickCount>=finishBy))clearMeal();
        if(isSleeping()){
            if(night)return;
            stopSleeping();
        }
        if(!breakTime(time)){
            claim=null;
            triedSeat=false;
        }
        boolean shift=day!=null?day.duty(time):time>=500&&time<10000;
        if(!shift)stocking=false;
        boolean walking=!night&&!shift&&!breakTime(time)&&time>=10000&&trade().ordinal()<6&&aisle==null;
        if(day!=null)walking=!night&&!shift&&!breakTime(time)&&time>=9000;
        else if(!walking&&time>=10600&&time<11000&&trade().ordinal()>=6)walking=true;
        if(!walking)stroll=null;
        if(night||shift)companion=null;
        boolean retreat=(level.isThundering()||day!=null&&level.isRaining()&&!breakTime(time)
            &&(temper()==SocialLife.Temper.CAUTIOUS||temper()==SocialLife.Temper.RESERVED))&&!shift&&!night||getLastHurtByMob()!=null&&tickCount-getLastHurtByMobTimestamp()<100;
        var meeting=life.destination(level,time,retreat||day!=null&&(shift||night));
        if(meeting!=null||retreat)claim=null;
        else if(claim!=null&&approachSeat(level))return;
        var target=night||retreat?home:shift?counter(level,time):meeting!=null?meeting:walking?promenade(level):square;
        // Leave through the garden opening or tavern aisle before heading
        // across town. A direct line home can run straight into a table.
        if(seatExit!=null){
            if(tickCount>=leaveBy||distanceToSqr(Vec3.atBottomCenterOf(seatExit))<0.65)seatExit=null;
            else target=seatExit;
        }
        if(!target.equals(destination))beginTrip(target);
        while(!turns.isEmpty()&&reachedTurn(turns.peek())){
            getNavigation().stop();
            turns.remove();
        }
        if(!turns.isEmpty())target=turns.peek();
        if(!level.hasChunkAt(target))return;
        // Do not stop in the previous bay, behind a pillar beside the window.
        boolean barStop=shift&&!retreat&&trade()==Trade.TAVERN&&target.equals(shelf);
        if(!turns.isEmpty()||distanceToSqr(Vec3.atBottomCenterOf(target))>(barStop?.12:.82)
                ||meeting!=null&&FootTraffic.approach(level,blockPosition())){
            sample(false);
            if(walkAisle(level,target))return;
            traffic.navigate(level,this,target,1.0);
            return;
        }
        getNavigation().stop();
        if(seatExit!=null){seatExit=null;return;}
        if(meeting!=null){
            life.arrived(level);
        }else if(night){
            var state=level.getBlockState(bed);
            if(state.getBlock() instanceof AbstractBedBlock&&!state.getValue(AbstractBedBlock.OCCUPIED))
                startSleeping(bed);
        }else if(!shift&&!breakTime(time)){
            converse(level);
        }else if(breakTime(time)&&!triedSeat&&trade()!=Trade.INNKEEPER){
            findSeat(level);
        }else if(shift&&!retreat){
            boolean present=!level.getBlockState(barStop?supplies:station).isAir();
            sample(present);
            if(present){
                if(trade()==Trade.TAVERN&&getMainHandItem().isEmpty()&&getOffhandItem().isEmpty()
                        &&!isUsingItem()&&Dining.polish(level,this))return;
                var facing=stocking?supplies:station;
                float yaw=(float)Math.toDegrees(Math.atan2(target.getX()-facing.getX(),facing.getZ()-target.getZ()));
                setYRot(yaw);
                setYBodyRot(yaw);
                getLookControl().setLookAt(Vec3.atCenterOf(facing).add(0,0.65,0));
                if(stocking&&trade()!=Trade.TAVERN&&tickCount%30==0)wave();
                if(tickCount%200==0&&(trade()==Trade.FARMER||trade()==Trade.FARMSTEAD))Households.tend(level,work);
                if(trade()!=Trade.TAVERN&&trade()!=Trade.MUSICIAN&&tickCount%65==0)swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
            }
        }
    }

    boolean serving(){
        if(station==null||isSleeping()||isPassenger()||!isAlive())return false;
        if(innShift!=null)return level() instanceof ServerLevel w&&InnStaff.onDuty(w,this)
            &&(InnStaff.worker(this)||distanceToSqr(Vec3.atBottomCenterOf(work))<=9);
        int time=Math.floorMod(level().getOverworldClockTime(),24000);
        if(level() instanceof ServerLevel w&&schedule(w)!=null){
            if(!Hours.open(trade(),w)||!routine.duty(time))return false;
            if(trade()==Trade.INNKEEPER)return distanceToSqr(Vec3.atBottomCenterOf(work))<=9;
            // Interaction ends an idle job before the trade menu rechecks its
            // owner. Keep the conversation open anywhere along the same aisle.
            if(trade()==Trade.TAVERN&&(Dining.idle(this)||talking>0&&inStaffAisle()
                    ||shelf!=null&&distanceToSqr(Vec3.atBottomCenterOf(shelf))<=4
                        &&!w.getBlockState(supplies).isAir()))return true;
            return distanceToSqr(Vec3.atBottomCenterOf(work))<=4&&!w.getBlockState(station).isAir();
        }
        if(trade()==Trade.INNKEEPER&&time>=10000&&time<12500)return true;
        return time>=500&&time<10000&&(trade()==Trade.TAVERN||getMainHandItem().is(trade().sample()))
            &&distanceToSqr(Vec3.atBottomCenterOf(work))<=4&&!level().getBlockState(station).isAir();
    }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||isSleeping())return InteractionResult.PASS;
        if(InnStaff.worker(this)){
            if(player instanceof net.minecraft.server.level.ServerPlayer p)
                Law.tell(p,getName().getString()+" · "+trade().greeting);
            return InteractionResult.SUCCESS;
        }
        if(!level().isClientSide()){
            Dining.interruptPolish(this);
            getNavigation().stop();
            talking=45;
            getLookControl().setLookAt(player,60,45);
            if(player instanceof net.minecraft.server.level.ServerPlayer p&&!player.isSecondaryUseActive()
                    &&Commerce.visit(p,this))return InteractionResult.SUCCESS;
            if(player instanceof net.minecraft.server.level.ServerPlayer p){
                var town=Law.home(p,this);
                if(town!=null)TradeMenu.talk(p,town,this);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
