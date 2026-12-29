package ages.town;

import ages.Decor;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;

/** Match the actual mount to the two chairs in the saved survey, including booths. */
record GameTable(BlockPos pos,Seat host,Seat other,Town town,Plan.Lot lot,int number){
    private static Seat chair(Town town,BlockPos pos){
        for(var seat:town.seats())if(seat.game()&&seat.pos().equals(pos))return seat;
        return null;
    }
    static GameTable at(ServerPlayer p,BlockPos clicked){
        var w=p.level();
        if(!Seat.mount(p.getVehicle())||!Hours.open(Resident.Trade.TAVERN,w)||Law.held(p))return null;
        var seat=p.getVehicle().blockPosition();
        var t=Town.find(w,seat);
        if(t==null)return null;
        for(var l:t.plan.taverns){
            int index=0;
            for(int v:t.plan.boards(l)){
                index++;
                int u=t.plan.board(l,v);
                var board=t.at(l,u,1,v);
                if(clicked!=null&&!board.equals(clicked))continue;
                var a=t.at(l,-2,1,v);
                var b=t.at(l,-4,1,u==-4?v-1:v);
                if(!seat.equals(a)&&!seat.equals(b))continue;
                var host=chair(t,seat);
                var other=chair(t,seat.equals(a)?b:a);
                if(host==null||other==null)continue;
                var table=new GameTable(board,host,other,t,l,index);
                if(table.intact(w)&&table.ready(w,p,host))return table;
            }
        }
        return null;
    }
    boolean intact(ServerLevel w){
        return w.hasChunkAt(pos)&&Decor.id(w.getBlockState(pos)).equals("games_table")
            &&Seat.intact(w,host.pos())&&Seat.intact(w,other.pos());
    }
    boolean inside(ServerLevel w,LivingEntity who){
        if(who==null||!who.isAlive()||who.level()!=w||who.isSpectator()||who.isSleeping())return false;
        var p=who.blockPosition();
        return p.getY()>=lot.y()&&p.getY()<lot.y()+4&&Math.abs(Hours.u(town,lot,p))<lot.span()
            &&Hours.v(town,lot,p)>0&&Hours.v(town,lot,p)<lot.depth();
    }
    boolean ready(ServerLevel w,LivingEntity who,Seat seat){
        return inside(w,who)&&(!(who instanceof ServerPlayer p)||!Law.held(p))
            &&Seat.mount(who.getVehicle())&&who.getVehicle().blockPosition().equals(seat.pos());
    }
    boolean occupied(ServerLevel w,LivingEntity except){
        return !w.getEntities(except,new AABB(other.pos()).deflate(.08),
            e->e.isVehicle()&&e.getFirstPassenger()!=except).isEmpty();
    }
    String name(){
        return Establishments.name(town.plan,lot,Resident.Trade.TAVERN)+" · Table "+number;
    }
    boolean blocks(BlockPos seat,UUID who,UUID hostId,LivingEntity target){
        return host.pos().equals(seat)&&!hostId.equals(who)
            ||other.pos().equals(seat)&&(target==null||!target.getUUID().equals(who));
    }
}
