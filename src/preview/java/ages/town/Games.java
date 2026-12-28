package ages.town;

import ages.Decor;
import java.util.*;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.AABB;
import static ages.town.Law.tell;
import static ages.town.Council.links;

/** Server-authoritative tables. A player's reserved coins remain a persistent
 * claim until settlement, so a restart cancels unfinished games at par. */
final class Games {
    static final List<String> keys=List.of("dice","hazard","cards","checkers","morris","chess");
    static final List<String> titles=List.of("Liar's Dice","Hazard","Thirty-One","Checkers","Nine Men's Morris","Chess");
    private static final AttachmentType<Map<String,Integer>> COINS=AttachmentRegistry.<Map<String,Integer>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,Codec.INT))
        .buildAndRegister(Identifier.parse("crafttheages:table_coins"));
    private static final Map<UUID,Offer> offers=new HashMap<>();
    private static final Map<UUID,Match> live=new HashMap<>();
    private static final Random random=new Random();
    private record Offer(String key,UUID host,BlockPos pos,String game,int cost,long until){}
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
        String account(int i){return i==0?offer.host.toString():guest==null?house(offer.pos):guest.toString();}
    }
    private static String house(BlockPos pos){return "table."+pos.asLong();}
    private static String title(String game){return titles.get(keys.indexOf(game));}
    private static boolean near(ServerPlayer p,BlockPos pos){
        if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=p.level().getServer().overworld()
                ||!p.blockPosition().closerThan(pos,5)||!Hours.open(Resident.Trade.TAVERN,p.level())||Law.held(p))return false;
        var t=Town.find(p.level(),pos);
        if(t==null||!Decor.id(p.level().getBlockState(pos)).equals("games_table"))return false;
        for(var l:t.plan.taverns)if((pos.equals(t.at(l,-3,1,3))||pos.equals(t.at(l,-3,1,6)))
            &&Math.abs(Hours.u(t,l,p.blockPosition()))<l.span()&&Hours.v(t,l,p.blockPosition())>0
            &&Hours.v(t,l,p.blockPosition())<l.depth())return true;
        return false;
    }
    private static BlockPos closest(ServerPlayer p){
        var t=Town.find(p.level(),p.blockPosition());
        if(t==null)return null;
        BlockPos best=null;
        for(var l:t.plan.taverns)for(int v:new int[]{3,6}){
            var pos=t.at(l,-3,1,v);
            if((best==null||pos.distSqr(p.blockPosition())<best.distSqr(p.blockPosition()))&&near(p,pos))best=pos;
        }
        return best;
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
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{offers.clear();live.clear();});
    }
    static void heartbeat(MinecraftServer server){
        var w=server.overworld();
        offers.values().removeIf(o->o.until<w.getGameTime()||!near(player(w,o.host),o.pos));
        for(var m:new HashSet<>(live.values())){
            boolean a=near(player(w,m.offer.host),m.offer.pos),b=m.guest==null||near(player(w,m.guest),m.offer.pos);
            if(!Hours.open(Resident.Trade.TAVERN,w)||!a&&!b)finish(w,m,2,"Table closed");
            else if(!a||!b)finish(w,m,a?0:1,"Left the table");
            else if(w.getGameTime()>m.deadline)finish(w,m,1-m.game.turn(),"Time expired");
        }
    }
    private static void finish(ServerLevel w,Match m,int result,String reason){
        live.remove(m.offer.host);
        if(m.guest!=null)live.remove(m.guest);
        var book=accounts(w);
        if(result!=2&&m.offer.cost!=0){
            book.merge(m.account(1-result),-m.offer.cost,Integer::sum);
            book.merge(m.account(result),m.offer.cost,Integer::sum);
            w.setAttached(COINS,Map.copyOf(book));
        }
        for(int i=0;i<2;i++){
            var p=player(w,i==0?m.offer.host:m.guest);
            if(p==null)continue;
            tell(p,reason+" · "+(result==2?"Draw":(result==0?m.hostName:m.guestName)+" wins")+" · "+title(m.offer.game));
            claim(p);
            links(p,"Play again=games");
        }
    }
    static String invitation(ServerPlayer host,ServerPlayer guest){
        var o=offers.get(host.getUUID());
        return o!=null&&guest!=host&&guest.level().getGameTime()<=o.until&&near(host,o.pos)&&near(guest,o.pos)?o.key:null;
    }
    private static int start(ServerPlayer host,ServerPlayer guest,Offer o){
        var w=host.level();
        if(!near(host,o.pos)||guest!=null&&(!near(guest,o.pos)||guest==host)
            ||live.values().stream().anyMatch(m->m.offer.pos.equals(o.pos))
            ||live.containsKey(o.host)||guest!=null&&live.containsKey(guest.getUUID())){
            tell(guest==null?host:guest,"These players and this table must be free and together.");return 0;
        }
        String name;
        if(guest==null){
            var npc=w.getEntitiesOfClass(Resident.class,new AABB(o.pos).inflate(12,5,12),
                r->r.trade()==Resident.Trade.TAVERN||r.trade()==Resident.Trade.MUSICIAN);
            if(npc.isEmpty()){tell(host,"Wait for the publican or minstrel, or invite a player.");return 0;}
            name=npc.getFirst().getName().getString();
        }else name=guest.getScoreboardName();
        claim(host);claim(guest);
        var book=accounts(w);
        if(book.containsKey(host.getStringUUID())||guest!=null&&book.containsKey(guest.getStringUUID()))return 0;
        var a=new Purse(host);
        var b=guest==null?null:new Purse(guest);
        if(o.cost>0&&(a.pay(o.cost)!=null||(b==null?book.getOrDefault(house(o.pos),24)<o.cost:b.pay(o.cost)!=null))){
            tell(host,"Both players need the stake and room for change. Practice is always free.");
            if(guest!=null)tell(guest,"Both players must be able to pay the stake.");return 0;
        }
        var m=new Match(o,host,guest,name);
        if(o.cost>0){
            book.put(m.account(0),o.cost);
            if(guest==null)book.putIfAbsent(m.account(1),24);else book.put(m.account(1),o.cost);
            a.commit();if(b!=null)b.commit();w.setAttached(COINS,Map.copyOf(book));
        }
        offers.remove(o.host);live.put(o.host,m);
        if(guest!=null){offers.remove(guest.getUUID());live.put(guest.getUUID(),m);}
        display(host,m,0);if(guest!=null)display(guest,m,0);
        return 1;
    }
    private static void display(ServerPlayer p,Match m,int page){
        if(p==null)return;
        int side=m.side(p);
        tell(p,title(m.offer.game)+" · "+m.hostName+" vs "+m.guestName+" · "+(m.offer.cost==0?"Practice":m.offer.cost*2+" nickel pot"));
        for(String line:m.game.lines(side))p.sendSystemMessage(Component.literal(line).withStyle(s->s.withColor(0xffe6bf)));
        String key=m.key();
        if(m.game.turn()==side){
            var options=m.game.moves();
            if(page<0||page>=(options.size()+11)/12)page=0;
            for(int i=page*12;i<Math.min(page*12+12,options.size());i+=4){
                var labels=new ArrayList<String>();
                for(int j=i;j<Math.min(i+4,options.size());j++)
                    labels.add(options.get(j)+"=games move "+key+" "+options.get(j));
                links(p,labels.toArray(String[]::new));
            }
            if(options.size()>12)links(p,"Previous=games page "+Math.max(0,page-1),"More moves=games page "+(page+1));
        }else tell(p,"Waiting for the other player.");
        links(p,"Refresh=games","Resign=games resign "+key);
    }
    private static int handle(ServerPlayer p,Match m,String[] args){
        String action=args.length>1?args[1]:"";
        if(!near(p,m.offer.pos))return 0;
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
                    display(player(p.level(),m.offer.host),m,0);
                    display(player(p.level(),m.guest),m,0);
                }
                return 1;
            }
        }
        int page=0;
        if(action.equals("page")&&args.length>2)try{page=Integer.parseInt(args[2]);}catch(NumberFormatException ignored){}
        display(p,m,page);return action.isEmpty()||action.equals("page")?1:0;
    }
    static int run(ServerPlayer p,String[] args){
        var active=live.get(p.getUUID());
        if(active!=null)return handle(p,active,args);
        claim(p);
        String action=args.length>1?args[1]:"";
        if(action.equals("join")&&args.length==3){
            for(var o:List.copyOf(offers.values()))if(o.key.equals(args[2])&&p.level().getGameTime()<=o.until){
                var host=player(p.level(),o.host);
                if(host!=null)return start(host,p,o);
            }
            tell(p,"That invitation expired.");return 0;
        }
        BlockPos pos=closest(p);
        if(pos==null){tell(p,"Sit by a tavern game table between 16:00 and 02:00.");return 0;}
        if(action.equals("choose")&&args.length==3&&keys.contains(args[2])){
            tell(p,title(args[2])+" · Stakes in nickel per player. Leaving or idling for two minutes forfeits.");
            for(String mode:List.of("npc","invite")){
                String cmd="=games "+mode+" "+args[2]+" ";
                tell(p,mode.equals("npc")?"Play the house":"Invite nearby players");
                links(p,"Free"+cmd+"0","1 nickel"+cmd+"1","2 nickel"+cmd+"2","5 nickel"+cmd+"5");
            }
            return 1;
        }
        if((action.equals("npc")||action.equals("invite"))&&args.length==4&&keys.contains(args[2])
            &&List.of("0","1","2","5").contains(args[3])){
            var o=new Offer(UUID.randomUUID().toString(),p.getUUID(),pos,args[2],Integer.parseInt(args[3]),p.level().getGameTime()+600);
            if(action.equals("npc"))return start(p,null,o);
            offers.put(p.getUUID(),o);
            tell(p,"Invitation open for 30 seconds. Both stakes are taken on acceptance.");
            for(var other:p.level().players())if(other!=p&&near(other,pos)){
                tell(other,p.getScoreboardName()+" invites you to "+title(o.game)+". Leaving or idling forfeits.");
                links(other,"Join for "+o.cost+" nickel=games join "+o.key);
            }
            return 1;
        }
        for(var host:p.level().players()){
            var key=invitation(host,p);
            if(key!=null){
                var o=offers.get(host.getUUID());
                links(p,"Join "+host.getScoreboardName()+" · "+title(o.game)+" · "+o.cost+" nickel=games join "+key);
            }
        }
        tell(p,"Tavern games · Choose a game, then an opponent and a stake.");
        for(int i=0;i<6;i+=2)links(p,titles.get(i)+"=games choose "+keys.get(i),titles.get(i+1)+"=games choose "+keys.get(i+1));
        return action.isEmpty()?1:0;
    }
    private Games(){}
}
