package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;

final class Commerce {
    static AttachmentType<Map<String,Ledger>> BOOKS;
    static AttachmentType<List<String>> NOTES;
    static void register(){
        BOOKS=AttachmentRegistry.<Map<String,Ledger>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,Ledger.CODEC))
            .buildAndRegister(Identifier.parse("crafttheages:town_books"));
        NOTES=AttachmentRegistry.<List<String>>builder().persistent(Codec.STRING.listOf()).copyOnDeath()
            .syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
            .buildAndRegister(Identifier.parse("crafttheages:town_notes"));
        PlayerBlockBreakEvents.BEFORE.register((level,user,pos,state,entity)->
            !(user instanceof ServerPlayer p)||p.isCreative()||!restricted(p,pos));
        UseBlockCallback.EVENT.register((user,level,hand,hit)->{
            if(!(user instanceof ServerPlayer p)||p.isSpectator())return InteractionResult.PASS;
            var pos=hit.getBlockPos();
            var state=level.getBlockState(pos);
            if(!p.isCreative()&&(restricted(p,pos)||p.getItemInHand(hand).getItem() instanceof BlockItem
                    &&restricted(p,pos.relative(hit.getDirection()))))return InteractionResult.FAIL;
            if(!(state.getBlock() instanceof SignBlock||state.getBlock() instanceof AbstractBedBlock))return InteractionResult.PASS;
            var town=Town.find(p.level(),pos);
            if(town==null)return InteractionResult.PASS;
            if(state.getBlock() instanceof AbstractBedBlock){
                var foot=state.getValue(AbstractBedBlock.PART)==BedPart.FOOT?pos:pos.relative(state.getValue(AbstractBedBlock.FACING).getOpposite());
                int room=town.rooms.indexOf(foot);
                if(room<0||p.isCreative())return InteractionResult.PASS;
                var ledger=Ledger.read(p.level(),town);
                if(p.getStringUUID().equals(ledger.claims().get("room."+room)))return InteractionResult.PASS;
                message(p,"Guest room. Rent this bed from the innkeeper first.");
                return InteractionResult.FAIL;
            }
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
            if(town.board(pos)){
                TradeMenu.open(p,town,null,pos,-1);
                return InteractionResult.SUCCESS;
            }
            for(int i=0;i<town.plots.size();i++)if(town.plots.get(i).sign().equals(pos)){
                TradeMenu.open(p,town,null,pos,i);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
    private static boolean restricted(ServerPlayer p,BlockPos pos){
        var level=p.level();
        var records=level.getAttachedOrElse(BOOKS,Map.of());
        if(records.isEmpty()||!level.hasChunkAt(pos)||level.getChunkAt(pos).getAllReferences().keySet().stream().noneMatch(MarketTown.class::isInstance))return false;
        var town=Town.find(level,pos);
        if(town==null)return false;
        var book=records.get(town.id);
        if(book==null)return false;
        for(int i=0;i<town.plots.size();i++)if(town.plots.get(i).inside(pos)){
            String owner=book.claims().get("plot."+i);
            if(owner!=null&&!owner.equals(p.getStringUUID())){
                message(p,"Private homestead of "+book.claims().get("name.plot."+i));
                return true;
            }
        }
        return false;
    }
    static void message(ServerPlayer p,String text){p.sendOverlayMessage(Component.literal(text));}
    static boolean visit(ServerPlayer p,Resident merchant){
        if(Law.held(p))return false;
        var town=Law.officer(merchant)?Law.home(p,merchant):Town.find(p.level(),merchant.blockPosition());
        if(town==null)return false;
        if(Law.officer(merchant)){
            TradeMenu.open(p,town,merchant,null,-1);
            return true;
        }
        if(!merchant.serving()||Market.offers(town,merchant.trade()).isEmpty()){
            record(p,town,Ledger.read(p.level(),town));
            if(!merchant.serving())message(p,"Visit during work hours. The notice board is always open.");
            return false;
        }
        TradeMenu.open(p,town,merchant,null,-1);
        return true;
    }
    static void record(ServerPlayer p,Town town,Ledger book){
        var before=p.getAttachedOrElse(NOTES,List.of());
        String header=town.location()+"\n";
        var text=new StringBuilder(header).append(town.plan.size).append("\nBoard ").append(town.x-4).append(", ").append(town.z+3)
            .append("\n10 nickel = 1 gold\n");
        String id=p.getStringUUID();
        text.append(book.standing(id)).append(" / ").append(book.deliveries(id)).append(" deliveries\n");
        if(book.job(id).equals("taken")){
            var job=Market.job(town,book.day());
            text.append("Day ").append(book.day()+1).append("  ").append(job.client().title)
                .append("\n").append(job.count()).append(" x ").append(job.good().title()).append(" for ").append(job.pay()).append(" n")
                .append("\n").append(town.coords(town.shops.get(job.client())));
        }
        for(int i=0;i<town.plots.size();i++)if(id.equals(book.claims().get("plot."+i))){
            var sign=town.plots.get(i).sign();
            text.append("\nHome ").append(sign.getX()).append(", ").append(sign.getZ());
        }
        for(int i=0;i<4;i++)if(id.equals(book.claims().get("stall."+i)))text.append("\nStall ").append(i+1);
        var entry=text.toString();
        if(before.contains(entry))return;
        var notes=new ArrayList<>(before);
        notes.removeIf(n->n.startsWith(header));
        notes.add(entry);
        if(notes.size()>48)notes.removeFirst();
        p.setAttached(NOTES,List.copyOf(notes));
        if(notes.size()>before.size())message(p,"Town recorded in your journal. Press J.");
    }
}
