package ages.town;

import ages.Decor;
import com.mojang.serialization.Codec;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static ages.town.Law.tell;

/** Explicit superflat exhibits. Returning to a bay preserves edits and the clock. */
final class Design {
    static final AttachmentType<Map<String,Integer>> BUILT=AttachmentRegistry.<Map<String,Integer>>builder()
        .persistent(Codec.unboundedMap(Codec.STRING,Codec.INT)).buildAndRegister(Identifier.parse("crafttheages:exhibits"));
    static void register(){} // Register before the first save is loaded.
    private static final Map<ServerLevel,Map<Integer,Town>> cache=new WeakHashMap<>();
    private static final int PITCH=192;
    private static final List<String> names=List.of("blocks","hamlet","village","market","borough","city");
    private static final List<String> details=List.of("square","street","court","tavern","tavern2","tavern3","games","inn","bakery","forge","gate","homes","view");
    static Town find(ServerLevel w,BlockPos pos){
        if(!(w.getChunkSource().getGenerator() instanceof FlatLevelSource))return null;
        if(pos.getX()<0){
            var inn=InnWorkshop.find(w,pos);
            return inn!=null?inn:TavernWorkshop.find(w,pos);
        }
        if(Math.abs(pos.getZ())>75)return null;
        int bay=Math.floorDiv(pos.getX()+PITCH/2,PITCH)-2;
        if(bay<=0||bay>=names.size())return null;
        Integer floor=w.getAttachedOrElse(BUILT,Map.of()).get(names.get(bay));
        if(floor==null)return null;
        var t=get(w,bay,floor);
        return Math.max(Math.abs(pos.getX()-t.x),Math.abs(pos.getZ()))<=t.plan.radius?t:null;
    }
    private static Town get(ServerLevel w,int bay,int y){
        return cache.computeIfAbsent(w,key->new HashMap<>()).computeIfAbsent(bay,key->{
            var size=District.Size.values()[key];
            int d=2*size.radius/Plan.STEP+1;
            int[] plane=new int[d*d];
            Arrays.fill(plane,y);
            // Build 1 recorded only the floor. Never reinterpret those exhibits
            // using a different plan when the save is opened with a newer build.
            var sites=w.getAttachedOrElse(BUILT,Map.of());
            String name=names.get(key);
            int layout=sites.getOrDefault("layout."+name,sites.containsKey(name)?15:Plan.CURRENT);
            return new Town(new Plan(plane,2,y-3,layout,size),(key+2)*PITCH,0);
        });
    }
    static int visit(ServerPlayer p,String name){
        var w=p.level();
        if(!Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack())
                ||!(p.isCreative()||p.isSpectator())){
            tell(p,"Design visits require Creative or Spectator and permission to teleport.");return 0;
        }
        if(!(w.getChunkSource().getGenerator() instanceof FlatLevelSource flat)){
            tell(p,"Create a separate Superflat world with commands enabled for the town tour.");return 0;
        }
        if(name.isEmpty()){
            tell(p,"First visits build a permanent exhibit on untouched flat ground. Return visits keep edits.");
            Council.links(p,"Block hall=design blocks","Hamlet=design hamlet","Village=design village","Market=design market","Borough=design borough","City=design city");
            Council.links(p,"Guild street=design street","Court=design court","Tavern=design tavern","Inn=design inn","Bakery=design bakery","Homes=design homes");
            Council.links(p,"Tavern I=design tavern","Tavern II=design tavern2","Tavern III=design tavern3");
            Council.links(p,"Tavern workshop · A1–C5=design workshop");
            Council.links(p,"Inn workshop · A1–C1=design inns");
            return 1;
        }
        if(name.equalsIgnoreCase("inns")||name.matches("(?i)inn[a-c]1"))return InnWorkshop.visit(p,name);
        if(name.equalsIgnoreCase("workshop")||name.matches("[A-Ca-c][1-5]"))return TavernWorkshop.visit(p,name);
        int bay=details.contains(name)?5:names.indexOf(name);
        if(bay<0){tell(p,"Use /ages design for the tour.");return 0;}
        int x=(bay+2)*PITCH;
        String key=names.get(bay);
        Map<String,Integer> sites=w.getAttachedOrElse(BUILT,Map.of());
        int y=sites.getOrDefault(key,w.getMinY()+flat.settings().getLayers().size()-1);
        if(y==0||y<w.getMinY()+2||y+30>=w.getMaxY()){
            tell(p,"Choose the classic Superflat preset with a solid grass surface.");return 0;
        }
        Town t=bay==0?null:get(w,bay,y);
        if(!sites.containsKey(key)){
            int r=t==null?25:t.plan.radius;
            if(t!=null&&(t.plan.district==null||!t.plan.district.viable()))return 0;
            var layers=flat.settings().getLayers();
            for(int cx=(x-r)>>4;cx<=(x+r)>>4;cx++)for(int cz=(-r)>>4;cz<=(r>>4);cz++)
                w.getChunk(cx,cz);
            var pos=new BlockPos.MutableBlockPos();
            for(int a=x-r;a<=x+r;a++)for(int b=-r;b<=r;b++){
                if(!w.getWorldBorder().isWithinBounds(pos.set(a,y,b))||
                    w.getHeight(Heightmap.Types.WORLD_SURFACE,a,b)!=y+1||
                    !w.getBlockState(pos).isSolidRender()||w.getBlockState(pos)!=layers.getLast()
                    ||!w.getBlockState(pos.below()).isSolidRender()||w.getBlockEntity(pos)!=null){
                    tell(p,"No blocks changed. The exhibit needs clear, unmodified Superflat ground near "+a+", "+b+".");return 0;
                }
            }
            // The untouched plane is already a foundation. Keep subsurface
            // blocks, including the bedrock layer on classic flat, intact.
            var m=new Mason(w,new BoundingBox(x-r,y,-r,x+r,w.getMaxY(),r),x,0);
            if(t==null)gallery(m,y);else m.build(t.plan);
            var copy=new HashMap<>(sites);copy.put(key,y);copy.put("layout."+key,Plan.CURRENT);w.setAttached(BUILT,Map.copyOf(copy));
        }
        if(t==null)move(p,x,y+1,-20,0,0);
        else {
            var q=t.plan;
            var l=switch(name){
                case "street","court"->q.lots.get(4);
                case "tavern","games"->q.taverns.getFirst();
                case "tavern2"->q.taverns.get(1);
                case "tavern3"->q.taverns.get(2);
                case "inn"->q.lots.getFirst();
                case "bakery"->q.lots.get(5);
                case "forge"->q.lots.get(1);
                default->null;
            };
            if(l!=null){
                int v=switch(name){case "street"->-5;case "court"->11;case "forge"->-l.gap();case "tavern","tavern2","tavern3","inn","bakery","games"->2;default->-2;};
                int u=switch(name){case "games"->-2;case "street"->10;case "court"->11;default->0;};
                float yaw=(float)Math.toDegrees(Math.atan2(-l.dx(),l.dz()));
                move(p,x+l.X(u,v),y+1,l.Z(u,v),yaw+(name.equals("court")?98:name.equals("street")?67:name.equals("games")?43:0),
                    switch(name){case "games"->35;case "street"->-14;case "forge"->-19;case "court"->-9;default->0;});
            }else if(name.equals("homes")&&q.layout>=16){
                var plot=q.district.sites.stream().filter(site->site.use()==District.Use.PLOT).findFirst().orElseThrow().lot();
                move(p,x+plot.X(0,-3),y+1,plot.Z(0,-3),(float)Math.toDegrees(Math.atan2(-plot.dx(),plot.dz()))+10,-2);
            }else if(name.equals("gate")||name.equals("homes")){
                var g=q.district.gates.getFirst();
                int d=q.wall()+(q.layout>=16?6:name.equals("homes")?6:15);
                move(p,x+g.dx()*d+g.dz()*g.shift(),y+1,g.dz()*d-g.dx()*g.shift(),
                    (float)Math.toDegrees(Math.atan2(g.dx(),-g.dz()))+(name.equals("homes")?106:0),name.equals("homes")?-6:-18);
            }else if(name.equals("view")){
                p.getAbilities().flying=true;p.onUpdateAbilities();
                move(p,x+40,y+34,-47,40,30);
            }else move(p,x,y+1,-6,0,-10);
        }
        tell(p,(t==null?"Six collections · 72 pieces and a sign gallery":t.name+" · "+name)+"   /ages design");
        return 1;
    }
    private static void move(ServerPlayer p,int x,int y,int z,float yaw,float pitch){
        p.teleportTo(p.level(),x+.5,y,z+.5,Set.of(),yaw,pitch,false);
    }
    private static void gallery(Mason m,int y){
        String[] sections={"Framing","Shopfronts","Taverns","Inns","Merchants","Streets"};
        var catalog=Decor.ids();
        var boards=Decor.all().stream().filter(id->id.startsWith("guild_")
            &&!Set.of("guild_waypost","guild_plaque","guild_parchment","guild_brass").contains(id)).toList();
        for(int i=0;i<boards.size();i++){
            // A walk around the perimeter shows both faces of each hanging sign.
            int side=i<15?0:i<25?-1:1;
            int x=side==0?3*(i-7):24*side,z=side==0?-24:4*((i-15)%10)-16;
            Direction face=side==0?Direction.SOUTH:side<0?Direction.EAST:Direction.WEST;
            m.put(x,y,z,Blocks.STONE_BRICKS);
            for(int h=1;h<=4;h++)m.put(x,y+h,z,Blocks.DARK_OAK_LOG);
            m.put(x,y+5,z,Blocks.LANTERN);
            String id=boards.get(i);
            var role=Resident.Trade.valueOf(id.substring(6).toUpperCase(Locale.ROOT));
            Signboard.place(m,x+face.getStepX(),y+3,z+face.getStepZ(),face,id,
                role==Resident.Trade.TAVERN?"The Tipsy Wagon":"Exhibit "+(i+1),Establishments.kind(role));
        }
        for(int row=0;row<6;row++){
            int z=-15+row*7;
            for(int x=-22;x<=22;x++)for(int dz=-4;dz<=1;dz++)
                m.put(x,y,z+dz,dz==1||dz==-4||Math.abs(x)==21?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS);
            for(int x:new int[]{-20,20}){
                for(int h=1;h<=4;h++)m.put(x,y+h,z,Blocks.DARK_OAK_LOG);
                m.put(x,y+5,z,Blocks.LANTERN);
                m.sign(x,y+2,z-1,Direction.NORTH,"0"+(row+1),sections[row]);
            }
            for(int i=0;i<12;i++){
                int x=(i-6)*3+(i<6?-1:2);
                var id=catalog.get(12*row+i);
                m.put(x,y+1,z,Blocks.POLISHED_ANDESITE);
                // The display's nameplate occupies the north edge. Extend the bed behind it.
                if(id.equals("oak_bed")){
                    var foot=Decor.state(id,Direction.SOUTH);
                    m.put(x,y+1,z+1,Blocks.POLISHED_ANDESITE);
                    m.put(x,y+2,z,foot);
                    m.put(x,y+2,z+1,foot.setValue(AbstractBedBlock.PART,BedPart.HEAD));
                }else m.put(x,y+2,z,Decor.state(id,Direction.NORTH));
                String[] words=id.split("_",2);
                m.sign(x,y+1,z-1,Direction.NORTH,words[0],words.length>1?words[1].replace('_',' '):"");
            }
        }
    }
    private Design(){}
}
