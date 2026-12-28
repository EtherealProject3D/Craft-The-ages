package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;

final class Taverns {
    static final AttachmentType<Integer> MUSIC=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:tavern_music"));

    static int music(ServerPlayer player){
        var w=player.level();
        if(!Hours.open(Resident.Trade.TAVERN,w))return 0;
        var pos=player.blockPosition();
        var t=Town.find(w,pos);
        if(t==null)return 0;
        int gain=0;
        for(var l:t.plan.taverns){
            int x=Hours.u(t,l,pos),z=Hours.v(t,l,pos),h=pos.getY()-l.y();
            if(h<0||h>7||Math.abs(x)>l.span()+3||z< -5||z>l.depth()+2)continue;
            int outdoor=Math.max(Math.abs(x)-l.span(),Math.max(-z,z-l.depth()));
            double distance=Math.hypot(x+3,z-9);
            double level=Math.max(.20,1-distance*.045)*(h>4?.33:1);
            if(outdoor>0)level*=.38*(1-outdoor/6.0);
            gain=Math.max(gain,5*(int)Math.round(level*20));
        }
        return gain;
    }
    static void register(){
        Games.register();
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%10!=0)return;
            Games.heartbeat(server);
            for(var p:server.getPlayerList().getPlayers()){
                int gain=music(p);
                if(gain!=p.getAttachedOrElse(MUSIC,0))p.setAttached(MUSIC,gain);
            }
        });
    }
    private Taverns(){}
}
