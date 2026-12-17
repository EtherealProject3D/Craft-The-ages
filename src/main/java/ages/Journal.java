package ages;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.item.*;

final class Journal {
    static final String[] ENTRIES={"sticks","stone","tools","flint","fire","charcoal","food","bed","tent","copper","clay","smelt","tin","bronze","iron","stonework","nickel","dust","steel","refined","recycle","inherit","diamond","netherite"};
    static AttachmentType<Integer> pages;
    static void register() {
        pages=AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath()
            .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly()).buildAndRegister(Ages.id("journal"));
    }
    static void discover(ServerPlayer player,int index) {
        int old=player.getAttachedOrElse(pages,0);
        int updated=old|1<<index;
        if(old==updated) return;
        player.setAttached(pages,updated);
        if(player.connection==null) return; // Server-side simulated players have no HUD.
        player.sendOverlayMessage(Component.translatable("message.crafttheages.discovery"));
        var adv=player.level().getServer().getAdvancements().get(Ages.id(ENTRIES[index]));
        if(adv!=null) player.getAdvancements().award(adv,"discover");
    }
    static void produced(ServerPlayer p,ItemStack output){
        switch(Metals.path(output.getItem())){
            case "copper_ingot" -> discover(p,11);
            case "bronze_ingot" -> discover(p,13);
            case "iron_ingot" -> discover(p,14);
            case "mild_steel_ingot" -> discover(p,18);
            case "tool_steel_ingot" -> discover(p,19);
        }
    }

    static void observe(ServerPlayer p) {
        int known=p.getAttachedOrElse(pages,0);
        if(known==(1<<ENTRIES.length)-1) return;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            ItemStack s=inv.getItem(i);
            if(s.isEmpty()) continue;
            if(s.is(Items.STICK)) discover(p,0);
            else if(s.is(Ages.item("loose_stone"))) discover(p,1);
            else if(Camping.flint(s)||s.is(Items.STONE_AXE)||s.is(Items.STONE_PICKAXE)||s.is(Items.STONE_HOE)||s.is(Items.STONE_SHOVEL)
                ||s.is(Ages.item("stone_hatchet"))||s.is(Ages.item("stone_pickaxe"))||s.is(Ages.item("stone_shovel"))
                ||s.is(Ages.item("stone_hoe"))||s.is(Ages.item("stone_club"))) discover(p,2);
            else if(s.is(Items.FLINT)) discover(p,3);
            else if(s.is(Items.CHARCOAL)) discover(p,5);
            else if(s.is(Ages.item("flint_knife"))||s.is(Ages.item("wool_blanket"))) discover(p,6);
            else if(s.is(Items.STRAW_BED)) discover(p,7);
            else if(s.is(Ages.item("cow_hide"))||s.is(Ages.item("hide_tent"))) discover(p,8);
            else if(s.is(Items.RAW_COPPER)) discover(p,9);
            else if(s.is(Ages.item("unfired_clay_furnace"))||s.is(Ages.item("clay_furnace"))) discover(p,10);
            else if(s.is(Ages.item("raw_tin")))discover(p,12);
            else if(s.is(Items.COBBLESTONE))discover(p,15);
            else if(s.is(Ages.item("raw_nickel")))discover(p,16);
            else if(s.is(Ages.item("coal_dust")))discover(p,17);
            else if(s.is(Items.DIAMOND))discover(p,22);
            else if(s.is(Items.NETHERITE_INGOT))discover(p,23);
        }
    }
}
