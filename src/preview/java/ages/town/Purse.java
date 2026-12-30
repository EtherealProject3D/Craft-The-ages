package ages.town;

import ages.Ages;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

// Simulate a complete transaction in the 36 ordinary inventory slots. Never
// consume equipped or altered stacks, drop overflow, or leave partial change.
final class Purse {
    static final Item NICKEL=Ages.item("nickel_coin"),GOLD=Ages.item("gold_coin");
    static final String FULL="Make room for the goods and change.";
    private final ServerPlayer player;
    private final List<ItemStack> slots=new ArrayList<>();
    Purse(ServerPlayer p){
        player=p;
        for(var stack:p.getInventory().getNonEquipmentItems())slots.add(stack.copy());
    }
    int count(Item item){
        var standard=new ItemStack(item);
        return slots.stream().filter(s->ItemStack.isSameItemSameComponents(s,standard)).mapToInt(ItemStack::getCount).sum();
    }
    int balance(){return count(NICKEL)+10*count(GOLD);}
    boolean take(Item item,int quantity){
        var sample=new ItemStack(item);
        for(var stack:slots)if(ItemStack.isSameItemSameComponents(stack,sample)){
            int n=Math.min(quantity,stack.getCount());
            stack.shrink(n);
            quantity-=n;
            if(quantity==0)return true;
        }
        return quantity==0;
    }
    boolean give(Item item,int quantity){
        return give(new ItemStack(item),quantity);
    }
    boolean give(ItemStack sample,int quantity){
        if(quantity==0)return true;
        if(quantity<0||sample.isEmpty())return false;
        for(var stack:slots)if(ItemStack.isSameItemSameComponents(stack,sample)){
            int n=Math.min(quantity,stack.getMaxStackSize()-stack.getCount());
            stack.grow(n);
            quantity-=n;
            if(quantity==0)return true;
        }
        for(int i=0;i<slots.size();i++)if(slots.get(i).isEmpty()){
            int n=Math.min(quantity,sample.getMaxStackSize());
            slots.set(i,sample.copyWithCount(n));
            quantity-=n;
            if(quantity==0)return true;
        }
        return false;
    }
    String pay(int price){
        if(balance()<price)return "You need "+price+" nickel.";
        int gold=Math.min(count(GOLD),price/10);
        int remainder=price-gold*10;
        if(count(NICKEL)<remainder){gold++;remainder-=10;}
        take(GOLD,gold);
        if(remainder>=0)take(NICKEL,remainder);
        else if(!give(NICKEL,-remainder))return FULL;
        return null;
    }
    boolean earn(int amount){return give(GOLD,amount/10)&&give(NICKEL,amount%10);}
    void commit(){
        var inventory=player.getInventory();
        for(int i=0;i<slots.size();i++)if(!ItemStack.matches(slots.get(i),inventory.getItem(i)))inventory.setItem(i,slots.get(i));
        inventory.setChanged();
    }
}
