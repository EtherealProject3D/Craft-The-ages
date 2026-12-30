package ages.town;

import ages.Decor;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Both seats are present on a board and absent on a standing dice tray. */
record GameTable(BlockPos pos,Seat host,Seat other,Town town,Plan.Lot lot,int number){
    private static Seat chair(Town town,BlockPos pos){
        for(var seat:town.seats())if(seat.game()&&seat.pos().equals(pos))return seat;
        return null;
    }
    static List<GameTable> tables(Town t,Plan.Lot l){
        var tables=new ArrayList<GameTable>();
        int index=0;
        for(int v:t.plan.boards(l)){
            index++;
            int u=t.plan.board(l,v);
            var a=chair(t,t.at(l,-2,1,v));
            var b=chair(t,t.at(l,-4,1,u==-4?v-1:v));
            if(a!=null&&b!=null)tables.add(new GameTable(t.at(l,u,1,v),a,b,t,l,index));
        }
        return tables;
    }
    static boolean trayAt(ServerLevel w,BlockPos pos){
        return pos!=null&&w.hasChunkAt(pos)&&Decor.id(w.getBlockState(pos)).equals("dice_tray");
    }
    static GameTable at(ServerPlayer p,BlockPos clicked){
        var w=p.level();
        if(w!=w.getServer().overworld()||Law.held(p))return null;
        if(trayAt(w,clicked)){
            var town=Town.find(w,clicked);
            var table=new GameTable(clicked,null,null,town,tavernAt(town,clicked),0);
            return table.open(w)&&table.ready(w,p,null)&&Commerce.mayUseFurniture(p,clicked)?table:null;
        }
        if(!Seat.mount(p.getVehicle()))return null;
        var seat=p.getVehicle().blockPosition();
        var t=Town.find(w,seat);
        if(t!=null)for(var l:t.plan.taverns)for(var board:tables(t,l)){
            if(clicked!=null&&!board.pos.equals(clicked))continue;
            if(!seat.equals(board.host.pos())&&!seat.equals(board.other.pos()))continue;
            var table=seat.equals(board.host.pos())?board:new GameTable(board.pos,board.other,board.host,t,l,board.number);
            return table.open(w)&&table.intact(w)&&table.ready(w,p,table.host)?table:null;
        }
        // Never reinterpret a tavern seat as a home seat after hours.
        if(inTavern(t,seat)||!furniture(w,seat))return null;
        for(var dir:Direction.Plane.HORIZONTAL){
            var board=seat.relative(dir);
            if(clicked!=null&&!clicked.equals(board)||!boardAt(w,board))continue;
            var far=board.relative(dir);
            if(!furniture(w,far)||inTavern(Town.find(w,board),board)||inTavern(Town.find(w,far),far))continue;
            var table=new GameTable(board,place(seat),place(far),null,null,0);
            if(table.ready(w,p,table.host)&&Commerce.mayUseFurniture(p,seat)&&Commerce.mayUseFurniture(p,board))return table;
        }
        return null;
    }
    private static Seat place(BlockPos pos){return new Seat(pos,pos,null,false,true);}
    static boolean inTavern(Town t,BlockPos pos){return tavernAt(t,pos)!=null;}
    private static Plan.Lot tavernAt(Town t,BlockPos pos){
        if(t!=null)for(var l:t.plan.taverns)
            if(pos.getY()>=l.y()&&pos.getY()<l.y()+4&&Math.abs(Hours.u(t,l,pos))<=l.span()
                    &&Hours.v(t,l,pos)>=0&&Hours.v(t,l,pos)<=l.depth())return l;
        return null;
    }
    private static boolean boardAt(ServerLevel w,BlockPos pos){
        return w.hasChunkAt(pos)&&Decor.id(w.getBlockState(pos)).equals("games_table");
    }
    private static boolean furniture(ServerLevel w,BlockPos pos){
        if(!Seat.intact(w,pos))return false;
        var state=w.getBlockState(pos);
        return Seat.customSeat(state)||Seat.modChair(state);
    }
    static boolean besideBoard(ServerLevel w,BlockPos seat){
        for(var d:Direction.Plane.HORIZONTAL)if(boardAt(w,seat.relative(d)))return true;
        return false;
    }
    boolean tavern(){return lot!=null;}
    boolean tray(){return host==null;}
    String kind(){return tray()?"tray":tavern()?"tavern":"local";}
    boolean open(ServerLevel w){return !tavern()||Hours.open(Resident.Trade.TAVERN,w);}
    boolean intact(ServerLevel w){
        if(tray())return trayAt(w,pos);
        return boardAt(w,pos)&&(tavern()?Seat.intact(w,host.pos())&&Seat.intact(w,other.pos())
            :furniture(w,host.pos())&&furniture(w,other.pos()));
    }
    boolean inside(ServerLevel w,LivingEntity who){
        if(who==null||!who.isAlive()||who.level()!=w||who.isSpectator()||who.isSleeping())return false;
        if(tray()&&!(who instanceof ServerPlayer))return false;
        var p=who.blockPosition();
        if(!tavern())return who instanceof ServerPlayer&&pos.closerThan(p,16);
        return p.getY()>=lot.y()&&p.getY()<lot.y()+4&&Math.abs(Hours.u(town,lot,p))<lot.span()
            &&Hours.v(town,lot,p)>0&&Hours.v(town,lot,p)<lot.depth();
    }
    boolean ready(ServerLevel w,LivingEntity who,Seat seat){
        if(!inside(w,who)||who instanceof ServerPlayer p&&Law.held(p))return false;
        if(!tray())return Seat.mount(who.getVehicle())&&who.getVehicle().blockPosition().equals(seat.pos());
        // The tray may sit on a counter or directly on the ground. Check adjacent
        // floor squares and a clear reach, including when commands bypass a click.
        var feet=who.blockPosition();
        if(who.isPassenger()||who.isSwimming()||who.isFallFlying()||Math.abs(who.getY()-pos.getY())>1.1
            ||Math.max(Math.abs(feet.getX()-pos.getX()),Math.abs(feet.getZ()-pos.getZ()))!=1)return false;
        var hit=w.clip(new ClipContext(who.getEyePosition(),Vec3.atBottomCenterOf(pos).add(0,.1,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,who));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(pos);
    }
    boolean occupied(ServerLevel w,LivingEntity except){
        if(tray())return false;
        return !w.getEntities(except,new AABB(other.pos()).deflate(.08),
            e->e.isVehicle()&&e.getFirstPassenger()!=except).isEmpty();
    }
    String name(){
        if(tray())return tavern()?Establishments.name(town.plan,lot,Resident.Trade.TAVERN)+" · Dice tray"
            :"Dice tray · "+pos.toShortString();
        if(!tavern())return "Games table · "+pos.toShortString();
        return Establishments.name(town.plan,lot,Resident.Trade.TAVERN)+" · Table "+number;
    }
    boolean blocks(BlockPos seat,UUID who,UUID hostId,LivingEntity target){
        if(tray())return false;
        return host.pos().equals(seat)&&!hostId.equals(who)
            ||other.pos().equals(seat)&&(target==null||!target.getUUID().equals(who));
    }
}
