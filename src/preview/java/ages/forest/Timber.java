package ages.forest;

import ages.Camping;
import java.util.*;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import static ages.forest.Forest.*;
import static ages.forest.TreeForm.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class Timber extends Block {
    // 0 is a stump. Other poses encode direction, incline and sub-block height.
    private static final IntegerProperty POSE=IntegerProperty.create("pose",0,48);
    // Waiting for impact, fresh, mossy, mushrooms.
    private static final IntegerProperty ROT=IntegerProperty.create("rot",0,3);
    private static final Map<String,Timber> BLOCKS=new HashMap<>();
    private static final int REGROW=20*60*5;
    private final String wood;
    private Timber(Properties props,String wood){super(props);this.wood=wood;}

    static void register(){
        for(var type:Species.values()){
            String name=type.timber();
            BLOCKS.computeIfAbsent(name,k->Forest.add(k+"_timber",Forest.wood().noLootTable(),
                props->new Timber(props,k)));
        }
        FallingTree.register();
        Camping.woodRule=Timber::canCut;
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player,level,hand,pos,face)->{
            if(player instanceof ServerPlayer p&&!p.isCreative()&&!p.isSpectator()){
                var tool=p.getItemInHand(hand);
                var state=level.getBlockState(pos);
                if(Boolean.FALSE.equals(canCut(state,tool))){
                    if(Camping.flint(tool))warn(p,"Use flint on thin branches and outer tips.");
                    else if(state.getValueOrElse(GIRTH,1)==4)warn(p,"This wide trunk needs an iron axe or better.");
                    else warn(p,"Use copper on softwoods and bronze or better on hardwoods.");
                }
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        // Registered after the custody and deed checks. A tree cut replaces a single
        // block break, so vanilla must not drop a second log or spend a second use.
        PlayerBlockBreakEvents.BEFORE.register((level,player,pos,s,entity)->{
            if(!(player instanceof ServerPlayer p)||player.isCreative()||player.isSpectator())return true;
            if(s.getBlock() instanceof Limb limb&&Camping.flint(p.getMainHandItem())&&s.getValue(PART)==1){
                // Old saves have thick-looking single branches. Distinguish a real
                // bough by its planned outer tip, even after that tip was pruned.
                var root=base(p.level(),pos,s,limb.species);
                if(root==null)return false;
                var form=new TreeForm(limb.species,seed(p.level(),root),p.level().getBlockState(root).getValue(AGE));
                var part=form.parts.get(new Cell(pos.getX()-root.getX(),pos.getY()-root.getY(),pos.getZ()-root.getZ()));
                if(part==null||part.scale()>1)return warn(p,"Cut the thin tip at the end of this bough.");
            }
            if(!(s.getBlock() instanceof Stem stem))return true;
            if(s.getValue(AGE)==0){
                // Allow cleanup of broken trees from earlier previews.
                var below=pos.below();
                while(below.getY()>=p.level().getMinY()&&p.level().getBlockState(below).is(stem)){
                    if(p.level().getBlockState(below).getValue(AGE)>0)return warn(p,"Chop at the base of the trunk.");
                    below=below.below();
                }
                return true;
            }
            return fell(p,pos,s,stem);
        });
    }
    private static boolean warn(ServerPlayer p,String message){
        p.sendOverlayMessage(Component.literal(message));
        return false;
    }
    private static Boolean canCut(BlockState s,ItemStack axe){
        if(s.getBlock() instanceof Limb limb)
            return Camping.flint(axe)||Camping.canCut(axe,limb.species.timber()+"_log");
        String wood;
        if(s.getBlock() instanceof Stem stem)wood=stem.species.timber();
        else if(s.getBlock() instanceof Timber log){
            if(s.getValue(ROT)==0)return false;
            wood=log.wood;
        }else return null;
        if(!Camping.canCut(axe,wood+"_log"))return false;
        return s.getValue(GIRTH)!=4||!(axe.is(Items.COPPER_AXE)||axe.is(ages.Ages.item("bronze_axe")));
    }

    private static BlockPos base(ServerLevel w,BlockPos cut,BlockState state,Species species){
        var inward=state.getValue(HORIZONTAL_FACING).getOpposite();
        var anchor=state.getValue(PART)==2?cut.relative(inward,2).below():cut.relative(inward);
        if(!w.hasChunkAt(anchor))return null;
        for(int i=0;i<22;i++){
            var p=anchor.below(i);
            var s=w.getBlockState(p);
            if(!s.is(WOODS.get(species).stem()))break;
            if(s.getValue(AGE)>0)return p;
        }
        return null;
    }
    static void pruned(ServerLevel w,BlockPos pos,BlockState state,Species species){
        var p=base(w,pos,state,species);
        if(p!=null)w.scheduleTick(p,WOODS.get(species).stem(),REGROW);
    }
    static void regrow(ServerLevel w,BlockPos root,BlockState base,Species species){
        int age=base.getValue(AGE);
        if(age==0)return;
        long seed=seed(w,root);
        var form=new TreeForm(species,seed,age);
        var wood=WOODS.get(species);
        if(!loaded(w,root)||w.getMaxLocalRawBrightness(root.above(form.height+1))<9){
            w.scheduleTick(root,wood.stem(),REGROW);
            return;
        }
        for(int i=1;i<form.height;i++)if(!w.getBlockState(root.above(i)).is(wood.stem()))return;
        if(!ages.town.TreeClearance.fits(w,root,form))return;
        boolean retry=false;
        for(var e:form.parts.entrySet()){
            var part=e.getValue();
            if(part.kind()!=Kind.LIMB&&part.kind()!=Kind.TIP)continue;
            var p=at(root,e.getKey());
            var expected=state(wood,e.getKey(),part,age,seed);
            var old=w.getBlockState(p);
            if(same(old,expected))continue;
            var anchor=p.relative(expected.getValue(HORIZONTAL_FACING).getOpposite()).below();
            if(!old.isAir()||part.kind()==Kind.TIP&&!w.getBlockState(anchor).is(wood.arm())){
                retry=true;
                continue;
            }
            w.setBlockAndUpdate(p,expected);
        }
        if(retry)w.scheduleTick(root,wood.stem(),REGROW);
    }

    private static boolean fell(ServerPlayer p,BlockPos root,BlockState base,Stem stem){
        ServerLevel w=p.level();
        if(!loaded(w,root))return warn(p,"Wait for the surrounding forest to load.");
        int age=base.getValue(AGE);
        long seed=seed(w,root);
        var species=stem.species;
        var form=new TreeForm(species,seed,age);
        var wood=WOODS.get(species);
        var direction=p.getDirection();
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:form.parts.entrySet()){
            var pos=at(root,e.getKey());
            var actual=w.getBlockState(pos);
            if(same(actual,state(wood,e.getKey(),e.getValue(),age,seed)))blocks.put(pos,actual);
            else if(e.getValue().kind()==Kind.STEM){
                // A previously cut trunk cannot yield a whole tree. Break one log.
                return true;
            }
        }
        int length=form.height-1;
        int[] surface=new int[length+1];
        for(int i=1;i<=length;i++){
            var col=root.relative(direction,i);
            if(!w.hasChunkAt(col)||!w.getWorldBorder().isWithinBounds(col))return warn(p,"Choose a loaded fall lane.");
            surface[i]=-length-2;
            int ceiling=(int)Math.ceil(Math.sqrt((double)length*length-i*i));
            for(int y=ceiling;y>=-length/2-2;y--){
                var spot=col.above(y);
                var s=w.getBlockState(spot);
                if(blocks.containsKey(spot)||free(s)||s.is(BlockTags.LEAVES)
                        ||s.getCollisionShape(w,spot).isEmpty()&&s.getFluidState().isEmpty())continue;
                surface[i]=y+1;
                break;
            }
        }
        var fit=FallPlan.fit(length,i->surface[i]);
        if(fit.isEmpty())return warn(p,"Too steep or obstructed. Face another direction to fell this tree.");
        var plan=fit.get();
        var log=BLOCKS.get(species.timber());
        var landed=new LinkedHashMap<BlockPos,BlockState>();
        for(int i=0;i<=length;i++){
            var target=root.relative(direction,i).above(plan.rise(i));
            var current=w.getBlockState(target);
            if(w.isOutsideBuildHeight(target)||(!blocks.containsKey(target)&&!free(current))
                    ||!w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(target),
                        entity->!entity.isSpectator()).isEmpty())
                return warn(p,"Clear the landing area or face another direction.");
            Direction uphill=plan.slope()<0?direction.getOpposite():direction;
            int rotation=switch(uphill){case SOUTH->0;case WEST->1;case NORTH->2;default->3;};
            int pose=i==0?0:1+rotation*12+plan.pitch()*4+plan.offset(i)+2;
            landed.put(target,log.defaultBlockState().setValue(GIRTH,blocks.get(root.above(i)).getValue(GIRTH))
                .setValue(POSE,pose).setValue(ROT,i==0?1:0));
        }
        // Preflight the entire write set, including the canopy and any second plot.
        for(var pos:blocks.keySet())if(Camping.protectedSite.test(p,pos))return false;
        for(var pos:landed.keySet())if(Camping.protectedSite.test(p,pos))return false;
        for(var e:blocks.entrySet()){
            if(e.getValue().getBlock() instanceof LeavesBlock)Block.dropResources(e.getValue(),w,e.getKey());
            if(!landed.containsKey(e.getKey()))w.removeBlock(e.getKey(),false);
        }
        landed.forEach((pos,s)->{
            w.setBlockAndUpdate(pos,s);
            w.scheduleTick(pos,log,pos.equals(root)?decay(w.getRandom()):FallingTree.DURATION);
        });
        FallingTree.start(w,root,blocks,direction,plan.slope());
        w.playSound(null,root,SoundEvents.WOOD_BREAK,SoundSource.BLOCKS,1.6f,.55f);
        p.getMainHandItem().hurtAndBreak(1,p,InteractionHand.MAIN_HAND);
        p.causeFoodExhaustion(.05f);
        return false;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(GIRTH,POSE,ROT);
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext ctx){
        if(s.getValue(ROT)==0)return Shapes.empty();
        double r=radius(s.getValue(GIRTH));
        int pose=s.getValue(POSE)-1;
        if(pose<0)return box(8-r,0,8-r,8+r,7,8+r);
        double y=4*(pose%4-2);
        return (pose/12)%2==1?box(0,y,8-r,16,y+2*r,8+r):box(8-r,y,0,8+r,y+2*r,16);
    }
    private static double radius(int size){return switch(size){case 1->2.25;case 2->3.75;case 3->5.65;default->7.75;};}
    private static int decay(RandomSource random){return 20*60*(20+random.nextInt(11));}
    @Override protected void tick(BlockState s,ServerLevel w,BlockPos pos,RandomSource random){
        int age=s.getValue(ROT);
        if(age==3){w.removeBlock(pos,false);return;}
        w.setBlockAndUpdate(pos,s.setValue(ROT,age+1));
        if(age==0&&random.nextInt(4)==0)w.playSound(null,pos,SoundEvents.WOOD_FALL,SoundSource.BLOCKS,1,.55f);
        w.scheduleTick(pos,this,decay(random));
    }
    @Override public void playerDestroy(ServerLevel w,ServerPlayer p,BlockPos pos,BlockState s,BlockEntity be,ItemStack hand){
        int age=s.getValue(ROT),girth=s.getValue(GIRTH);
        if(age==0)return;
        if(age==3){popResource(w,pos,new ItemStack(Items.STICK));return;}
        if(s.getValue(POSE)==0||girth==1)popResource(w,pos,new ItemStack(Camping.cutBranch));
        else{
            popResource(w,pos,new ItemStack(Forest.vanilla(wood+"_log")));
            if(girth==4&&age==1)popResource(w,pos,new ItemStack(Camping.cutBranch));
        }
    }
}
