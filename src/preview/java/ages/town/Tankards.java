package ages.town;

import ages.Ages;
import ages.BarCounter;
import ages.Vessel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.*;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** The counter's block state is the stock. A served drink carries one borrowed vessel. */
public final class Tankards {
    private Tankards(){}
    private static final String MUG="crafttheages_tavern_tankard";

    static ItemStack serving(Item item){
        var stack=new ItemStack(item);
        if(item instanceof Serving)CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putBoolean(MUG,true));
        return stack;
    }
    public static final class Drink extends Serving {
        public final Vessel vessel;
        public Drink(Item.Properties properties,Vessel vessel){super(properties,vessel.emptyId);this.vessel=vessel;}
    }
    public static final class Meal extends Serving {
        public Meal(Item.Properties properties){super(properties,"empty_plate");}
    }
    public abstract static class Serving extends Item {
        private final String emptyId;
        Serving(Item.Properties properties,String emptyId){super(properties);this.emptyId=emptyId;}
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user){
            int before=stack.getCount();
            var data=stack.get(DataComponents.CUSTOM_DATA);
            var rest=super.finishUsingItem(stack,level,user);
            if(!(user instanceof ServerPlayer p)||data==null||!data.copyTag().getBooleanOr(MUG,false))return rest;
            // A successful handoff in Creative consumes the borrowed mug too.
            // An ordinary creative sip away from the bar still grants no free item.
            if(p.hasInfiniteMaterials()){
                if(Dining.empty(p,emptyId)&&rest.getCount()==before)rest.shrink(1);
                return rest;
            }
            if(rest.getCount()>=before||Dining.empty(p,emptyId))return rest;
            var empty=new ItemStack(Ages.item(emptyId));
            if(rest.isEmpty())return empty;
            p.getInventory().placeItemBackInInventory(empty,Prediction.SERVER_ONLY);
            return rest;
        }
    }

    private record Shelf(BlockPos pos,int stock){}
    private static List<Shelf> shelves(ServerLevel w,Town t,Plan.Lot l,Vessel vessel){
        var layout=new BarLayout(w,t,l);
        var station=layout.station();
        if(station==null)station=Taproom.trayStation(t,l);
        int row=station==null?3:Hours.v(t,l,station);
        var shelves=new ArrayList<Shelf>();
        for(int u=1-l.span();u<l.span();u++)for(int v=1;v<l.depth();v++){
            var pos=t.at(l,u,1,v);
            if(!w.hasChunkAt(pos))continue;
            int stock=BarCounter.count(w.getBlockState(pos),vessel);
            if(stock>=0&&!InnService.bar(t,l,pos)&&!ages.Decor.id(w.getBlockState(pos.above())).equals("dice_tray")&&layout.approach(pos)!=null)shelves.add(new Shelf(pos,stock));
        }
        shelves.sort(Comparator.comparingInt((Shelf s)->Hours.u(t,l,s.pos)==2?0:1)
            .thenComparingInt(s->Math.abs(Hours.v(t,l,s.pos)-row)));
        return shelves;
    }
    static BlockPos shelf(ServerLevel w,Town t,Plan.Lot l){
        return shelf(w,t,l,Vessel.TANKARD);
    }
    static BlockPos shelf(ServerLevel w,Town t,Plan.Lot l,Vessel vessel){
        for(var shelf:shelves(w,t,l,vessel))if(shelf.stock>0)return shelf.pos;
        if(Dining.returnPolished(w,t,l,vessel))
            for(var shelf:shelves(w,t,l,vessel))if(shelf.stock>0)return shelf.pos;
        return null;
    }
    static BlockPos returnShelf(ServerLevel w,Town t,Plan.Lot l,Vessel vessel){
        for(var shelf:shelves(w,t,l,vessel))if(shelf.stock<vessel.capacity)return shelf.pos;
        return null;
    }
    static boolean take(ServerLevel w,Town t,Plan.Lot l,int n){
        return take(w,t,l,n,Vessel.TANKARD);
    }
    static boolean take(ServerLevel w,Town t,Plan.Lot l,int n,Vessel vessel){
        if(n<=0)return n==0;
        var shelves=shelves(w,t,l,vessel);
        if(shelves.stream().mapToInt(Shelf::stock).sum()<n){
            if(!Dining.returnPolished(w,t,l,vessel))return false;
            shelves=shelves(w,t,l,vessel);
            if(shelves.stream().mapToInt(Shelf::stock).sum()<n)return false;
        }
        int remaining=n;
        for(var shelf:shelves){
            int count=Math.min(remaining,shelf.stock);
            if(count==0)continue;
            if(!BarCounter.change(w,shelf.pos,-count,vessel)){
                // Every earlier shelf was emptied. Restore its exact count, even if a
                // neighbor update removed a later counter after the stock check.
                int displaced=0;
                for(var prior:shelves){
                    if(prior==shelf)break;
                    if(prior.stock>0&&!BarCounter.change(w,prior.pos,prior.stock,vessel))displaced+=prior.stock;
                }
                put(w,t,l,displaced,vessel);
                return false;
            }
            remaining-=count;
            if(remaining==0)return true;
        }
        return false;
    }
    static void put(ServerLevel w,Town t,Plan.Lot l,int n){
        put(w,t,l,n,Vessel.TANKARD);
    }
    static void put(ServerLevel w,Town t,Plan.Lot l,int n,Vessel vessel){
        if(n<=0)return;
        for(var shelf:shelves(w,t,l,vessel)){
            int count=Math.min(n,vessel.capacity-shelf.stock);
            if(count>0&&BarCounter.change(w,shelf.pos,count,vessel))n-=count;
            if(n==0)return;
        }
        var at=t.at(l,3,1,3);
        var empty=new ItemStack(Ages.item(vessel.emptyId));
        while(n>0){
            int count=Math.min(n,empty.getMaxStackSize());
            var drop=new ItemEntity(w,at.getX()+.5,at.getY()+.3,at.getZ()+.5,empty.copyWithCount(count));
            drop.setDefaultPickUpDelay();
            w.addFreshEntity(drop);
            n-=count;
        }
    }
}
