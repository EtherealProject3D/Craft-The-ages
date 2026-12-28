package ages.town;

import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

// Memories stay with a specific resident, even when somebody else takes over
// the same shop. The private journal holds only the player's last encounters.
final class Bonds {
    record Memory(int score,long spoke,long dealt,long apologized,String incident,long when){
        static final Codec<Memory> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.intRange(-6,6).fieldOf("score").forGetter(Memory::score),
            Codec.LONG.fieldOf("spoke").forGetter(Memory::spoke),
            Codec.LONG.fieldOf("dealt").forGetter(Memory::dealt),
            Codec.LONG.fieldOf("apologized").forGetter(Memory::apologized),
            Codec.STRING.fieldOf("incident").forGetter(Memory::incident),
            Codec.LONG.fieldOf("when").forGetter(Memory::when)
        ).apply(i,Memory::new));
        String standing(){
            if(score<0)return "Grudge";
            if(score==0)return "Stranger";
            if(score<3)return "Acquaintance";
            return score<5?"Friend":"Trusted friend";
        }
    }
    private static final long NEVER=Long.MIN_VALUE;
    private static AttachmentType<Map<String,Memory>> memories;
    static AttachmentType<List<String>> notes;
    static void register(){
        memories=AttachmentRegistry.<Map<String,Memory>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,Memory.CODEC))
            .buildAndRegister(Identifier.parse("crafttheages:relationships"));
        notes=AttachmentRegistry.<List<String>>builder().persistent(Codec.STRING.listOf()).copyOnDeath()
            .syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
            .buildAndRegister(Identifier.parse("crafttheages:acquaintances"));
    }
    static Memory read(Resident r,ServerPlayer p,Town town){
        var known=r.getAttachedOrElse(memories,Map.of()).get(p.getStringUUID());
        if(known!=null)return known;
        var old=p.level().getAttachedOrElse(Commerce.BOOKS,Map.of()).get(town.id);
        String key="bond."+p.getStringUUID()+"."+r.getUUID();
        int score=old==null?0:Math.clamp(old.counts().getOrDefault(key,0),-6,6);
        long spoke=old!=null&&old.claims().containsKey("today."+key)?old.day():NEVER;
        return new Memory(score,spoke,NEVER,NEVER,"",NEVER);
    }
    private static void store(Resident r,ServerPlayer p,Memory memory){
        var map=new HashMap<>(r.getAttachedOrElse(memories,Map.of()));
        map.put(p.getStringUUID(),memory);
        r.setAttached(memories,Map.copyOf(map));
    }
    private static void journal(Resident r,ServerPlayer p,Town t,Memory m){
        var list=new ArrayList<>(p.getAttachedOrElse(notes,List.of()));
        String heading=r.getName().getString()+"\n"+t.name+" · "+t.id+"\n";
        list.removeIf(entry->entry.startsWith(heading));
        String detail=m.incident.isEmpty()?"":m.score<0?"\nWitnessed "+m.incident:"\nMade amends for "+m.incident;
        list.addFirst(heading+r.temper().label+" · "+r.family(t)+" household\n"+m.standing()+" ("+m.score+")"+detail);
        if(list.size()>8)list.removeLast();
        if(!list.equals(p.getAttachedOrElse(notes,List.of())))p.setAttached(notes,List.copyOf(list));
    }
    static boolean clear(ServerPlayer p,Town t){
        var record=Exile.history(p).get(t.id);
        return !Law.held(p)&&Law.local(p,t)==null&&(record==null||!record.banned());
    }
    static Memory greet(Resident r,ServerPlayer p,Town t){
        Exile.meet(r,p);
        var m=read(r,p,t);
        long day=Law.day(p.level());
        if(day>m.spoke&&m.score>=0&&clear(p,t)){
            m=new Memory(Math.min(6,m.score+1),day,m.dealt,m.apologized,m.incident,m.when);
            store(r,p,m);
        }
        journal(r,p,t,m);
        return m;
    }
    static void deal(Resident r,ServerPlayer p,Town t){
        var m=read(r,p,t);
        long day=Law.day(p.level());
        if(day<=m.dealt||m.score<0||!clear(p,t))return;
        var next=new Memory(Math.min(6,m.score+1),m.spoke,day,m.apologized,m.incident,m.when);
        store(r,p,next);
        journal(r,p,t,next);
    }
    static String apologize(Resident r,ServerPlayer p,Town t){
        var m=read(r,p,t);
        long day=Law.day(p.level());
        if(m.score>=0)return "There's no quarrel between us.";
        if(!clear(p,t))return "You'll have to settle things with the watch first.";
        if(day<=m.when)return "It's too soon. Give me until tomorrow.";
        if(day<=m.apologized)return "I heard you the first time. Give me another day.";
        var next=new Memory(Math.min(0,m.score+2),day,day,day,m.incident,m.when);
        store(r,p,next);
        journal(r,p,t,next);
        return next.score<0?"I appreciate the apology. It'll take time.":"We can start again. Let's leave it there.";
    }
    static void witnesses(ServerPlayer p,Town t,Warrant.Crime crime){
        for(var r:p.level().getEntitiesOfClass(Resident.class,p.getBoundingBox().inflate(14))){
            if(!witness(r,p,t))continue;
            Exile.meet(r,p);
            var m=read(r,p,t);
            long day=Law.day(p.level());
            int loss=switch(crime){
                case MURDER->6;
                case ASSAULT,AGGRAVATED,GUARD_ATTACK,LIVESTOCK->4;
                default->2;
            };
            store(r,p,new Memory(Math.min(-loss,m.score),m.spoke,m.dealt,m.apologized,crime.title,day));
        }
    }
    static boolean witness(Resident r,ServerPlayer p,Town t){
        if(r.getType()!=TownPreview.RESIDENT||!r.isAlive()||r.isSleeping()||r.distanceToSqr(p)>196||
            p.isInvisible()||!r.hasLineOfSight(p))return false;
        var home=Law.home(p,r);
        return home!=null&&home.id.equals(t.id);
    }
    private Bonds(){}
}
