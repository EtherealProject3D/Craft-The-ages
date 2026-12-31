package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Casual hands of Thirty-One. Only player games affect stakes and the town clock. */
final class PatronGames {
    private static final Map<BlockPos,Pair> pairs=new HashMap<>();
    private static final Map<BlockPos,Long> cooldown=new HashMap<>();

    static void register(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{pairs.clear();cooldown.clear();});
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            long now=w.getGameTime();
            if(now%5!=0)return;
            for(var pair:List.copyOf(pairs.values()))
                if(!pair.tick(w,now))pair.finish(w);
            if(now%60!=0)return;
            cooldown.values().removeIf(time->time<=now);
            if(!Hours.open(Resident.Trade.TAVERN,w))return;
            var visited=new HashSet<BlockPos>();
            for(var player:w.players()){
                var t=Town.find(w,player.blockPosition());
                if(t==null||t.plan.layout<16)continue;
                for(var lot:t.plan.taverns){
                    var door=t.at(lot,0,1,1);
                    if(door.closerThan(player.blockPosition(),48)&&visited.add(door))tryStart(w,t,lot);
                }
            }
        });
    }

    static boolean tryStart(ServerLevel w,Town t,Plan.Lot lot){
        var door=t.at(lot,0,1,1);
        if(!Hours.open(Resident.Trade.TAVERN,w)||!w.hasChunkAt(door)
                ||pairs.containsKey(door)||cooldown.getOrDefault(door,0L)>w.getGameTime())return false;
        int time=Hours.time(w);
        var guests=w.getEntitiesOfClass(Visitor.class,new AABB(door).inflate(30,4,30),v->v.freeForGame(t,time));
        if(guests.size()<2)return false;
        guests.sort(Comparator.comparingDouble(v->v.blockPosition().distSqr(door)));
        var a=guests.get(0);
        var b=guests.get(1);
        // Keep the first free board completely clear for players.
        var free=GameTable.tables(w,t,lot).stream()
            .filter(g->g.intact(w)&&w.hasChunkAt(g.host().approach())&&w.hasChunkAt(g.other().approach())
                &&Seat.available(w,g.host().pos(),a)&&Seat.available(w,g.other().pos(),b)).toList();
        if(free.size()<2)return false;
        var game=free.get(1+w.getRandom().nextInt(free.size()-1));
        pairs.put(door,new Pair(w,game,a,b));
        return true;
    }

    // Both a click on the board and a click on either chair have priority.
    static void takeBoard(ServerLevel w,BlockPos pos,ServerPlayer p){
        if(pairs.isEmpty()||p.level()!=w||w!=w.getServer().overworld()||!p.isAlive()
                ||p.isSpectator()||!pos.closerThan(p.blockPosition(),6)||Games.playing(p)||Law.held(p))return;
        for(var pair:pairs.values()){
            var g=pair.table;
            if(pos.equals(g.pos())||pos.equals(g.host().pos())||pos.equals(g.other().pos())){
                pair.finish(w);
                return;
            }
        }
    }

    // A patron who accepts a player's invitation leaves their friendly game.
    static void release(ServerLevel w,Visitor guest){
        for(var pair:pairs.values())if(pair.a==guest||pair.b==guest){
            pair.finish(w);
            return;
        }
    }

    private static final class Pair {
        final GameTable table;
        final Visitor a,b;
        final TavernRules rules;
        final long arriveBy;
        long next;

        Pair(ServerLevel w,GameTable table,Visitor a,Visitor b){
            this.table=table;
            this.a=a;
            this.b=b;
            rules=new TavernRules("cards",new Random(w.getRandom().nextLong()));
            arriveBy=w.getGameTime()+400;
            a.joinTable(w,table.host());
            b.joinTable(w,table.other());
        }

        private boolean valid(ServerLevel w,Visitor v,Seat seat){
            return v.level()==w&&v.isAlive()&&!v.isSleeping()&&!v.pursuing&&!v.entityTags().contains(Dining.STAFF)
                &&v.claims(seat.pos())&&!Games.playing(v)&&!Games.reserved(w,seat.pos(),v)
                &&w.hasChunkAt(seat.approach())&&(!v.isPassenger()||table.ready(w,v,seat));
        }

        private void approach(ServerLevel w,Visitor guest,Seat chair){
            if(guest.isPassenger())return;
            if(guest.distanceToSqr(Vec3.atBottomCenterOf(chair.approach()))>.7){
                guest.traffic.navigate(w,guest,chair.approach(),.95);
            }else{
                guest.getNavigation().stop();
                chair.sit(w,guest);
            }
        }

        boolean tick(ServerLevel w,long now){
            if(!table.open(w)||!table.intact(w)||!valid(w,a,table.host())||!valid(w,b,table.other()))return false;
            if(next==0){
                if(now>=arriveBy)return false;
                approach(w,a,table.host());
                approach(w,b,table.other());
                if(!a.isPassenger()||!b.isPassenger())return true;
                a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.PAPER));
                b.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.PAPER));
                next=now+30;
            }
            if(!table.ready(w,a,table.host())||!table.ready(w,b,table.other()))return false;
            var active=rules.turn()==0?a:b;
            var other=active==a?b:a;
            active.setYBodyRot(active.getVehicle().getYRot());
            other.setYBodyRot(other.getVehicle().getYRot());
            active.getLookControl().setLookAt(table.pos().getX()+.5,table.pos().getY()+1,table.pos().getZ()+.5,60,45);
            other.getLookControl().setLookAt(active,60,45);
            if(now>=next){
                if(rules.outcome()!=-1)return false;
                active.wave();
                rules.play(rules.bot());
                next=now+30+w.getRandom().nextInt(21);
            }
            return true;
        }

        void finish(ServerLevel w){
            var door=table.host().exit();
            pairs.remove(door);
            cooldown.put(door,w.getGameTime()+400);
            a.leaveTable(w,table.host());
            b.leaveTable(w,table.other());
        }
    }
}
