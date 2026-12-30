package ages;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;

/** A single row of storage in each luggage chest, even when placed side by side. */
public final class LuggageChest extends Decor.Piece implements EntityBlock {
    private static BlockEntityType<Storage> type;

    LuggageChest(Properties properties,String[] data){super(properties,data);}

    public static void register(){
        var block=Decor.state("luggage_chest",Direction.NORTH).getBlock();
        type=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,Ages.id("luggage_chest"),
            new BlockEntityType<>(Storage::new,Set.of(block)));
    }

    @Override public Storage newBlockEntity(BlockPos pos,BlockState state){
        return new Storage(pos,state);
    }

    @Override protected MenuProvider getMenuProvider(BlockState state,Level level,BlockPos pos){
        // The level creates a missing entity on first access for older decorative chests.
        return level.getBlockEntity(pos) instanceof Storage chest?chest:null;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level instanceof ServerLevel){
            var menu=getMenuProvider(state,level,pos);
            if(menu!=null)player.openMenu(menu);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state){return true;}
    @Override protected int getAnalogOutputSignal(BlockState state,Level level,BlockPos pos,Direction side){
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state,ServerLevel level,BlockPos pos,boolean moved){
        // BlockEntity.preRemoveSideEffects already drops the contents of a Container.
        Containers.updateNeighboursAfterDestroy(state,level,pos);
    }

    static final class Storage extends BaseContainerBlockEntity {
        private static final int SLOTS=9;
        private NonNullList<ItemStack> items=NonNullList.withSize(SLOTS,ItemStack.EMPTY);

        Storage(BlockPos pos,BlockState state){super(LuggageChest.type,pos,state);}
        @Override public int getContainerSize(){return SLOTS;}
        @Override protected NonNullList<ItemStack> getItems(){return items;}
        @Override protected void setItems(NonNullList<ItemStack> items){this.items=items;}
        @Override protected Component getDefaultName(){return getBlockState().getBlock().getName();}
        @Override protected AbstractContainerMenu createMenu(int id,Inventory inventory){
            return new ChestMenu(MenuType.GENERIC_9x1,id,inventory,this,1);
        }
        @Override protected void saveAdditional(ValueOutput out){
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out,items);
        }
        @Override protected void loadAdditional(ValueInput in){
            super.loadAdditional(in);
            items=NonNullList.withSize(SLOTS,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in,items);
        }
    }
}
