package ages;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Each of the two shelves holds a pair of matching vessels. Keep the original stock property for saved counters. */
public final class BarCounter extends Decor.Piece {
    public static final IntegerProperty MUGS=IntegerProperty.create("mugs",0,4);
    private final Vessel vessel;

    BarCounter(Properties properties,String[] data,Vessel vessel){
        super(properties,data);
        this.vessel=vessel;
        registerDefaultState(defaultBlockState().setValue(MUGS,vessel.capacity));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);
        b.add(MUGS);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var state=super.getStateForPlacement(ctx);
        // The Creative preview matches a fresh placement. Survival never grants free stock.
        return state==null?null:state.setValue(MUGS,ctx.getPlayer()!=null&&ctx.getPlayer().isCreative()?vessel.capacity:0);
    }
    /** The type accepted even when empty, or null for a block without shelves. */
    public static Vessel vessel(BlockState state){
        return state.getBlock() instanceof BarCounter shelf?shelf.vessel:null;
    }
    public static int count(BlockState state){
        return count(state,Vessel.TANKARD);
    }
    public static int count(BlockState state,boolean glass){
        return count(state,glass?Vessel.GLASS:Vessel.TANKARD);
    }
    public static int count(BlockState state,Vessel vessel){
        return vessel!=null&&vessel(state)==vessel?state.getValue(MUGS):-1;
    }
    public static boolean change(ServerLevel w,BlockPos pos,int delta){
        return change(w,pos,delta,Vessel.TANKARD);
    }
    public static boolean change(ServerLevel w,BlockPos pos,int delta,boolean glass){
        return change(w,pos,delta,glass?Vessel.GLASS:Vessel.TANKARD);
    }
    public static boolean change(ServerLevel w,BlockPos pos,int delta,Vessel vessel){
        var state=w.getBlockState(pos);
        int stock=count(state,vessel);
        return stock>=0&&delta>=-stock&&delta<=vessel.capacity-stock
            &&w.setBlockAndUpdate(pos,state.setValue(MUGS,stock+delta));
    }
    private static boolean permitted(Player p,Level level,BlockPos pos){
        return !p.isSpectator()&&p.mayBuild()&&level.mayInteract(p,pos)
            &&(p.isCreative()||!(p instanceof ServerPlayer user)||!Camping.protectedSite.test(user,pos));
    }
    @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                   Player player,InteractionHand hand,BlockHitResult hit){
        if(!stack.is(Ages.item(vessel.emptyId)))return super.useItemOn(stack,state,level,pos,player,hand,hit);
        if(state.getValue(MUGS)==vessel.capacity||!permitted(player,level,pos))return InteractionResult.FAIL;
        if(level instanceof ServerLevel w){
            if(!change(w,pos,1,vessel))return InteractionResult.FAIL;
            stack.consume(1,player);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
                                                        Player player,BlockHitResult hit){
        if(!player.isShiftKeyDown()||!player.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(state.getValue(MUGS)==0||!permitted(player,level,pos))return InteractionResult.FAIL;
        if(level instanceof ServerLevel w){
            if(!change(w,pos,-1,vessel))return InteractionResult.FAIL;
            player.getInventory().placeItemBackInInventory(new ItemStack(Ages.item(vessel.emptyId)),Prediction.SERVER_ONLY);
        }
        return InteractionResult.SUCCESS;
    }
}
