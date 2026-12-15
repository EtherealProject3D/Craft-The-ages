package ages.town;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;

public final class Resident extends PathfinderMob {
    enum Trade {
        INNKEEPER("Innkeeper","Marta","Edith",Items.GLASS_BOTTLE,"There's room at the long table. Come in and warm up."),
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
        GROOM("Stable hand","Clara","Joan",Items.SADDLE,"The horses like a dry stall and fresh hay.");

        final String title,first,second,greeting;
        final Item sample;
        Trade(String title,String first,String second,Item sample,String greeting){
            this.title=title;this.first=first;this.second=second;this.sample=sample;this.greeting=greeting;
        }
    }
    private static final EntityDataAccessor<Integer> TRADE=SynchedEntityData.defineId(Resident.class,EntityDataSerializers.INT);
    private BlockPos home,bed,work,station,square,destination,aisle;
    private final java.util.ArrayDeque<BlockPos> turns=new java.util.ArrayDeque<>();
    private int talking;

    public Resident(EntityType<? extends Resident> type,Level level){
        super(type,level);
        getNavigation().setCanOpenDoors(true);
        getNavigation().setCanFloat(true);
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND,0f);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(TRADE,0);
    }

    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new OpenDoorGoal(this,true));
        goalSelector.addGoal(2,new LookAtPlayerGoal(this,Player.class,5f,0.12f));
        goalSelector.addGoal(3,new LookAtPlayerGoal(this,Resident.class,4f,0.06f));
        goalSelector.addGoal(4,new RandomLookAroundGoal(this));
    }

    Trade trade(){return Trade.values()[getEntityData().get(TRADE)];}

    void moveIn(Trade trade,long seed,BlockPos home,BlockPos bed,BlockPos work,BlockPos station,BlockPos square,BlockPos aisle){
        getEntityData().set(TRADE,trade.ordinal());
        this.home=home;this.bed=bed;this.work=work;this.station=station;this.square=square;this.aisle=aisle;
        String name=((seed>>>trade.ordinal())&1)==0?trade.first:trade.second;
        setCustomName(Component.literal(name+" · "+trade.title));
        snapTo(home,0,0);
    }

    @Override protected void addAdditionalSaveData(ValueOutput out){
        super.addAdditionalSaveData(out);
        if(home==null)return;
        out.putString("Profession",trade().name());
        out.store("House",BlockPos.CODEC,home);
        out.store("Bed",BlockPos.CODEC,bed);
        out.store("Workplace",BlockPos.CODEC,work);
        out.store("Station",BlockPos.CODEC,station);
        out.store("Square",BlockPos.CODEC,square);
        out.storeNullable("Aisle",BlockPos.CODEC,aisle);
    }

    @Override protected void readAdditionalSaveData(ValueInput in){
        super.readAdditionalSaveData(in);
        String name=in.getStringOr("Profession","");
        for(var role:Trade.values())if(role.name().equals(name))getEntityData().set(TRADE,role.ordinal());
        home=in.read("House",BlockPos.CODEC).orElse(null);
        bed=in.read("Bed",BlockPos.CODEC).orElse(home);
        work=in.read("Workplace",BlockPos.CODEC).orElse(home);
        station=in.read("Station",BlockPos.CODEC).orElse(work);
        square=in.read("Square",BlockPos.CODEC).orElse(home);
        aisle=in.read("Aisle",BlockPos.CODEC).orElse(null);
    }

    private void sample(boolean onDuty){
        if(onDuty){
            if(getMainHandItem().isEmpty())setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(trade().sample));
        }else if(getMainHandItem().is(trade().sample))setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
    }

    private void beginTrip(BlockPos target){
        getNavigation().stop();
        destination=target;
        sample(false);
        turns.clear();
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

    private boolean walkAisle(ServerLevel level,BlockPos target){
        if(aisle==null||Math.abs(target.getY()-getY())>0.15)return false;
        Vec3 step=Vec3.atBottomCenterOf(target).subtract(position());
        if(step.horizontalDistanceSqr()>64)return false;
        // Check the entire swept area above the runner. Use normal collision and
        // movement controls in the clear lane so the pathfinder cannot skip a corner.
        var space=getBoundingBox().move(0,0.09,0).expandTowards(step.x,0,step.z);
        if(!level.noCollision(this,space))return false;
        getNavigation().stop();
        getMoveControl().setWantedPosition(target.getX()+0.5,target.getY(),target.getZ()+0.5,0.85);
        return true;
    }

    @Override protected void customServerAiStep(ServerLevel level){
        super.customServerAiStep(level);
        if(home==null)return;
        if(talking>0){talking--;return;}
        if(aisle==null&&tickCount%5!=0)return;
        int time=Math.floorMod(level.getOverworldClockTime(),24000);
        boolean night=time>=12500&&time<23000;
        if(isSleeping()){
            if(night)return;
            stopSleeping();
        }
        boolean shift=time>=500&&time<10000;
        var target=night?home:shift?work:square;
        if(!target.equals(destination))beginTrip(target);
        while(!turns.isEmpty()&&distanceToSqr(Vec3.atBottomCenterOf(turns.peek()))<0.14){
            getNavigation().stop();
            turns.remove();
        }
        if(!turns.isEmpty())target=turns.peek();
        if(!level.hasChunkAt(target))return;
        if(!turns.isEmpty()||distanceToSqr(Vec3.atBottomCenterOf(target))>0.82){
            sample(false);
            if(walkAisle(level,target))return;
            if(getNavigation().isDone()||tickCount%60==0)
                getNavigation().moveTo(target.getX()+0.5,target.getY(),target.getZ()+0.5,0,1.0);
            return;
        }
        getNavigation().stop();
        if(night){
            var state=level.getBlockState(bed);
            if(state.getBlock() instanceof AbstractBedBlock&&!state.getValue(AbstractBedBlock.OCCUPIED))
                startSleeping(bed);
        }else if(shift){
            boolean present=!level.getBlockState(station).isAir();
            sample(present);
            if(present){
                float yaw=(float)Math.toDegrees(Math.atan2(work.getX()-station.getX(),station.getZ()-work.getZ()));
                setYRot(yaw);
                setYBodyRot(yaw);
                getLookControl().setLookAt(Vec3.atCenterOf(station).add(0,0.65,0));
                if(tickCount%65==0)swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
            }
        }
    }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||isSleeping())return InteractionResult.PASS;
        if(!level().isClientSide()){
            getNavigation().stop();
            talking=45;
            getLookControl().setLookAt(player,60,45);
            String line=getMainHandItem().is(trade().sample)?trade().greeting:
                destination!=null&&destination.equals(home)?"It's late. Time to turn in.":"Good to see you in town. I'm the "+trade().title.toLowerCase(java.util.Locale.ROOT)+".";
            player.sendSystemMessage(getName().copy().append(" — "+line));
        }
        return InteractionResult.SUCCESS;
    }
}
