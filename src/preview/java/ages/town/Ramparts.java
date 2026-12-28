package ages.town;

import net.minecraft.core.Direction;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;


// Place one course at a time on the terrain. Gate roads and their clearances
// were reserved before the district planner chose any building sites.
final class Ramparts {
    private final Mason m;
    private final Plan p;
    private final int WALL;
    Ramparts(Mason mason,Plan plan){m=mason;p=plan;WALL=p.wall();}

    void build(){
        if(p.layout>=16){
            // Open roads take the place of enclosing ramparts. One shallow
            // timber gateway per main approach leaves the neighbouring meadows open.
            for(var g:p.district.gates)arch(g);
            return;
        }
        for(int[] axis:District.AXES){
            int dx=axis[0],dz=axis[1];
            District.Gate gate=null;
            for(var g:p.district.gates)if(g.dx()==dx&&g.dz()==dz)gate=g;
            for(int u=-WALL+3;u<=WALL-3;u++){
                if(gate!=null&&Math.abs(u-gate.shift())<=5)continue;
                int x=dx*WALL+dz*u,z=dz*WALL-dx*u;
                int y=Math.max(p.sea,p.height(x,z));
                if(p.layout>=14){
                    // Long level courses. Follow the survey in six-block steps.
                    int mid=Math.floorDiv(u,6)*6+3;
                    y=Math.max(p.sea,p.height(dx*WALL+dz*mid,dz*WALL-dx*mid));
                }
                for(int a=-1;a<=1;a++){
                    int xx=x+a*dx,zz=z+a*dz;
                    if(!m.inside(xx,zz))continue;
                    int bottom=Math.max(p.sea,Math.min(y,p.height(xx,zz)))-3;
                    m.foundation(xx,bottom,zz,COBBLESTONE,14,60);
                    for(int h=bottom+1;h<=y+5;h++)m.put(xx,h,zz,
                        h<=y+1?COBBLESTONE:(h+u)%11==0?MOSSY_STONE_BRICKS:STONE_BRICKS);
                    if(a==1){
                        m.put(xx,y+6,zz,STONE_BRICKS);
                        if(u%2==0)m.put(xx,y+7,zz,STONE_BRICKS);
                        if(u%12==0)m.put(xx,y+8,zz,LANTERN);
                    }
                }
            }
            if(gate!=null)gatehouse(gate);
            int x=(dx+dz)*WALL,z=(dz-dx)*WALL;
            tower(x,z,Math.max(p.sea,p.height(x,z)),dx,dz);
        }
    }
    private void arch(District.Gate g){
        int dx=g.dx(),dz=g.dz(),y=g.y();
        int x=dx*WALL+dz*g.shift(),z=dz*WALL-dx*g.shift();
        Direction out=dx>0?Direction.EAST:dx<0?Direction.WEST:dz>0?Direction.SOUTH:Direction.NORTH;
        var beam=DARK_OAK_LOG.defaultBlockState().setValue(AXIS,out.getClockWise().getAxis());
        for(int u=-4;u<=4;u++){
            int a=x+u*dz,b=z-u*dx;
            for(int v=-2;v<=2;v++){
                m.foundation(a+v*dx,y,b+v*dz,Math.abs(u)<=2?COBBLESTONE:GRASS_BLOCK,10);
                if(Math.abs(u)==3&&Math.abs(v)==1){
                    for(int h=1;h<=5;h++)m.put(a+v*dx,y+h,b+v*dz,h<3?STONE_BRICKS:DARK_OAK_LOG);
                    m.put(a+v*dx*2,y+4,b+v*dz*2,ages.Decor.state("wall_lantern",v<0?out.getOpposite():out));
                }
                if(Math.abs(v)==1)m.put(a+v*dx,y+6,b+v*dz,beam);
                if(Math.abs(v)==1&&Math.abs(u)==2)m.put(a+v*dx,y+5,b+v*dz,
                    ages.Decor.state("knee_brace",u<0?out.getCounterClockWise():out.getClockWise()));
                if(v==0)m.put(a,y+8,b,beam);
                else m.put(a+v*dx,y+8-Math.abs(v),b+v*dz,BRICK_STAIRS.defaultBlockState()
                    .setValue(HORIZONTAL_FACING,v<0?out:out.getOpposite()));
            }
            m.put(a,y+6,b,beam);
            if(Math.abs(u)==3||u==0)m.put(a,y+7,b,beam);
            if(u==0){
                m.put(a,y+5,b,LANTERN.defaultBlockState().setValue(HANGING,true));
                m.put(a+dx,y+5,b+dz,beam);
                m.put(a+2*dx,y+5,b+2*dz,ages.Decor.state("town_banner",out));
            }
        }
        Signboard.road(m,x+4*dz+2*dx,y+1,z-4*dx+2*dz,out,Establishments.town(p),"City gate");
    }
    private void gatehouse(District.Gate g){
        int dx=g.dx(),dz=g.dz(),y=g.y();
        int x=dx*WALL+dz*g.shift(),z=dz*WALL-dx*g.shift();
        if(p.layout>=15){
            // Cut stone piers flank the outer walk. Keep the gate approach and
            // the gaps in the homestead fences free of posts and foliage.
            for(int side:new int[]{-1,1})for(int i=8;i<=39;i++){
                int u=g.shift()+i*side;
                if(Math.abs(u)>WALL-5)continue;
                int xx=dx*(WALL+2)+dz*u,zz=dz*(WALL+2)-dx*u;
                int h=p.height(xx,zz);
                if(h<p.sea)continue;
                if(i%8==0){
                    for(int n=0;n<=3;n++)m.put(xx,h+n,zz,n==1?CHISELED_STONE_BRICKS:STONE_BRICKS);
                    m.put(xx,h+4,zz,STONE_BRICK_SLAB);
                    m.put(xx+dx,h+3,zz+dz,ages.Decor.state("wall_lantern",dx>0?Direction.EAST:dx<0?Direction.WEST:dz>0?Direction.SOUTH:Direction.NORTH));
                }else{
                    m.put(xx,h,zz,MOSS_BLOCK);
                    if(i%5!=1)m.put(xx,h+1,zz,(i%3==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES).defaultBlockState().setValue(PERSISTENT,true));
                }
            }
        }
        for(int sign:new int[]{-1,1})tower(x+sign*4*dz,z-sign*4*dx,y,dx,dz);
        for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++){
            int xx=x+u*dz+v*dx,zz=z-u*dx+v*dz;
            if(!m.inside(xx,zz))continue;
            m.foundation(xx,y,zz,STONE_BRICKS,13,60);
            int top=6-Math.abs(u)/2;
            for(int h=top;h<=8;h++)m.put(xx,y+h,zz,h==top?DARK_OAK_LOG:STONE_BRICKS);
            if(v==2){
                m.put(xx,y+9,zz,u%2==0?CHISELED_STONE_BRICKS:STONE_BRICK_SLAB);
                if(u==0)m.put(xx,y+10,zz,LANTERN);
            }
            if(p.layout>=15&&Math.abs(v)==2){
                Direction facing=dx>0?Direction.EAST:dx<0?Direction.WEST:dz>0?Direction.SOUTH:Direction.NORTH;
                if(v<0)facing=facing.getOpposite();
                if(Math.abs(u)==2){
                    m.put(xx+facing.getStepX(),y+4,zz+facing.getStepZ(),ages.Decor.state("wall_lantern",facing));
                    m.put(xx+facing.getStepX(),y+7,zz+facing.getStepZ(),ages.Decor.state("forked_banner",facing));
                }
                if(u==0){
                    m.put(xx,y+7,zz,CHISELED_STONE_BRICKS);
                    m.put(xx+facing.getStepX(),y+7,zz+facing.getStepZ(),ages.Decor.state("town_banner",facing));
                }
            }
            if(Math.abs(u)==2){
                m.put(xx,y+1,zz,CHISELED_STONE_BRICKS);
                for(int h=2;h<top;h++)m.put(xx,y+h,zz,POLISHED_ANDESITE);
            }
        }
    }
    private void tower(int x,int z,int y,int dx,int dz){
        var inward=dx>0?Direction.WEST:dx<0?Direction.EAST:dz>0?Direction.NORTH:Direction.SOUTH;
        boolean corner=Math.abs(x)==WALL&&Math.abs(z)==WALL;
        // At a corner the wall meets the middle of both inner faces.
        // Open the inside elbow and give it a landing clear of both walls.
        if(corner)for(int u=-4;u<=-2;u++)for(int v=-4;v<=-2;v++)
            m.foundation(x+u*dz+v*dx,y,z-u*dx+v*dz,STONE_BRICKS,5,60);
        for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++){
            int xx=x+u*dz+v*dx,zz=z-u*dx+v*dz;
            if(!m.inside(xx,zz))continue;
            boolean edge=Math.abs(u)==2||Math.abs(v)==2;
            m.foundation(xx,y,zz,COBBLESTONE,16,60);
            for(int h=1;h<=11;h++){
                if(edge){
                    if(h<=3&&(corner?u<0&&v<0:v==-2&&u==0))continue;
                    boolean slit=(u==0||v==0)&&(h==8||h==9);
                    m.put(xx,y+h,zz,slit?IRON_BARS:h==5||h==10?DARK_OAK_PLANKS:STONE_BRICKS);
                }else if(h==10)m.put(xx,y+h,zz,SPRUCE_PLANKS);
            }
            if(edge&&(u+v)%2==0)m.put(xx,y+12,zz,CHISELED_STONE_BRICKS);
            if(Math.abs(u)==2&&Math.abs(v)==2)m.put(xx,y+13,zz,LANTERN);
            // Keep the ladder's support in the same chunk if a seam cuts the tower.
            if(u==1&&v==1){
                boolean back=m.inside(xx+dx,zz+dz);
                Direction face=back?inward:inward.getCounterClockWise();
                int ax=xx-face.getStepX(),az=zz-face.getStepZ();
                if(m.inside(ax,az))for(int h=1;h<=10;h++)
                    m.put(xx,y+h,zz,LADDER.defaultBlockState().setValue(HORIZONTAL_FACING,face));
            }
        }
    }
}
