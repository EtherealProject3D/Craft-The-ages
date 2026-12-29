package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.AABB;

final class Taverns {
    static final AttachmentType<Integer> MUSIC=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:tavern_music"));

    static final AttachmentType<Integer> STYLE=AttachmentRegistry.<Integer>builder()
        .syncWith(ByteBufCodecs.VAR_INT,AttachmentSyncPredicate.targetOnly())
        .buildAndRegister(Identifier.parse("crafttheages:tavern_style"));
    private record Room(int gain,int style){}
    private static final Room QUIET=new Room(0,-1);
    static int music(ServerPlayer player){return room(player).gain();}
    private static Room room(ServerPlayer player){
        var w=player.level();
        if(!Hours.open(Resident.Trade.TAVERN,w))return QUIET;
        var pos=player.blockPosition();
        var t=Town.find(w,pos);
        if(t==null)return QUIET;
        Room closest=QUIET;
        for(var l:t.plan.taverns){
            int x=Hours.u(t,l,pos),z=Hours.v(t,l,pos),h=pos.getY()-l.y();
            if(h<0||h>7||Math.abs(x)>l.span()+3||z< -5||z>l.depth()+2)continue;
            int outdoor=Math.max(Math.abs(x)-l.span(),Math.max(-z,z-l.depth()));
            double distance=Math.hypot(x,z-l.depth()*.5);
            double level=Math.max(.20,1-distance*.045)*(h>4?.33:1);
            if(outdoor>0)level*=.38*(1-outdoor/6.0);
            int gain=5*(int)Math.round(level*20);
            if(gain>closest.gain())closest=new Room(gain,t.plan.pub(l));
        }
        return closest;
    }
    // Small positional foley events. The local playlist stays separate from
    // ambient sounds, and each room emits once even with multiple listeners.
    private static void ambience(ServerPlayer player,Set<BlockPos> heard){
        var w=player.level();
        var here=player.blockPosition();
        var town=Town.find(w,here);
        if(town==null)return;
        for(var l:town.plan.taverns){
            if(Math.abs(Hours.u(town,l,here))>l.span()+2
                ||Hours.v(town,l,here)<-3||Hours.v(town,l,here)>l.depth()+2)continue;
            var center=town.at(l,0,1,l.depth()/2);
            if(!heard.add(center))continue;
            var actors=w.getEntitiesOfClass(Resident.class,new AABB(center).inflate(8,3,8),r->{
                var p=r.blockPosition();
                return !r.isSleeping()&&p.getY()>=l.y()&&p.getY()<=l.y()+3
                    &&Math.abs(Hours.u(town,l,p))<l.span()&&Hours.v(town,l,p)>0&&Hours.v(town,l,p)<l.depth();
            });
            var random=w.getRandom();
            var hearth=town.at(l,0,1,l.depth()-1);
            if(w.hasChunkAt(hearth)&&ages.Decor.id(w.getBlockState(hearth)).equals("hearth")&&random.nextBoolean())
                TavernAmbience.emit(w,hearth,SoundEvents.CAMPFIRE_CRACKLE,.24f,1f);
            if(actors.size()<2||random.nextInt(9)>=actors.size())continue;
            var who=actors.get(random.nextInt(actors.size()));
            SoundEvent effect=switch(random.nextInt(8)){
                case 0,1 -> SoundEvents.GLASS_HIT;
                case 2 -> SoundEvents.BOTTLE_EMPTY;
                case 3 -> SoundEvents.WOOD_STEP;
                case 4 -> SoundEvents.WOODEN_BUTTON_CLICK_OFF;
                default -> SoundEvents.VILLAGER_AMBIENT;
            };
            float volume=.07f+Math.min(8,actors.size())*.022f;
            TavernAmbience.emit(w,who.blockPosition(),effect,volume,.85f+.35f*random.nextFloat());
        }
    }
    static void register(){
        TavernAmbience.register();
        Games.register();
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTickCount()%10!=0)return;
            Games.heartbeat(server);
            Set<BlockPos> heard=server.getTickCount()%50==0?new HashSet<>():null;
            for(var p:server.getPlayerList().getPlayers()){
                Room room=room(p);
                int gain=room.gain();
                if(room.style()!=p.getAttachedOrElse(STYLE,-1))p.setAttached(STYLE,room.style());
                if(gain!=p.getAttachedOrElse(MUSIC,0))p.setAttached(MUSIC,gain);
                if(gain>0&&heard!=null)ambience(p,heard);
            }
        });
    }
    private Taverns(){}
}
