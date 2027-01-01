package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;

// Use the survey outside taverns. Never treat an arbitrary staircase as a bench.
record Seat(BlockPos pos,BlockPos approach,BlockPos exit,boolean tavern,boolean game){
    Seat(BlockPos pos,BlockPos approach,BlockPos exit,boolean tavern){
        this(pos,approach,exit,tavern,false);
    }
    private static final Identifier CHAIR=Identifier.parse("mcwfurnitures:chair");
    static final String TAG="crafttheages_seat";

    static List<Seat> layout(Plan p,int cx,int cz){
        if(p.layout<10)return List.of();
        var result=new ArrayList<Seat>();
        if(p.innWorkshop()){
            var l=p.lots.getFirst();
            var exit=at(l,cx,cz,0,1);
            for(var chair:InnLayout.seats(l)){
                var pos=at(l,cx,cz,chair.u(),chair.v());
                var approach=at(l,cx,cz,chair.u()-chair.du(),chair.v()-chair.dv());
                result.add(new Seat(pos,approach,exit,true));
            }
            return List.copyOf(result);
        }
        for(var place:p.extras){
            var l=place.plot();
            if(place.kind()==Commons.Kind.BENCH){
                for(int u:p.layout>=16?new int[]{0}:new int[]{0,-1,1})result.add(new Seat(at(l,cx,cz,u,1),at(l,cx,cz,u,0),null,false));
            }else if(place.kind()==Commons.Kind.GREEN){
                for(int s:new int[]{-1,1})for(int v:new int[]{2,4})
                    result.add(new Seat(at(l,cx,cz,2*s,v),at(l,cx,cz,s,v),at(l,cx,cz,0,0),false));
            }
        }
        if(p.layout>=15){
            var inns=new ArrayList<>(p.inns);
            if(!p.lots.isEmpty())inns.add(p.lots.getFirst());
            for(var l:inns)if(l.span()>=4&&l.depth()>=9){
                int side=l.style()%2==0?1:-1,u=side*(l.span()-2);
                if(p.layout>=16){
                    result.add(new Seat(at(l,cx,cz,-u-side,1),at(l,cx,cz,-u,1),at(l,cx,cz,0,1),true));
                    if(l.span()>4)for(int v:new int[]{l.depth()-6,l.depth()-4})
                        result.add(new Seat(at(l,cx,cz,-u,v),at(l,cx,cz,side-u,v),at(l,cx,cz,0,1),true));
                }
                for(int v:new int[]{l.depth()-4,l.depth()-2})
                    result.add(new Seat(at(l,cx,cz,u,v),at(l,cx,cz,u-side,v),at(l,cx,cz,0,1),true));
            }
            for(var l:p.taverns){
                var exit=at(l,cx,cz,0,1);
                boolean grandStone=p.grandStone(l);
                boolean workshop=p.layout>=Plan.WORKSHOP_REVISION;
                int theme=p.pub(l);
                for(int v:p.stools(l))
                    result.add(new Seat(at(l,cx,cz,1,v),at(l,cx,cz,0,v),exit,true));
                var boards=p.boards(l);
                for(int i=0;i<boards.length;i++){
                    int v=boards[i];
                    result.add(new Seat(at(l,cx,cz,-2,v),at(l,cx,cz,-1,v),exit,true,true));
                    // A booth has an end chair. Standard tables have a second
                    // seat by the wall, reached past the side of the table.
                    if(p.board(l,v)==-4)
                        result.add(new Seat(at(l,cx,cz,-4,v-1),at(l,cx,cz,-3,v-1),exit,true,true));
                    else if(grandStone)
                        result.add(new Seat(at(l,cx,cz,-4,v),at(l,cx,cz,-5,v),exit,true,true));
                    else{
                        // At paired boards the second chair must use the far aisle.
                        // The stone taproom also has firewood just before row 6.
                        int side=(i>0&&boards[i-1]==v-1||theme==2&&v==6)?1:-1;
                        result.add(new Seat(at(l,cx,cz,-4,v),at(l,cx,cz,-4,v+side),exit,true,true));
                    }
                }
                if(p.layout<16)continue;
                // Diners use the aisle on their own side of each supper table.
                if(l.depth()==14)for(int side:new int[]{-1,1})for(int v:new int[]{11,13}){
                    if(grandStone&&side<0||p.refittedAlehouse(l)&&side>0)continue;
                    result.add(new Seat(at(l,cx,cz,3*side,v),at(l,cx,cz,2*side,v),exit,true));
                    result.add(new Seat(at(l,cx,cz,4*side,v),at(l,cx,cz,5*side,v),exit,true));
                }
                if(grandStone){
                    // Row 11 runs behind the entire six-seat bench.
                    for(int u=-4;u<=-2;u++)for(int side:new int[]{-1,1})
                        result.add(new Seat(at(l,cx,cz,u,9+side),at(l,cx,cz,u,9+2*side),exit,true));
                    if(workshop){
                        // The wall table has two end seats and two facing the wall.
                        // Each diner has an adjacent aisle clear of the hearth.
                        for(int u=-5;u<=-2;u++){
                            int v=u==-5||u==-2?13:12;
                            result.add(new Seat(at(l,cx,cz,u,v),at(l,cx,cz,u,v-1),exit,true));
                        }
                    }else for(int v:new int[]{12,13})for(int side:new int[]{-1,1})
                        result.add(new Seat(at(l,cx,cz,-3+side,v),at(l,cx,cz,-3+2*side,v),exit,true));
                }
                if(workshop&&l.depth()==14&&theme==4)
                    for(int u:new int[]{-1,1})
                        result.add(new Seat(at(l,cx,cz,u,12),at(l,cx,cz,u,11),exit,true));
                if(l.depth()==11)switch(theme){
                    case 0 -> {
                        if(p.longTrestle(l)){
                            for(int v:new int[]{7,8}){
                                result.add(new Seat(at(l,cx,cz,-4,v),at(l,cx,cz,-4,v==7?6:9),exit,true));
                                result.add(new Seat(at(l,cx,cz,-2,v),at(l,cx,cz,-1,v),exit,true));
                            }
                        }else for(int u=-4;u<=-2;u++)
                            result.add(new Seat(at(l,cx,cz,u,9),at(l,cx,cz,u,8),exit,true));
                    }
                    case 1 -> {for(int v:new int[]{8,10})
                        result.add(new Seat(at(l,cx,cz,-3,v),at(l,cx,cz,-2,v),exit,true));}
                    case 2 -> {
                        result.add(new Seat(at(l,cx,cz,-4,8),at(l,cx,cz,-4,9),exit,true));
                        result.add(new Seat(at(l,cx,cz,-2,8),at(l,cx,cz,-1,8),exit,true));
                    }
                    case 3 -> {
                        if(workshop){
                            result.add(new Seat(at(l,cx,cz,-4,9),at(l,cx,cz,-4,8),exit,true));
                            result.add(new Seat(at(l,cx,cz,-2,9),at(l,cx,cz,-1,9),exit,true));
                        }else for(int v=8;v<=10;v++)
                            result.add(new Seat(at(l,cx,cz,-4,v),at(l,cx,cz,-3,v),exit,true));
                    }
                    case 4 -> {
                        for(int u:workshop?new int[]{-4,-2,-1,1}:new int[]{-2,2})
                            result.add(new Seat(at(l,cx,cz,u,10),at(l,cx,cz,u,9),exit,true));
                    }
                }
            }
        }else if(!p.lots.isEmpty()){
            var inn=p.lots.getFirst();
            if(inn.span()>=4&&inn.depth()>=9){
                int side=inn.style()%2==0?1:-1,table=-side*(inn.span()-2);
                for(int v=2;v<=inn.depth()-4;v+=3)for(int end:new int[]{-1,1})
                    result.add(new Seat(at(inn,cx,cz,table,v+end),at(inn,cx,cz,table+side,v+end),at(inn,cx,cz,0,1),true));
            }
        }
        return List.copyOf(result);
    }
    private static BlockPos at(Plan.Lot l,int cx,int cz,int u,int v){
        return new BlockPos(cx+l.X(u,v),l.y()+1,cz+l.Z(u,v));
    }

    static List<Seat> nearby(ServerLevel level,BlockPos square,boolean visitInn){
        if(!level.hasChunkAt(square))return List.of();
        var town=Town.find(level,square);
        if(town!=null){
            return town.restSeats(level).stream()
                .filter(s->s.approach.distSqr(square)<=(s.tavern&&visitInn?40*40:16*16))
                .filter(s->!s.tavern||town.plan.layout<15||Hours.open(Resident.Trade.TAVERN,level)
                    ||town.innRoom(s.pos)>=0)
                .sorted(Comparator.comparingInt((Seat s)->s.tavern==visitInn?0:1)
                    .thenComparingDouble(s->s.approach.distSqr(square))).toList();
        }
        return List.of();
    }

    static boolean mount(Entity vehicle){
        return vehicle instanceof BenchSeat||vehicle!=null&&CHAIR.equals(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()));
    }

    static boolean customSeat(net.minecraft.world.level.block.state.BlockState state){
        return switch(ages.Decor.id(state)){
            case "bar_stool","street_bench","armchair" -> true;
            default -> false;
        };
    }
    static boolean intact(ServerLevel level,BlockPos pos){
        if(!level.hasChunkAt(pos)||!level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty())return false;
        var state=level.getBlockState(pos);
        if(state.is(Blocks.SPRUCE_STAIRS)||customSeat(state))return true;
        return modChair(state);
    }
    static boolean modChair(net.minecraft.world.level.block.state.BlockState state){
        var key=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key.getNamespace().equals("mcwfurnitures")&&key.getPath().endsWith("_chair")
            &&state.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
    }
    static boolean furniture(ServerLevel w,BlockPos pos){
        if(!w.hasChunkAt(pos))return false;
        var state=w.getBlockState(pos);
        return (customSeat(state)||modChair(state))&&intact(w,pos);
    }
    static BlockPos facing(ServerLevel w,BlockPos chair){
        return chair.relative(w.getBlockState(chair).getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    // A walking patron reserves the seat, not its approach. Recheck the actual
    // mount and the live reservation on use, including player/NPC races.
    private static final Map<ServerLevel,Map<BlockPos,java.lang.ref.WeakReference<Resident>>> reservations=new WeakHashMap<>();
    void reserve(ServerLevel level,Resident who){
        reservations.computeIfAbsent(level,key->new HashMap<>()).put(pos,new java.lang.ref.WeakReference<>(who));
    }
    static boolean available(ServerLevel level,BlockPos pos,LivingEntity who){
        if(!who.isAlive()||who.isPassenger()||who.isSpectator()||!intact(level,pos)
                ||Games.reserved(level,pos,who)||BarService.dirty(level,pos))return false;
        var map=reservations.get(level);
        if(map!=null){
            var ref=map.get(pos);
            var other=ref==null?null:ref.get();
            if(other!=null&&other.isAlive()&&other.claims(pos)){
                // Walkers yield to a player who has already reached an empty seat.
                if(other!=who&&!(who instanceof net.minecraft.world.entity.player.Player))return false;
            }else if(ref!=null)map.remove(pos);
        }
        return level.getEntities(who,new AABB(pos).deflate(.08),
            e->e.isVehicle()||e instanceof LivingEntity&&!e.isSpectator()).isEmpty();
    }
    boolean available(ServerLevel level,Resident who){
        // Casual diners skip game seats. PatronGames assigns both chairs together.
        return (!game||Games.playing(who))&&level.hasChunkAt(approach)&&available(level,pos,who);
    }

    boolean sit(ServerLevel level,Resident who){return sit(level,pos,who,tavern);}
    static boolean sit(ServerLevel level,BlockPos pos,LivingEntity who,boolean tavern){
        if(who instanceof net.minecraft.server.level.ServerPlayer p&&!p.isPassenger()){
            if(BarService.dirty(level,pos))return false;
            PatronGames.takeBoard(level,pos,p);
        }
        if(!available(level,pos,who))return false;
        var state=level.getBlockState(pos);
        var view=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        boolean stairs=state.is(Blocks.SPRUCE_STAIRS);
        if(stairs)view=view.getOpposite();
        boolean custom=customSeat(state);
        EntityType<?> type=stairs||custom?TownPreview.SEAT:BuiltInRegistries.ENTITY_TYPE.getOptional(CHAIR).orElse(null);
        if(type==null||!type.canSerialize())return false;
        var mount=type.create(level,EntitySpawnReason.EVENT);
        if(mount==null)return false;
        // A street bench is half a block high. The bar stool seat is three pixels higher.
        double height=stairs||custom?0.66:0.4;
        if(custom&&BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("bar_stool"))height+=3.0/16;
        mount.snapTo(Vec3.atBottomCenterOf(pos).add(0,height,0),view.toYRot(),0);
        mount.addTag(TAG);
        if(custom)mount.addTag("crafttheages_furniture");
        if(tavern)mount.addTag("crafttheages_tavern");
        if(!level.addFreshEntity(mount))return false;
        if(!who.startRiding(mount)){
            mount.discard();
            return false;
        }
        who.setYRot(view.toYRot());
        who.setYBodyRot(view.toYRot());
        who.setYHeadRot(view.toYRot());
        if(who instanceof net.minecraft.server.level.ServerPlayer player)Games.seated(player,pos);
        return true;
    }
}
