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

// Only the seats in the town plan are public. A nearby staircase is never a bench.
record Seat(BlockPos pos,BlockPos approach,BlockPos exit,boolean tavern){
    private static final Identifier CHAIR=Identifier.parse("mcwfurnitures:chair");
    static final String TAG="crafttheages_seat";

    static List<Seat> layout(Plan p,int cx,int cz){
        if(p.layout<10)return List.of();
        var result=new ArrayList<Seat>();
        for(var place:p.extras){
            var l=place.plot();
            if(place.kind()==Commons.Kind.BENCH){
                for(int u:new int[]{0,-1,1})result.add(new Seat(at(l,cx,cz,u,1),at(l,cx,cz,u,0),null,false));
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
                for(int v:new int[]{l.depth()-4,l.depth()-2})
                    result.add(new Seat(at(l,cx,cz,u,v),at(l,cx,cz,u-side,v),at(l,cx,cz,0,1),true));
            }
            for(var l:p.taverns){
                for(int v:new int[]{3,5,7})
                    result.add(new Seat(at(l,cx,cz,1,v),at(l,cx,cz,0,v),at(l,cx,cz,0,1),true));
                for(int v:new int[]{3,6})
                    result.add(new Seat(at(l,cx,cz,-2,v),at(l,cx,cz,-1,v),at(l,cx,cz,0,1),true));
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
            return town.seats().stream()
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
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("crafttheages")&&(id.getPath().equals("bar_stool")||id.getPath().equals("street_bench"));
    }
    static boolean intact(ServerLevel level,BlockPos pos){
        if(!level.hasChunkAt(pos)||!level.getBlockState(pos.above()).isAir())return false;
        var state=level.getBlockState(pos);
        if(state.is(Blocks.SPRUCE_STAIRS)||customSeat(state))return true;
        var key=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key.getNamespace().equals("mcwfurnitures")&&key.getPath().endsWith("_chair")
            &&state.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
    }

    boolean available(ServerLevel level,Resident who){
        if(!intact(level,pos)||!level.hasChunkAt(approach))return false;
        var area=new AABB(pos);
        if(!level.getEntities(who,area,e->e.isVehicle()||e instanceof LivingEntity&&!e.isSpectator()).isEmpty())return false;
        return who.claims(pos)||level.getEntitiesOfClass(Resident.class,area.inflate(42),
            r->r!=who&&r.claims(pos)).isEmpty();
    }

    boolean sit(ServerLevel level,Resident who){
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
        if(tavern)mount.addTag("crafttheages_tavern");
        if(!level.addFreshEntity(mount))return false;
        if(!who.startRiding(mount)){
            mount.discard();
            return false;
        }
        who.setYRot(view.toYRot());
        who.setYBodyRot(view.toYRot());
        who.setYHeadRot(view.toYRot());
        return true;
    }
}
