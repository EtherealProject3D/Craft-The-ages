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
import net.minecraft.world.level.block.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BedPart;

public final class Commerce {
    static AttachmentType<Map<String,Ledger>> BOOKS;
    static AttachmentType<List<String>> NOTES;
    static void register(){
        Hours.register();
        ages.Camping.protectedSite=Commerce::denied;
        BOOKS=AttachmentRegistry.<Map<String,Ledger>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,Ledger.CODEC))
            .buildAndRegister(Identifier.parse("crafttheages:town_books"));
        NOTES=AttachmentRegistry.<List<String>>builder().persistent(Codec.STRING.listOf()).copyOnDeath()
            .syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
            .buildAndRegister(Identifier.parse("crafttheages:town_notes"));
        PlayerBlockBreakEvents.BEFORE.register((level,user,pos,state,entity)->
            !(user instanceof ServerPlayer p)||!restricted(p,pos,true));
        UseBlockCallback.EVENT.register((user,level,hand,hit)->{
            if(user.isSpectator())return InteractionResult.PASS;
            var pos=hit.getBlockPos();
            var state=level.getBlockState(pos);
            boolean stair=state.is(Blocks.SPRUCE_STAIRS);
            boolean sit=(Seat.customSeat(state)||Seat.modChair(state)||stair&&user.getItemInHand(hand).isEmpty())&&!user.isShiftKeyDown();
            // A mount repositions the player. Claim the main-hand action on the
            // client too, so a second use packet can't race the position ack.
            if(!(user instanceof ServerPlayer p))
                return sit&&hand==InteractionHand.MAIN_HAND?InteractionResult.SUCCESS:InteractionResult.PASS;
            var town=nearby(p,pos);
            if(!user.isShiftKeyDown()&&stair)sit=true;
            if(sit&&!Seat.customSeat(state)&&!(Seat.modChair(state)&&GameTable.besideBoard(p.level(),pos))
                    &&(town==null||town.restSeats(p.level()).stream().noneMatch(s->s.pos().equals(pos))))
                sit=false;
            if(sit){
                if(hand!=InteractionHand.MAIN_HAND||p.isPassenger()||Law.held(p))return InteractionResult.FAIL;
                if(town!=null&&Hours.locked(p,town,pos,state)||restricted(p,pos,false))return InteractionResult.FAIL;
                if(!Seat.sit(p.level(),pos,p,false))message(p,BarService.dirty(p.level(),pos)
                    ?"Please wait for this place to be cleared.":"This seat is occupied or blocked.");
                return InteractionResult.SUCCESS;
            }
            String piece=ages.Decor.id(state);
            if(piece.equals("games_table")||piece.equals("guest_ledger")||piece.equals("dice_tray")){
                if(!mayUseFurniture(p,pos))return InteractionResult.FAIL;
                if(hand==InteractionHand.MAIN_HAND){
                    if(piece.equals("guest_ledger"))GuestLedger.open(p,pos);
                    else Games.open(p,pos);
                }
                return InteractionResult.SUCCESS;
            }
            if(town==null)return Farm.restricted(p,pos,false)?InteractionResult.FAIL:InteractionResult.PASS;
            if(Hours.locked(p,town,pos,state))return InteractionResult.FAIL;
            int stall=town.stallAt(pos);
            if(stall>=0&&(Signboard.isSign(state)||state.is(Blocks.BARREL))){
                if(town.plan.layout>=15&&!Hours.stalls(p.level())){
                    message(p,"Market stalls open 07:00 - 18:00");
                    return InteractionResult.FAIL;
                }
                if(hand==InteractionHand.MAIN_HAND)TradeMenu.open(p,town,null,pos,-2-stall);
                return InteractionResult.SUCCESS;
            }
            if(state.getBlock() instanceof DoorBlock||Signboard.isSign(state)){
                int room=town.room(pos);
                if(room>=0){
                    if(!InnWorkshop.canEdit(p,town)&&!rented(p,town,room)){
                        String name=town.plan.innWorkshop()?"Room "+(room+1):(room%2==0?"Blue":"Green")+" room";
                        message(p,name+" locked. Rent at the inn for 6 nickel.");
                        return InteractionResult.FAIL;
                    }
                    if(Signboard.isSign(state))return InteractionResult.FAIL;
                    return InteractionResult.PASS;
                }
            }
            if(state.getBlock() instanceof AbstractBedBlock){
                if(restricted(p,pos,false))return InteractionResult.FAIL;
                var foot=state.getValue(AbstractBedBlock.PART)==BedPart.FOOT?pos:pos.relative(state.getValue(AbstractBedBlock.FACING).getOpposite());
                int room=town.rooms.indexOf(foot);
                if(room<0)return InteractionResult.PASS;
                var ledger=Ledger.read(p.level(),town);
                if(p.getStringUUID().equals(ledger.claims().get("room."+room)))return InteractionResult.PASS;
                message(p,"Guest room. Rent this bed from the innkeeper first.");
                return InteractionResult.FAIL;
            }
            if(town.board(pos)||town.board(pos.north())){
                if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.FAIL;
                TradeMenu.open(p,town,null,pos,-1);
                return InteractionResult.SUCCESS;
            }
            if(Signboard.isSign(state))for(int i=0;i<town.plots.size();i++)if(town.plots.get(i).sign().equals(pos)){
                TradeMenu.open(p,town,null,pos,i);
                return InteractionResult.SUCCESS;
            }
            var stack=p.getItemInHand(hand);
            boolean tool=stack.is(ItemTags.HOES)||stack.is(ItemTags.AXES)||stack.is(ItemTags.SHOVELS)
                ||stack.is(Items.SHEARS)||stack.is(Items.FLINT_AND_STEEL)||stack.is(Items.BONE_MEAL);
            if(tool&&!(state.getBlock() instanceof DoorBlock)&&!(state.getBlock() instanceof FenceGateBlock)
                    &&!(state.getBlock() instanceof TrapDoorBlock)&&denied(p,pos))return InteractionResult.FAIL;
            return restricted(p,pos,false)?InteractionResult.FAIL:InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            if(w.getGameTime()%10!=0)return;
            for(var p:w.players())if(!p.isSpectator()&&p.isAlive())secureRooms(p);
        });
    }
    private static Town nearby(ServerPlayer p,BlockPos pos){
        return Town.find(p.level(),pos);
    }
    static boolean mayUseFurniture(ServerPlayer p,BlockPos pos){
        if(p.isSpectator()||Law.held(p)||!p.level().hasChunkAt(pos))return false;
        var town=nearby(p,pos);
        return (town==null||!Hours.locked(p,town,pos,p.level().getBlockState(pos)))&&!restricted(p,pos,false);
    }
    private static boolean rented(ServerPlayer p,Town town,int room){
        return p.getStringUUID().equals(Ledger.read(p.level(),town).claims().get("room."+room));
    }
    private static void secureRooms(ServerPlayer p){
        var pos=p.blockPosition();
        var town=nearby(p,pos);
        Hours.tick(p,town);
        if(town==null)return;
        if(Law.eligible(p)&&!Law.held(p)){
            for(int i=0;i<town.plots.size();i++){
                var lot=town.plots.get(i);
                if(!lot.column(pos)||!lot.inside(pos))continue;
                var book=Ledger.read(p.level(),town);
                var owner=book.claims().get("plot."+i);
                if(owner!=null&&HomeAccess.town(book,owner,p.getStringUUID())==HomeAccess.NONE){
                    if(p.isSleeping())p.stopSleepInBed(true,true);
                    p.closeContainer();
                    Households.warning(p,town,false);
                    Law.move(p.level(),p,lot.gate(),false);
                    message(p,"Private homestead. Ask the owner for an invitation.");
                    return;
                }
                break;
            }
        }
        if(town.doors.isEmpty()||InnWorkshop.canEdit(p,town))return;
        var w=p.level();
        for(int i=0;i<town.doors.size();i++){
            var l=town.roomLots.get(i);
            var door=town.doors.get(i);
            if(!pos.closerThan(door,9)&&!town.plan.innWorkshop())continue;
            var state=w.getBlockState(door);
            boolean tenant=rented(p,town,i);
            if(state.getBlock() instanceof DoorBlock d&&state.getValue(DoorBlock.OPEN)){
                int index=i;
                boolean nearbyTenant=w.players().stream().anyMatch(user->user.blockPosition().closerThan(door,3)
                    &&rented(user,town,index));
                if(!nearbyTenant)d.setOpen(null,w,state,door,false);
            }
            int side=town.plan.innWorkshop()?town.workshopRoom(i).side():l.style()%2==0?1:-1;
            int u=((pos.getX()-door.getX())*l.dz()-(pos.getZ()-door.getZ())*l.dx())*side;
            int v=(pos.getX()-door.getX())*l.dx()+(pos.getZ()-door.getZ())*l.dz();
            int end=i%2==0?l.depth()/2+1-3:l.depth()-(l.depth()/2+2);
            boolean inside=town.plan.innWorkshop()?town.inWorkshopRoom(i,pos)
                :u>0&&u<l.span()-1&&v>=0&&v<end&&pos.getY()>=door.getY()&&pos.getY()<door.getY()+3;
            if(!tenant&&inside){
                var hall=door.offset(-side*l.dz(),0,side*l.dx());
                if(p.isSleeping())p.stopSleepInBed(true,true);
                p.teleportTo(hall.getX()+0.5,hall.getY(),hall.getZ()+0.5);
                message(p,"Private guest room. Rent from the innkeeper.");
                return;
            }
        }
    }
    public static boolean blastProtected(ServerLevel level,BlockPos pos){
        var town=Town.find(level,pos);
        return Farm.here(level,pos)!=null||town!=null&&(town.protectedBlock(pos)||!town.tunnel(level,pos));
    }
    public static boolean denied(ServerPlayer p,BlockPos pos){
        return restricted(p,pos,true);
    }
    private static boolean restricted(ServerPlayer p,BlockPos pos,boolean edit){
        if(Farm.restricted(p,pos,edit))return true;
        var town=nearby(p,pos);
        if(town==null)return false;
        if(edit&&(TavernWorkshop.canEdit(p,town)||InnWorkshop.canEdit(p,town)||town.tunnel(p.level(),pos)))return false;
        for(int i=0;i<town.plots.size();i++){
            var plot=town.plots.get(i);
            // Only the generated wall sign projects into the street. Reclaim
            // its supports without extending the building area onto the road.
            boolean sign=plot.sign().equals(pos)&&Signboard.isSign(p.level().getBlockState(pos));
            if(edit?!plot.column(pos)&&!sign:!plot.inside(pos))continue;
            var book=Ledger.read(p.level(),town);
            String owner=book.claims().get("plot."+i);
            if(owner==null){
                message(p,"Unclaimed homestead. Purchase at its sign first.");
                return true;
            }
            var access=HomeAccess.town(book,owner,p.getStringUUID());
            if(!access.permits(edit?HomeAccess.BUILD:HomeAccess.request(p.level(),pos))){
                if(access==HomeAccess.NONE)Households.warning(p,town,edit);
                message(p,"Private homestead of "+book.claims().get("name.plot."+i));
                return true;
            }
            return false;
        }
        if(edit){
            Households.warning(p,town,true);
            message(p,town.protectedBlock(pos)||town.room(pos)>=0?"Protected town property.":"Protected land · Build on your plot or tunnel 10 blocks below ground.");
        }
        return edit;
    }
    static void message(ServerPlayer p,String text){p.sendOverlayMessage(Component.literal(text));}
    static boolean visit(ServerPlayer p,Resident merchant){
        if(Law.held(p))return false;
        var town=Law.officer(merchant)?Law.home(p,merchant):Town.find(p.level(),merchant.blockPosition());
        if(town==null)return false;
        Exile.meet(merchant,p);
        if(Law.officer(merchant)){
            TradeMenu.open(p,town,merchant,null,-1);
            return true;
        }
        if(Law.local(p,town)!=null){
            Law.tell(p,"The guild refuses service while you are wanted here. Use /ages court.");
            return true;
        }
        if(!merchant.serving()||Market.offers(town,merchant.trade()).isEmpty()){
            record(p,town,Ledger.read(p.level(),town));
            if(!merchant.serving()&&!Market.offers(town,merchant.trade()).isEmpty())
                message(p,town.plan.layout>=15?merchant.trade().title+" · "+Hours.label(merchant.trade())+" · Visit the counter.":"Visit during work hours. The notice board is always open.");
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
        if(notes.size()>before.size())message(p,"Town recorded in your journal. J for notes, /ages for council.");
    }
}
