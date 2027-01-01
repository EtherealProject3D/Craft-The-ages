package ages.town;

import ages.Decor;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** South-facing cottages. The lane and each bedside landing are on one level. */
final class StaffHouse {
    private final Mason m;
    private final int y,span;
    private final boolean late;

    private StaffHouse(ServerLevel w,BlockPos door,int people,boolean late){
        this.late=late;
        span=Math.max(4,people);
        y=door.getY()-1;
        int x=door.getX(),z=door.getZ();
        m=new Mason(w,new BoundingBox(x-span-1,y,z-11,x+span+1,y+13,z+3),x,z);
    }
    static List<BlockPos> build(ServerLevel w,BlockPos door,int people,boolean late){
        var house=new StaffHouse(w,door,people,late);
        house.shell();
        house.entry();
        return house.rooms(people);
    }

    private void shell(){
        for(int u=-span;u<=span;u++)for(int v=0;v<=10;v++){
            boolean end=v==0||v==10,side=Math.abs(u)==span;
            m.put(u,y,-v,SPRUCE_PLANKS);
            m.put(u,y+4,-v,end||side?DARK_OAK_LOG.defaultBlockState().setValue(AXIS,
                end?Direction.Axis.X:Direction.Axis.Z):SPRUCE_PLANKS.defaultBlockState());
            if(!end&&!side)continue;
            var face=end?(v==0?Direction.SOUTH:Direction.NORTH):(u>0?Direction.EAST:Direction.WEST);
            boolean stud=side&&end||(end?Math.abs(u)==1||Math.abs(u)==4:v==5);
            boolean pane=end?Math.abs(u)==2||Math.abs(u)==span-1:v==2||v==3||v==7;
            m.put(u,y+1,-v,stud?STONE_BRICKS.defaultBlockState():Decor.state("fieldstone",face));
            for(int h=2;h<=3;h++)m.put(u,y+h,-v,stud?DARK_OAK_LOG.defaultBlockState():
                pane?Mason.palette("mcwwindows:spruce_window",GLASS,face):
                    Decor.state(h==3?"braced_panel":"lime_plaster",face));
            if(v==0)m.put(u,y+(stud?3:1),1,Decor.state(stud?"corbel":"flower_box",face));
        }
        for(int u=-span-1;u<=span+1;u++)for(int v=-1;v<=11;v++){
            int rise=span-Math.abs(u),top=y+5+rise;
            if(v==0||v==10){
                var face=v==0?Direction.SOUTH:Direction.NORTH;
                for(int h=1;h<=rise;h++){
                    if(h==rise||u==0||Math.abs(u)==2)m.put(u,y+4+h,-v,DARK_OAK_LOG);
                    else if(Math.abs(u)==1&&h<=2)m.put(u,y+4+h,-v,Mason.palette("mcwwindows:spruce_window",GLASS,face));
                    else m.put(u,y+4+h,-v,Decor.state(h==1?"crossed_panel":"lime_plaster",face));
                }
            }
            if(u==0)m.put(u,top,-v,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.Z));
            else{
                Direction up=u<0?Direction.EAST:Direction.WEST;
                m.put(u,top,-v,v==-1||v==11?DARK_OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,up):
                    late?Mason.palette("mcwroofs:deepslate_steep_roof",DEEPSLATE_TILE_STAIRS,up):
                        Mason.palette("mcwroofs:bricks_steep_roof",BRICK_STAIRS,up));
            }
        }
        for(int h=5;h<=9;h++)m.put(span-1,y+h,-5,h==9?BRICK_WALL:h==8?STONE_BRICKS:BRICKS);
    }
    private void entry(){
        var door=SPRUCE_DOOR.defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH);
        m.put(0,y+1,0,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER));
        m.put(0,y+2,0,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
        m.put(0,y+3,0,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,Direction.Axis.X));
        for(int u=-1;u<=1;u++)for(int v=1;v<=3;v++)
            m.put(u,y,v,u==0?SMOOTH_STONE:STONE_BRICKS);
        m.put(0,y+1,1,AIR);
        m.put(-1,y+2,1,Decor.state("wall_lantern",Direction.SOUTH));
        m.sign(1,y+2,1,Direction.SOUTH,"Inn staff",late?"Late shift":"Early shift");
        m.put(0,y+6,1,Decor.state("inn_banner",Direction.SOUTH));
        for(int u:new int[]{-span,span}){
            m.put(u,y,1,STONE_BRICKS);
            m.put(u,y+1,1,Decor.state("tree_planter",Direction.SOUTH));
        }
    }

    private List<BlockPos> rooms(int people){
        var beds=new ArrayList<BlockPos>();
        for(int i=0;i<people;i++){
            int u=1-people+2*i;
            var bed=(late?BED.blue():BED.green()).defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH);
            m.put(u,y+1,-8,bed.setValue(AbstractBedBlock.PART,BedPart.FOOT));
            m.put(u,y+1,-9,bed.setValue(AbstractBedBlock.PART,BedPart.HEAD));
            beds.add(new BlockPos(m.cx+u,y+1,m.cz-8));
            if(i>0){
                m.put(u-1,y+1,-9,Decor.state("bedside_table",Direction.SOUTH));
                m.put(u-1,y+2,-9,Decor.state(i%2==0?"reading_lamp":"flower_box",Direction.SOUTH));
            }
        }
        for(int side:new int[]{-1,1}){
            int x=side*(span-1);
            var in=side<0?Direction.EAST:Direction.WEST;
            m.put(x,y+1,-1,BOOKSHELF);
            m.put(x,y+2,-1,POTTED_FERN);
            m.put(x,y+1,-3,Decor.state("armchair",in));
            m.put(x,y+1,-4,Decor.state("bedside_table",in));
            m.put(x,y+2,-4,Decor.state("reading_lamp",in));
            m.put(x,y+1,-5,Decor.state(side<0?"washstand":"hearth",in));
            for(int v:new int[]{3,7})m.put(side*(span/2),y+3,-v,LANTERN.defaultBlockState().setValue(HANGING,true));
        }
        for(int v=2;v<=5;v++)m.put(0,y+1,-v,Decor.state("blue_runner",Direction.SOUTH));
        return beds;
    }
}
