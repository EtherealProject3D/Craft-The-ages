package ages.mixin;

import ages.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.*;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class HeatMixin {
    @ModifyExpressionValue(method="serverTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/crafting/AbstractCookingRecipe;assemble(Lnet/minecraft/world/item/crafting/SingleRecipeInput;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack filter(ItemStack out,ServerLevel level,BlockPos pos,BlockState state,AbstractFurnaceBlockEntity furnace){
        if(state.is(Blocks.FURNACE)&&!out.has(DataComponents.FOOD))return ItemStack.EMPTY;
        if(state.is(Blocks.BLAST_FURNACE)&&!out.is(Items.IRON_INGOT))return ItemStack.EMPTY;
        return out;
    }
    @Inject(method="getBurnDuration",at=@At("HEAD"),cancellable=true)
    private void fuel(ServerLevel level,ItemStack stack,CallbackInfoReturnable<Integer> cir){
        if((Object)this instanceof BlastFurnaceBlockEntity&&!stack.is(Items.COAL)&&!stack.is(Items.COAL_BLOCK))cir.setReturnValue(0);
    }
}

@Mixin(ItemStack.class)
abstract class BreakMixin {
    @Inject(method="applyDamage",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void salvage(int damage,ServerPlayer player,Consumer<ItemStack> callback,CallbackInfo ci){
        ItemStack stack=(ItemStack)(Object)this;
        if(player!=null&&Metals.refined(stack))Binding.recover(player,stack);
    }
}

@Mixin(RepairItemRecipe.class)
abstract class FieldRepairMixin {
    @Inject(method="canCombine",at=@At("HEAD"),cancellable=true)
    private static void deny(ItemStack a,ItemStack b,CallbackInfoReturnable<Boolean> cir){
        if(Metals.managed(a)||Metals.managed(b))cir.setReturnValue(false);
    }
}

@Mixin(GrindstoneMenu.class)
abstract class GrindMixin {
    @Inject(method="computeResult",at=@At("HEAD"),cancellable=true)
    private void grind(ItemStack a,ItemStack b,CallbackInfoReturnable<ItemStack> cir){
        if(!a.isEmpty()&&!b.isEmpty()&&(Metals.managed(a)||Metals.managed(b)||Binding.bound(a)||Binding.bound(b))){
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack input=a.isEmpty()?b:a;
        if(!Binding.bound(input))return;
        var old=input.getOrDefault(DataComponents.STORED_ENCHANTMENTS,ItemEnchantments.EMPTY);
        var keep=new ItemEnchantments.Mutable(old);
        keep.removeIf(e->!e.is(EnchantmentTags.CURSE));
        var curses=keep.toImmutable();
        if(curses.isEmpty())cir.setReturnValue(new ItemStack(Items.BOOK));
        else if(curses.equals(old))cir.setReturnValue(ItemStack.EMPTY);
        else{
            var output=input.copy();
            output.set(DataComponents.STORED_ENCHANTMENTS,curses);
            cir.setReturnValue(output);
        }
    }
}

@Mixin(EnchantmentMenu.class)
abstract class TableMixin {
    @Inject(method="getEnchantmentList",at=@At("RETURN"),cancellable=true)
    private void noMending(RegistryAccess registry,ItemStack item,int slot,int power,CallbackInfoReturnable<List<EnchantmentInstance>> cir){
        if(Metals.refined(item)){
            var result=new ArrayList<>(cir.getReturnValue());
            result.removeIf(e->e.enchantment().is(Enchantments.MENDING));
            cir.setReturnValue(result);
        }
    }
}
