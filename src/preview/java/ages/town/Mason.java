package ages.town;

import net.minecraft.tags.BlockTags;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class Mason {
    private final WorldGenLevel world;
    private final BoundingBox clip;
    private final int cx,cz;
    private Plan.Lot lot;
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
    private boolean inside(int x,int z){
        return clip.isInside(cx+x,clip.minY(),cz+z);
    }
    private void put(int x,int y,int z,BlockState s){
        if(clip.isInside(cx+x,y,cz+z))world.setBlock(new BlockPos(cx+x,y,cz+z),s,Block.UPDATE_CLIENTS);
    }
    private void put(int x,int y,int z,Block b){put(x,y,z,b.defaultBlockState());}
    private void foundation(int x,int y,int z,Block surface,int clearance){
        if(!inside(x,z))return;
        for(int i=1;i<=clearance;i++){
            BlockPos pos=new BlockPos(cx+x,y+i,cz+z);
            if(!world.getBlockState(pos).isAir())put(x,y+i,z,AIR);
        }
        for(int i=1;i<=12;i++){
            var state=world.getBlockState(new BlockPos(cx+x,y-i,cz+z));
            if(state.isSolidRender()&&state.getFluidState().isEmpty())break;
            put(x,y-i,z,(x+i+z)%5==0?MOSSY_COBBLESTONE:COBBLESTONE);
        }
        put(x,y,z,surface);
    }
    private void trimTrees(Plan p){
        // Run before placing timber. Keep the forest outside the street and roof margins.
        var pos=new BlockPos.MutableBlockPos();
        for(int x=Math.max(-Plan.R,clip.minX()-cx);x<=Math.min(Plan.R,clip.maxX()-cx);x++)
            for(int z=Math.max(-Plan.R,clip.minZ()-cz);z<=Math.min(Plan.R,clip.maxZ()-cz);z++){
                if(!p.clearance.contains(new Plan.Point(x,z)))continue;
                int ground=p.height(x,z);
                for(int y=ground-3;y<=ground+26;y++){
                    var state=world.getBlockState(pos.set(cx+x,y,cz+z));
                    if(state.is(BlockTags.LOGS)||state.is(BlockTags.LEAVES))put(x,y,z,AIR);
                }
            }
    }
    void build(Plan p){
        trimTrees(p);
        for(var e:p.paving.entrySet()){
            int x=e.getKey().x(),z=e.getKey().z();
            if(!inside(x,z))continue;
            int r=Math.floorMod(x*131+z*31+x*z,11);
            Block surface=x*x+z*z<60?(r<7?COBBLESTONE:r<9?ANDESITE:STONE_BRICKS):
                (r<3?GRAVEL:r<6?COARSE_DIRT:r<9?PACKED_MUD:COBBLESTONE);
            int y=e.getValue();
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
        for(int n=0;n<p.lots.size();n++){
            lot=p.lots.get(n);
            if(!clip.intersects(cx+lot.x()-13,cz+lot.z()-13,cx+lot.x()+13,cz+lot.z()+13))continue;
            if(n>=6&&n%4==2)garden();
            else house(n);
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
    }
    private void set(int u,int h,int v,BlockState state){
        put(lot.X(u,v),lot.y()+h,lot.Z(u,v),state);
    }
    private void set(int u,int h,int v,Block block){set(u,h,v,block.defaultBlockState());}
    private Direction direction(int u,int v){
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
    private void house(int n){
        int w=lot.span(),d=lot.depth(),s=lot.style();
        boolean forge=n==1, cottage=n==4;
        int eave=n==0||n==2||(!forge&&!cottage&&s%3==0)?8:4;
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
                for(int j=-2;j<=2;j++){
                    int v=d/2+j;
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
        }else if(n==1){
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
        furnish(n,eave,front,broadside,entry);
    }

    private void furnish(int n,int eave,Direction front,boolean broadside,int entry){
        int w=lot.span(),d=lot.depth();
        int side=entry!=0?-entry:(lot.style()%2==0?1:-1);
        int hearth=side*(w-1);
        int cap=eave+(broadside?4:w+2);
        for(int h=1;h<cap;h++)set(hearth,h,d-1,h%4==0?BRICKS:STONE_BRICKS);
        set(hearth,cap,d-1,BRICK_WALL);
        // The chimney is behind the furnace. Leave the aisle on its front face clear.
        var oven=n==1?BLAST_FURNACE:FURNACE;
        set(hearth,1,d-2,oven.defaultBlockState().setValue(HORIZONTAL_FACING,front));
        set(hearth,1,1,palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
        set(hearth-side,1,1,palette("mcwfurnitures:spruce_chair",SPRUCE_STAIRS,direction(side,0)));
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
}
