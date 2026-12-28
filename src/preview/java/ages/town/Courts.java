package ages.town;

import ages.Decor;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** All cross-chunk details are selected solely from the saved survey. */
final class Courts {
    private final Mason m;
    private final Plan.Lot row;
    private final Direction back,right;
    private Courts(Mason m,Plan.Lot l){
        this.m=m;row=l;
        back=l.dx()>0?Direction.EAST:l.dx()<0?Direction.WEST:l.dz()>0?Direction.SOUTH:Direction.NORTH;
        right=back.getCounterClockWise();
    }
    private void set(int u,int h,int v,Block block){
        m.put(row.X(u,v),row.y()+h,row.Z(u,v),block);
    }
    private void piece(int u,int h,int v,String name,Direction front){
        m.put(row.X(u,v),row.y()+h,row.Z(u,v),Decor.state(name,front));
    }
    static void build(Mason m,Plan p){
        if(p.lots.size()<6||!p.lots.get(4).joined())return;
        var court=new Courts(m,p.lots.get(4));
        court.yard(false);
        if(!p.arcade.isEmpty()){
            new Courts(m,p.arcade.get(1)).yard(true);
            court.silk();
        }
    }
    private void silk(){
        // Ties span only genuinely paired gables. Keep five blocks clear
        // through the middle of the high street, even beneath the lanterns.
        for(int u:new int[]{-4,4}){
            for(int v=-8;v<=-2;v++){
                int x=row.X(u,v),z=row.Z(u,v);
                m.put(x,row.y()+7,z,STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(AXIS,back.getAxis()));
                if(v==-3||v==-7){
                    m.put(x,row.y()+6,z,IRON_CHAIN);
                    m.put(x,row.y()+5,z,LANTERN.defaultBlockState().setValue(HANGING,true));
                }else if(v==-5)piece(u,6,v,u>0?"heron_banner":"town_banner",right);
                else if(v==-4||v==-6)piece(u,6,v,u>0?"wheat_banner":"forked_banner",right);
            }
            for(int v:new int[]{-2,-8})piece(u,6,v,"knee_brace",v==-2?back.getOpposite():back);
        }
        for(int u:new int[]{-12,-4,4,12})for(int v:new int[]{-7,-3}){
            var front=v==-3?back.getOpposite():back;
            piece(u,1,v,Math.abs(u)==12?"street_lamp":"tree_planter",front);
            if(Math.abs(u)==4)piece(u,0,v,"drain_grate",front);
        }
    }
    private void yard(boolean west){
        // A clear two-block aisle leads to every private stair. The far
        // edge is furnished as the working side of each merchant's home.
        for(int u=-11;u<=11;u++){
            set(u,0,14,STONE_BRICKS);
            if(u%4!=0)set(u,0,13,ANDESITE);
            if(Math.abs(u)%8!=0)set(u,1,14,(u&1)==0?MOSSY_COBBLESTONE_SLAB:STONE_BRICK_SLAB);
        }
        for(int u:new int[]{-8,0,8}){
            piece(u-2,1,10,west?"firewood_stack":"rain_barrel",back);
            piece(u+1,1,10,"flower_box",back);
            if(u==0){
                piece(u,1,13,"stone_trough",back.getOpposite());
                piece(u-2,1,13,"handcart",right);
                piece(u+3,1,13,"street_lamp",back.getOpposite());
            }else{
                piece(u+2,1,13,"street_bench",back.getOpposite());
                piece(u-2,1,13,"tree_planter",back.getOpposite());
            }
            int trunk=u+(u==0?1:0);
            set(trunk,0,13,MOSS_BLOCK);
            for(int h=1;h<=4;h++)set(trunk,h,13,OAK_LOG);
            for(int i=-2;i<=2;i++)for(int j=-1;j<=1;j++)for(int h=3;h<=6;h++){
                if(i==0&&j==0&&h<=4||i*i+j*j+Math.abs(5-h)*2>5)continue;
                var leaves=Math.floorMod(i*7+j*3+h+u,5)==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES;
                m.put(row.X(trunk+i,13+j),row.y()+h,row.Z(trunk+i,13+j),leaves.defaultBlockState().setValue(PERSISTENT,true));
            }
        }
    }
}
