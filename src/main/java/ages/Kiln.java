package ages;

import java.util.*;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.item.context.BlockPlaceContext;

final class KilnBlock extends Block implements EntityBlock {
    KilnBlock(Properties properties){super(properties);}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Kiln(pos,state);}
    @Override protected void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource rng){
        if(world.getBlockEntity(pos) instanceof Kiln kiln) kiln.advance(world);
    }
}

final class Kiln extends BlockEntity {
    static BlockEntityType<Kiln> TYPE;
    static final List<Job> RECIPES=new ArrayList<>();
    int remaining;
    boolean recycling;
    ItemStack pending=ItemStack.EMPTY;
    ItemStack ready=ItemStack.EMPTY;
    List<ItemStack> inputs=List.of();

    record Job(int tier,int seconds,boolean hot,String output,int count,Map<String,Integer> needs){
        ItemStack result(){return new ItemStack(Metals.lookup(output),count);}
        String materials(){
            return String.join(" + ",needs.entrySet().stream().map(e->e.getValue()+" "+e.getKey().replace('_',' ')).sorted().toList());
        }
    }
    static void register(){
        var blocks=Metals.BLOCKS.values().stream().filter(b->b instanceof KilnBlock).toArray(Block[]::new);
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,Ages.id("kiln"),
            FabricBlockEntityTypeBuilder.create(Kiln::new,blocks).build());
        RECIPES.add(new Job(0,30,false,"clay_furnace",1,Map.of()));
        for(String metal:List.of("copper","tin","nickel"))
            RECIPES.add(new Job(1,20,false,metal+"_ingot",1,Map.of("raw_"+metal,1)));
        RECIPES.add(new Job(1,20,false,"brick",4,Map.of("clay_ball",4)));
        RECIPES.add(new Job(2,15,false,"bronze_ingot",4,Map.of("copper_ingot",3,"tin_ingot",1)));
        RECIPES.add(new Job(2,15,true,"iron_ingot",1,Map.of("raw_iron",1)));
        RECIPES.add(new Job(2,15,true,"mild_steel_ingot",1,Map.of("iron_ingot",1,"coal_dust",1)));
        RECIPES.add(new Job(3,15,true,"tool_steel_ingot",1,Map.of("mild_steel_ingot",1,"coal_dust",1,"nickel_ingot",1)));
        RECIPES.add(new Job(3,10,true,"mild_steel_ingot",1,Map.of("tool_steel_scrap",1)));
        RECIPES.add(new Job(2,15,true,"smooth_stone",1,Map.of("cobblestone",1)));
        RECIPES.add(new Job(1,20,false,"glass",1,Map.of("sand",1)));
        RECIPES.add(new Job(2,15,true,"gold_ingot",1,Map.of("raw_gold",1)));
        RECIPES.add(new Job(3,20,true,"netherite_scrap",1,Map.of("ancient_debris",1)));
        RECIPES.add(new Job(2,15,true,"stone",1,Map.of("cobblestone",1)));
    }
    Kiln(BlockPos pos,BlockState state){super(TYPE,pos,state);}
    int tier(){
        Block b=getBlockState().getBlock();
        if(b==Metals.BLOCKS.get("unfired_clay_furnace"))return 0;
        if(b==Metals.BLOCKS.get("clay_furnace"))return 1;
        return b==Metals.BLOCKS.get("brick_furnace")?2:3;
    }
    boolean supports(Job recipe){return recipe.tier==0?tier()==0:tier()>=recipe.tier;}
    static boolean accepts(Job recipe,ItemStack fuel){
        if(fuel.is(Items.COAL))return true;
        if(recipe.hot)return false;
        if(fuel.is(Items.CHARCOAL))return true;
        return recipe.tier>0&&!recipe.output.equals("brick")&&(fuel.is(ItemTags.LOGS)||fuel.is(ItemTags.PLANKS));
    }
    boolean start(ServerPlayer player,Job recipe,int batches){
        if(isRemoved()||!supports(recipe)||remaining>0||!ready.isEmpty()||batches<1||batches>8||tier()==0&&batches!=1)return false;
        var fuel=player.getInventory().getNonEquipmentItems().stream()
            .filter(s->!s.isEmpty()&&accepts(recipe,s)).min(Comparator.comparingInt(s->s.is(Items.COAL)?2:s.is(Items.CHARCOAL)?1:0));
        if(fuel.isEmpty())return false;
        boolean wood=fuel.get().is(ItemTags.LOGS)||fuel.get().is(ItemTags.PLANKS);
        int max=wood?1:4;
        batches=Math.min(max,batches);
        for(var e:recipe.needs.entrySet())batches=Math.min(batches,Workshop.available(player,Metals.lookup(e.getKey()))/e.getValue());
        if(batches==0)return false;
        var reserved=new ArrayList<ItemStack>();
        for(var e:recipe.needs.entrySet()){
            Item item=Metals.lookup(e.getKey());
            int count=e.getValue()*batches;
            Workshop.spend(player,item,count);
            reserved.add(new ItemStack(item,count));
        }
        fuel.get().shrink(1);
        inputs=reserved;
        recycling=recipe.needs.containsKey("tool_steel_scrap");
        pending=recipe.result().copyWithCount(recipe.count*batches);
        remaining=recipe.seconds*batches;
        setChanged();
        player.level().scheduleTick(getBlockPos(),getBlockState().getBlock(),20);
        return true;
    }
    void advance(ServerLevel world) {
        if(remaining<=0)return;
        var pos=getBlockPos();
        remaining--;
        setChanged();
        if(remaining>0){
            world.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5,3,.15,.1,.15,.01);
            world.scheduleTick(pos,getBlockState().getBlock(),20);
            return;
        }
        inputs=List.of();
        if(tier()==0){
            pending=ItemStack.EMPTY;
            world.setBlockAndUpdate(pos,Metals.BLOCKS.get("clay_furnace").defaultBlockState());
        }else{
            ready=pending;
            pending=ItemStack.EMPTY;
        }
    }
    void collect(ServerPlayer p){
        if(isRemoved()||ready.isEmpty())return;
        ItemStack output=ready;
        ready=ItemStack.EMPTY;
        setChanged();
        if(recycling)Journal.discover(p,20);
        else Journal.produced(p,output);
        recycling=false;
        Workshop.give(p,output);
    }
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);
        out.putInt("Seconds",remaining);
        out.putInt("Recycle",recycling?1:0);
        out.store("Ready",ItemStack.OPTIONAL_CODEC,ready);
        out.store("Pending",ItemStack.OPTIONAL_CODEC,pending);
        out.store("Inputs",ItemStack.CODEC.listOf(),inputs);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);
        recycling=in.getIntOr("Recycle",0)==1;
        remaining=in.getIntOr("Seconds",0);
        ready=in.read("Ready",ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        pending=in.read("Pending",ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        inputs=in.read("Inputs",ItemStack.CODEC.listOf()).orElse(List.of());
    }
    @Override public void preRemoveSideEffects(BlockPos p,BlockState state){
        if(getLevel() instanceof ServerLevel world){
            for(var item:inputs)Block.popResource(world,getBlockPos(),item);
            if(!ready.isEmpty())Block.popResource(world,getBlockPos(),ready);
        }
        super.preRemoveSideEffects(p,state);
    }
}
