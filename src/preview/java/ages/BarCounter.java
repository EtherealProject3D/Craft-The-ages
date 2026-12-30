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
    private final boolean glass;

    BarCounter(Properties properties,String[] data){
        super(properties,data);
        glass=data[0].equals("glass_counter");
        registerDefaultState(defaultBlockState().setValue(MUGS,4));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);
        b.add(MUGS);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var state=super.getStateForPlacement(ctx);
        // The Creative preview matches a fresh placement. Survival never grants free stock.
        return state==null?null:state.setValue(MUGS,ctx.getPlayer()!=null&&ctx.getPlayer().isCreative()?4:0);
    }
    public static int count(BlockState state){
        return count(state,false);
    }
    public static int count(BlockState state,boolean glass){
        return state.getBlock() instanceof BarCounter shelf&&shelf.glass==glass?state.getValue(MUGS):-1;
    }
    public static boolean change(ServerLevel w,BlockPos pos,int delta){
        return change(w,pos,delta,false);
    }
    public static boolean change(ServerLevel w,BlockPos pos,int delta,boolean glass){
        var state=w.getBlockState(pos);
        int stock=count(state,glass);
        return stock>=0&&delta>=-stock&&delta<=4-stock
            &&w.setBlockAndUpdate(pos,state.setValue(MUGS,stock+delta));
    }
    private String vessel(){return glass?"empty_glass":"empty_tankard";}
    private static boolean permitted(Player p,Level level,BlockPos pos){
        return !p.isSpectator()&&p.mayBuild()&&level.mayInteract(p,pos)
            &&(p.isCreative()||!(p instanceof ServerPlayer user)||!Camping.protectedSite.test(user,pos));
    }
    @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
                                                   Player player,InteractionHand hand,BlockHitResult hit){
        if(!stack.is(Ages.item(vessel())))return super.useItemOn(stack,state,level,pos,player,hand,hit);
        if(state.getValue(MUGS)==4||!permitted(player,level,pos))return InteractionResult.FAIL;
        if(level instanceof ServerLevel w){
            if(!change(w,pos,1,glass))return InteractionResult.FAIL;
            stack.consume(1,player);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
                                                        Player player,BlockHitResult hit){
        if(!player.isShiftKeyDown()||!player.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(state.getValue(MUGS)==0||!permitted(player,level,pos))return InteractionResult.FAIL;
        if(level instanceof ServerLevel w){
            if(!change(w,pos,-1,glass))return InteractionResult.FAIL;
            player.getInventory().placeItemBackInInventory(new ItemStack(Ages.item(vessel())),Prediction.SERVER_ONLY);
        }
        return InteractionResult.SUCCESS;
    }
}
