package ages;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;

public final class Binding {
    record Plan(ItemStack stack,int cost,String message){}
    static Plan fail(String reason){return new Plan(ItemStack.EMPTY,0,reason);}
    static int shelves(Level level,BlockPos pos){
        return (int)EnchantingTableBlock.BOOKSHELF_OFFSETS.stream()
            .filter(offset->EnchantingTableBlock.isValidBookShelf(level,pos,offset)).limit(15).count();
    }
    static int required(int level){return switch(level){case 1->0;case 2->3;case 3->6;case 4->10;default->15;};}
    public static boolean bound(ItemStack stack){return Metals.BOOKS.containsValue(stack.getItem());}
    public static ItemStack book(ItemStack gear){
        if(!gear.isEnchanted())return ItemStack.EMPTY;
        var result=new ItemStack(Metals.BOOKS.get(gear.getItem()));
        result.set(DataComponents.STORED_ENCHANTMENTS,gear.getEnchantments());
        return result;
    }
    public static ItemStack scraps(ItemStack gear){
        return new ItemStack(Ages.item("tool_steel_scrap"),Metals.SCRAPS.get(gear.getItem()));
    }
    public static void recover(ServerPlayer p,ItemStack gear){
        // Drop at the player so returning material cannot overwrite the breaking equipment slot.
        p.spawnAtLocation(p.level(),scraps(gear));
        ItemStack inheritance=book(gear);
        if(!inheritance.isEmpty())p.spawnAtLocation(p.level(),inheritance);
    }
    static Plan combine(ItemStack base,ItemStack book,int shelves){
        if(base.isEmpty()||base.getCount()!=1||bound(base))return fail("Place a single target in slot 1");
        boolean restore=bound(book);
        if(restore){
            if(!book.is(Metals.BOOKS.getOrDefault(base.getItem(),Items.AIR))||base.isEnchanted())
                return fail("Needs its matching unenchanted tool steel item");
        }else if(!book.is(Items.ENCHANTED_BOOK))return fail("Put an enchanted book in slot 2");
        var incoming=book.getOrDefault(DataComponents.STORED_ENCHANTMENTS,ItemEnchantments.EMPTY);
        if(incoming.isEmpty())return fail("Empty book");
        boolean merging=base.is(Items.ENCHANTED_BOOK);
        var merged=new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(base));
        int highest=0;
        for(var key:incoming.keySet()){
            if(key.is(Enchantments.MENDING)&&Metals.refined(base))return fail("Tool steel cannot take Mending");
            if(!restore&&!merging&&!key.value().canEnchant(base))return fail("Book does not fit this item");
            for(var old:merged.keySet())if(!old.equals(key)&&!Enchantment.areCompatible(old,key))return fail("Conflicting enchantments");
            int current=merged.getLevel(key), next=incoming.getLevel(key);
            if(!restore)next=Math.min(key.value().getMaxLevel(),next==current?next+1:next);
            if(next>current){merged.upgrade(key,next);highest=Math.max(highest,next);}
        }
        if(highest==0)return fail("No improvement");
        if(shelves<required(highest))return fail("Needs "+required(highest)+" bookshelves");
        ItemStack result=base.copy();
        result.set(merging?DataComponents.STORED_ENCHANTMENTS:DataComponents.ENCHANTMENTS,merged.toImmutable());
        int cost=restore?1:highest;
        return new Plan(result,cost,cost+" XP levels and "+cost+" lapis");
    }
    static String apply(ServerPlayer p,BlockPos pos){
        var inv=p.getInventory();
        var source=inv.getItem(1);
        var plan=combine(inv.getItem(0),source,shelves(p.level(),pos));
        if(plan.stack.isEmpty())return plan.message;
        if(!p.isCreative()){
            if(p.experienceLevel<plan.cost||Workshop.available(p,Items.LAPIS_LAZULI)<plan.cost)return "Insufficient XP or lapis";
            Workshop.spend(p,Items.LAPIS_LAZULI,plan.cost);
            p.giveExperienceLevels(-plan.cost);
        }
        if(bound(source))Journal.discover(p,21);
        source.shrink(1);
        inv.setItem(0,plan.stack);
        inv.setChanged();
        return "Enchantments transferred";
    }
}
