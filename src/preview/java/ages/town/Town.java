package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import static ages.town.Resident.Trade.*;

// Coordinates come from the saved survey, including in existing preview towns.
final class Town {
    final Plan plan;
    final int x,z;
    final String id,name;
    final List<Plot> plots=new ArrayList<>();
    final List<BlockPos> rooms=new ArrayList<>();
    final Map<Resident.Trade,BlockPos> shops=new EnumMap<>(Resident.Trade.class);
    record Plot(BlockPos sign,int west,int east,int north,int south){
        boolean inside(BlockPos pos){
            return pos.equals(sign)||pos.getX()>=west&&pos.getX()<=east&&pos.getZ()>=north&&pos.getZ()<=south
                &&pos.getY()>=sign.getY()-6&&pos.getY()<=sign.getY()+30;
        }
    }

    Town(Plan p,int x,int z){
        this.plan=p;this.x=x;this.z=z;
        id=x+","+z;
        String[] first={"Ash","Birch","Elder","Thorn","Oak","Fox","Raven","Heather","High","Stone","Alder","Briar","Kings","Willow","Grey","Hart"};
        String[] last={"ford","bridge","stead","wick","mere","field","brook","bury","combe","haven","wood","gate","wall","hall","fell","hill"};
        name=first[(int)(p.seed&15)]+last[(int)((p.seed>>>8)&15)];
        for(int i=0;i<Math.min(Plan.BUILDINGS,p.lots.size());i++){
            var l=p.lots.get(i);
            shops.put(Resident.Trade.values()[i],at(l,0,1,-1));
            if(i==0){
                int side=l.style()%2==0?1:-1;
                for(int v:new int[]{3,l.depth()/2+2})if(v+1<l.depth())rooms.add(at(l,side*(l.span()-1),5,v));
            }
        }
        for(var site:p.district.sites){
            var l=site.lot();
            if(site.use()==District.Use.PLOT){
                var a=at(l,-l.span(),0,0);var b=at(l,l.span(),0,l.depth());
                plots.add(new Plot(at(l,1,2,-1),Math.min(a.getX(),b.getX()),Math.max(a.getX(),b.getX()),
                    Math.min(a.getZ(),b.getZ()),Math.max(a.getZ(),b.getZ())));
            }else if(site.use()!=District.Use.CEMETERY){
                shops.putIfAbsent(Resident.Trade.valueOf(site.use().name()),at(l,0,1,-1));
            }
        }
    }
    BlockPos at(Plan.Lot l,int u,int h,int v){return new BlockPos(x+l.X(u,v),l.y()+h,z+l.Z(u,v));}
    static Town find(ServerLevel w,BlockPos pos){
        if(w!=w.getServer().overworld()||!w.hasChunkAt(pos))return null;
        var start=w.structureManager().getStructureWithPieceAt(pos,h->h.value() instanceof MarketTown);
        for(var piece:start.getPieces())if(piece instanceof TownPiece t&&t.plan.layout>=10&&t.plan.district!=null)return t.town();
        return null;
    }
    boolean board(BlockPos p){
        return p.getY()==plan.base+2&&p.getZ()==z+3&&Math.abs(p.getX()-x+4)<=1;
    }
    int rank(){return plan.size.ordinal();}
    boolean has(Resident.Trade trade){return shops.containsKey(trade);}
    String location(){return name+" ("+x+", "+z+")";}
    String coords(BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
}
