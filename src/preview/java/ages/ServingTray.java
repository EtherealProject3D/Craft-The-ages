package ages;

import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A dining table keeps the loaded decoration. The bar lends its empty tray to a server. */
public final class ServingTray extends Decor.Piece {
    private enum Mode implements StringRepresentable {
        LOADED, EMPTY, AWAY;
        public String getSerializedName(){return name().toLowerCase(Locale.ROOT);}
    }
    private static final EnumProperty<Mode> MODE=EnumProperty.create("tray",Mode.class);
    private static final Map<Direction,VoxelShape> BASE=Shapes.rotateHorizontal(box(1,0,2,15,2,14));

    ServingTray(Properties properties,String[] data){
        super(properties,data);
        registerDefaultState(defaultBlockState().setValue(MODE,Mode.LOADED));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        super.createBlockStateDefinition(b);
        b.add(MODE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var state=super.getStateForPlacement(ctx);
        if(state==null)return null;
        // Placing a tray on a counter sets up a working pass. Sneak to do
        // the same on a player-built surface, leaving dining tables decorative.
        var below=ctx.getLevel().getBlockState(ctx.getClickedPos().below());
        return counter(below)||ctx.isSecondaryUseActive()?station(state,false):state;
    }
    public static boolean counter(BlockState below){
        return below.getBlock() instanceof BarCounter||Decor.backCabinet(below)||switch(Decor.id(below)){
            case "bar_corner","bar_outside_corner","plate_counter"->true;
            default->false;
        };
    }
    public static boolean isStation(BlockState state){
        return state.getBlock() instanceof ServingTray&&state.getValue(MODE)!=Mode.LOADED;
    }
    public static boolean away(BlockState state){
        return state.getBlock() instanceof ServingTray&&state.getValue(MODE)==Mode.AWAY;
    }
    public static String loanTag(BlockPos station){return "cta_tray_"+station.asLong();}
    public static BlockState station(BlockState state,boolean away){
        return state.getBlock() instanceof ServingTray?state.setValue(MODE,away?Mode.AWAY:Mode.EMPTY):state;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter w,BlockPos pos,CollisionContext context){
        return switch(state.getValue(MODE)){
            case LOADED->super.getShape(state,w,pos,context);
            case EMPTY->BASE.get(state.getValue(FACING));
            case AWAY->Shapes.empty();
        };
    }
    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState previous,boolean moved){
        if(level instanceof ServerLevel w&&away(state)&&!away(previous)){
            // A previous visit may have returned its tray before the timeout.
            if(w.getBlockTicks().hasScheduledTick(pos,this))w.getBlockTicks().clearArea(new BoundingBox(pos));
            w.scheduleTick(pos,this,30*20);
        }
    }
    @Override protected void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource random){
        if(!away(state))return;
        // A long collection route can outlast the orphaned-tray timeout.
        String loan=loanTag(pos);
        if(!w.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,
                new net.minecraft.world.phys.AABB(pos).inflate(24),
                d->d.isAlive()&&d.entityTags().contains(loan)).isEmpty()){
            w.scheduleTick(pos,this,100);
        }else w.setBlockAndUpdate(pos,station(state,false));
    }
}
