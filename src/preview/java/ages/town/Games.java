package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import static ages.town.Law.tell;
import static ages.town.Council.links;

/** Server-authoritative tables. A player's reserved coins remain a persistent
 * claim until settlement, so a restart cancels unfinished games at par. */
final class Games {
    static final List<String> keys=List.of("dice","hazard","cards","checkers","morris","chess");
    static final List<String> trayGames=List.of("dice","hazard");
    static final List<String> titles=List.of("Liar's Dice","Hazard","Thirty-One","Checkers","Nine Men's Morris","Chess");
    static final AttachmentType<List<String>> PANEL=AttachmentRegistry.<List<String>>builder()
        .syncWith(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.apply(net.minecraft.network.codec.ByteBufCodecs.list()),
            AttachmentSyncPredicate.targetOnly()).buildAndRegister(Identifier.parse("crafttheages:game_panel"));
    private static long revision;
    private static void panel(ServerPlayer p,String... data){
        var lines=new ArrayList<String>();
        lines.add(Long.toString(++revision));Collections.addAll(lines,data);
        p.setAttached(PANEL,List.copyOf(lines));
    }
    private static final AttachmentType<Map<String,Integer>> COINS=AttachmentRegistry.<Map<String,Integer>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,Codec.INT))
        .buildAndRegister(Identifier.parse("crafttheages:table_coins"));
    private static final Map<UUID,Offer> offers=new HashMap<>();
    private static final Map<UUID,Match> live=new HashMap<>();
    private static final Map<UUID,Long> declined=new HashMap<>();
    private static final Set<UUID> patrons=new HashSet<>();
    private static final Random random=new Random();
    private record Offer(String key,UUID host,GameTable table,String game,int cost,long until,LivingEntity target){
        String stake(){return cost==0?"Free game":cost+" nickel each";}
        boolean held(BlockPos pos,UUID id){return table.blocks(pos,id,host,target);}
    }
    private static final class Match {
        final Offer offer;
        final UUID guest;
        final String hostName,guestName;
        final TavernRules game;
        long deadline;
        int round;
        Match(Offer offer,ServerPlayer host,ServerPlayer guest,String name){
            this.offer=offer;this.guest=guest==null?null:guest.getUUID();
            hostName=host.getScoreboardName();guestName=name;
            game=new TavernRules(offer.game,new Random(random.nextLong()));
            deadline=host.level().getGameTime()+2400;
        }
        int side(ServerPlayer p){return offer.host.equals(p.getUUID())?0:1;}
        String key(){return offer.key+"."+round;}
        String account(int i){return i==0?offer.host.toString():guest==null?house(offer.table.pos()):guest.toString();}
    }
    private static String house(BlockPos pos){return "table."+pos.asLong();}
    private static String title(String game){return titles.get(keys.indexOf(game));}
    static boolean playing(Resident npc){return patrons.contains(npc.getUUID());}
    static boolean playing(ServerPlayer p){return live.containsKey(p.getUUID());}
    static boolean allPlaying(List<ServerPlayer> players){
        if(live.isEmpty()||players.isEmpty())return false;
        for(var p:players)if(!playing(p))return false;
        return true;
    }
    static boolean coolingDown(Resident npc,long now){return declined.getOrDefault(npc.getUUID(),0L)>now;}
    static boolean reserved(ServerLevel w,BlockPos pos,LivingEntity who){
        if(w!=w.getServer().overworld())return false;
        for(var o:offers.values())if(o.held(pos,who.getUUID()))return true;
        for(var m:live.values())if(m.offer.held(pos,who.getUUID()))return true;
        return false;
    }
    static void seated(ServerPlayer p,BlockPos pos){
        for(var o:offers.values())if(o.target==p&&!o.table.tray()&&o.table.other().pos().equals(pos)){
            showInvite(p,o);
            return;
        }
        var table=GameTable.at(p,null);
        if(table!=null)p.sendOverlayMessage(Component.literal(table.name()+" · Right-click the board to play"));
    }
    private static ServerPlayer player(ServerLevel w,UUID id){
        return id==null?null:w.getServer().getPlayerList().getPlayer(id);
    }
    private static Map<String,Integer> accounts(ServerLevel w){return new HashMap<>(w.getAttachedOrElse(COINS,Map.of()));}
    private static void claim(ServerPlayer p){
        if(p==null||live.containsKey(p.getUUID()))return;
        var w=p.level().getServer().overworld();
        var book=accounts(w);
        int due=book.getOrDefault(p.getStringUUID(),0);
        if(due<=0)return;
        var wallet=new Purse(p);
        if(!wallet.earn(due)){tell(p,"Clear a slot and use /ages games to collect "+due+" nickel.");return;}
        wallet.commit();book.remove(p.getStringUUID());w.setAttached(COINS,Map.copyOf(book));
        tell(p,"Collected "+due+" nickel from the table.");
    }
    static void register(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{
            offers.clear();live.clear();declined.clear();patrons.clear();
        });
    }
    private static boolean active(ServerLevel w,Offer o){
        return o.table.open(w)&&o.table.intact(w)
            &&o.table.ready(w,player(w,o.host),o.table.host());
    }
    static void heartbeat(MinecraftServer server){
        var w=server.overworld();
        declined.values().removeIf(until->until<=w.getGameTime());
        for(var o:List.copyOf(offers.values())){
            if(o.until<w.getGameTime()||!active(w,o)||!o.table.inside(w,o.target)){
                cancel(w,o,"Invitation ended");
            }else if(o.target instanceof Resident npc){
                var seat=o.table.other();
                var approach=seat.approach();
                if(npc.distanceToSqr(Vec3.atBottomCenterOf(approach))<.75){
                    npc.getNavigation().stop();
                    if(seat.sit(w,npc))start(player(w,o.host),o);
                }else npc.traffic.navigate(w,npc,approach,1.0);
            }
        }
        for(var m:new HashSet<>(live.values()))validate(w,m);
    }
    private static boolean validate(ServerLevel w,Match m){
        var o=m.offer;
        boolean a=o.table.ready(w,player(w,o.host),o.table.host());
        boolean b=o.target==null||o.table.ready(w,o.target,o.table.other());
        if(!o.table.open(w)||!o.table.intact(w)||!a&&!b)finish(w,m,2,"Table closed");
        else if(!a||!b)finish(w,m,a?0:1,o.table.tray()?"Left the dice tray · Resigned":"Left the chair · Resigned");
        else if(w.getGameTime()>m.deadline)finish(w,m,1-m.game.turn(),"Time expired");
        else return true;
        return false;
    }
    private static void stand(Resident npc){
        var mount=npc.getVehicle();
        if(Seat.mount(mount)){
            npc.stopRiding();
            if(!mount.isVehicle())mount.discard();
        }
    }
    private static void release(Offer o){
        if(o.target instanceof Resident npc){
            patrons.remove(npc.getUUID());
            stand(npc);
            npc.getNavigation().stop();
        }
    }
    private static void cancel(ServerLevel w,Offer o,String reason){
        if(!offers.remove(o.host,o))return;
        release(o);
        var host=player(w,o.host);
        if(host!=null)panel(host,"result",reason,"No coins were taken.",title(o.game),menu(o.table));
        if(o.target instanceof ServerPlayer guest&&guest.isAlive()){
            tell(guest,reason+" · "+title(o.game));
            var ui=guest.getAttached(PANEL);
            if(ui!=null&&ui.get(1).equals("join")&&ui.get(2).equals(o.key))
                panel(guest,"result",reason,"No coins were taken.",title(o.game),menu(o.table));
        }
    }
    private static String menu(GameTable table){
        return table.tray()?"menu "+table.pos().asLong():"menu";
    }
    private static void finish(ServerLevel w,Match m,int result,String reason){
        live.remove(m.offer.host);
        release(m.offer);
        if(m.guest!=null)live.remove(m.guest);
        var book=accounts(w);
        if(result!=2&&m.offer.cost!=0){
            // A losing player has no outstanding claim. Keep an empty house
            // balance explicit so playing again cannot refill its bankroll.
            if(result==0&&m.guest==null)book.merge(m.account(1),-m.offer.cost,Integer::sum);
            else book.remove(m.account(1-result));
            book.merge(m.account(result),m.offer.cost,Integer::sum);
            w.setAttached(COINS,Map.copyOf(book));
        }
        for(int i=0;i<2;i++){
            var p=player(w,i==0?m.offer.host:m.guest);
            if(p==null)continue;
            panel(p,"result",reason,result==2?"Draw":(result==0?m.hostName:m.guestName)+" wins",title(m.offer.game),menu(m.offer.table));
            tell(p,reason+" · "+(result==2?"Draw":(result==0?m.hostName:m.guestName)+" wins")+" · "+title(m.offer.game));
            claim(p);
            links(p,"Play again=games "+menu(m.offer.table));
        }
    }
    static String invitation(ServerPlayer host,ServerPlayer guest){
        var o=offers.get(host.getUUID());
        return o!=null&&o.target==guest&&guest.level().getGameTime()<o.until&&active(host.level(),o)?o.key:null;
    }
    private static int fail(ServerPlayer p,String message){
        tell(p,message);
        panel(p,"result","Game unavailable",message,"No new stakes were taken.");
        return 0;
    }
    private static int start(ServerPlayer host,Offer o){
        var w=host.level();
        var guest=o.target instanceof ServerPlayer other?other:null;
        if(!active(w,o)||o.target!=null&&!o.table.ready(w,o.target,o.table.other())
            ||o.table.occupied(w,o.target)||live.values().stream().anyMatch(m->m.offer.table.pos().equals(o.table.pos()))
            ||playing(host)||guest!=null&&(playing(guest)||guest==host)){
            cancel(w,o,"Table unavailable");
            return fail(host,o.table.tray()?"Both players must stand beside the dice tray.":"Both players must be in their own chairs at this table.");
        }
        String name;
        if((o.table.tray()||!o.table.tavern())&&o.target==null){
            // Portable boards have no house treasury. New coordinates must
            // never create a fresh bankroll for practice.
            if(o.cost!=0)return fail(host,"Solo practice is free. Invite a player to wager.");
            name="Practice opponent";
        }else if(o.target==null){
            var npc=w.getEntitiesOfClass(Resident.class,new AABB(o.table.pos()).inflate(16,4,16),
                r->!(r instanceof Visitor)&&r.trade()==Resident.Trade.TAVERN&&o.table.inside(w,r));
            if(npc.isEmpty())return fail(host,"Wait for the tavern keeper, or invite another player.");
            name=npc.getFirst().getName().getString();
        }else name=o.target.getName().getString();
        claim(host);claim(guest);
        var book=accounts(w);
        if(book.getOrDefault(host.getStringUUID(),0)>0||guest!=null&&book.getOrDefault(guest.getStringUUID(),0)>0){
            cancel(w,o,"Clear a slot for your winnings");
            return fail(host,"Clear a slot to collect the last payout first.");
        }
        var a=new Purse(host);
        var b=guest==null?null:new Purse(guest);
        if(o.cost>0&&(a.pay(o.cost)!=null||(b==null?book.getOrDefault(house(o.table.pos()),24)<o.cost:b.pay(o.cost)!=null))){
            cancel(w,o,"Insufficient funds");
            return fail(host,"Both sides need the stake and room for change. Practice is always free.");
        }
        var m=new Match(o,host,guest,name);
        if(o.cost>0){
            book.put(m.account(0),o.cost);
            if(guest==null)book.putIfAbsent(m.account(1),24);else book.put(m.account(1),o.cost);
            a.commit();if(b!=null)b.commit();w.setAttached(COINS,Map.copyOf(book));
        }
        offers.remove(o.host);live.put(o.host,m);
        if(guest!=null)live.put(guest.getUUID(),m);
        display(host,m);if(guest!=null)display(guest,m);
        return 1;
    }
    private static void display(ServerPlayer p,Match m){
        if(p==null)return;
        int side=m.side(p);
        var lines=m.game.lines(side);
        var moves=m.game.turn()==side?m.game.moves():List.<String>of();
        panel(p,"play",m.offer.game,m.key(),m.hostName+" vs "+m.guestName,
            m.offer.cost==0?"Practice":m.offer.cost*2+" nickel pot",
            m.game.squares(),String.join("\n",lines),String.join(" ",moves),side==0?"P1":"P2",
            m.offer.table.kind());
    }
    private static int handle(ServerPlayer p,Match m,String[] args){
        String action=args.length>1?args[1]:"";
        if(!validate(p.level().getServer().overworld(),m))return 0;
        if(args.length>2&&m.key().equals(args[2])){
            if(action.equals("resign")){finish(p.level(),m,1-m.side(p),"Resigned");return 1;}
            if(action.equals("move")&&args.length==4&&m.game.turn()==m.side(p)&&m.game.moves().contains(args[3])){
                m.game.play(args[3]);m.round++;
                while(m.guest==null&&m.game.outcome()<0&&m.game.turn()==1){
                    String turn=m.game.bot();
                    m.game.play(turn);
                    tell(p,m.guestName+" · "+turn);
                }
                m.deadline=p.level().getGameTime()+2400;
                if(m.game.outcome()>=0){
                    for(int i=0;i<2;i++){
                        var viewer=player(p.level(),i==0?m.offer.host:m.guest);
                        if(viewer!=null)for(String line:m.game.lines(i))tell(viewer,line);
                    }
                    finish(p.level(),m,m.game.outcome(),"Game over");
                }else{
                    display(player(p.level(),m.offer.host),m);
                    display(player(p.level(),m.guest),m);
                }
                return 1;
            }
        }
        display(p,m);
        return action.isEmpty()||action.equals("menu")?1:0;
    }
    private static void showInvite(ServerPlayer p,Offer o){
        var host=player(p.level(),o.host);
        if(host==null)return;
        panel(p,"join",o.key,host.getScoreboardName(),title(o.game),o.stake(),o.table.name(),
            o.table.ready(p.level(),p,o.table.other())?"ready":"stand",o.table.kind());
    }
    private static boolean busy(LivingEntity who){
        return live.containsKey(who.getUUID())||offers.containsKey(who.getUUID())
            ||offers.values().stream().anyMatch(o->o.target==who);
    }
    private static boolean eligible(ServerPlayer host,GameTable table,LivingEntity other){
        var w=host.level();
        if(other==host||!table.inside(w,other)||busy(other)||table.occupied(w,other))return false;
        if(other instanceof ServerPlayer guest)return !Law.held(guest);
        return other instanceof Resident r&&(r instanceof Visitor||r.getType()==TownPreview.RESIDENT)
            &&r.trade()!=Resident.Trade.TAVERN&&r.trade()!=Resident.Trade.INNKEEPER
            &&!r.serving()&&!r.pursuing&&!playing(r)&&(!r.isPassenger()||Seat.mount(r.getVehicle()))
            &&!coolingDown(r,w.getGameTime());
    }
    private static List<LivingEntity> candidates(ServerPlayer p,GameTable table){
        var guests=new ArrayList<LivingEntity>();
        var w=p.level();
        for(var other:w.players())if(eligible(p,table,other))guests.add(other);
        if(table.tavern()&&!table.tray())guests.addAll(w.getEntitiesOfClass(Resident.class,new AABB(table.pos()).inflate(16,4,16),r->eligible(p,table,r)));
        return guests;
    }
    private static void list(ServerPlayer p,GameTable table,String game,int cost){
        var roster=new ArrayList<>(List.of("roster",game,Integer.toString(cost),Long.toString(table.pos().asLong()),table.name()));
        for(var other:candidates(p,table)){
            roster.add(other.getUUID().toString());
            roster.add(other instanceof ServerPlayer?"Player":"Patron");
            roster.add(other.getName().getString());
        }
        panel(p,roster.toArray(String[]::new));
    }
    private static void waiting(ServerPlayer host,Offer o){
        panel(host,"waiting",title(o.game),o.stake(),o.target.getName().getString(),o.key,
            o.target instanceof Resident?"Walking to the table":"Waiting for a reply",o.table.name());
    }
    private static int invite(ServerPlayer host,GameTable table,String game,int cost,LivingEntity target){
        var w=host.level();
        if(offers.values().stream().anyMatch(o->o.table.pos().equals(table.pos()))
                ||live.values().stream().anyMatch(m->m.offer.table.pos().equals(table.pos())))
            return fail(host,"This board is already in use.");
        var o=new Offer(UUID.randomUUID().toString(),host.getUUID(),table,game,cost,w.getGameTime()+600,target);
        if(target==null)return start(host,o);
        if(!eligible(host,table,target))return fail(host,"That guest is no longer available.");
        if(target instanceof Resident npc){
            if(npc.getRandom().nextInt(4)==0){
                declined.put(npc.getUUID(),w.getGameTime()+1200);
                panel(host,"result","Invitation declined",npc.getName().getString()+" would rather sit this one out.",
                    "Try another guest or wait 60 seconds.");
                return 1;
            }
            stand(npc);
            npc.prepareForGame(w);
            patrons.add(npc.getUUID());
        }
        offers.put(o.host,o);
        waiting(host,o);
        if(target instanceof ServerPlayer guest){
            var notice=host.getScoreboardName()+" invites you to "+title(game)+" · "+o.stake();
            guest.sendOverlayMessage(Component.literal(notice));
            tell(guest,notice+" at "+table.name()+(table.tray()?". Stand beside the tray and right-click it within 30 seconds.":". Sit opposite within 30 seconds to accept."));
            links(guest,"View invitation=games view "+o.key,"Decline=games decline "+o.key);
            if(table.ready(w,guest,table.other()))showInvite(guest,o);
        }
        return 1;
    }
    static void open(ServerPlayer p,BlockPos pos){
        if(p.level()!=p.level().getServer().overworld()){
            panel(p,"result","Table unavailable","Games are available in the Overworld.","");return;
        }
        if(playing(p)){run(p,new String[]{"games"});return;}
        claim(p);
        var sent=offers.get(p.getUUID());
        if(sent!=null){waiting(p,sent);return;}
        for(var o:offers.values())if(o.target==p){showInvite(p,o);return;}
        var table=GameTable.at(p,pos);
        if(pos!=null&&p.blockPosition().closerThan(pos,5)&&(!p.isPassenger()||table!=null)
                &&ages.Decor.id(p.level().getBlockState(pos)).equals("games_table"))
            PatronGames.takeBoard(p.level(),pos,p);
        if(table==null){
            var here=pos!=null?pos:p.blockPosition();
            boolean tavern=GameTable.inTavern(Town.find(p.level(),here),here);
            String reason=tavern&&!Hours.open(Resident.Trade.TAVERN,p.level())?"Tavern games run from 16:00 to 02:00."
                :GameTable.trayAt(p.level(),pos)?"Stand on a square beside the dice tray and right-click it. No chair needed."
                :tavern?"Sit in one of this board's two game chairs, then right-click the board."
                :"Put two chairs directly opposite each other, one against each side of the table. Sit in one and right-click the board.";
            panel(p,"result","Table unavailable",reason,"");return;
        }
        panel(p,"menu",Long.toString(table.pos().asLong()),table.name(),table.kind());
    }
    static int run(ServerPlayer p,String[] args){
        var active=live.get(p.getUUID());
        if(active!=null)return handle(p,active,args);
        claim(p);
        var w=p.level();
        String action=args.length>1?args[1]:"";
        if(action.equals("menu")&&args.length==3){
            BlockPos pos;
            try{pos=BlockPos.of(Long.parseLong(args[2]));}catch(NumberFormatException bad){return 0;}
            if(!GameTable.trayAt(w,pos)&&GameTable.at(p,pos)==null)return fail(p,"Return to the table or tray to play.");
            open(p,pos);return 1;
        }
        if(action.equals("menu")||action.isEmpty()){open(p,null);return 1;}
        if(action.equals("cancel")&&args.length==3){
            var o=offers.get(p.getUUID());
            if(o==null||!o.key.equals(args[2]))return 0;
            cancel(w,o,"Invitation withdrawn");return 1;
        }
        if((action.equals("join")||action.equals("decline")||action.equals("view"))&&args.length==3){
            for(var o:List.copyOf(offers.values()))if(o.target==p&&o.key.equals(args[2])
                    &&w.getGameTime()<o.until&&active(w,o)){
                if(action.equals("decline")){cancel(w,o,"Invitation declined");return 1;}
                if(action.equals("view")){showInvite(p,o);return 1;}
                if(!o.table.ready(w,p,o.table.other())){showInvite(p,o);return 0;}
                if(o.table.tray()?!Commerce.mayUseFurniture(p,o.table.pos())
                        :!o.table.tavern()&&(!Commerce.mayUseFurniture(p,o.table.pos())||!Commerce.mayUseFurniture(p,o.table.other().pos())))
                    return fail(p,"You need permission to play here.");
                return start(player(w,o.host),o);
            }
            return fail(p,"That invitation has expired.");
        }
        if(busy(p)){open(p,null);return 0;}
        BlockPos pos=null;
        if(args.length>=5){
            try{pos=BlockPos.of(Long.parseLong(args[4]));}catch(NumberFormatException bad){return 0;}
        }
        var table=GameTable.at(p,pos);
        if(table==null){
            if(pos==null)open(p,null);
            else fail(p,GameTable.trayAt(w,pos)?"Stand next to an available dice tray first.":"Sit in one of this table's two chairs first.");
            return 0;
        }
        if(table.tray()&&!trayGames.contains(args[2]))return fail(p,"Dice trays offer Liar's Dice and Hazard.");
        if(action.equals("choose")&&args.length==3&&keys.contains(args[2])){
            tell(p,title(args[2])+" · Leaving your chair or idling for two minutes forfeits.");
            for(String mode:List.of("npc","invite")){
                String cmd="=games "+mode+" "+args[2]+" ";
                boolean solo=mode.equals("npc")&&!table.tavern();
                tell(p,solo?"Solo practice":mode.equals("npc")?"Play the house":"Invite a guest");
                if(solo)links(p,"Play free"+cmd+"0");
                else links(p,"Free"+cmd+"0","1 nickel"+cmd+"1","2 nickel"+cmd+"2","5 nickel"+cmd+"5");
            }
            return 1;
        }
        if(args.length>=4&&args.length<=6&&keys.contains(args[2])&&List.of("0","1","2","5").contains(args[3])){
            int cost=Integer.parseInt(args[3]);
            if(action.equals("npc")&&args.length<=5)return invite(p,table,args[2],cost,null);
            if(action.equals("invite")){
                if(args.length<=5){list(p,table,args[2],cost);return 1;}
                for(var candidate:candidates(p,table))if(candidate.getUUID().toString().equals(args[5]))
                    return invite(p,table,args[2],cost,candidate);
                return fail(p,"That guest has moved or is busy. Choose another opponent.");
            }
        }
        return 0;
    }
    private Games(){}
}
