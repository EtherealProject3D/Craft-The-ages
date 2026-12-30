package ages.town;

import ages.Decor;
import com.mojang.authlib.GameProfile;
import java.util.OptionalInt;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LuggageTest {
    @GameTest public void luggageStorage(GameTestHelper h){
        var w=h.getLevel();
        var local=new BlockPos(3,2,3);
        var pos=h.absolutePos(local);
        var state=Decor.state("luggage_chest",Direction.NORTH);
        w.setBlockAndUpdate(pos,state);
        w.setBlockAndUpdate(pos.east(),state);
        // Older worlds have a chest block but no saved block entity.
        w.removeBlockEntity(pos);
        var player=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"Traveller"),
                ClientInformation.createDefault()){
            @Override public OptionalInt openMenu(MenuProvider provider){
                containerMenu=provider.createMenu(1,getInventory(),this);
                return OptionalInt.of(1);
            }
        };
        player.setPos(Vec3.atBottomCenterOf(pos.north()));
        h.useBlock(local,player);
        h.assertTrue(player.containerMenu instanceof ChestMenu menu && menu.getType()==MenuType.GENERIC_9x1
            && menu.stillValid(player) && menu.getContainer().getContainerSize()==9
            && menu.getContainer().isEmpty(),"Using a legacy chest should open nine empty slots");
        player.containerMenu.getSlot(8).set(new ItemStack(Items.EMERALD,37));
        h.assertTrue(w.getBlockEntity(pos.east()) instanceof Container other && other.isEmpty(),
            "Adjacent luggage chests must have separate inventories");

        var data=w.getBlockEntity(pos).saveWithFullMetadata(w.registryAccess());
        w.removeBlockEntity(pos);
        var restored=BlockEntity.loadStatic(pos,state,data,w.registryAccess());
        h.assertTrue(restored instanceof Container,"Saved chest must resolve through the block entity registry");
        w.setBlockEntity(restored);
        h.useBlock(local,player);
        h.assertTrue(player.containerMenu instanceof ChestMenu reopened && reopened.getContainer()==restored
            && reopened.getSlot(8).getItem().is(Items.EMERALD) && reopened.getSlot(8).getItem().getCount()==37,
            "Reopening a reloaded chest should preserve its last slot");

        h.assertTrue(w.destroyBlock(pos,true),"Chest should break");
        h.assertTrue(!player.containerMenu.stillValid(player),"A broken chest must invalidate its open menu");
        int dropped=w.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1)).stream()
            .map(ItemEntity::getItem).filter(stack->stack.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(dropped==37,"Expected exactly 37 emeralds after breaking the chest, got "+dropped);
        h.succeed();
    }
}
