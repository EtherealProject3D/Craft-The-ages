package ages.town;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static ages.town.Law.tell;
import static net.minecraft.world.level.block.Blocks.*;

/** Three independent inn surveys. Opening a plot after the first build only moves the visitor. */
final class InnWorkshop {
    private InnWorkshop(){}
    private static final String KEY="inns";
    private static final int FIRST=-336, PITCH=48, STREET=-11, NORTH=-30;
    private static final List<String> SIZES=List.of("Small","Medium","Grand");
    private static final Map<ServerLevel,Map<Integer,Town>> bays=new WeakHashMap<>();
    private static int x(int i){return FIRST+i*PITCH;}
    static boolean entrance(BlockPos pos){
        if(pos.getZ()!=0)return false;
        for(int i=0;i<SIZES.size();i++)if(pos.getX()==x(i))return true;
        return false;
    }
    private static String id(int i){return (char)('A'+i)+"1";}
    static String title(int i){return id(i)+" · "+SIZES.get(i)+" Inn";}

    private static Town bay(ServerLevel w,int i,int y,int layout,boolean restaurant){
        return bays.computeIfAbsent(w,k->new HashMap<>()).computeIfAbsent(i,k->{
            var lot=new Plan.Lot(0,16,0,1,7+2*i,14+4*i,y,i,3,0);
            var town=new Town(Plan.workshopInn(lot,i,layout,restaurant),x(i),-lot.z());
            town.stalls.clear();
            return town;
        });
    }
    static Town find(ServerLevel w,BlockPos pos){
        int i=Math.floorDiv(pos.getX()-FIRST+PITCH/2,PITCH);
        if(i<0||i>=SIZES.size()||pos.getZ()<NORTH||pos.getZ()>31)return null;
        var sites=w.getAttachedOrElse(Design.BUILT,Map.of());
        boolean restaurant=sites.getOrDefault("layout.restaurant",0)>0;
        if(!restaurant&&pos.getZ()<-17)return null;
        Integer y=sites.get(KEY);
        return y==null?null:bay(w,i,y,sites.get("layout."+KEY),restaurant);
    }
    static boolean canEdit(ServerPlayer p,Town town){
        return town.plan.innWorkshop()&&p.isCreative()
            &&Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    private static String create(ServerLevel w,FlatLevelSource flat){
        var sites=w.getAttachedOrElse(Design.BUILT,Map.of());
        var layers=flat.settings().getLayers();
        int y=w.getMinY()+layers.size()-1;
        int west=x(0)-20,east=x(2)+20,north=NORTH,south=28;
        if(layers.size()<3||y+30>=w.getMaxY()||layers.getLast()==null||!layers.getLast().isSolidRender())
            return "Choose a Superflat preset with a solid surface.";
        var spawn=w.getRespawnData().pos();
        if(spawn.getX()>=west-24&&spawn.getX()<=east+24&&spawn.getZ()>=north-24&&spawn.getZ()<=south+24)
            return "The inn workshop would overlap spawn. Choose a separate Creative Superflat world.";
        var border=w.getWorldBorder();
        if(!border.isWithinBounds(new BlockPos(west,y,north))||!border.isWithinBounds(new BlockPos(east,y,south)))
            return "The inn workshop would cross the world border.";
        // Survey the entire footprint before placing anything. Never dig below the top layer.
        for(int cx=west>>4;cx<=east>>4;cx++)for(int cz=north>>4;cz<=south>>4;cz++)w.getChunk(cx,cz);
        var pos=new BlockPos.MutableBlockPos();
        for(int a=west;a<=east;a++)for(int b=north;b<=south;b++){
            pos.set(a,y,b);
            if(w.getHeight(Heightmap.Types.WORLD_SURFACE,a,b)!=y+1||w.getBlockState(pos)!=layers.getLast()
                ||!w.getBlockState(pos.below()).isSolidRender()||w.getBlockEntity(pos)!=null||Farm.here(w,pos)!=null)
                return "No blocks changed. The inn workshop needs untouched Superflat ground near "+a+", "+b+".";
        }
        var road=new Mason(w,new BoundingBox(west,y,north,east,y+5,south),0,0);
        for(int a=west;a<=east;a++)for(int b=-2;b<=2;b++)
            road.put(a,y,STREET+b,Math.abs(b)==2?POLISHED_ANDESITE:STONE_BRICKS);
        for(int i=0;i<SIZES.size();i++){
            var town=bay(w,i,y,Plan.CURRENT,true);
            int x=x(i);
            new Mason(w,new BoundingBox(x-18,y,-5,x+18,y+30,south),town.x,town.z).build(town.plan);
            for(int u=-1;u<=1;u++)for(int v=STREET+2;v<=-4;v++)
                road.put(x+u,y,v,u==0?SMOOTH_STONE:STONE_BRICKS);
            InnStaff.build(w,town);
            for(int side:new int[]{-1,1}){
                int a=x+side*4;
                road.put(a,y,-6,CHISELED_STONE_BRICKS);
                road.put(a,y+1,-6,STONE_BRICKS);
                road.put(a,y+2,-6,DARK_OAK_LOG);
                road.put(a,y+3,-6,LANTERN);
                if(side<0)road.sign(a,y+2,-7,Direction.NORTH,id(i),SIZES.get(i)+" Inn");
                else road.sign(a,y+2,-7,Direction.NORTH,town.rooms.size()+" rooms","Inn Workshop");
            }
        }
        var copy=new HashMap<>(sites);
        copy.put(KEY,y);copy.put("layout."+KEY,Plan.CURRENT);
        copy.put("layout.restaurant",1);
        w.setAttached(Design.BUILT,Map.copyOf(copy));
        return null;
    }

    // Design.visit checks dimension, game mode, command permission and terrain type.
    static int visit(ServerPlayer p,String name){
        var w=p.level();
        boolean tour=name.equalsIgnoreCase(KEY);
        if(!w.getAttachedOrElse(Design.BUILT,Map.of()).containsKey(KEY)){
            if(!tour||!p.isCreative()){
                tell(p,"First create the inn workshop in Creative with /ages design inns.");
                return 0;
            }
            var error=create(w,(FlatLevelSource)w.getChunkSource().getGenerator());
            if(error!=null){tell(p,error);return 0;}
        }
        int i=tour?0:Character.toUpperCase(name.charAt(3))-'A';
        var sites=w.getAttached(Design.BUILT);
        var path=new BlockPos(x(i),sites.get(KEY),STREET);
        w.getChunkAt(path);
        var landing=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,path);
        p.stopRiding();
        p.resetFallDistance();
        p.teleportTo(w,x(i)+.5,landing.getY(),STREET+.5,Set.of(),0,-14,false);
        String coins=KEY+".coins."+p.getStringUUID();
        if(p.isCreative()&&!sites.containsKey(coins)){
            var purse=new Purse(p);
            if(purse.give(Purse.NICKEL,64)){
                purse.commit();
                var copy=new HashMap<>(sites);
                copy.put(coins,1);
                w.setAttached(Design.BUILT,Map.copyOf(copy));
                tell(p,"64 nickel for testing. Hold V to inspect blocks and choose a hotbar slot.");
            }else tell(p,"Free a slot and revisit to get your test coins.");
        }
        tell(p,title(i)+" · Restaurant hours 06:00–22:00 · Return visits keep your edits.");
        Council.links(p,"A1 Small=design innA1","B1 Medium=design innB1","C1 Grand=design innC1");
        return 1;
    }
}
