package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;

// The existing "trust" town grant and "guest" farm grant retain full building rights.
enum HomeAccess {
    NONE, ENTER, USE, BUILD;

    boolean permits(HomeAccess requested){return ordinal()>=requested.ordinal();}
    static HomeAccess request(ServerLevel w,BlockPos pos){
        var state=w.getBlockState(pos);
        var block=state.getBlock();
        if(block instanceof DoorBlock||block instanceof FenceGateBlock||block instanceof TrapDoorBlock)return ENTER;
        if(Seat.customSeat(state)||Seat.modChair(state)||block instanceof AbstractBedBlock
                ||ages.Decor.id(state).equals("games_table")||ages.Decor.id(state).equals("guest_ledger")
                ||ages.Decor.id(state).equals("luggage_chest")||state.getMenuProvider(w,pos)!=null)return USE;
        return BUILD;
    }
    static HomeAccess town(Ledger book,String owner,String id){
        if(owner.equals(id)||Council.trusted(book,owner,id))return BUILD;
        if(book.claims().containsKey("helper."+owner+"."+id))return USE;
        if(book.claims().containsKey("invite."+owner+"."+id))return ENTER;
        return NONE;
    }
    static HomeAccess farm(Ledger book,String id){
        if(id.equals(book.claims().get("owner"))||book.claims().containsKey("guest."+id))return BUILD;
        if(book.claims().containsKey("helper."+id))return USE;
        if(book.claims().containsKey("invite."+id))return ENTER;
        return NONE;
    }
    static boolean townGrant(String key,String owner){
        return key.startsWith("trust."+owner+".")||key.startsWith("invite."+owner+".")
            ||key.startsWith("helper."+owner+".")||key.startsWith("partner."+owner+".");
    }
    static boolean farmGrant(String key){
        return key.startsWith("guest.")||key.startsWith("invite.")||key.startsWith("helper.");
    }
    static void grant(Map<String,String> records,String owner,String id,String name,String level){
        String suffix=owner==null?"."+id:"."+owner+"."+id;
        if(!level.equals("partner")){
            records.remove((owner==null?"guest":"trust")+suffix);
            records.remove("invite"+suffix);
            records.remove("helper"+suffix);
        }
        records.put(level+suffix,name);
    }
}
