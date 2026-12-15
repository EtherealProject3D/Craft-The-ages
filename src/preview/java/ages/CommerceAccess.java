package ages;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

// Keep preview items and trade rules out of the survival-only build.
public final class CommerceAccess {
    public static void register(){
        for(String id:new String[]{"nickel_coin","gold_coin","flour"})Ages.add(id,p->p);
    }
    public static Item item(String id){return Metals.lookup(id);}
    public static boolean discovered(ServerPlayer player,int page){
        return page<0||(player.getAttachedOrElse(Journal.pages,0)&(1<<page))!=0;
    }
}
