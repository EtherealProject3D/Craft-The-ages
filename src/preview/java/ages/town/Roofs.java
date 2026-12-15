package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.District.Use.*;

// Keep the roof within the one-block verge already reserved around the lot.
final class Roofs {
    private final Mason m;
    private final District.Site site;
    private final int w,d,start,eave;
    private final String roof;
    private final Block timber,wall,stair,cap;
    private final Direction front,right;

    Roofs(Mason m,District.Site site,String roof,Block timber,Block wall,int start,int eave){
        this.m=m;this.site=site;this.roof=roof;this.timber=timber;this.wall=wall;
        this.start=start;this.eave=eave;w=site.lot().span();d=site.lot().depth();
        front=m.direction(0,-1);right=m.direction(1,0);
        stair=switch(roof){
            case "deepslate" -> DEEPSLATE_TILE_STAIRS;
            case "bricks" -> BRICK_STAIRS;
            case "orange_terracotta" -> RED_SANDSTONE_STAIRS;
            default -> SPRUCE_STAIRS;
        };
        cap=switch(roof){
            case "deepslate" -> DEEPSLATE_TILES;
            case "bricks" -> BRICKS;
            case "orange_terracotta" -> DYED_TERRACOTTA.orange();
            default -> SPRUCE_PLANKS;
        };
    }
    private void tile(int u,int h,int v,Direction up){
        m.set(u,h,v,Mason.palette("mcwroofs:"+roof+"_steep_roof",stair,up));
    }
    private BlockState beam(Direction dir){
        return DARK_OAK_LOG.defaultBlockState().setValue(AXIS,dir.getAxis());
    }
    void build(){
        switch(site.roof()){
            case GABLE,STEPPED -> gable();
            case DORMER -> transverse();
            case HIP -> hip();
            case BATTLEMENT -> treasury();
        }
        if(site.use()==BREWERY||site.use()==TOWNHOUSE||site.use()==FARMSTEAD||
           site.use()==MANOR||site.use()==APOTHECARY||site.use()==BARRACKS){
            int side=site.variant()%2==0?1:-1;
            int u=side*(w-1),v=d-2;
            // Begin at the ceiling so the flue cannot obstruct a bed or landing.
            int top=eave+4;
            for(int y=eave+1;y<=top;y++)m.set(u,y,v,y==top?POLISHED_ANDESITE:BRICKS);
            m.set(u,top+1,v,BRICK_WALL);
        }
    }
    private void gable(){
        boolean stepped=site.roof()==District.Roof.STEPPED;
        for(int u=-w-1;u<=w+1;u++){
            int a=Math.abs(u),rise=w-a;
            int y=eave+rise+1;
            for(int v=stepped?start:start-1;v<=d+1;v++){
                if(v==start||v==d)for(int h=1;h<=rise;h++){
                    if(h==2&&a==0)m.set(u,eave+h,v,Mason.palette("mcwwindows:spruce_window",GLASS,v==start?front:front.getOpposite()));
                    else m.set(u,eave+h,v,h==rise||u==0?timber:wall);
                }
                if(u==0)m.set(u,y,v,beam(front));
                else tile(u,y,v,u<0?right:right.getOpposite());
            }
            if(stepped&&a<=w){
                // The masonry rises one course above the pitch, capped in stone.
                Block trim=site.use()==COURT?SMOOTH_SANDSTONE:BRICKS;
                m.set(u,y,start,trim);
                m.set(u,y+1,start,a%2==0?CHISELED_STONE_BRICKS:STONE_BRICKS);
                m.set(u,y+2,start,STONE_BRICK_SLAB);
                m.set(u,eave,start-1,STONE_BRICK_SLAB.defaultBlockState().setValue(SLAB_TYPE,SlabType.TOP));
            }
        }
        if(!stepped){
            for(int s:new int[]{-1,1})m.set(s,eave+1,start,timber);
            m.set(0,eave,start-1,beam(front));
        }
    }
    private void transverse(){
        int middle=(d+start)/2;
        for(int v=start-1;v<=d+1;v++){
            int rise=Math.min(v-start,d-v);
            for(int u=-w-1;u<=w+1;u++){
                if(Math.abs(u)==w)for(int h=1;h<=rise;h++)
                    m.set(u,eave+h,v,h==rise||v==middle?timber:wall);
                if(rise==(d-start)/2)m.set(u,eave+rise+1,v,beam(right));
                else tile(u,eave+rise+1,v,v<middle?front.getOpposite():front);
            }
        }
        int offset=w>=4?2:0;
        for(int center=-offset;center<=offset;center+=4){
            for(int j=-2;j<=2;j++){
                int top=eave+3-Math.abs(j),u=center+j;
                if(Math.abs(j)<=1)m.set(u,eave,start-1,beam(right));
                for(int v=start-1;v<=start+2;v++){
                    if(top<eave+v-start+1)continue;
                    if(v==start)for(int y=eave+1;y<top;y++){
                        if(j==0)m.set(u,y,v,STAINED_GLASS.lightBlue());
                        else m.set(u,y,v,timber);
                    }
                    if(j==0)m.set(u,top,v,beam(front));
                    else tile(u,top,v,j<0?right:right.getOpposite());
                }
            }
        }
    }
    private void hip(){
        int peak=Math.min(w,(d-start)/2);
        for(int v=start-1;v<=d+1;v++)for(int u=-w-1;u<=w+1;u++){
            int side=w-Math.abs(u),end=Math.min(v-start,d-v);
            int rise=Math.min(side,end),y=eave+rise+1;
            if(side==end||rise==peak)m.set(u,y,v,cap);
            else if(side<end)tile(u,y,v,u<0?right:right.getOpposite());
            else tile(u,y,v,v-start<d-v?front.getOpposite():front);
        }
        if(site.use()==MANOR||site.use()==BARRACKS){
            int middle=(d+start)/2;
            for(int u=-1;u<=1;u++)for(int v=middle-1;v<=middle+1;v++){
                boolean corner=u!=0&&v!=middle;
                for(int h=peak;h<=peak+2;h++)m.set(u,eave+h,v,h==peak?STONE_BRICKS:corner?DARK_OAK_LOG:GLASS);
            }
            for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)
                m.set(a,eave+5+peak-Math.max(Math.abs(a),Math.abs(b)),middle+b,DEEPSLATE_TILES);
            m.set(0,eave+peak+6,middle,LANTERN);
        }
    }
    private void treasury(){
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            boolean side=Math.abs(u)==w,end=v==0||v==d;
            m.set(u,eave,v,side||end?POLISHED_ANDESITE:STONE_BRICKS);
            if(!side&&!end)continue;
            m.set(u,eave+1,v,STONE_BRICKS);
            if((u+v)%2==0||side&&end)m.set(u,eave+2,v,CHISELED_STONE_BRICKS);
            if(side&&end)m.set(u,eave+3,v,LANTERN);
        }
    }
}
