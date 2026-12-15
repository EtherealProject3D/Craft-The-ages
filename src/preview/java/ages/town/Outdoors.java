package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.District.Use.*;

// Local axes follow the wing or face away from the street. All work
// stays in the reserved rectangle, including tree crowns and roof edges.
final class Outdoors {
    private final Mason m;
    private final Commons.Place place;
    private final Plan.Lot l;
    private final Direction front,right;
    private final int style,d;
    Outdoors(Mason mason,Commons.Place place){
        m=mason;this.place=place;l=place.plot();style=l.style();d=l.depth();
        front=m.direction(0,-1);right=m.direction(1,0);
    }
    private void put(int u,int h,int v,Block b){m.set(u,h,v,b);}
    private void put(int u,int h,int v,BlockState b){m.set(u,h,v,b);}
    private void floor(int u,int v,Block b,int clearance){
        m.foundation(l.X(u,v),l.y(),l.Z(u,v),b,clearance);
    }
    private void post(int u,int v,int h,Block block){
        for(int i=1;i<=h;i++)put(u,i,v,block);
    }
    private BlockState beam(Direction dir){
        return DARK_OAK_LOG.defaultBlockState().setValue(AXIS,dir.getAxis());
    }
    private void hang(int u,int h,int v){
        put(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));
    }
    private void window(int u,int h,int v,Direction face){
        put(u,h,v,Mason.palette("mcwwindows:spruce_window",GLASS,face));
    }

    void build(){
        if(place.extension()){wing();return;}
        for(int u=-l.span();u<=l.span();u++)for(int v=0;v<=d;v++)floor(u,v,GRASS_BLOCK,9);
        switch(place.kind()){
            case GREEN -> garden();
            case GROVE -> grove();
            case FOUNTAIN -> fountain();
            case WASH -> laundry();
            case CART -> cart();
            case LAMP -> lamp();
            case FLOWERS -> flowers();
            case BENCH -> bench();
            default -> throw new IllegalStateException(place.kind().name());
        }
    }

    private void wing(){
        boolean glazed=place.kind()==Commons.Kind.GLASSHOUSE;
        boolean open=place.kind()==Commons.Kind.WORKSHED;
        String roof=open?"spruce_planks":style%2==0?"bricks":"deepslate";
        // Join through one wall section only. The eave immediately outside
        // the wall is rebuilt with the lower roof, including across seams.
        put(0,1,0,AIR);put(0,2,0,AIR);put(0,3,0,beam(right));
        for(int v=1;v<=d;v++)for(int u=-2;u<=2;u++){
            int a=Math.abs(u);
            floor(u,v,open?COBBLESTONE:SPRUCE_PLANKS,10);
            boolean end=v==d,side=a==2;
            if(side||end){
                boolean column=side&&(v==1||end);
                if(column)post(u,v,3,DARK_OAK_LOG);
                else if(!open){
                    put(u,1,v,glazed?MUD_BRICKS:STONE_BRICKS);
                    var face=end?front.getOpposite():u<0?right.getOpposite():right;
                    if(glazed||end||v==2||v==d-1)window(u,2,v,face);
                    else put(u,2,v,CALCITE);
                    if(glazed)window(u,3,v,face);
                }
                if(!glazed||column)put(u,3,v,beam(end?right:front));
            }
            if(end)for(int y=4;y<6-a;y++)put(u,y,v,glazed?GLASS:u==0?DARK_OAK_LOG:CALCITE);
            if(a==0)put(0,6,v,beam(front));
            else if(glazed&&v!=d&&v!=1)put(u,6-a,v,GLASS);
            else put(u,6-a,v,Mason.palette("mcwroofs:"+roof+"_steep_roof",
                open?SPRUCE_STAIRS:style%2==0?BRICK_STAIRS:DEEPSLATE_TILE_STAIRS,u<0?right:right.getOpposite()));
        }
        for(int u=-1;u<=1;u++)put(u,4,1,beam(right));
        hang(0,3,1);
        if(open){
            for(int v=2;v<=d;v++){
                put(-1,1,v,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
                if(v==d)put(1,1,v,BARREL);
            }
            put(-1,2,d,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
            put(1,1,1,CRAFTING_TABLE);
        }else if(glazed){
            for(int s:new int[]{-1,1})for(int v=1;v<d;v++){
                put(s,1,v,SPRUCE_PLANKS);
                put(s,2,v,(s+v)%3==0?POTTED_FERN:v%2==0?POTTED_ALLIUM:POTTED_RED_TULIP);
            }
        }else{
            put(-1,1,d-1,BOOKSHELF);put(-1,2,d-1,BOOKSHELF);
            put(1,1,d-1,Mason.palette("mcwfurnitures:spruce_desk",CRAFTING_TABLE,right.getOpposite()));
            put(1,1,d-2,m.chair("spruce_chair",front.getOpposite()));
            if(d>=4){put(-1,1,1,BARREL);put(-1,2,1,POTTED_FERN);}
            put(0,1,d-1,CARPET.red());
        }
    }

    private BlockState leaves(Block block){
        return block.defaultBlockState().setValue(PERSISTENT,true);
    }
    private void tree(int v,int h,boolean pink){
        var leaf=leaves(pink?CHERRY_LEAVES:OAK_LEAVES);
        for(int y=h-2;y<=h+1;y++)for(int u=-2;u<=2;u++)for(int j=-2;j<=2;j++){
            int dist=u*u+j*j;
            int radius=y==h+1?1:y==h-2?4:6;
            if(dist>radius)continue;
            if(dist>4&&Math.floorMod(u*7+j*3+y+style,5)==0)continue;
            put(u,y,v+j,leaf);
        }
        post(0,v,h-1,pink?CHERRY_LOG:OAK_LOG);
        put(1,h-2,v,(pink?CHERRY_LOG:OAK_LOG).defaultBlockState().setValue(AXIS,right.getAxis()));
    }
    private Block bloom(int i){
        return switch(Math.floorMod(i+style,5)){
            case 0 -> POPPY;case 1 -> OXEYE_DAISY;case 2 -> CORNFLOWER;case 3 -> DANDELION;
            default -> ALLIUM;
        };
    }
    private void grove(){
        tree(2,5+style%2,style%5==0);
        for(int u=-2;u<=2;u++)for(int v=0;v<=4;v++){
            if(u==0&&v==2)continue;
            int i=Math.floorMod(u*7+v*3+style,11);
            if(i<2)put(u,1,v,bloom(u+v));
            if(i==3||i==6)put(u,1,v,SHORT_GRASS);
            if(i==4&&Math.abs(u)==2)put(u,1,v,leaves(AZALEA_LEAVES));
        }
    }
    private void garden(){
        for(int u=-3;u<=3;u++)for(int v=0;v<=6;v++){
            if(Math.abs(u)==3||v==6||v==0&&Math.abs(u)>=2){
                if(Math.abs(u)==3&&(v==0||v==6)){
                    put(u,1,v,STONE_BRICKS);put(u,2,v,LANTERN);
                }else put(u,1,v,leaves((u+v)%3==0?FLOWERING_AZALEA_LEAVES:AZALEA_LEAVES));
            }else if(Math.abs(u)<=1&&v<=2||Math.abs(u)==1&&v<=4||v==5)
                put(u,0,v,(u+v)%3==0?GRAVEL:PACKED_MUD);
            else if(v<=2||v==4)put(u,1,v,bloom(v+u));
        }
        for(int s:new int[]{-1,1}){
            put(2*s,1,2,m.chair("oak_chair",front.getOpposite()));
            put(2*s,1,3,Mason.palette("mcwfurnitures:oak_table",OAK_PLANKS,front));
            put(2*s,1,4,m.chair("oak_chair",front));
        }
        tree(3,6,true);
    }
    private void fountain(){
        // The entire lip is a full block above ground. Even at a
        // chunk seam the source is placed no higher than its rim.
        for(int u=-2;u<=2;u++)for(int v=0;v<=4;v++){
            int r=Math.max(Math.abs(u),Math.abs(v-2));
            put(u,-1,v,STONE_BRICKS);
            put(u,0,v,r==1?WATER:STONE_BRICKS);
            if(r==2){
                boolean corner=Math.abs(u)==2&&(v==0||v==4);
                put(u,1,v,corner?CHISELED_STONE_BRICKS:STONE_BRICKS);
                if(corner)put(u,2,v,LANTERN);
            }
        }
        put(0,1,2,WATER);
        for(var step:District.AXES)
            put(step[0],1,2+step[1],WATER.defaultBlockState().setValue(LEVEL,1));
    }
    private void bench(){
        for(int u=-1;u<=1;u++){
            put(u,0,0,COARSE_DIRT);
            var seat=m.rowSeat(front);
            put(u,1,1,seat);
            if(u!=0&&seat.is(SPRUCE_STAIRS))
                put(u,1,0,SPRUCE_TRAPDOOR.defaultBlockState().setValue(OPEN,true).setValue(HORIZONTAL_FACING,front));
        }
    }
    private void flowers(){
        for(int u=-1;u<=1;u++){
            if(u==0)put(u,1,0,bloom(style));
            else put(u,1,0,leaves(u>0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES));
        }
    }
    private void lamp(){
        put(0,1,0,STONE_BRICKS);put(0,2,0,DARK_OAK_FENCE);put(0,3,0,DARK_OAK_FENCE);
        put(0,4,0,LANTERN);
    }
    private void cart(){
        for(int u=-2;u<=2;u++)for(int v=0;v<=2;v++)put(u,0,v,COARSE_DIRT);
        for(int u=-1;u<=1;u++){
            put(u,1,1,beam(right));put(u,2,1,u==-1?BARREL:style%2==0?HAY_BLOCK:MELON);
        }
        for(int v:new int[]{0,2}){
            put(0,1,v,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
            put(-1,1,v,SPRUCE_TRAPDOOR.defaultBlockState().setValue(OPEN,true)
                .setValue(HORIZONTAL_FACING,v==0?front:front.getOpposite()));
            put(1,1,v,SPRUCE_SLAB);
            put(2,1,v,SPRUCE_SLAB);
        }
    }
    private void laundry(){
        for(int s:new int[]{-1,1}){
            post(s*2,2,4,SPRUCE_FENCE);
            put(s*2,1,0,s<0?BARREL.defaultBlockState():WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3));
        }
        for(int u=-1;u<=1;u++){
            put(u,4,2,IRON_CHAIN.defaultBlockState().setValue(AXIS,right.getAxis()));
            put(u,3,2,u==0?WOOL.lightBlue():WOOL.white());
            if(u!=0)put(u,2,2,WOOL.white());
        }
        for(int u=-1;u<=1;u++)put(u,0,1,COARSE_DIRT);
    }
}
