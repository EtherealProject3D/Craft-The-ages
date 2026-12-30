package ages.town;

import ages.Ages;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Paid orders live on the table, including across chunk unloads. One display is one serving. */
final class TableOrders {
    private TableOrders(){}
    private static final AttachmentType<String> OWNER=AttachmentRegistry.<String>builder()
        .persistent(com.mojang.serialization.Codec.STRING)
        .syncWith(ByteBufCodecs.STRING_UTF8,AttachmentSyncPredicate.all())
        .buildAndRegister(Identifier.parse("crafttheages:table_order"));
    private static List<Display.ItemDisplay> at(Level w,BlockPos table){
        return w.getEntitiesOfClass(Display.ItemDisplay.class,new AABB(table.above()).inflate(.01),
            d->occupies(d)&&d.blockPosition().equals(table.above()));
    }
    static boolean occupies(Display.ItemDisplay item){
        return item.isAlive()&&item.hasAttached(OWNER);
    }
    static boolean waiting(ServerPlayer p,BlockPos table){
        return at(p.level(),table).stream().anyMatch(d->p.getStringUUID().equals(d.getAttached(OWNER)));
    }
    static void register(){
        UseBlockCallback.EVENT.register((p,w,hand,hit)->{
            if(hand!=InteractionHand.MAIN_HAND||p.isSpectator()||p.isShiftKeyDown())return InteractionResult.PASS;
            var pos=hit.getBlockPos();
            if(pickup(p,pos,hit.getLocation())||pickup(p,pos.below(),hit.getLocation()))return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.AFTER.register((w,p,pos,state,entity)->{
            for(var d:at(w,pos)){
                net.minecraft.world.level.block.Block.popResource(w,pos,d.getItemStack().copy());
                d.discard();
            }
        });
    }
    static boolean pickup(Player p,BlockPos table,Vec3 hit){
        if(p.isSpectator()||!p.isWithinBlockInteractionRange(table,0))return false;
        var order=at(p.level(),table).stream().filter(d->p.getStringUUID().equals(d.getAttached(OWNER)))
            .min(Comparator.comparingDouble(d->d.position().distanceToSqr(hit))).orElse(null);
        if(order==null)return false;
        if(p instanceof ServerPlayer user){
            var purse=new Purse(user);
            if(!purse.give(order.getItemStack(),1))Law.tell(user,Purse.FULL);
            else{
                order.discard();
                purse.commit();
            }
        }
        return true;
    }
    // The checkers reach 15/16 of a full block. Keep entity anchors in the cell
    // above the board for reliable pickup, lowering the visible models only.
    static Vector3f offset(ServerLevel w,BlockPos table){
        return ages.Decor.id(w.getBlockState(table)).equals("games_table")?new Vector3f(0,-1/16f,0):null;
    }
    static boolean place(ServerPlayer p,BlockPos table,BlockPos chair,List<Market.Good> dishes,List<Display.ItemDisplay> staged){
        var w=p.level();
        var toward=Vec3.atLowerCornerOf(chair.subtract(table)).normalize();
        var edge=Vec3.atBottomCenterOf(table).add(toward.scale(.28));
        for(int i=0;i<dishes.size();i++){
            var dish=dishes.get(i);
            boolean drink=dish.item() instanceof Tankards.Drink;
            var item=drink?dish.item():Ages.item("plated_"+dish.key());
            var d=new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY,w);
            d.setAttached(OWNER,p.getStringUUID());
            d.setItemStack(Tankards.serving(item));
            d.setItemTransform(ItemDisplayContext.NONE);
            d.setTransformation(new com.mojang.math.Transformation(offset(w,table),null,new Vector3f(drink?.65f:.45f),null));
            double shift=dishes.size()==1?0:i==0?-.19:.19;
            double height=drink?((Tankards.Drink)item).glass()?1.165:1.145:1.006;
            d.snapTo(edge.add(toward.z*shift,height,-toward.x*shift));
            if(!w.addFreshEntity(d))return false;
            staged.add(d);
        }
        return true;
    }
}
