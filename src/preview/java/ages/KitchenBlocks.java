package ages;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Kitchen fittings face the cook. Passes and storage counters keep their plate counts between visits. */
public final class KitchenBlocks {
    private KitchenBlocks(){}
    private static final IntegerProperty PLATES=IntegerProperty.create("plates",0,6);
    private static final BooleanProperty PAN=BooleanProperty.create("pan");
    private static final BooleanProperty LIT=BlockStateProperties.LIT;
    private enum Food implements StringRepresentable {
        EMPTY, BREAD, CHEESE, SMOKED_MEAT, COOKED_BEEF, COOKED_PORKCHOP, BAKED_POTATO, COOKED_COD;
        public String getSerializedName(){return name().toLowerCase(Locale.ROOT);}
    }
    private static final EnumProperty<Food> PREP=EnumProperty.create("prep",Food.class);

    static final class Counter extends Decor.Piece {
        Counter(Properties p,String[] data){
            super(p,data);
            registerDefaultState(defaultBlockState().setValue(PLATES,6));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);
            b.add(PLATES);
        }
    }
    public static int plates(BlockState state){
        return state.getBlock() instanceof Counter?state.getValue(PLATES):-1;
    }
    private static boolean change(ServerLevel w,BlockPos pos,int delta){
        var state=w.getBlockState(pos);
        int stock=plates(state);
        return stock>=0&&stock+delta>=0&&stock+delta<=6
            &&w.setBlockAndUpdate(pos,state.setValue(PLATES,stock+delta));
    }
    public static boolean takePlate(ServerLevel w,BlockPos pos){return change(w,pos,-1);}
    public static boolean returnPlate(ServerLevel w,BlockPos pos){return change(w,pos,1);}

    // A cook normally clears these states immediately. A saved block tick also
    // releases the fitting if its cook disappears while the chunk is unloaded.
    private abstract static class Station extends Decor.Piece {
        Station(Properties p,String[] data){super(p,data);}
        @Override protected void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource random){
            w.setBlockAndUpdate(pos,defaultBlockState().setValue(FACING,state.getValue(FACING)));
        }
    }
    static final class Oven extends Station {
        Oven(Properties p,String[] data){
            super(p.lightLevel(s->s.getValue(LIT)?15:8),data);
            registerDefaultState(defaultBlockState().setValue(LIT,false).setValue(PREP,Food.EMPTY));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);
            b.add(LIT,PREP);
        }
    }
    static final class Rack extends Station {
        Rack(Properties p,String[] data){
            super(p,data);
            registerDefaultState(defaultBlockState().setValue(PAN,true));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);
            b.add(PAN);
        }
    }
    static final class Prep extends Station {
        Prep(Properties p,String[] data){
            super(p,data);
            registerDefaultState(defaultBlockState().setValue(PREP,Food.EMPTY));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);
            b.add(PREP);
        }
    }
    private static <T extends Comparable<T>> void set(ServerLevel w,BlockPos pos,Class<? extends Station> type,
                                                       Property<T> key,T value){
        var state=w.getBlockState(pos);
        var block=state.getBlock();
        if(!type.isInstance(block)||!w.setBlockAndUpdate(pos,state.setValue(key,value)))return;
        resetLater(w,pos,block,!block.defaultBlockState().getValue(key).equals(value));
    }
    private static void resetLater(ServerLevel w,BlockPos pos,Block block,boolean active){
        if(w.getBlockTicks().hasScheduledTick(pos,block))w.getBlockTicks().clearArea(new BoundingBox(pos));
        if(active)w.scheduleTick(pos,block,1200);
    }
    public static boolean hasPan(BlockState state){
        return state.getBlock() instanceof Rack&&state.getValue(PAN);
    }
    public static ItemStack panItem(){return new ItemStack(Ages.item("copper_pan"));}
    public static void pan(ServerLevel w,BlockPos pos,boolean present){set(w,pos,Rack.class,PAN,present);}
    public static void bake(ServerLevel w,BlockPos pos,String key){
        var state=w.getBlockState(pos);
        if(!(state.getBlock() instanceof Oven))return;
        var food=PREP.getValue(key).orElse(Food.EMPTY);
        boolean lit=food!=Food.EMPTY;
        if(w.setBlockAndUpdate(pos,state.setValue(LIT,lit).setValue(PREP,food)))resetLater(w,pos,state.getBlock(),lit);
    }
    public static void prep(ServerLevel w,BlockPos pos,String goodKey){
        set(w,pos,Prep.class,PREP,PREP.getValue(goodKey).orElse(Food.EMPTY));
    }
}
