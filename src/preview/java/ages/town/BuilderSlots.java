package ages.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The active nine are always the real hotbar. Only the other five groups live here. */
record BuilderSlots(int group,List<ItemStack> spare,int revision) {
    static final int N=Inventory.SELECTION_SIZE, GROUPS=6, TOTAL=N*GROUPS;
    private static final int STORED=TOTAL-N;
    static final BuilderSlots EMPTY=new BuilderSlots(0,Collections.nCopies(STORED,ItemStack.EMPTY),0);
    private static final Codec<BuilderSlots> SAVE=RecordCodecBuilder.create(b->b.group(
        Codec.intRange(0,GROUPS-1).fieldOf("group").forGetter(BuilderSlots::group),
        ItemStack.OPTIONAL_CODEC.listOf(STORED,STORED).fieldOf("spare").forGetter(BuilderSlots::spare)
    ).apply(b,(group,spare)->new BuilderSlots(group,spare,0)));
    private static final StreamCodec<RegistryFriendlyByteBuf,BuilderSlots> SYNC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,BuilderSlots::group,ItemStack.OPTIONAL_LIST_STREAM_CODEC,BuilderSlots::spare,
        ByteBufCodecs.VAR_INT,BuilderSlots::revision,BuilderSlots::new);
    static final AttachmentType<BuilderSlots> SAVED=AttachmentRegistry.<BuilderSlots>builder()
        .persistent(SAVE).copyOnDeath().syncWith(SYNC,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:builder_slots"));

    static final AttachmentType<Integer> PLOT=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:workshop_plot"));

    static void updatePlot(Player player,Town town){
        if(player.isCreative()&&town!=null&&town.plan.innWorkshop()){
            int inn=ages.TavernPlot.ALL.size()+town.plan.innIndex();
            if(inn!=player.getAttachedOrElse(PLOT,-1))player.setAttached(PLOT,inn);
            return;
        }
        // Workshop seeds are one-based indices shared by the F7 list and entrance plaques.
        if(!player.isCreative()||town==null||!town.plan.tavernWorkshop()||town.plan.seed<1||town.plan.seed>ages.TavernPlot.ALL.size()){
            if(player.hasAttached(PLOT))player.removeAttached(PLOT);
            return;
        }
        int index=(int)town.plan.seed-1;
        if(index!=player.getAttachedOrElse(PLOT,-1))player.setAttached(PLOT,index);
    }

    record Switch(int group) implements CustomPacketPayload {
        static final Type<Switch> TYPE=new Type<>(Identifier.parse("crafttheages:builder_group"));
        @Override public Type<Switch> type(){return TYPE;}
    }

    static void register(){
        PayloadTypeRegistry.serverboundPlay().register(Switch.TYPE,ByteBufCodecs.VAR_INT.map(Switch::new,Switch::group));
        ServerPlayNetworking.registerGlobalReceiver(Switch.TYPE,(msg,context)->{
            var player=context.player();
            int target=msg.group();
            if(!player.isCreative()||target<0||target>=GROUPS)return;
            var bar=player.getAttachedOrElse(SAVED,EMPTY);
            if(bar.group==target)return;
            player.setAttached(SAVED,bar.exchange(player,target));
            // Both ends have just performed the same exchange. Avoid late, redundant
            // slot packets overwriting a subsequent scroll or Creative edit on a LAN.
            for(int i=0;i<N;i++){
                player.inventoryMenu.setRemoteSlot(net.minecraft.world.inventory.InventoryMenu.USE_ROW_SLOT_START+i,
                    player.getInventory().getItem(i));
            }
            player.inventoryMenu.broadcastChanges();
        });
    }

    ItemStack stack(Player player,int index){
        if(index/N==group)return player.getInventory().getItem(index%N);
        return spare.get(index<group*N?index:index-N);
    }

    BuilderSlots exchange(Player player,int target){
        var inventory=player.getInventory();
        // Read all outgoing slots before replacing them. Never mutate an attached list.
        var next=new ArrayList<ItemStack>(STORED);
        for(int i=0;i<TOTAL;i++)if(i/N!=target)next.add(stack(player,i));
        for(int i=0;i<N;i++)inventory.setItem(i,stack(player,target*N+i).copy());
        inventory.setChanged();
        return new BuilderSlots(target,List.copyOf(next),revision+1);
    }
}
