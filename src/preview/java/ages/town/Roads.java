package ages.town;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import static net.minecraft.world.level.block.Blocks.*;

final class Roads {
    // Evaluate in world coordinates so neighbouring chunks agree on the trail
    // without loading one another. Leave cliffs, deep water and structures alone.
    static int bend(int along){return (int)Math.round(10*Math.sin(along/47.0)+4*Math.cos(along/21.0));}
    static int distance(int lateral,int along){return Math.abs(Math.floorMod(lateral-bend(along),384)-192);}
    private static final Map<ServerLevel,Deque<BlockPos>> pending=new WeakHashMap<>();
    private record Lane(boolean north,int band,int along){
        BlockPos at(int y,int side){
            int across=band+bend(along)+side;
            return new BlockPos(north?across:along,y,north?along:across);
        }
        Lane next(int delta){return new Lane(north,band,along+delta);}
    }
    // Only span newly surveyed road tiles. Never reopen existing terrain or load
    // a neighbour from CHUNK_LOAD. A short delay lets both banks arrive.
    private static final Map<ServerLevel,Set<Lane>> surveys=new WeakHashMap<>();
    private static final Map<ServerLevel,Map<net.minecraft.world.level.ChunkPos,Long>> freshRoads=new WeakHashMap<>();
    private static boolean recent(ServerLevel w,BlockPos pos){
        var stamp=freshRoads.get(w).get(net.minecraft.world.level.ChunkPos.containing(pos));
        return stamp!=null&&w.getGameTime()-stamp<100&&w.hasChunkAt(pos);
    }
    private static void crossing(ServerLevel w,Lane start){
        var bank=start.at(0,0);
        if(!recent(w,bank))return;
        int y=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bank).getY()-1;
        if(!w.getBlockState(bank.atY(y)).is(DIRT_PATH))return;
        int low=y;
        for(int gap=1;gap<=13;gap++){
            var point=start.next(gap).at(0,0);
            if(!recent(w,point)||!w.getChunkAt(point).getAllReferences().isEmpty())return;
            int h=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,point).getY()-1;
            if(h>=y-1){
                if(gap<2||low>y-3||h>y+1||!w.getBlockState(point.atY(h)).is(DIRT_PATH))return;
                for(int i=1;i<gap;i++)for(int side=-1;side<=1;side++){
                    var pos=start.next(i).at(y,side);
                    if(!recent(w,pos)||!w.getChunkAt(pos).getAllReferences().isEmpty())return;
                    for(int k=0;k<=2;k++){
                        var state=w.getBlockState(pos.above(k));
                        if(!state.isAir()&&!state.is(SHORT_GRASS)&&!state.is(WATER)
                                &&!(k==0&&(state.is(DIRT_PATH)||state.is(COARSE_DIRT)||state.is(GRASS_BLOCK))))return;
                    }
                }
                for(int i=1;i<gap;i++)for(int side=-1;side<=1;side++){
                    var pos=start.next(i).at(y,side);
                    w.setBlock(pos,OAK_PLANKS.defaultBlockState(),2);
                    if(side!=0&&(i==1||i==gap-1||i%5==0)){
                        for(int down=1;down<=18&&pos.getY()-down>w.getMinY();down++){
                            var foot=pos.below(down);
                            var state=w.getBlockState(foot);
                            if(!state.isAir()&&!state.is(WATER))break;
                            w.setBlock(foot,OAK_LOG.defaultBlockState(),2);
                        }
                    }
                }
                return;
            }
            low=Math.min(low,h);
        }
    }
    static void register(){
        ServerChunkEvents.CHUNK_LOAD.register((w,chunk,fresh)->{
            if(!fresh||w!=w.getServer().overworld()||!chunk.getAllReferences().isEmpty())return;
            if(w.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource)return;
            var pos=chunk.getPos();
            int x=pos.getMiddleBlockX(),z=pos.getMiddleBlockZ();
            var origin=w.getRespawnData().pos();
            if(Math.hypot(x-origin.getX(),z-origin.getZ())<720)return;
            if(distance(x,z)>16&&distance(z,x)>16)return;
            freshRoads.computeIfAbsent(w,key->new HashMap<>()).put(pos,w.getGameTime());
            for(int i=0;i<16;i++)for(int j=0;j<16;j++)surface(w,chunk,x-8+i,z-8+j);
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            var w=server.overworld();
            // SignBlockEntity.setText notifies the level. During CHUNK_LOAD that
            // would wait for the very same chunk to finish becoming available.
            var lanes=surveys.get(w);
            if(lanes!=null&&!lanes.isEmpty()){
                for(int n=0;n<96&&!lanes.isEmpty();n++){
                    var lane=lanes.iterator().next();
                    lanes.remove(lane);
                    crossing(w,lane);
                }
            }
            var fresh=freshRoads.get(w);
            if(fresh!=null&&w.getGameTime()%100==0)fresh.values().removeIf(time->w.getGameTime()-time>=100);
            var queue=pending.get(w);
            if(queue!=null)for(int n=0;n<32&&!queue.isEmpty();n++){
                var pos=queue.removeFirst();
                if(w.hasChunkAt(pos)&&w.getBlockEntity(pos) instanceof SignBlockEntity sign)label(w,pos,sign);
            }
            if(w.getGameTime()%200!=0)return;
            for(var p:w.players()){
                if(p.isSpectator())continue;
                var town=Town.find(w,p.blockPosition());
                if(town!=null){Works.advance(w,town);continue;}
                if(Math.floorMod(w.getOverworldClockTime(),24000)>11000||!w.getEntitiesOfClass(Peddler.class,p.getBoundingBox().inflate(96)).isEmpty())continue;
                int x=p.getBlockX(),z=p.getBlockZ();
                boolean north=distance(x,z)<distance(z,x);
                if(Math.min(distance(x,z),distance(z,x))>20)continue;
                int along=(north?z:x)+24;
                int cross=(north?x:z);
                cross=384*Math.floorDiv(cross-bend(north?z:x),384)+192+bend(along);
                var point=new BlockPos(north?cross:along,0,north?along:cross);
                if(!w.hasChunkAt(point))continue;
                var pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,point);
                if(!w.getBlockState(pos.below()).is(DIRT_PATH)||Town.find(w,pos)!=null)continue;
                var trader=Peddler.TYPE.create(w,EntitySpawnReason.EVENT);
                if(trader==null)continue;
                trader.north=north;
                trader.snapTo(pos,north?180:90,0);
                if(w.noCollision(trader))w.addFreshEntity(trader);
            }
        });
    }
    private static void surface(ServerLevel w,LevelChunk chunk,int x,int z){
        int dx=distance(x,z),dz=distance(z,x),d=Math.min(dx,dz);
        boolean marker=d==2&&Math.floorMod(dx<dz?z:x,96)==0;
        if(d>1&&!marker)return;
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15);
        if(y<w.getSeaLevel()-1||y>w.getSeaLevel()+55)return;
        var ground=new BlockPos(x,y,z);
        var soil=chunk.getBlockState(ground);
        var air=chunk.getBlockState(ground.above());
        if(!air.isAir()&&!air.is(SHORT_GRASS))return;
        if(soil.is(WATER)&&!marker){
            int depth=y-chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,x&15,z&15);
            if(depth>0&&depth<=5)chunk.setBlockState(ground,OAK_PLANKS.defaultBlockState(),2);
            return;
        }
        if(!soil.is(GRASS_BLOCK)&&!soil.is(DIRT)&&!soil.is(PODZOL)&&!soil.is(COARSE_DIRT))return;
        if(!air.isAir())chunk.setBlockState(ground.above(),AIR.defaultBlockState(),2);
        if(!marker){
            // The country lane is laid after decoration, outside the town survey.
            // Allow high branches over the road but keep the first three blocks clear.
            for(int h=2;h<=3;h++){
                var pos=ground.above(h);
                var overhead=chunk.getBlockState(pos);
                if(overhead.is(net.minecraft.tags.BlockTags.LEAVES)
                        &&!overhead.getValueOrElse(LeavesBlock.PERSISTENT,true))
                    chunk.setBlockState(pos,AIR.defaultBlockState(),2);
            }
            if(d==0){
                boolean north=dx==0;
                int along=north?z:x;
                var lane=new Lane(north,(north?x:z)-bend(along),along);
                var queue=surveys.computeIfAbsent(w,k->new LinkedHashSet<>());
                queue.add(lane);
                // The other end may be across a chunk seam.
                if(Math.floorMod(along,16)<13)for(int i=1;i<=13;i++)
                    if(Math.floorDiv(along-i,16)!=Math.floorDiv(along,16))queue.add(lane.next(-i));
            }
            chunk.setBlockState(ground,(d==0||Math.floorMod(x*31+z,5)!=0?DIRT_PATH:COARSE_DIRT).defaultBlockState(),2);
            return;
        }
        chunk.setBlockState(ground.above(),OAK_SIGN.defaultBlockState(),2);
        pending.computeIfAbsent(w,k->new ArrayDeque<>()).addLast(ground.above());
    }
    private static void label(ServerLevel w,BlockPos point,SignBlockEntity sign){
        int x=point.getX(),z=point.getZ(),dx=distance(x,z),dz=distance(z,x);
        var target=nearest(w,x,z).stream().findFirst().orElse(null);
        String name=target==null?"Old road":target.claims().get("place");
        int a=target==null?0:target.counts().get("x")-x,b=target==null?0:target.counts().get("z")-z;
        String way=target==null?(dx<dz?"North / South":"East / West"):Region.bearing(a,b)+" "+Math.round(Math.hypot(a,b))+" m";
        var lines=List.<Component>of(Component.literal(name),Component.literal(way),Component.empty(),Component.literal("/ages map"));
        var text=new SignText(lines,lines,net.minecraft.world.item.DyeColor.BLACK,false);
        for(var side:List.of(SignTextSlot.FRONT,SignTextSlot.BACK))sign.setText(text,side);
    }
    static List<Ledger> nearest(ServerLevel w,int x,int z){
        return w.getAttachedOrElse(Commerce.BOOKS,Map.of()).values().stream().filter(b->b.claims().containsKey("place"))
            .sorted(Comparator.comparingDouble(b->Math.hypot(b.counts().get("x")-x,b.counts().get("z")-z))).limit(8).toList();
    }
    static void atlas(ServerPlayer p){
        var towns=nearest(p.level(),p.getBlockX(),p.getBlockZ());
        Law.tell(p,"Regional gazetteer · X "+p.getBlockX()+", Z "+p.getBlockZ()+" · North is -Z");
        if(towns.isEmpty())Law.tell(p,"No towns recorded yet. Follow the country lanes beyond the starting region.");
        if(towns.isEmpty())return;
        // A compact north-up overview in chat. Hover a marker for its address.
        int scale=1;
        for(var b:towns)scale=Math.max(scale,(Math.max(Math.abs(b.counts().get("x")-p.getBlockX()),
            Math.abs(b.counts().get("z")-p.getBlockZ()))+2)/3);
        var cells=new String[7][7];
        for(var b:towns){
            int x=3+Math.round((b.counts().get("x")-p.getBlockX())/(float)scale);
            int z=3+Math.round((b.counts().get("z")-p.getBlockZ())/(float)scale);
            String address=Region.directions(b,p.getBlockX(),p.getBlockZ())+" · "+b.counts().get("x")+", "+b.counts().get("z");
            cells[z][x]=cells[z][x]==null?address:cells[z][x]+"\n"+address;
            Law.tell(p,address);
        }
        Law.tell(p,"North ↑   ·   "+scale+" blocks per square   ·   Blue marks your position");
        for(int z=0;z<7;z++){
            var row=Component.empty();
            for(int x=0;x<7;x++){
                String title=cells[z][x];
                int color=x==3&&z==3?0x62dbfa:title==null?0x4d7163:0xffce73;
                row.append(Component.literal("■ ").withStyle(s->{
                    var style=s.withColor(color);
                    return title==null?style:style.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal(title)));
                }));
            }
            p.sendSystemMessage(row);
        }
    }
}
