package ages.town;

import ages.Decor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.server.network.TextFilter;

/** Visitor signatures belong to the book's chunk, independently of the town's accounts. */
public final class GuestLedger {
    private GuestLedger(){}
    static final int MAX_NOTE=48, FIRST_ENTRY=5;
    private static final int LIMIT=36;
    private record Visit(String id,String name,long clock,String note){
        static final Codec<Visit> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.STRING.fieldOf("id").forGetter(Visit::id),
            Codec.STRING.fieldOf("name").forGetter(Visit::name),
            Codec.LONG.fieldOf("clock").forGetter(Visit::clock),
            Codec.string(0,MAX_NOTE).fieldOf("note").forGetter(Visit::note)
        ).apply(i,Visit::new));
        String stamp(){
            int minutes=Math.floorMod(clock+6000,24000)*60/1000;
            return String.format(Locale.ROOT,"Day %d  ·  %02d:%02d",Math.floorDiv(clock,24000)+1,minutes/60,minutes%60);
        }
    }
    private static AttachmentType<Map<String,List<Visit>>> BOOKS;
    static AttachmentType<List<String>> PANEL;
    static void register(){
        BOOKS=AttachmentRegistry.<Map<String,List<Visit>>>builder()
            .persistent(Codec.unboundedMap(Codec.STRING,Visit.CODEC.listOf(0,LIMIT)))
            .buildAndRegister(Identifier.parse("crafttheages:guest_books"));
        PANEL=AttachmentRegistry.<List<String>>builder()
            .syncWith(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),AttachmentSyncPredicate.targetOnly())
            .buildAndRegister(Identifier.parse("crafttheages:guest_page"));
    }
    private static String key(BlockPos pos){return Long.toString(pos.asLong());}
    private static List<Visit> read(ServerLevel w,BlockPos pos){
        return w.getChunkAt(pos).getAttachedOrElse(BOOKS,Map.of()).getOrDefault(key(pos),List.of());
    }
    public static void removed(ServerLevel w,BlockPos pos){
        var chunk=w.getChunkAt(pos);
        var books=chunk.getAttached(BOOKS);
        if(books!=null&&books.containsKey(key(pos))){
            var copy=new HashMap<>(books);
            copy.remove(key(pos));
            if(copy.isEmpty())chunk.removeAttached(BOOKS);
            else chunk.setAttached(BOOKS,Map.copyOf(copy));
        }
        for(var p:w.players()){
            var page=p.getAttached(PANEL);
            if(page!=null&&page.get(2).equals(key(pos)))p.removeAttached(PANEL);
        }
    }
    private static boolean near(ServerPlayer p,BlockPos pos){
        var w=p.level();
        return w==w.getServer().overworld()&&p.isAlive()&&!p.isSleeping()&&p.isWithinBlockInteractionRange(pos,0)
            &&w.hasChunkAt(pos)&&Decor.id(w.getBlockState(pos)).equals("guest_ledger")&&Commerce.mayUseFurniture(p,pos);
    }
    private static String status(ServerPlayer p,List<Visit> visits){
        long today=Law.day(p.level());
        int count=0;
        for(var v:visits)if(Math.floorDiv(v.clock,24000)==today){
            if(v.id.equals(p.getStringUUID()))return "You signed today.";
            count++;
        }
        // Never evict a signature from the current day to make room for a duplicate.
        return count==LIMIT?"Today's page is full.":"";
    }
    static void open(ServerPlayer p,BlockPos pos){
        if(near(p,pos))show(p,pos,"open","");
    }
    private static void show(ServerPlayer p,BlockPos pos,String mode,String feedback){
        var visits=read(p.level(),pos);
        var page=new ArrayList<>(List.of(UUID.randomUUID().toString(),mode,key(pos),status(p,visits),feedback));
        for(var visit:visits)Collections.addAll(page,visit.name,visit.stamp(),visit.note);
        p.setAttached(PANEL,List.copyOf(page));
    }
    private static boolean valid(String note){
        return note.length()<=MAX_NOTE&&note.codePoints().noneMatch(c->c=='§'||Character.isISOControl(c)
            ||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE
            ||Character.getType(c)==Character.LINE_SEPARATOR||Character.getType(c)==Character.PARAGRAPH_SEPARATOR);
    }
    static int run(ServerPlayer p,String[] args){
        var page=p.getAttached(PANEL);
        if(args.length<3||page==null||page.getFirst().isEmpty()||!page.getFirst().equals(args[2]))return 0;
        var pos=BlockPos.of(Long.parseLong(page.get(2)));
        if(!near(p,pos)){p.removeAttached(PANEL);return 0;}
        if(args[1].equals("refresh")&&args.length==3){show(p,pos,"update","");return 1;}
        if(!args[1].equals("sign"))return 0;
        String note=String.join(" ",Arrays.copyOfRange(args,3,args.length)).strip();
        if(!valid(note)){
            show(p,pos,"update","Use up to "+MAX_NOTE+" plain characters.");
            return 0;
        }
        if(note.isEmpty()||p.getTextFilter()==TextFilter.DUMMY)return sign(p,pos,note);
        // Filtering can finish after another visitor signs, the book is removed or its reader leaves.
        var pending=List.of("","pending",key(pos));
        p.setAttached(PANEL,pending);
        p.getTextFilter().processStreamMessage(note).whenCompleteAsync((result,error)->{
            if(p.getAttached(PANEL)!=pending)return;
            if(!near(p,pos)){p.removeAttached(PANEL);return;}
            if(error!=null||result==null||result.isFiltered())show(p,pos,"update","Try another note or sign without one.");
            else sign(p,pos,note);
        },p.level().getServer());
        return 1;
    }
    private static int sign(ServerPlayer p,BlockPos pos,String note){
        var w=p.level();
        var visits=new ArrayList<>(read(w,pos));
        if(!status(p,visits).isEmpty()){show(p,pos,"update","");return 0;}
        if(visits.size()==LIMIT)visits.removeLast();
        visits.addFirst(new Visit(p.getStringUUID(),p.getScoreboardName(),w.getOverworldClockTime(),note));
        var chunk=w.getChunkAt(pos);
        var books=new HashMap<>(chunk.getAttachedOrElse(BOOKS,Map.of()));
        books.put(key(pos),List.copyOf(visits));
        chunk.setAttached(BOOKS,Map.copyOf(books));
        show(p,pos,"update","");
        return 1;
    }
}
