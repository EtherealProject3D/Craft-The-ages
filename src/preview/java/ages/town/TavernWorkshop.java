package ages.town;

import ages.TavernPlot;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.world.level.block.Blocks.*;
import static ages.town.Law.tell;

/** An opt-in Superflat survey. Only the floor and layout revision need saving. */
final class TavernWorkshop {
    private TavernWorkshop(){}
    private static final String KEY="workshop";
    private static final int CENTER=-576, PITCH=40, ROW=48;
    private static final Map<ServerLevel,Map<Integer,Town>> bays=new WeakHashMap<>();
    private static int x(int i){return CENTER+PITCH*(i%5-2);}
    private static int z(int i){return ROW*(i/5);}

    private static Town bay(ServerLevel w,int i,int y,int layout){
        return bays.computeIfAbsent(w,k->new HashMap<>()).computeIfAbsent(i,k->{
            // The virtual town centre sits well outside the survey and the mason's clip.
            // Each staff member's own door, work post and bed stay within one survey.
            var lot=new Plan.Lot(0,20,0,1,i>=10?6:5,8+3*(i/5),y,i%5,3,0);
            // A one-tavern hamlet's theme is (seed - 1) modulo five.
            var town=new Town(new Plan(lot,i+1,layout),x(i),z(i)-20);
            town.stalls.clear();
            return town;
        });
    }
    static Town find(ServerLevel w,BlockPos pos){
        int column=Math.floorDiv(pos.getX()-CENTER+PITCH/2,PITCH)+2;
        int row=Math.floorDiv(pos.getZ()+12,ROW);
        if(column<0||column>=5||row<0||row>=3)return null;
        int i=row*5+column;
        if(Math.abs(pos.getX()-x(i))>18||pos.getZ()-z(i)>28)return null;
        var sites=w.getAttachedOrElse(Design.BUILT,Map.of());
        Integer y=sites.get(KEY);
        return y==null?null:bay(w,i,y,sites.get("layout."+KEY));
    }

    static boolean canEdit(ServerPlayer p,Town town){
        var workshop=bays.get(p.level());
        return workshop!=null&&workshop.containsValue(town)&&p.isCreative()
            &&Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    /** Null on success. Re-entry never places a second block, staff member or clock change. */
    static String create(ServerLevel w){
        if(w!=w.getServer().overworld()||!(w.getChunkSource().getGenerator() instanceof FlatLevelSource flat))
            return "The tavern workshop needs a separate Creative Superflat world.";
        var sites=w.getAttachedOrElse(Design.BUILT,Map.of());
        if(sites.containsKey(KEY))return null;
        var layers=flat.settings().getLayers();
        int y=w.getMinY()+layers.size()-1;
        if(layers.size()<3||y+26>=w.getMaxY()||layers.getLast()==null||!layers.getLast().isSolidRender())
            return "Choose a Superflat preset with a solid surface.";

        // Preflight the whole site, including all connecting lanes, before the first write.
        // Nothing below grade is in the mason's clip, even on a thin classic flat world.
        int west=CENTER-102,east=CENTER+102,north=-12,south=ROW*2+28;
        var spawn=w.getRespawnData().pos();
        if(spawn.getX()>=west-24&&spawn.getX()<=east+24&&spawn.getZ()>=north-24&&spawn.getZ()<=south+24)
            return "The workshop is too close to spawn. Choose another Superflat world.";
        var border=w.getWorldBorder();
        if(!border.isWithinBounds(new BlockPos(west,y,north))||!border.isWithinBounds(new BlockPos(east,y,south)))
            return "The workshop would cross the world border.";
        for(int cx=west>>4;cx<=east>>4;cx++)for(int cz=north>>4;cz<=south>>4;cz++)w.getChunk(cx,cz);
        var pos=new BlockPos.MutableBlockPos();
        for(int a=west;a<=east;a++)for(int b=north;b<=south;b++){
            pos.set(a,y,b);
            if(w.getHeight(Heightmap.Types.WORLD_SURFACE,a,b)!=y+1||w.getBlockState(pos)!=layers.getLast()
                ||!w.getBlockState(pos.below()).isSolidRender()||w.getBlockEntity(pos)!=null||Farm.here(w,pos)!=null)
                return "No blocks changed. The workshop needs untouched Superflat ground near "+a+", "+b+".";
        }
        var paths=new Mason(w,new BoundingBox(west,y,north,east,y+4,south),0,0);
        for(int a=CENTER-100;a<=CENTER+100;a+=PITCH)
            for(int b=-10;b<=ROW*2+18;b++)for(int dx=-2;dx<=2;dx++)
                paths.put(a+dx,y,b,Math.abs(dx)==2?POLISHED_ANDESITE:STONE_BRICKS);
        for(int row=0;row<3;row++)for(int a=west;a<=east;a++)for(int dz=-2;dz<=2;dz++)
            paths.put(a,y,ROW*row-10+dz,Math.abs(dz)==2?POLISHED_ANDESITE:STONE_BRICKS);
        for(int i=0;i<TavernPlot.ALL.size();i++){
            int x=x(i),z=z(i);
            var town=bay(w,i,y,Plan.CURRENT);
            entrance(paths,i,x,y,z);
            new Mason(w,new BoundingBox(x-10,y,z-4,x+10,y+26,z+19),town.x,town.z).build(town.plan);
        }
        var copy=new HashMap<>(sites);
        copy.put(KEY,y);copy.put("layout."+KEY,Plan.CURRENT);
        w.setAttached(Design.BUILT,Map.copyOf(copy));
        var clock=w.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        long now=w.getOverworldClockTime();
        w.clockManager().setTotalTicks(clock,now-Math.floorMod(now,24000)+11000);
        return null;
    }

    private static void entrance(Mason m,int i,int x,int y,int z){
        var plot=TavernPlot.ALL.get(i);
        var stripe=switch(i/5){case 0->BRICKS;case 1->DYED_TERRACOTTA.blue();default->DYED_TERRACOTTA.green();};
        for(int a=-5;a<=5;a++)for(int b=-12;b<=-8;b++)
            if(Math.abs(a)==5||b==-12||b==-8)m.put(x+a,y,z+b,stripe);
        for(int b=-7;b<=-1;b++)for(int a=-1;a<=1;a++)m.put(x+a,y,z+b,a==0?SMOOTH_STONE:STONE_BRICKS);
        for(int a:new int[]{-3,3}){
            m.put(x+a,y,z-6,CHISELED_STONE_BRICKS);
            m.put(x+a,y+1,z-6,STONE_BRICKS);
            m.put(x+a,y+2,z-6,DARK_OAK_LOG);
            m.put(x+a,y+3,z-6,LANTERN);
        }
        m.sign(x-3,y+2,z-7,Direction.NORTH,plot.id()+"    "+plot.footprint(),plot.style());
        m.sign(x+3,y+2,z-7,Direction.NORTH,plot.size(),"F7 · Design");
    }

    static int visit(ServerPlayer p,String name){
        var w=p.level();
        boolean tour=name.equalsIgnoreCase(KEY);
        if(!w.getAttachedOrElse(Design.BUILT,Map.of()).containsKey(KEY)){
            if(!tour||!p.isCreative()){
                tell(p,"First create the tavern workshop in Creative with /ages design workshop.");
                return 0;
            }
            String error=create(w);
            if(error!=null){tell(p,error);return 0;}
        }
        int i=tour?0:(Character.toUpperCase(name.charAt(0))-'A')*5+name.charAt(1)-'1';
        var sites=w.getAttached(Design.BUILT);
        int y=sites.get(KEY);
        p.stopRiding();
        p.resetFallDistance();
        var path=new BlockPos(x(i),y,z(i)-10);
        w.getChunkAt(path);
        var landing=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,path);
        p.teleportTo(w,x(i)+.5,landing.getY(),z(i)-9.5,Set.of(),0,-6,false);
        var plot=TavernPlot.ALL.get(i);
        tell(p,plot.id()+" · "+plot.size()+" "+plot.style()+" · "+plot.footprint()+" · Open 16:00–02:00");
        String coins=KEY+".coins."+p.getStringUUID();
        if(p.isCreative()&&!sites.containsKey(coins)){
            var purse=new Purse(p);
            if(purse.give(Purse.NICKEL,64)){
                purse.commit();
                var copy=new HashMap<>(sites);
                copy.put(coins,1);
                w.setAttached(Design.BUILT,Map.copyOf(copy));
                tell(p,"64 nickel for testing. Use F7 to set the time and record your notes.");
            }else tell(p,"Make room and revisit for your test coins.");
        }
        if(tour){
            tell(p,"Choose a tavern. Return visits keep your edits.");
            for(int row=0;row<3;row++){
                var links=new String[5];
                for(int c=0;c<5;c++){
                    String id=TavernPlot.ALL.get(row*5+c).id();
                    links[c]=id+"=design "+id;
                }
                Council.links(p,links);
            }
        }
        return 1;
    }
}
