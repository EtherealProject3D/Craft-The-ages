package ages.town;

import ages.Decor;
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
    private void decor(int u,int h,int v,String id){put(u,h,v,Decor.state(id,front));}
    private boolean modern(){return m.plan.layout>=15;}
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
        if(modern()){
            orchard(v,h,pink);
            return;
        }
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
    private void orchard(int v,int h,boolean pink){
        // Three overlapping crowns lean into the green. The lowest branch
        // is above head height, including at each public seat.
        boolean birch=!pink&&style%3==0;
        Block trunk=pink?CHERRY_LOG:birch?BIRCH_LOG:OAK_LOG;
        var leaf=leaves(pink?CHERRY_LEAVES:birch?BIRCH_LEAVES:OAK_LEAVES);
        int lean=style%2==0?1:-1;
        for(int branch=-1;branch<=1;branch++){
            int x=branch*lean,z=branch==0?0:branch;
            int peak=h+(branch==0?2:branch>0?1:0);
            for(int u=-2;u<=2;u++)for(int j=-2;j<=2;j++)for(int i=-2;i<=0;i++){
                int distance=(u-x)*(u-x)+(j-z)*(j-z);
                int radius=i==-1?4:i==0?1:2;
                if(distance>radius||distance>1&&Math.floorMod(13*u+7*j+i+style,5)==0)continue;
                put(u,peak+i,v+j,leaf);
            }
        }
        post(0,v,h,trunk);
        for(int side:new int[]{-1,1}){
            int y=side<0?h-2:h-1;
            put(side*lean,y,v,trunk.defaultBlockState().setValue(AXIS,right.getAxis()));
            put(side*lean,y,v+side,trunk.defaultBlockState().setValue(AXIS,front.getAxis()));
            put(side*lean,y+1,v+side,leaf);
        }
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
        if(modern()){
            int side=style%2==0?1:-1;
            for(int i=0;i<=2;i++){
                put(side*i,1,4,leaves(i==1?FLOWERING_AZALEA_LEAVES:AZALEA_LEAVES));
                put(-side*2,1,4-i,i==2?MOSSY_COBBLESTONE_SLAB.defaultBlockState():leaves(OAK_LEAVES));
            }
            put(side*2,2,4,leaves(OAK_LEAVES));
            put(side,1,3,FERN);
            if(style%3==0)decor(-side,1,1,"firewood_stack");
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
        if(modern()){
            for(int side:new int[]{-1,1}){
                decor(side*2,2,3,style%2==0?"serving_tray":"copper_tankard");
                decor(side*3,1,0,"stone_plinth");
                put(side*3,2,5,leaves(FLOWERING_AZALEA_LEAVES));
            }
            if(style%3==0){
                pergola();
                return;
            }
        }
        tree(3,6,!modern()||style%2==0);
    }
    private void pergola(){
        for(int s:new int[]{-1,1})for(int v=1;v<=5;v++){
            int u=s*2;
            put(u,4,v,beam(front));
            if(v==1||v==5){
                for(int h=1;h<=3;h++)decor(u,h,v,"oak_post");
                if(m.plan.layout>=16)put(s,3,v,Decor.state("knee_brace",m.direction(-s,0)));
                else decor(s,3,v,"knee_brace");
            }
            if(v%2==1){
                for(int x=-1;x<=1;x++)put(x,4,v,beam(right));
                hang(0,3,v);
            }
            put(u,5,v,leaves(v%2==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES));
            if(v!=3)put(s,5,v,leaves(AZALEA_LEAVES));
        }
        decor(0,1,3,"village_well");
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
                if(corner){
                    if(modern())decor(u,2,v,"street_lamp");
                    else put(u,2,v,LANTERN);
                }else if(modern()&&(u==0||v==2))decor(u,1,v,"fieldstone");
            }
        }
        put(0,1,2,WATER);
        for(var step:District.AXES)
            put(step[0],1,2+step[1],WATER.defaultBlockState().setValue(LEVEL,1));
    }
    private void bench(){
        if(m.plan.layout>=16){
            // A single public seat on paving, framed by plants instead of
            // loose chairs in a row on the grass.
            for(int u=-1;u<=1;u++){
                put(u,0,0,COBBLESTONE);
                put(u,0,1,STONE_BRICKS);
            }
            decor(0,1,1,"street_bench");
            decor(-1,1,1,"flower_box");
            decor(1,1,1,style%3==0?"tree_planter":"flower_box");
            return;
        }
        for(int u=-1;u<=1;u++){
            put(u,0,0,COARSE_DIRT);
            if(modern()&&style%2==0){
                put(u,0,1,STONE_BRICKS);
                decor(u,1,1,"street_bench");
                continue;
            }
            var seat=m.rowSeat(front);
            put(u,1,1,seat);
            if(u!=0&&seat.is(SPRUCE_STAIRS)&&!modern())
                put(u,1,0,SPRUCE_TRAPDOOR.defaultBlockState().setValue(OPEN,true).setValue(HORIZONTAL_FACING,front));
        }
    }
    private void flowers(){
        for(int u=-1;u<=1;u++){
            if(u==0)put(u,1,0,bloom(style));
            else put(u,1,0,leaves(u>0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES));
        }
        if(modern())switch(style%4){
            case 0 -> decor(0,1,0,"tree_planter");
            case 1 -> {
                decor(0,1,0,"stone_trough");
                put(1,2,0,leaves(AZALEA_LEAVES));
            }
            case 2 -> {
                decor(-1,1,0,"rain_barrel");
                decor(0,1,0,"tree_planter");
            }
            default -> put(-1,2,0,leaves(FLOWERING_AZALEA_LEAVES));
        }
    }
    private void lamp(){
        if(modern()&&style%4!=0){
            put(0,0,0,STONE_BRICKS);
            decor(0,1,0,style%7==0?"waypost":"street_lamp");
            return;
        }
        put(0,1,0,STONE_BRICKS);put(0,2,0,DARK_OAK_FENCE);put(0,3,0,DARK_OAK_FENCE);
        put(0,4,0,LANTERN);
    }
    private void cart(){
        for(int u=-2;u<=2;u++)for(int v=0;v<=2;v++)put(u,0,v,COARSE_DIRT);
        if(modern()&&style%3!=0){
            decor(0,1,1,"handcart");
            decor(-2,1,2,"rain_barrel");
            decor(2,1,1,"flour_sack");
            decor(2,1,2,style%3==1?"flour_sack":"produce_stand");
            put(-2,0,0,GRASS_BLOCK);
            put(-2,1,0,bloom(style));
            return;
        }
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
        if(modern()){
            decor(-2,1,0,"rain_barrel");
            decor(1,1,0,"stone_trough");
            put(-2,1,3,leaves(FLOWERING_AZALEA_LEAVES));
            put(-1,1,3,bloom(style));
        }
    }
}
