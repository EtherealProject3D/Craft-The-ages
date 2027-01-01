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
    final List<Plan.Lot> roomLots=new ArrayList<>();
    private final List<InnLayout.Room> workshopRooms;
    final List<Hours.Site> premises=new ArrayList<>();
    private List<Seat> seats;
    List<Seat> seats(){return seats==null?(seats=Seat.layout(plan,x,z)):seats;}
    // Inn and street seats still belong to the survey. In pubs, leave game
    // chairs to PatronGames and use the furniture currently on the floor.
    List<Seat> restSeats(ServerLevel level){
        if(plan.restaurant())return Dining.seats(level,this,plan.lots.getFirst());
        if(plan.taverns.isEmpty())return seats();
        var result=new ArrayList<Seat>();
        for(var seat:seats())if(!seat.tavern()||!GameTable.inTavern(this,seat.pos()))result.add(seat);
        for(var lot:plan.taverns)if(level.hasChunkAt(at(lot,0,1,1)))
            result.addAll(Dining.seats(level,this,lot));
        return result;
    }
    final Set<BlockPos> posts=new HashSet<>();
    final List<BlockPos> doors=new ArrayList<>(),stalls=new ArrayList<>();
    final Map<String,BlockPos> gates=new LinkedHashMap<>();
    final Map<Resident.Trade,BlockPos> shops=new EnumMap<>(Resident.Trade.class);
    record Plot(BlockPos sign,int west,int east,int north,int south){
        boolean column(BlockPos pos){
            return pos.getX()>=west&&pos.getX()<=east&&pos.getZ()>=north&&pos.getZ()<=south;
        }
        BlockPos gate(){
            int dx=sign.getX()<west?1:sign.getX()>east?-1:0;
            int dz=sign.getZ()<north?1:sign.getZ()>south?-1:0;
            return sign.offset(-dz,-1,dx);
        }
        boolean inside(BlockPos pos){
            return pos.equals(sign)||column(pos)
                &&pos.getY()>=sign.getY()-6&&pos.getY()<=sign.getY()+30;
        }
    }

    Town(Plan p,int x,int z){
        this.plan=p;this.x=x;this.z=z;
        workshopRooms=p.innWorkshop()?InnLayout.rooms(p.lots.getFirst()):List.of();
        id=x+","+z;
        name=Establishments.town(p);
        for(int side:new int[]{-1,1})for(int offset:new int[]{-1,1})
            stalls.add(new BlockPos(x+4*side+offset,p.base+1,z+3*side));
        for(var g:p.district.gates){
            String name=g.dx()==1?"East":g.dx()==-1?"West":g.dz()==1?"South":"North";
            gates.put(name+" gate",new BlockPos(x+g.dx()*p.wall()+g.dz()*g.shift(),g.y()+1,
                z+g.dz()*p.wall()-g.dx()*g.shift()));
        }
        for(int i=0;i<Math.min(Plan.BUILDINGS,p.lots.size());i++){
            var l=p.lots.get(i);
            shops.put(Resident.Trade.values()[i],at(l,0,1,-1));
            if(i==0)inn(l);
            else premises.add(new Hours.Site(l,Resident.Trade.values()[i],0));
        }
        for(var l:p.inns)inn(l);
        for(var l:p.taverns){
            shops.putIfAbsent(TAVERN,at(l,0,1,-1));
            premises.add(new Hours.Site(l,TAVERN,0));
        }
        for(var site:p.district.sites){
            var l=site.lot();
            if(site.use()==District.Use.PLOT){
                var a=at(l,-l.span(),0,0);var b=at(l,l.span(),0,l.depth());
                posts.add(at(l,1,2,0));
                posts.add(at(l,1,1,0));
                plots.add(new Plot(at(l,1,2,-1),Math.min(a.getX(),b.getX()),Math.max(a.getX(),b.getX()),
                    Math.min(a.getZ(),b.getZ()),Math.max(a.getZ(),b.getZ())));
            }else if(site.use()!=District.Use.CEMETERY){
                int start=switch(site.use()){
                    case FARMSTEAD,COOP,FISHERY->3;
                    case SAWMILL,TANNERY->2;
                    default->0;
                };
                var role=Resident.Trade.valueOf(site.use().name());
                shops.putIfAbsent(role,at(l,0,1,start-1));
                premises.add(new Hours.Site(l,role,start));
            }
        }
    }
    private void inn(Plan.Lot l){
        premises.add(new Hours.Site(l,INNKEEPER,0));
        if(plan.innWorkshop()){
            // Keep bed feet, doors, and rental keys in the same order as the signs.
            for(var room:workshopRooms){
                roomLots.add(l);
                rooms.add(at(l,room.bedU(),room.h(),room.bedV()));
                doors.add(at(l,room.side()*3,room.h(),room.door()));
            }
            return;
        }
        int side=l.style()%2==0?1:-1;
        for(int v:new int[]{3,l.depth()/2+2})if(v+1<l.depth()){
            roomLots.add(l);
            rooms.add(at(l,side*(l.span()-1),5,v));
            doors.add(at(l,side*Architecture.roomWall(plan,l),5,v));
        }
    }
    InnLayout.Room workshopRoom(int i){return workshopRooms.get(i);}
    boolean inWorkshopRoom(int i,BlockPos pos){
        var room=workshopRoom(i);
        var l=roomLots.get(i);
        int h=pos.getY()-l.y()-room.h();
        int u=Hours.u(this,l,pos)*room.side(),v=Hours.v(this,l,pos);
        return h>=0&&h<3&&u>3&&u<l.span()&&v>room.start()&&v<room.end();
    }
    int innRoom(BlockPos desk){
        for(int i=0;i<roomLots.size();i++){
            var l=roomLots.get(i);
            int u=Hours.u(this,l,desk),v=Hours.v(this,l,desk);
            if(Math.abs(u)<=l.span()&&v>=0&&v<=l.depth())return i;
        }
        return -1;
    }
    BlockPos at(Plan.Lot l,int u,int h,int v){return new BlockPos(x+l.X(u,v),l.y()+h,z+l.Z(u,v));}
    static Town find(ServerLevel w,BlockPos pos){
        if(w!=w.getServer().overworld()||!w.hasChunkAt(pos))return null;
        var preview=Design.find(w,pos);
        if(preview!=null)return preview;
        var start=w.structureManager().getStructureWithPieceAt(pos,h->h.value() instanceof MarketTown);
        for(var piece:start.getPieces())if(piece instanceof TownPiece t&&t.plan.layout>=10&&t.plan.district!=null)return t.town();
        return null;
    }
    boolean board(BlockPos p){
        return !plan.innWorkshop()&&p.getY()==plan.base+2&&p.getZ()==z+3&&Math.abs(p.getX()-x+4)<=1;
    }
    int room(BlockPos pos){
        for(int i=0;i<doors.size();i++){
            var door=doors.get(i);
            if(door.equals(pos)||door.above().equals(pos))return i;
            if(plan.innWorkshop()){
                var r=workshopRoom(i);
                if(pos.equals(at(roomLots.get(i),r.side()*2,r.h()+1,r.door()-1)))return i;
            }else if(door.above(2).equals(pos)||door.above(2).distSqr(pos)==1)return i;
        }
        return -1;
    }
    int stallAt(BlockPos pos){
        for(int i=0;i<stalls.size();i++){
            var sign=stalls.get(i);
            if(pos.equals(sign)||pos.equals(backing(sign)))return i;
        }
        return -1;
    }
    BlockPos backing(BlockPos sign){return sign.offset(0,0,Integer.signum(sign.getZ()-z));}
    private final Map<Long,Integer> ground=new HashMap<>();
    boolean tunnel(ServerLevel level,BlockPos pos){
        int u=pos.getX()-x,v=pos.getZ()-z;
        // A generated base height stays fixed through landscaping, mining and reloading.
        int original=ground.computeIfAbsent(BlockPos.asLong(u,0,v),key->
            level.getChunkSource().getGenerator().getBaseHeight(pos.getX(),pos.getZ(),
                net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                level,level.getChunkSource().randomState())-1);
        int floor=plan.paving.getOrDefault(new Plan.Point(u,v),original);
        return pos.getY()<=Math.min(floor,original)-10;
    }
    boolean protectedBlock(BlockPos pos){
        if(plan.innWorkshop()){
            for(int i=0;i<workshopRooms.size();i++)if(inWorkshopRoom(i,pos))return true;
            return room(pos)>=0;
        }
        int dx=pos.getX()-x,dz=pos.getZ()-z,h=pos.getY()-plan.base;
        if(dx>=-6&&dx<=-2&&dz==4&&h>=0&&h<=4||board(pos)||stallAt(pos)>=0)return true;
        if(posts.contains(pos))return true;
        for(var lot:plots)if(lot.sign().equals(pos))return true;
        for(var l:roomLots){
            int u=Hours.u(this,l,pos),v=Hours.v(this,l,pos);
            if(u*(l.style()%2==0?1:-1)>=1&&Math.abs(u)<=l.span()&&v>=2&&v<=l.depth()
                    &&pos.getY()>=l.y()+4&&pos.getY()<=l.y()+8)return true;
        }
        return false;
    }
    // A two-block grid of surveyed roads and buildings. No chunk loads or map items.
    private String[] chart;
    String[] chart(){
        if(chart!=null)return chart;
        int r=(plan.radius+1)/2,n=2*r+1;
        char[][] grid=new char[n][n];
        for(var row:grid)Arrays.fill(row,'.');
        for(var pt:plan.paving.keySet())grid[r+Math.floorDiv(pt.z(),2)][r+Math.floorDiv(pt.x(),2)]='r';
        var lots=new ArrayList<>(plan.lots);
        lots.addAll(plan.inns);lots.addAll(plan.taverns);
        for(var site:plan.district.sites)lots.add(site.lot());
        for(var l:lots)for(int v=0;v<=l.depth();v++)for(int u=-l.span();u<=l.span();u++)
            grid[r+Math.floorDiv(l.Z(u,v),2)][r+Math.floorDiv(l.X(u,v),2)]='h';
        for(var gate:gates.values())grid[r+Math.floorDiv(gate.getZ()-z,2)][r+Math.floorDiv(gate.getX()-x,2)]='g';
        var lines=new String[n+1];
        lines[0]=x+", "+z;
        for(int i=0;i<n;i++)lines[i+1]=new String(grid[i]);
        return chart=lines;
    }
    int openPlots(Ledger book){
        if(plan.layout<12)return plots.size();
        return Math.min(plots.size(),plan.district.initialPlots()+book.counts().getOrDefault("works",0)/2);
    }
    int rank(){return plan.size.ordinal();}
    boolean has(Resident.Trade trade){return shops.containsKey(trade);}
    String location(){return name+" ("+x+", "+z+")";}
    String coords(BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
}
