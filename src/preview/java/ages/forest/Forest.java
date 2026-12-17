package ages.forest;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.phys.shapes.*;
import static ages.forest.TreeForm.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** A growing tree stores its age in its base. No per-tree ticking entities or save index. */
public final class Forest {
    static final Map<Block,Block> TINTS=new LinkedHashMap<>();
    private static final Map<Block,Species> SAPLINGS=new IdentityHashMap<>(),LOGS=new IdentityHashMap<>();
    static final Map<Species,Wood> WOODS=new EnumMap<>(Species.class);
    static final IntegerProperty GIRTH=IntegerProperty.create("girth",1,4);
    static final IntegerProperty AGE=IntegerProperty.create("tree_age",0,3);
    static final IntegerProperty PART=IntegerProperty.create("part",0,2);
    private static final Direction[] OUT={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    record Wood(Stem stem,Limb arm,Block[] leaves){}
    private static Identifier id(String name){return Identifier.fromNamespaceAndPath("crafttheages",name);}
    static Block vanilla(String name){
        return Objects.requireNonNull(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name)),name);
    }
    static <T extends Block> T add(String name,BlockBehaviour.Properties props,
                                             java.util.function.Function<BlockBehaviour.Properties,T> factory){
        var key=ResourceKey.create(Registries.BLOCK,id(name));
        return Registry.register(BuiltInRegistries.BLOCK,key,factory.apply(props.setId(key)));
    }
    static BlockBehaviour.Properties wood(){
        return BlockBehaviour.Properties.of().sound(SoundType.WOOD).strength(2).noOcclusion()
            .ignitedByLava().pushReaction(PushReaction.IMMOVEABLE);
    }
    public static void harvesting(){Timber.register();}
    public static void register(){
        for(var species:Species.values()){
            String name=species.id(),type=species.timber();
            Block log=vanilla(type+"_log"),sapling=vanilla(type+"_sapling");
            if(name.equals(type))LOGS.put(log,species);
            else{
                var props=BlockBehaviour.Properties.ofFullCopy(sapling);
                sapling=add(name+"_sapling",props,p->new SaplingBlock(
                    species.conifer()?TreeGrower.SPRUCE:TreeGrower.OAK,p));
                var key=ResourceKey.create(Registries.ITEM,id(name+"_sapling"));
                var item=Registry.register(BuiltInRegistries.ITEM,key,new BlockItem(sapling,
                    new Item.Properties().setId(key).useBlockDescriptionPrefix()));
                net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(
                    ResourceKey.create(Registries.CREATIVE_MODE_TAB,Identifier.withDefaultNamespace("natural_blocks")))
                    .register(output->output.accept(new ItemStack(item)));
            }
            SAPLINGS.put(sapling,species);
            Stem stem=add(name+"_stem",wood().randomTicks().overrideLootTable(log.getLootTable()),p->new Stem(p,species));
            Limb arm=add(name+"_limb",wood().strength(.75f).randomTicks().noCollision(),p->new Limb(p,species));
            var foliage=species==Species.POPLAR?List.of("yellow_poplar","orange_poplar","red_poplar"):List.of(type);
            var crowns=new Block[foliage.size()];
            for(int i=0;i<foliage.size();i++){
                String texture=foliage.get(i);
                var source=vanilla(texture+"_leaves");
                var props=BlockBehaviour.Properties.of().strength(.2f).sound(SoundType.GRASS)
                    .noOcclusion().noCollision().randomTicks().ignitedByLava().pushReaction(PushReaction.POPPED);
                if(name.equals(type))props.overrideLootTable(source.getLootTable());
                String crown=species==Species.POPLAR?texture:name;
                crowns[i]=add(crown+"_crown",props,p->new LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(),p));
                if(species!=Species.POPLAR&&species!=Species.CHERRY)TINTS.put(crowns[i],source);
            }
            WOODS.put(species,new Wood(stem,arm,crowns));
        }
    }

    static final class Stem extends Block implements BonemealableBlock {
        private static final VoxelShape[] SHAPES=new VoxelShape[5];
        static {
            double[] radii={0,2.25,3.75,5.65,7.75};
            for(int i=1;i<=4;i++){
                double r=radii[i],a=r*.55;
                SHAPES[i]=Shapes.or(box(8-r,0,8-a,8+r,16,8+a),box(8-a,0,8-r,8+a,16,8+r),
                    box(8-r*.78,0,8-r*.78,8+r*.78,16,8+r*.78));
            }
        }
        final Species species;
        Stem(Properties p,Species species){super(p);this.species=species;}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(GIRTH,AGE);}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext c){
            return SHAPES[s.getValue(GIRTH)];
        }
        @Override protected void tick(BlockState state,ServerLevel level,BlockPos p,RandomSource random){
            Timber.regrow(level,p,state,species);
        }
        @Override protected boolean isRandomlyTicking(BlockState state){
            int stage=state.getValue(AGE);
            return stage>0&&stage<MATURE;
        }
        @Override protected void randomTick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
            int age=state.getValue(AGE);
            if(!isRandomlyTicking(state)||!loaded(level,pos))return;
            var biome=level.getBiome(pos).value();
            if(ages.town.Frontier.season(level)==3)return;
            float temperature=biome.getBaseTemperature();
            int wait=species.conifer()?temperature>.9?10:4:temperature<.2?12:5;
            if(!biome.hasPrecipitation()&&species!=Species.ACACIA)wait+=5;
            if(level.isRainingAt(pos.above(14))||moist(level,pos))wait=Math.max(2,wait-2);
            if(random.nextInt(wait)==0)grow(level,pos,species,age);
        }
        @Override public boolean isValidBonemealTarget(LevelReader level,BlockPos p,BlockState s,BonemealSource source){
            return isRandomlyTicking(s);
        }
        @Override public boolean isBonemealSuccess(Level l,RandomSource r,BlockPos p,BlockState s,BonemealSource source){return true;}
        @Override public void performBonemeal(ServerLevel level,RandomSource random,BlockPos pos,BlockState s,BonemealSource source){
            if(isRandomlyTicking(s))grow(level,pos,species,s.getValue(AGE));
        }
    }

    static final class Limb extends Block {
        final Species species;
        Limb(Properties p,Species species){super(p);this.species=species;}
        @Override public void playerDestroy(ServerLevel level,ServerPlayer player,BlockPos pos,BlockState s,
                net.minecraft.world.level.block.entity.BlockEntity entity,ItemStack tool){
            Timber.pruned(level,pos,s,species);
            if(ages.Camping.flint(tool)){
                Block.popResource(level,pos,new ItemStack(ages.Camping.cutBranch));
                player.causeFoodExhaustion(.005f);
            }else super.playerDestroy(level,player,pos,s,entity,tool);
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(HORIZONTAL_FACING,PART);}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext c){
            boolean tip=s.getValue(PART)==2;
            return s.getValue(HORIZONTAL_FACING).getAxis()==Direction.Axis.X
                ?box(0,tip?0:8,5,16,tip?8:16,11):box(5,tip?0:8,0,11,tip?8:16,16);
        }
        @Override protected void randomTick(BlockState s,ServerLevel level,BlockPos p,RandomSource random){
            var behind=p.relative(s.getValue(HORIZONTAL_FACING).getOpposite());
            boolean tip=s.getValue(PART)==2;
            var anchor=tip?behind.below():behind;
            if(!level.hasChunkAt(anchor))return;
            var support=level.getBlockState(anchor);
            if(tip?!support.is(this):!(support.getBlock() instanceof Stem))level.removeBlock(p,false);
        }
    }

    private static boolean moist(ServerLevel level,BlockPos pos){
        for(Direction d:Direction.Plane.HORIZONTAL)for(int i=1;i<=3;i++)
            if(level.getFluidState(pos.relative(d,i).below()).is(FluidTags.WATER))return true;
        return false;
    }
    static boolean loaded(ServerLevel level,BlockPos root){
        return level.hasChunksAt(root.getX()-5,root.getZ()-5,root.getX()+5,root.getZ()+5);
    }
    private static boolean soil(BlockState s){
        return s.is(BlockTags.DIRT)||s.is(GRASS_BLOCK)||s.is(PODZOL)||s.is(MYCELIUM)
            ||s.is(MOSS_BLOCK)||s.is(MUD)||s.is(FARMLAND);
    }
    static long seed(WorldGenLevel level,BlockPos p){
        return level.getSeed()^net.minecraft.util.Mth.getSeed(p);
    }
    static BlockPos at(BlockPos root,Cell cell){return root.offset(cell.x(),cell.y(),cell.z());}
    static BlockState state(Wood wood,Cell cell,Part part,int age,long seed){
        return switch(part.kind()){
            case STEM->wood.stem.defaultBlockState().setValue(GIRTH,part.scale()).setValue(AGE,cell.y()==0?age:0);
            case LIMB,TIP->wood.arm.defaultBlockState().setValue(HORIZONTAL_FACING,OUT[part.direction()])
                .setValue(PART,part.kind()==Kind.TIP?2:part.scale()-1);
            case LEAF->wood.leaves[Math.floorMod(seed,wood.leaves.length)].defaultBlockState()
                .setValue(LeavesBlock.DISTANCE,part.scale());
        };
    }
    static boolean same(BlockState actual,BlockState expected){
        // Preview 3 gave every mature single limb the thick model.
        if(expected.getBlock() instanceof Limb&&expected.getValue(PART)==0&&actual==expected.setValue(PART,1))return true;
        return expected.getBlock() instanceof LeavesBlock
            ?actual.is(expected.getBlock())&&!actual.getValue(LeavesBlock.PERSISTENT)&&actual.getFluidState().isEmpty()
            :actual==expected;
    }
    static boolean free(BlockState s){
        return s.isAir()||s.is(SHORT_GRASS)||s.is(TALL_GRASS)||s.is(FERN)||s.is(LARGE_FERN)||s.is(SNOW);
    }

    /** Validate the whole replacement before writing. A roof, foreign trunk or
     * partially harvested stem must never be overwritten by a later growth tick. */
    private static boolean plant(WorldGenLevel level,BlockPos root,Species species,int age,TreeForm prior,boolean wild,TreeForm form){
        var wood=WOODS.get(species);
        long seed=seed(level,root);
        if(!ages.town.TreeClearance.fits(level,root,form))return false;
        if(root.getY()+form.height+1>level.getMaxY()||!soil(level.getBlockState(root.below())))return false;
        if(prior!=null)for(var e:prior.parts.entrySet()){
            if(e.getValue().kind()==Kind.LEAF)continue;
            if(!same(level.getBlockState(at(root,e.getKey())),state(wood,e.getKey(),e.getValue(),age-1,seed)))return false;
        }
        for(var e:form.parts.entrySet()){
            var cell=e.getKey();
            var pos=at(root,cell);
            var current=level.getBlockState(pos);
            if(!wild&&pos.equals(root)&&prior==null&&SAPLINGS.get(current.getBlock())==species)continue;
            if(!wild&&cell.y()<=4&&e.getValue().kind()!=Kind.STEM){
                for(int h=1;h<=3;h++)if(level.getBlockState(pos.below(h)).is(DIRT_PATH))return false;
            }
            if(free(current))continue;
            var old=prior==null?null:prior.parts.get(cell);
            if(old!=null&&same(current,state(wood,cell,old,age-1,seed)))continue;
            if(wild&&e.getValue().kind()==Kind.LEAF&&current.is(BlockTags.LEAVES)
                    &&!current.getValueOrElse(LeavesBlock.PERSISTENT,true))continue;
            return false;
        }
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
        if(prior!=null)for(var e:prior.parts.entrySet()){
            var cell=e.getKey();
            if(form.parts.containsKey(cell))continue;
            var pos=at(root,cell);
            if(same(level.getBlockState(pos),state(wood,cell,e.getValue(),age-1,seed)))
                level.setBlock(pos,AIR.defaultBlockState(),flags);
        }
        for(var e:form.parts.entrySet()){
            var pos=at(root,e.getKey());
            if(wild&&e.getValue().kind()==Kind.LEAF&&level.getBlockState(pos).is(BlockTags.LEAVES))continue;
            level.setBlock(pos,state(wood,e.getKey(),e.getValue(),age,seed),flags);
        }
        return true;
    }

    private static void grow(ServerLevel level,BlockPos root,Species species,int age){
        if(!loaded(level,root))return;
        var prior=age==0?null:new TreeForm(species,seed(level,root),age);
        var top=root.above(prior==null?1:prior.height+1);
        if(level.getMaxLocalRawBrightness(top)<9)return;
        plant(level,root,species,age+1,prior,false,new TreeForm(species,seed(level,root),age+1));
    }
    public static boolean sapling(ServerLevel level,BlockPos root,BlockState state){
        Species species=SAPLINGS.get(state.getBlock());
        if(species==null)return false;
        grow(level,root,species,0);
        return true;
    }
    public static boolean orchardTree(BlockState s){
        return s.getBlock() instanceof Stem stem&&s.getValue(AGE)>=2&&(stem.species==Species.OAK||stem.species==Species.CHERRY);
    }
    public static Species species(Block log){return LOGS.get(log);}
    public static boolean wild(WorldGenLevel level,BlockPos root,Species species,RandomSource random,TreeFeature feature){
        if(!(level instanceof WorldGenRegion region))return false;
        var chunk=region.getCenter();
        // Features can read and write only the local decoration neighbourhood.
        if(Math.abs(root.getX()-chunk.getMiddleBlockX())>17||Math.abs(root.getZ()-chunk.getMiddleBlockZ())>17)return false;
        if(!free(level.getBlockState(root))||!soil(level.getBlockState(root.below())))return false;
        // Vanilla worlds have no dedicated pine, redwood or willow features.
        // Keep ReTerraForged template choices when a template supplied the species.
        if(feature!=null){
            int variant=Math.floorMod(net.minecraft.util.Mth.getSeed(root),12);
            if(species==Species.SPRUCE&&variant<4)
                species=variant==0?Species.REDWOOD:Species.PINE;
            if(species==Species.OAK&&variant<6&&root.getY()<=level.getSeaLevel()+2){
                for(var dir:Direction.Plane.HORIZONTAL)if(level.getFluidState(root.relative(dir,2).below()).is(FluidTags.WATER)){
                    species=Species.WILLOW;
                    break;
                }
            }
        }
        int roll=random.nextInt(100);
        int age=roll<10?1:roll<35?2:3;
        var form=new TreeForm(species,seed(level,root),age);
        if(!plant(level,root,species,age,null,true,form))return false;
        if(feature!=null&&age==MATURE&&!feature.decorators().isEmpty()){
            Set<BlockPos> logs=new LinkedHashSet<>(),leaves=new LinkedHashSet<>();
            form.parts.forEach((p,part)->{
                if(part.kind()==Kind.STEM)logs.add(at(root,p));
                if(part.kind()==Kind.LEAF)leaves.add(at(root,p));
            });
            var context=new TreeDecorator.Context(level,(p,s)->feature.setBlock(level,p,s),random,logs,leaves,Set.of());
            for(var decorator:feature.decorators())decorator.place(context);
        }
        return true;
    }
    private Forest(){}
}
