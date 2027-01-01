package ages.town;

import ages.Decor;
import net.minecraft.tags.BlockTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.core.component.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class Mason {
    final WorldGenLevel world;
    final BoundingBox clip;
    final int cx,cz;
    private Plan.Lot lot;
    Plan plan;
    private java.util.Map<Plan.Lot,Plan.Lot> lodging;
    private boolean newSeating,animated;
    boolean rotor(int u,int h,int v,boolean water){
        if(!animated)return false;
        var pos=at(u,v).above(h-1);
        if(clip.isInside(pos)){
            var rotor=MillRotor.TYPE.create(world.getLevel(),net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
            if(rotor!=null){
                rotor.getEntityData().set(MillRotor.WATER,water);
                rotor.snapTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,direction(0,-1).toYRot(),0);
                rotor.addTag(water?"cta_waterwheel":"cta_sails");
                world.addFreshEntity(rotor);
            }
        }
        return true;
    }
    private static final Block[] PLASTER={DYED_TERRACOTTA.white(),CALCITE,SMOOTH_SANDSTONE,PACKED_MUD};
    private static final Block[] CLOTH={WOOL.red(),WOOL.blue(),WOOL.green(),WOOL.yellow(),WOOL.cyan()};
    private static final String[] ROOFS={"spruce_planks","bricks","deepslate","dark_oak_planks","orange_terracotta"};
    Mason(WorldGenLevel world,BoundingBox clip,int cx,int cz){
        this.world=world;this.clip=clip;this.cx=cx;this.cz=cz;
    }
    // Optional Macaw blocks are resolved after mod registration, with a vanilla fallback.
    static BlockState palette(String id,Block fallback,Direction facing){
        var key=Identifier.parse(id);
        var block=BuiltInRegistries.BLOCK.containsKey(key)?BuiltInRegistries.BLOCK.getValue(key):fallback;
        var state=block.defaultBlockState();
        if(state.hasProperty(HORIZONTAL_FACING))state=state.setValue(HORIZONTAL_FACING,facing);
        if(state.hasProperty(HALF))state=state.setValue(HALF,Half.BOTTOM);
        return state;
    }
    boolean inside(int x,int z){
        return clip.isInside(cx+x,clip.minY(),cz+z);
    }
    void put(int x,int y,int z,BlockState s){
        if(clip.isInside(cx+x,y,cz+z))world.setBlock(new BlockPos(cx+x,y,cz+z),s,Block.UPDATE_CLIENTS);
    }
    void put(int x,int y,int z,Block b){put(x,y,z,b.defaultBlockState());}
    void foundation(int x,int y,int z,Block surface,int clearance){
        foundation(x,y,z,surface,clearance,12);
    }
    void foundation(int x,int y,int z,Block surface,int clearance,int depth){
        if(!inside(x,z))return;
        for(int i=1;i<=clearance;i++){
            BlockPos pos=new BlockPos(cx+x,y+i,cz+z);
            if(!world.getBlockState(pos).isAir())put(x,y+i,z,AIR);
        }
        put(x,y,z,surface);
        for(int i=1;i<=depth;i++){
            var state=world.getBlockState(new BlockPos(cx+x,y-i,cz+z));
            if(state.isSolidRender()&&state.getFluidState().isEmpty())break;
            put(x,y-i,z,(x+i+z)%5==0?MOSSY_COBBLESTONE:COBBLESTONE);
        }
    }
    private void trimTrees(Plan p){
        // Run before placing timber. Keep the forest outside the street and roof margins.
        var pos=new BlockPos.MutableBlockPos();
        for(int x=Math.max(-p.radius,clip.minX()-cx);x<=Math.min(p.radius,clip.maxX()-cx);x++)
            for(int z=Math.max(-p.radius,clip.minZ()-cz);z<=Math.min(p.radius,clip.maxZ()-cz);z++){
                if(!p.clearance.contains(new Plan.Point(x,z)))continue;
                int ground=p.height(x,z);
                for(int y=ground-3;y<=ground+26;y++){
                    var state=world.getBlockState(pos.set(cx+x,y,cz+z));
                    if(state.is(BlockTags.LOGS)||state.is(BlockTags.LEAVES))put(x,y,z,AIR);
                }
            }
    }
    // Neighbouring chunks can place tree crowns after our structure pass. Only
    // inspect newly generated chunks, without requesting any adjacent chunks.
    static void clearLateFoliage(LevelChunk chunk,int sea){
        var origin=chunk.getPos();
        var pos=new BlockPos.MutableBlockPos();
        for(int i=0;i<16;i++)for(int j=0;j<16;j++){
            int x=origin.getMinBlockX()+i,z=origin.getMinBlockZ()+j;
            int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,i,j);
            for(int y=sea;y<=top;y++){
                var floor=chunk.getBlockState(pos.set(x,y,z));
                if(!floor.is(SPRUCE_PLANKS)&&!floor.is(OAK_STAIRS)&&!floor.is(STONE_BRICKS)
                        &&!floor.is(PACKED_MUD)&&!floor.is(COBBLESTONE)&&!floor.is(COARSE_DIRT)){
                    // The forge aisle mixes brick and andesite. Only trim above
                    // andesite under the forge roof, leaving natural outcrops alone.
                    if(!floor.is(ANDESITE))continue;
                    var roof=chunk.getBlockState(pos.set(x,y+4,z));
                    if(!roof.is(DEEPSLATE_TILE_SLAB)&&!roof.is(DEEPSLATE_BRICK_STAIRS))continue;
                }
                for(int dy=1;dy<=3;dy++){
                    var state=chunk.getBlockState(pos.set(x,y+dy,z));
                    if(state.is(BlockTags.LEAVES)){
                        chunk.setBlockState(pos,AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
                    }else if(state.isSolidRender())break;
                }
            }
        }
    }

    // Macaw faces the sitter forwards. A vanilla stair faces its high back.
    BlockState chair(String model,Direction view){
        var state=palette("mcwfurnitures:"+model,SPRUCE_STAIRS,view);
        return newSeating&&state.is(SPRUCE_STAIRS)?state.setValue(HORIZONTAL_FACING,view.getOpposite()):state;
    }
    BlockState workshopSeat(Direction view){
        return newSeating?chair("spruce_stool_chair",view):SPRUCE_STAIRS.defaultBlockState();
    }
    // Tall chair backs can catch residents turning into narrow aisles.
    // Leave the inner seat out when using freestanding furniture.
    int aisleStart(){
        return newSeating&&BuiltInRegistries.BLOCK.containsKey(Identifier.parse("mcwfurnitures:spruce_chair"))?2:1;
    }
    BlockState rowSeat(Direction view){
        return newSeating?chair("spruce_chair",view):
            SPRUCE_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,view.getOpposite());
    }

    void build(Plan p){
        plan=p;
        newSeating=p.layout>=10;
        animated=p.layout>=12;
        if(p.innWorkshop()){
            lot=p.lots.getFirst();
            new InnShell(this,lot).build();
            new WorkshopInn(this,lot).furnish();
            return;
        }
        trimTrees(p);
        for(var e:p.paving.entrySet()){
            int x=e.getKey().x(),z=e.getKey().z();
            if(!inside(x,z))continue;
            int r=Math.floorMod(x*131+z*31+x*z,11);
            Block surface=x*x+z*z<60?(r<7?COBBLESTONE:r<9?ANDESITE:STONE_BRICKS):
                (r<3?GRAVEL:r<6?COARSE_DIRT:r<9?PACKED_MUD:COBBLESTONE);
            int y=e.getValue();
            if(p.layout>=14){
                pave(p,e.getKey(),y,r);
                continue;
            }
            if(x*x+z*z>=60 && y==p.sea && (p.height(x,z)<p.sea ||
                    !world.getFluidState(new BlockPos(cx+x,y-1,cz+z)).isEmpty())){
                // Boardwalks leave water between the piles instead of filling in the shore.
                boolean boundary=false;
                for(Direction side:Direction.Plane.HORIZONTAL)
                    if(!p.paving.containsKey(new Plan.Point(x+side.getStepX(),z+side.getStepZ())))boundary=true;
                boolean pile=boundary&&Math.floorMod(Math.max(Math.abs(x),Math.abs(z)),4)==0;
                for(int h=1;h<=5;h++)put(x,y+h,z,AIR);
                put(x,y,z,pile?SPRUCE_LOG:SPRUCE_PLANKS);
                if(pile){
                    for(int h=1;h<=12;h++){
                        if(world.getBlockState(new BlockPos(cx+x,y-h,cz+z)).isSolidRender())break;
                        put(x,y-h,z,SPRUCE_LOG);
                    }
                }
            }else foundation(x,y,z,surface,8);
        }
        square(p.base);
        if(p.layout>=14)platform(p);
        if(p.layout>=11){
            int stall=1;
            for(int side:new int[]{-1,1})for(int offset:new int[]{-1,1})
                sign(4*side+offset,p.base+1,3*side,side<0?Direction.SOUTH:Direction.NORTH,
                    "Stall "+stall++,side<0?"Blue canopy":"Red canopy");
        }
        if(p.district!=null){
            notice(p);
            if(p.size==District.Size.CITY)new Ramparts(this,p).build();
            for(var site:p.district.sites){
                lot=site.lot();
                if(!clip.intersects(cx+lot.x()-14,cz+lot.z()-14,cx+lot.x()+14,cz+lot.z()+14))continue;
                if(p.layout>=15&&site.use()!=District.Use.PLOT&&site.use()!=District.Use.CEMETERY
                        &&Modern.building(this,p,lot,Resident.Trade.valueOf(site.use().name())))continue;
                new Quarter(this,site,p.layout>=9).build();
                if(site.use()==District.Use.PLOT||site.use()==District.Use.CEMETERY)continue;
                var job=Resident.Trade.valueOf(site.use().name());
                int d=lot.depth();
                settle(p,job,-2,at(1,d-2),at(2,d-2),at(0,-2),null);
            }
        }
        if(p.layout>=12)for(var site:p.district.projects){
            for(int u=-2;u<=2;u++)for(int v=0;v<=4;v++)
                foundation(site.X(u,v),site.y(),site.Z(u,v),Math.abs(u)==2||v==0||v==4?STONE_BRICKS:PACKED_MUD,7);
        }
        if(p.layout>=12)for(var garden:p.district.gardens){
            lot=garden;
            if(clip.intersects(cx+lot.x()-12,cz+lot.z()-12,cx+lot.x()+12,cz+lot.z()+12))garden();
        }
        for(int n=0;n<p.lots.size();n++){
            lot=p.lots.get(n);
            if(!clip.intersects(cx+lot.x()-13,cz+lot.z()-13,cx+lot.x()+13,cz+lot.z()+13))continue;
            if(p.layout>=15&&n<Plan.BUILDINGS&&Modern.building(this,p,lot,Resident.Trade.values()[n]))continue;
            if(p.layout>=5&&n>=6){
                if(n>=Plan.BUILDINGS){garden();continue;}
                var trade=Resident.Trade.values()[n];
                new Buildings(this,lot).build(trade);
                if(p.layout>=9)new Streetscape(this,lot).landmark(trade);
                int d=lot.depth();
                // The outlying trades take their break on the street by the door.
                settle(p,trade,-2,at(1,d-2),at(2,d-2),at(0,-2),null);
                continue;
            }
            if(n>=6&&n%4==2)garden();
            else house(n,p.layout>=3);
            if(p.layout>=5){
                if(n==0)new Buildings(this,lot).guestRooms(hearthSide(n),p.layout>=11);
                if(n==5)new Buildings(this,lot).bakery(hearthSide(n));
            }
            if(p.layout>=9&&n<6)new Streetscape(this,lot).market(n);
            if(p.layout>=4&&n<6)household(p,n);
        }
        for(var inn:p.inns){
            lot=inn;
            if(clip.intersects(cx+lot.x()-15,cz+lot.z()-15,cx+lot.x()+15,cz+lot.z()+15))
                Modern.building(this,p,lot,Resident.Trade.INNKEEPER);
        }
        for(var pub:p.taverns){
            lot=pub;
            if(clip.intersects(cx+lot.x()-15,cz+lot.z()-15,cx+lot.x()+15,cz+lot.z()+15))
                Modern.tavern(this,p,lot);
        }
        for(var place:p.extras){
            lot=place.plot();
            if(!clip.intersects(cx+lot.x()-8,cz+lot.z()-8,cx+lot.x()+8,cz+lot.z()+8))continue;
            new Outdoors(this,place).build();
        }
        if(p.layout>=15)Courts.build(this,p);
        // Facade and yard clearance can erase steps. Restore only clear street tiles.
        for(var pt:p.rises.keySet()){
            int x=pt.x(),z=pt.z();
            if(!inside(x,z))continue;
            int y=p.paving.get(pt);
            var floor=new BlockPos(cx+x,y,cz+z);
            if(!world.getBlockState(floor.above()).isAir())continue;
            var state=world.getBlockState(floor);
            if(state.is(COBBLESTONE)||state.is(ANDESITE)||state.is(SPRUCE_PLANKS))
                step(p.rises.get(pt),x,y,z,state.is(SPRUCE_PLANKS),state.is(ANDESITE));
        }
    }
    void sign(int x,int y,int z,Direction face,String first,String second){
        if(!inside(x,z))return;
        if(plan==null||plan.layout>=16){Signboard.plaque(this,x,y,z,face,first,second);return;}
        put(x,y,z,OAK_WALL_SIGN.defaultBlockState().setValue(HORIZONTAL_FACING,face));
        if(world.getBlockEntity(new BlockPos(cx+x,y,cz+z)) instanceof SignBlockEntity sign){
            var lines=java.util.List.of(Component.empty(),Component.literal(first),Component.literal(second),Component.empty());
            // World generation has no live level to notify. Set the same data
            // component used when a player places a sign with existing text.
            var text=new SignText(java.util.List.copyOf(lines),java.util.List.copyOf(lines),DyeColor.BLACK,false);
            sign.applyComponents(DataComponentMap.EMPTY,DataComponentPatch.builder().set(DataComponents.SIGN_TEXT_FRONT,text).build());
        }
    }
    private void notice(Plan p){
        int y=p.base;
        for(int x=-6;x<=-2;x++){
            for(int h=1;h<=3;h++)put(x,y+h,4,x==-6||x==-2?DARK_OAK_LOG:SPRUCE_PLANKS);
            put(x,y+4,4,DARK_OAK_SLAB);
        }
        sign(-5,y+2,3,Direction.NORTH,"Market","at noon");
        sign(-4,y+2,3,Direction.NORTH,p.layout>=16?Establishments.town(p):p.size==District.Size.CITY?"WALLED CITY":p.size.name(),p.district.total()+" plots");
        sign(-3,y+2,3,Direction.NORTH,"Lodging","at the inn");
    }
    void hen(int u,int v){
        var pos=at(u,v);
        if(!clip.isInside(pos))return;
        var hen=net.minecraft.world.entity.EntityTypes.CHICKEN.create(world.getLevel(),net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if(hen!=null){
            hen.snapTo(pos,0,0);
            hen.setPersistenceRequired();
            world.addFreshEntity(hen);
        }
    }
    private void pave(Plan p,Plan.Point pt,int y,int variation){
        int x=pt.x(),z=pt.z();
        boolean light=variation<3;
        var base=new BlockPos(cx+x,y,cz+z);
        boolean bridge=x*x+z*z>=60&&(!world.getFluidState(base).isEmpty()
            ||world.getBlockState(base.below(2)).isAir()&&world.getBlockState(base.below()).isAir());
        if(bridge){
            for(int i=1;i<=5;i++)put(x,y+i,z,AIR);
            put(x,y,z,SPRUCE_PLANKS);
            if(x%5==0||z%5==0)for(int i=1;i<=18;i++){
                if(world.getBlockState(base.below(i)).isSolidRender())break;
                put(x,y-i,z,SPRUCE_LOG);
            }
        }else{
            int edge=Math.max(Math.abs(x),Math.abs(z));
            boolean lane=p.layout>=16&&edge>=p.radius*(p.size==District.Size.CITY?.62:.60)
                &&!p.rises.containsKey(pt);
            Block path=lane?(variation<4?COARSE_DIRT:variation==4?GRAVEL:PACKED_MUD):light?ANDESITE:COBBLESTONE;
            foundation(x,y,z,path,8);
            // Retain exposed banks, never build a kerb across another street.
            for(var d:Direction.Plane.HORIZONTAL){
                int a=x+d.getStepX(),b=z+d.getStepZ();
                if(p.paving.containsKey(new Plan.Point(a,b))||p.height(a,b)<y+2)continue;
                for(int h=1;h<=Math.min(4,p.height(a,b)-y);h++)
                    put(a,y+h,b,COBBLESTONE);
            }
        }
    }
    private void step(Plan.Rise rise,int x,int y,int z,boolean bridge,boolean light){
        if(rise.stair()){
            var facing=rise.dx()>0?Direction.EAST:rise.dx()<0?Direction.WEST:rise.dz()>0?Direction.SOUTH:Direction.NORTH;
            var stairs=bridge?SPRUCE_STAIRS:light?ANDESITE_STAIRS:COBBLESTONE_STAIRS;
            put(x,y+1,z,stairs.defaultBlockState().setValue(HORIZONTAL_FACING,facing));
        }else put(x,y+1,z,bridge?SPRUCE_SLAB:light?ANDESITE_SLAB:COBBLESTONE_SLAB);
    }

    // The north-east corner is opposite the board and outside both stall rows.
    private void platform(Plan p){
        int y=p.base;
        for(int x=3;x<=5;x++)for(int z=-5;z<=-3;z++)
            put(x,y+1,z,x==4?SPRUCE_PLANKS:DARK_OAK_PLANKS);
        put(4,y+1,-2,SPRUCE_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH));
        if(p.hasHeadsman()){
            put(4,y+2,-4,STRIPPED_DARK_OAK_LOG);
            for(int x:new int[]{3,5}){
                put(x,y+2,-5,DARK_OAK_FENCE);
                put(x,y+3,-5,LANTERN);
            }
        }else{
            for(int x:new int[]{3,5})for(int h=2;h<=5;h++)put(x,y+h,-4,DARK_OAK_LOG);
            put(4,y+5,-4,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.X));
            put(4,y+4,-4,IRON_CHAIN);
            put(4,y+3,-4,IRON_CHAIN);
        }
    }

    private void square(int y){
        // Open-sided roof over the stone well. The four street mouths stay clear.
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            if(x==0&&z==0)put(x,y+1,z,WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3));
            else put(x,y+1,z,STONE_BRICKS);
            if(x*z!=0)for(int h=2;h<=4;h++)put(x,y+h,z,SPRUCE_FENCE);
        }
        for(int z=-2;z<=2;z++){
            if(Math.abs(z)==1)for(int x=-1;x<=1;x++)
                put(x,y+4,z,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.X));
            put(0,y+6,z,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.Z));
            for(int x:new int[]{-2,-1,1,2})
                put(x,y+6-Math.abs(x),z,palette("mcwroofs:dark_oak_planks_steep_roof",DARK_OAK_STAIRS,x<0?Direction.EAST:Direction.WEST));
        }
        put(0,y+4,0,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.Z));
        put(0,y+3,0,LANTERN.defaultBlockState().setValue(HANGING,true));
        for(int sign:new int[]{-1,1}){
            int x=sign*4,z=sign*4;
            for(int i=-2;i<=2;i++)for(int j=-1;j<=1;j++){
                foundation(x+i,y,z+j,COBBLESTONE,6);
                if(j==0){
                    put(x+i,y+1,z,BARREL);
                    if(i==-1)put(x+i,y+2,z,sign>0?PUMPKIN:MELON);
                    if(i==1)put(x+i,y+2,z,sign>0?POTTED_FERN:POTTED_POPPY);
                    if(i==0)put(x+i,y+3,z,LANTERN.defaultBlockState().setValue(HANGING,true));
                }
                if(Math.abs(i)==2&&j==0)for(int h=2;h<=3;h++)put(x+i,y+h,z,OAK_FENCE);
                put(x+i,y+4,z+j,i%2==0?(sign>0?WOOL.red():WOOL.blue()):WOOL.white());
            }
        }
        if(plan.layout>=15)marketDay(y);
    }

    private void marketDay(int y){
        // The survey marker is still the filled cauldron. Keep the four
        // rentable signs at knee height, with a whole barrel behind each.
        for(Direction face:Direction.Plane.HORIZONTAL){
            int x=face.getStepX(),z=face.getStepZ();
            put(x,y+1,z,Decor.state("stone_plinth",face));
            put(x*2,y+3,z*2,LANTERN.defaultBlockState().setValue(HANGING,true));
            put(x*2,y+4,z*2,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,face.getAxis()));
        }
        for(int side:new int[]{-1,1}){
            var face=side>0?Direction.NORTH:Direction.SOUTH;
            for(int end:new int[]{-1,1}){
                put(end,y+1,side,Decor.state("fieldstone",face));
                for(int h=2;h<=3;h++)put(end,y+h,side,Decor.state("oak_post",face));
            }
            int x=side*4,z=side*4;
            for(int i=-2;i<=2;i++){
                put(x+i,y+4,z,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.X));
                put(x+i,y+4,z-side,Decor.state(side>0?"red_awning":"blue_awning",face));
                put(x+i,y+4,z+side,Decor.state(side>0?"red_awning":"blue_awning",face.getOpposite()));
                if(Math.abs(i)==2){
                    for(int h=1;h<=3;h++){
                        if(plan.layout>=16)put(x+i,y+h,z,h==1?STONE_BRICKS:DARK_OAK_LOG);
                        else put(x+i,y+h,z,Decor.state("oak_post",face));
                    }
                    put(x+i,y+3,z-side,Decor.state("knee_brace",face));
                    put(x+i,y+3,z+side,Decor.state("knee_brace",face.getOpposite()));
                }
            }
            put(x-1,y+2,z,Decor.state(side>0?"produce_stand":"pastry_case",face));
            put(x+1,y+2,z,Decor.state(side>0?"merchant_scales":"flour_sack",face));
            put(x,y+2,z,Decor.state("coin_box",face));
        }
    }
    void set(int u,int h,int v,BlockState state){
        put(lot.X(u,v),lot.y()+h,lot.Z(u,v),state);
    }
    void set(int u,int h,int v,Block block){set(u,h,v,block.defaultBlockState());}
    Direction direction(int u,int v){
        int x=lot.X(u,v)-lot.x(),z=lot.Z(u,v)-lot.z();
        return x>0?Direction.EAST:x<0?Direction.WEST:z>0?Direction.SOUTH:Direction.NORTH;
    }
    private void garden(){
        int w=lot.span(),d=lot.depth();
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            boolean edge=Math.abs(u)==w||v==0||v==d;
            foundation(lot.X(u,v),lot.y(),lot.Z(u,v),edge?GRASS_BLOCK:DIRT,6);
            if(edge){
                if(u!=0||v!=0)set(u,1,v,OAK_FENCE);
            }else if(u==0)set(u,0,v,WATER);
            else{
                set(u,0,v,FARMLAND.defaultBlockState().setValue(MOISTURE,7));
                set(u,1,v,WHEAT.defaultBlockState().setValue(AGE_7,7));
            }
        }
    }
    private void house(int n,boolean expanded){
        int w=lot.span(),d=lot.depth(),s=lot.style();
        boolean forge=n==1, cottage=n==4;
        int eave=n==0||n==2||(!forge&&lot.wing()!=0)||(!forge&&!cottage&&s%3==0)?8:4;
        // A shallow upstairs needs one extra block for the landing above the entry.
        int facade=eave==8&&(d==6||n==0)?-1:0;
        boolean broadside=forge||cottage||(n>4&&eave==4&&s%2==0);
        int entry=cottage?(s%2==0?1:-1):0;
        var front=direction(0,-1);
        var right=direction(1,0);
        var plaster=forge?STONE_BRICKS:PLASTER[s%PLASTER.length];
        var timber=s%2==0?SPRUCE_LOG:DARK_OAK_LOG;
        var roof=forge?"deepslate":ROOFS[(s/5)%ROOFS.length];
        var beam=timber.defaultBlockState().setValue(AXIS,right.getAxis());
        var rail=timber.defaultBlockState().setValue(AXIS,front.getAxis());
        var door=palette("mcwdoors:spruce_barn_door",SPRUCE_DOOR,front.getOpposite());
        for(int u=-w-1;u<=w+1;u++)for(int v=facade-1;v<=d+1;v++){
            if(!inside(lot.X(u,v),lot.Z(u,v)))continue;
            int a=Math.abs(u);
            boolean side=a==w;
            if(a<=w&&v>=0&&v<=d)
                foundation(lot.X(u,v),lot.y(),lot.Z(u,v),side||v==0||v==d?COBBLESTONE:SPRUCE_PLANKS,eave+w+5);
            else
                for(int h=2;h<=eave+w+4;h++)set(u,h,v,AIR);
            if(a<=w&&v>=facade&&v<=d){
                for(int h=1;h<=eave;h++){
                    int edge=h>=4?facade:0;
                    if(v<edge)continue;
                    boolean end=v==edge||v==d;
                    if(!end&&!side){
                        if(h%4==0)set(u,h,v,SPRUCE_PLANKS);
                        continue;
                    }
                    boolean post=side&&(end||v==d/2)||end&&(a==1||a==w);
                    if(h%4==0)set(u,h,v,end?beam:rail);
                    else if(post)set(u,h,v,timber);
                    else if(h==1)set(u,h,v,(s+u+v)%4==0?MOSSY_COBBLESTONE:COBBLESTONE);
                    else if((h%4==2||h%4==3)&&(end?(a==w-1||u==0&&h>4):(v==2||v==d-2))){
                        var outward=end?(v==d?front.getOpposite():front):(u<0?right.getOpposite():right);
                        set(u,h,v,palette("mcwwindows:spruce_window",GLASS,outward));
                    }else set(u,h,v,plaster);
                }
            }
            // Turn the ridge across the lot for the smithy and low cottages.
            int rise=broadside?Math.min(v,d-v):w-a;
            boolean ridge=broadside?rise==d/2:a==0;
            boolean gable=broadside?side:v==facade||v==d;
            if(gable)for(int j=1;j<=rise;j++){
                var outward=broadside?(u<0?right.getOpposite():right):(v==d?front.getOpposite():front);
                if(ridge&&j==2)set(u,eave+j,v,palette("mcwwindows:spruce_window",GLASS,outward));
                else set(u,eave+j,v,ridge||j==rise?timber:plaster);
            }
            int ry=eave+1+rise;
            var up=broadside?(v<d/2?front.getOpposite():front):(u<0?right:right.getOpposite());
            if(ridge)set(u,ry,v,broadside?beam:rail);
            else set(u,ry,v,palette("mcwroofs:"+roof+"_steep_roof",SPRUCE_STAIRS,up));
        }
        set(entry,1,0,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER));
        set(entry,2,0,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
        set(entry,3,0,beam);
        // Join the reserved three-wide walk to the full frontage, even on banks.
        if(expanded&&(forge||n==0)){
            for(int u=-w-1;u<=w+1;u++)for(int v=-2;v<=-1;v++){
                if(Math.abs(u)<=1)continue;
                foundation(lot.X(u,v),lot.y(),lot.Z(u,v),v==-1?COBBLESTONE:ANDESITE,2);
            }
        }
        int porch=forge?w:cottage?1:2;
        for(int u=-porch;u<=porch;u++){
            if(n==2)set(u,3,-1,u%2==0?CLOTH[s%5]:WOOL.white());
            else if(forge)set(u,3,-1,DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite()));
            else set(entry+u,3,-1,n==0?beam:DARK_OAK_SLAB.defaultBlockState());
        }
        for(int side:new int[]{-1,1}){
            int post=entry+side*porch;
            set(post,2,-1,n==0?timber:SPRUCE_FENCE);
            set(post,1,-1,n==0?timber:SPRUCE_FENCE);
            set(post,0,-1,COBBLESTONE);
            if(!forge)set(side*w,2,-1,SPRUCE_TRAPDOOR.defaultBlockState().setValue(OPEN,true).setValue(HORIZONTAL_FACING,front));
            if(eave>4){
                set(side*(w-1),5,facade-1,SPRUCE_PLANKS);
                set(side*(w-1),6,facade-1,(s+side)%3==0?POTTED_FERN:POTTED_RED_TULIP);
            }
        }
        if(!cottage&&!forge)set(1,2,-1,LANTERN.defaultBlockState().setValue(HANGING,true));
        if(n==0){
            // The inn has two cross gables above the long walls.
            for(int side:new int[]{-1,1}){
                var facing=side<0?right.getOpposite():right;
                int[] dormers=expanded&&d>=10?new int[]{3,d-3}:new int[]{d/2};
                for(int center:dormers)for(int j=-2;j<=2;j++){
                    int v=center+j;
                    int top=eave+3-Math.abs(j);
                    for(int u=w-2;u<=w+1;u++){
                        if(u==w)for(int h=eave+1;h<top;h++)
                            set(side*u,h,v,j==0?palette("mcwwindows:spruce_window",GLASS,facing):timber.defaultBlockState());
                        if(top<eave+w+1-u)continue;
                        if(j==0)set(side*u,top,v,beam);
                        else set(side*u,top,v,palette("mcwroofs:"+roof+"_steep_roof",SPRUCE_STAIRS,j<0?front.getOpposite():front));
                    }
                }
            }
        }else if(n==1&&lot.wing()==0){
            // Stone counter and stored fuel outside the forge.
            for(int u=-w;u<-1;u++){
                set(u,0,-1,STONE_BRICKS);
                set(u,1,-1,STONE_BRICKS);
            }
            set(-w,2,-1,CAULDRON);
        }else if(n==2){
            set(w,1,-1,BARREL);
            set(w,2,-1,HAY_BLOCK);
            set(w-1,1,-1,BARREL);
        }
        furnish(n,eave,front,broadside);
        if(expanded&&n==0&&w>=4&&d>=9)tavern(front,timber,beam);
        if(lot.wing()!=0){
            if(forge)smithy(front);
            else sideHall(front,timber,plaster,roof);
        }
    }

    BlockPos at(int u,int v){
        return new BlockPos(cx+lot.X(u,v),lot.y()+1,cz+lot.Z(u,v));
    }

    // Use the furniture layout's handedness so the bed stays opposite the stairs.
    private int hearthSide(int n){
        if(lot.wing()!=0)return Integer.signum(lot.wing())*(n==1?-1:1);
        return (lot.style()%2==0?1:-1)*(n==4?-1:1);
    }

    private void household(Plan plan,int n){
        int side=hearthSide(n),w=lot.span(),d=lot.depth(),bedU=side*(w-2);
        // A serving gap lets the innkeeper step out without climbing the counter.
        if(n==0&&w>=4&&d>=9){
            for(int v=1;v<=2;v++){
                set(side*(w-3),1,v,AIR);
                set(side*(w-3),2,v,AIR);
                if(w>=5)set(side*(w-4),1,v,AIR);
            }
            // Keep a two-block service lane beside the counter, with casks at the ends.
            for(int v=3;v<=d-4;v++){
                set(side*(w-1),1,v,AIR);
                set(side*(w-1),2,v,AIR);
            }
            set(side*(w-3),2,d-4,POTTED_FERN);
        }
        var station=at(side*(w-1),d-2);
        var work=at(side*(w-1),d-3);
        var role=Resident.Trade.values()[n];
        switch(role){
            case INNKEEPER -> {
                if(w>=4&&d>=9){
                    work=at(bedU,3);
                    station=at(side*(w-3),3);
                }
            }
            case SMITH -> {
                if(lot.wing()!=0){
                    station=at(-side*(w+2),0);
                    work=at(-side*(w+2),1);
                }
            }
            case WEAVER -> {
                if(lot.wing()!=0){
                    station=at(lot.outer()-side,d-2);
                    work=at(lot.outer()-side,d-3);
                }
            }
            case GROCER, FLORIST -> {
                int sign=role==Resident.Trade.GROCER?1:-1;
                station=new BlockPos(cx+sign*4,plan.base+1,cz+sign*4);
                work=station.offset(0,0,sign);
            }
            case BAKER -> {}
        }
        var square=new BlockPos(cx+(n%3-1)*2,plan.base+1,cz+(n<3?-3:3));
        settle(plan,role,bedU,work,station,square,n==0&&w>=4&&d>=9?at(0,1):null);
    }

    void livestock(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type,int side){
        var corner=at(side*2,0);
        var center=net.minecraft.world.phys.Vec3.atBottomCenterOf(corner)
            .add(lot.dz()*side*0.5+lot.dx()*0.5,0,lot.dz()*0.5-lot.dx()*side*0.5);
        if(!clip.isInside(BlockPos.containing(center)))return;
        var animal=type.create(world.getLevel(),net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if(animal!=null){
            animal.snapTo(center,direction(0,-1).toYRot(),0);
            animal.setPersistenceRequired();
            animal.setAttached(Law.STOCK,corner);
            world.addFreshEntity(animal);
        }
    }

    // Fixed item frames are visual samples, separate from the town ledger.
    void display(int u,int h,int v,Direction face,net.minecraft.world.item.Item item){
        var pos=at(u,v).above(h-1);
        if(!clip.isInside(pos)||!world.getBlockState(pos).isAir())return;
        var frame=new net.minecraft.world.entity.decoration.ItemFrame(world.getLevel(),pos,face);
        ((ages.town.mixin.DisplayFrame)frame).crafttheages$setFixed(true);
        frame.setSilent(true);
        frame.setItem(new net.minecraft.world.item.ItemStack(item),false);
        frame.addTag("crafttheages_display");
        world.addFreshEntity(frame);
    }
    private void shopfront(Resident.Trade role){
        var goods=Market.counters.get(role);
        if(goods==null||goods.isEmpty())return;
        var front=direction(0,-1);
        int d=lot.depth();
        display(1,2,d-1,front,goods.getFirst().good().item());
        if(role==Resident.Trade.BAKER){
            int side=hearthSide(5),edge=side*(lot.span()-1);
            // Leave the central path and the stairs on the opposite wall clear.
            set(edge,1,2,palette("mcwfurnitures:spruce_counter",SPRUCE_PLANKS,direction(-side,0)));
            set(edge,2,2,POTTED_FERN);
            set(edge,3,1,SPRUCE_SLAB.defaultBlockState().setValue(SLAB_TYPE,SlabType.TOP));
            display(edge,3,2,direction(-side,0),net.minecraft.world.item.Items.BREAD);
            display(edge,3,3,direction(-side,0),net.minecraft.world.item.Items.BAKED_POTATO);
        }else if(role==Resident.Trade.GROCER||role==Resident.Trade.WEAVER||role==Resident.Trade.FLORIST){
            int side=hearthSide(role.ordinal()),edge=side*(lot.span()-1);
            set(edge,1,2,BARREL);
            set(edge,2,2,role==Resident.Trade.GROCER?PUMPKIN:role==Resident.Trade.FLORIST?POTTED_POPPY:WOOL.orange());
            display(edge,3,2,direction(-side,0),goods.get(1).good().item());
        }else if(role.ordinal()>=Plan.BUILDINGS){
            display(-1,2,d-1,front,goods.get(1).good().item());
        }
    }
    private void loftBed(int u,int v){
        var bed=STRAW_BED.defaultBlockState().setValue(HORIZONTAL_FACING,direction(0,1));
        set(u,5,v,bed.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.FOOT));
        set(u,5,v+1,bed.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.HEAD));
    }
    private void upstairs(Resident.Trade role){
        if(role==Resident.Trade.TOWNHOUSE||role==Resident.Trade.MANOR){
            loftBed(-2,3);
            set(-1,5,1,CRAFTING_TABLE);
            set(-1,6,1,LANTERN);
            set(-1,5,3,CARPET.red());
        }else if(role==Resident.Trade.GROCER||role==Resident.Trade.WEAVER&&lot.wing()!=0){
            int side=hearthSide(role.ordinal());
            loftBed(side*(lot.span()-1),2);
            set(side,5,1,BARREL);
            set(side,6,1,POTTED_FERN);
            set(side,5,lot.depth()-2,CRAFTING_TABLE);
            set(0,5,lot.depth()-3,CARPET.yellow());
        }
    }
    // Assign a single nearby shopkeeper even when the tailor works across town.
    private boolean manorTenant(Plan plan){
        if(plan.layout<14)return false;
        Plan.Lot tenant=null;
        double distance=32*32;
        for(var house:plan.district.sites)if(house.use()==District.Use.MANOR){
            var door=house.lot();
            var entrance=new BlockPos(cx+door.x(),door.y()+1,cz+door.z());
            for(var site:plan.district.sites){
                switch(site.use()){
                    case STORE,CARPENTER,TANNERY,TAILOR,APOTHECARY,JEWELER,BOOKSHOP,WAREHOUSE,LIBRARY,BREWERY -> {}
                    default -> {continue;}
                }
                var l=site.lot();
                double d=entrance.distSqr(new BlockPos(cx+l.X(-2,l.depth()-3),l.y()+1,cz+l.Z(-2,l.depth()-3)));
                if(d<distance){distance=d;tenant=l;}
            }
        }
        return lot==tenant;
    }
    private void settle(Plan plan,Resident.Trade role,int bedU,BlockPos work,BlockPos station,BlockPos square,BlockPos aisle){
        int d=lot.depth();
        var home=at(bedU,d-3);
        var bedroom=at(bedU,d-2);
        var doorstep=home;
        if(plan.layout>=11){
            shopfront(role);
            upstairs(role);
            if(role==Resident.Trade.GROCER||role==Resident.Trade.WEAVER&&lot.wing()!=0){
                int side=hearthSide(role.ordinal());
                bedroom=at(side*(lot.span()-1),3).above(4);
                doorstep=at(side*(lot.span()-2),3).above(4);
            }
            if(plan.layout>=15&&Architecture.annex(role)){
                if(lodging==null)lodging=Architecture.lodging(plan);
                var host=lodging.get(lot);
                if(host!=null){
                    bedroom=new BlockPos(cx+host.X(-2,4),host.y()+5,cz+host.Z(-2,4));
                    doorstep=new BlockPos(cx+host.X(-1,4),host.y()+5,cz+host.Z(-1,4));
                }
                new Buildings(this,lot).privateWing(role,host!=null);
            }else if(plan.layout<15&&(role==Resident.Trade.FLORIST||manorTenant(plan))){
                // One commuter per loft. The household downstairs keeps its original bed.
                var host=role==Resident.Trade.FLORIST?District.Use.TOWNHOUSE:District.Use.MANOR;
                Plan.Lot best=null;
                double distance=42*42;
                for(var site:plan.district.sites)if(site.use()==host){
                    var l=site.lot();
                    var entrance=new BlockPos(cx+l.x(),l.y()+1,cz+l.z());
                    if(home.distSqr(entrance)<distance){distance=home.distSqr(entrance);best=l;}
                }
                if(best!=null){
                    bedroom=new BlockPos(cx+best.X(-2,4),best.y()+5,cz+best.Z(-2,4));
                    doorstep=new BlockPos(cx+best.X(-1,4),best.y()+5,cz+best.Z(-1,4));
                }
            }
        }
        if(doorstep.equals(home)){
            var bed=STRAW_BED.defaultBlockState().setValue(HORIZONTAL_FACING,direction(0,-1));
            set(bedU,1,d-1,bed.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.FOOT));
            set(bedU,1,d-2,bed.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.HEAD));
        }else{
            set(bedU,1,d-1,BARREL);
            set(bedU,2,d-1,POTTED_FERN);
        }
        inhabit(plan,role,home,doorstep,bedroom,work,station,square,aisle);
    }

    void inhabit(Plan plan,Resident.Trade role,BlockPos home,BlockPos doorstep,BlockPos bedroom,
                 BlockPos work,BlockPos station,BlockPos square,BlockPos aisle){
        // A single owning chunk spawns the household, even if the bed crosses a seam.
        if(!clip.isInside(home))return;
        var person=TownPreview.RESIDENT.create(world.getLevel(),net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if(person!=null){
            person.moveIn(role,plan.seed,doorstep,bedroom,work,station,square,aisle);
            person.snapTo(home,0,0);
            world.addFreshEntity(person);
        }
    }

    private void furnish(int n,int eave,Direction front,boolean broadside){
        int w=lot.span(),d=lot.depth();
        int side=hearthSide(n);
        int hearth=side*(w-1);
        if(n!=1||lot.wing()==0){
            hearth(n,eave,front,broadside,hearth);
        }
        set(hearth,1,1,palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
        set(hearth-side,1,1,chair("spruce_chair",direction(side,0)));
        set(0,3,d/2,LANTERN.defaultBlockState().setValue(HANGING,true));
        set(0,1,d-1,n==0?CRAFTING_TABLE:BARREL);
        if(eave==4)return;
        // One flat tile at each end plus an adjacent clear tile to turn on.
        // Keep three full blocks of air above every tread, including the first.
        int stair=-hearth;
        for(int h=1;h<=4;h++){
            int v=d-1-h;
            for(int j=1;j<h;j++)set(stair,j,v,SPRUCE_PLANKS);
            set(stair,h,v,OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,front));
            for(int j=1;j<=3;j++)set(stair,h+j,v,AIR);
        }
        set(0,7,d/2,LANTERN.defaultBlockState().setValue(HANGING,true));
        set(side,5,d-1,BOOKSHELF);
    }

    private void hearth(int n,int eave,Direction front,boolean broadside,int hearth){
        int w=lot.span(),d=lot.depth();
        int cap=eave+(broadside?4:w+2);
        for(int h=1;h<cap;h++)set(hearth,h,d-1,h%4==0?BRICKS:STONE_BRICKS);
        set(hearth,cap,d-1,BRICK_WALL);
        // The chimney is behind the furnace. Leave the aisle on its front face clear.
        var oven=n==1?BLAST_FURNACE:FURNACE;
        set(hearth,1,d-2,oven.defaultBlockState().setValue(HORIZONTAL_FACING,front));
    }

    private void tavern(Direction front,Block timber,BlockState beam){
        int w=lot.span(),d=lot.depth(),side=lot.style()%2==0?1:-1;
        // Projecting gallery with a central pair of casements and lantern brackets.
        for(int u=1-w;u<w;u++){
            set(u,4,-2,beam);
            set(u,5,-2,Math.abs(u)==w-1?timber:DARK_OAK_FENCE);
            if(Math.abs(u)==w-1)set(u,6,-2,LANTERN);
            if(Math.abs(u)==2){
                set(u,3,-2,WOOL.red());
                set(u,2,-2,WOOL.yellow());
            }
            if(Math.abs(u)<=1)for(int h=6;h<=7;h++)
                set(u,h,-1,palette("mcwwindows:spruce_window",GLASS,front));
        }
        // Break up the wide plaster panels with paired windows and timber studs.
        for(int sign:new int[]{-1,1}){
            for(int h=5;h<=7;h++)set(sign*2,h,-1,timber);
            for(int h=2;h<=3;h++)set(sign*(w-2),h,0,palette("mcwwindows:spruce_window",GLASS,front));
            set(sign*(w-1),1,-1,SPRUCE_PLANKS);
            set(sign*(w-1),2,-1,POTTED_RED_TULIP);
            set(sign*2,9,-1,timber);
        }
        // The bar, casks and stools run down the hearth side. Keep the centre open.
        for(int v=1;v<=d-4;v++){
            set(side*(w-1),1,v,v%2==0?BARREL:SPRUCE_PLANKS);
            if(v%2==0)set(side*(w-1),2,v,BARREL);
            set(side*(w-2),1,v,AIR);
            set(side*(w-3),1,v,palette("mcwfurnitures:spruce_counter",DARK_OAK_PLANKS,direction(-side,0)));
            if(v%2==0&&w>=5)set(side*(w-4),1,v,chair("spruce_stool_chair",direction(side,0)));
        }
        set(side*(w-3),2,1,POTTED_FERN);
        for(int u=-1;u<=1;u++){
            set(u,1,d-1,u==0?BARREL:SPRUCE_PLANKS);
            set(u,2,d-1,u==0?POTTED_RED_TULIP:FLOWER_POT);
        }
        for(int v=1;v<=d-2;v++)set(0,1,v,v==1||v==d-2?CARPET.yellow():CARPET.red());
        int table=-side*(w-2);
        for(int v=2;v<=d-4;v+=3){
            set(table,1,v,palette("mcwfurnitures:spruce_table",DARK_OAK_PLANKS,front));
            for(int end:new int[]{-1,1})
                set(table,1,v+end,chair("spruce_chair",direction(0,-end)));
            set(table,3,v,LANTERN.defaultBlockState().setValue(HANGING,true));
        }
        // A reading nook in the loft, opposite the stairwell.
        set(side*(w-1),5,1,BOOKSHELF);
        set(side*(w-1),6,1,BOOKSHELF);
        set(side*(w-2),5,1,LECTERN.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite()));
        for(int v=2;v<d-2;v++)set(side,5,v,CARPET.green());
    }

    private void passage(int side,int v){
        int u=side*lot.span();
        set(u,0,v,SPRUCE_PLANKS);
        set(u,1,v,AIR);
        set(u,2,v,AIR);
        set(u,3,v,STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(AXIS,direction(0,1).getAxis()));
    }

    void sideHall(Direction front,Block timber,Block plaster,String roof){
        int w=lot.span(),sign=Integer.signum(lot.wing()),length=Math.abs(lot.wing());
        int centre=lot.wingStart(false)+2;
        var outward=direction(sign,0);
        var ridge=timber.defaultBlockState().setValue(AXIS,outward.getAxis());
        // The lower cross gable meets the solid upper wall of the two-storey house.
        for(int i=1;i<=length+1;i++)for(int j=-3;j<=3;j++){
            int u=sign*(w+i),v=centre+j,a=Math.abs(j);
            if(!inside(lot.X(u,v),lot.Z(u,v)))continue;
            boolean end=i==length,wall=a==2;
            if(i<=length&&a<=2){
                foundation(lot.X(u,v),lot.y(),lot.Z(u,v),end||wall?COBBLESTONE:SPRUCE_PLANKS,10);
                set(u,4,v,end||wall?ridge:SPRUCE_PLANKS.defaultBlockState());
                if(end||wall){
                    boolean post=end&&wall||wall&&i==1;
                    set(u,1,v,post?timber:COBBLESTONE);
                    var facing=end?outward:(j<0?front:front.getOpposite());
                    for(int h=2;h<=3;h++){
                        if(post)set(u,h,v,timber);
                        else if(end?j==0:i==length/2)set(u,h,v,palette("mcwwindows:spruce_window",GLASS,facing));
                        else set(u,h,v,plaster);
                    }
                }
                if(end)for(int h=1;h<=2-a;h++)set(u,4+h,v,j==0?timber:plaster);
            }else for(int h=2;h<=8;h++)set(u,h,v,AIR);
            if(j==0)set(u,7,v,ridge);
            else set(u,7-a,v,palette("mcwroofs:"+roof+"_steep_roof",SPRUCE_STAIRS,j<0?front.getOpposite():front));
        }
        passage(sign,centre-1);
        int far=sign*(w+length-1);
        set(far,1,centre,LOOM.defaultBlockState().setValue(HORIZONTAL_FACING,outward.getOpposite()));
        set(far,1,centre+1,WOOL.blue());
        set(sign*(w+2),3,centre,LANTERN.defaultBlockState().setValue(HANGING,true));
        for(int i=1;i<length-1;i++)set(sign*(w+i),1,centre,CARPET.cyan());
    }

    void smithy(Direction front){
        int w=lot.span(),sign=Integer.signum(lot.wing()),length=Math.abs(lot.wing());
        var beam=DARK_OAK_LOG.defaultBlockState().setValue(AXIS,direction(1,0).getAxis());
        // An open-sided stone yard with a slate canopy and a clear route through the shop.
        for(int i=1;i<=length;i++)for(int v=0;v<=4;v++){
            int u=sign*(w+i);
            foundation(lot.X(u,v),lot.y(),lot.Z(u,v),(i+v)%3==0?ANDESITE:STONE_BRICKS,4);
            if(v==0||v==4)set(u,4,v,beam);
            else set(u,4,v,DEEPSLATE_TILE_SLAB);
            if((v==0||v==4)&&i==length){
                set(u,1,v,STONE_BRICKS);
                for(int h=2;h<=3;h++)set(u,h,v,DARK_OAK_LOG);
            }
        }
        for(int u=w+1;u<=w+length;u++)
            foundation(lot.X(sign*u,-1),lot.y(),lot.Z(sign*u,-1),u%3==0?ANDESITE:COBBLESTONE,3);
        for(int u=w;u<=w+1;u++)
            set(sign*u,0,-2,STONE_BRICKS);
        passage(sign,2);
        int oven=sign*(w+2);
        for(int dx=-1;dx<=1;dx++){
            for(int h=1;h<=3;h++)set(oven+dx,h,4,h==1?STONE_BRICKS:BRICKS);
            set(oven+dx,3,3,BRICKS);
        }
        set(oven,1,3,BLAST_FURNACE.defaultBlockState().setValue(HORIZONTAL_FACING,front));
        set(oven,2,3,CAMPFIRE.defaultBlockState().setValue(LIT,true).setValue(HORIZONTAL_FACING,front));
        for(int h=4;h<=8;h++)set(oven,h,4,h==7?STONE_BRICKS:BRICKS);
        set(oven,9,4,BRICK_WALL);
        for(int i=1;i<=length;i++)
            set(sign*(w+i),4,-1,DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite()));
        set(oven,1,0,ANVIL.defaultBlockState().setValue(HORIZONTAL_FACING,front));
        set(sign*(w+length),1,2,WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3));
        set(sign*(w+length-1),1,4,SMITHING_TABLE);
        set(sign*(w+1),3,0,LANTERN.defaultBlockState().setValue(HANGING,true));
        set(sign*(w+length-1),3,0,LANTERN.defaultBlockState().setValue(HANGING,true));
    }
}
