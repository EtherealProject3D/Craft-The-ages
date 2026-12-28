package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.District.Use.*;

// Each frontage faces the road. The centre and the back of occupied plots
// stay clear for the walk from the front door to the bed and counter.
final class Quarter {
    private final Mason m;
    private final Plan.Lot lot;
    private final int w,d;
    private final Direction front,right;
    private final District.Use use;
    private final District.Site site;
    private final boolean detailed;
    Quarter(Mason m,District.Site site,boolean detailed){
        this.site=site;this.detailed=detailed;
        this.m=m;lot=site.lot();use=site.use();w=lot.span();d=lot.depth();
        front=m.direction(0,-1);right=m.direction(1,0);
    }
    private void set(int u,int h,int v,Block b){m.set(u,h,v,b);}
    private void set(int u,int h,int v,BlockState s){m.set(u,h,v,s);}
    private void facing(int u,int h,int v,Block b,Direction face){
        set(u,h,v,b.defaultBlockState().setValue(HORIZONTAL_FACING,face));
    }
    private void lamp(int u,int h,int v){set(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));}
    private void basin(int u,int v){set(u,1,v,WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3));}
    private void base(int u,int v,Block block){
        m.foundation(lot.X(u,v),lot.y(),lot.Z(u,v),block,16);
    }
    private void bed(int u,int v,Block block){
        var b=block.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite());
        set(u,1,v,b.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.FOOT));
        set(u,1,v+1,b.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.HEAD));
    }

    void build(){
        boolean open=use==CEMETERY||use==PLOT;
        boolean loft=use==MANOR||use==TOWNHOUSE;
        int start=switch(use){case FARMSTEAD,COOP,FISHERY -> 3;case SAWMILL,TANNERY -> 2;default -> 0;};
        boolean civic=use==COURT||use==TREASURY||use==BARRACKS||use==LIBRARY;
        int eave=loft?8:civic||use==GRANARY||use==WAREHOUSE?6:4;
        var wall=switch(use){
            case MANOR,APOTHECARY,JEWELER -> CALCITE;
            case COURT,LIBRARY -> SMOOTH_SANDSTONE;
            case GRANARY,COOP,SAWMILL -> SPRUCE_PLANKS;
            case WAREHOUSE,BREWERY,BOOKSHOP -> BRICKS;
            case TREASURY,BARRACKS,BOUNTY -> STONE_BRICKS;
            case CARPENTER,FARMSTEAD,TANNERY -> MUD_BRICKS;
            default -> DYED_TERRACOTTA.white();
        };
        Block post=civic?POLISHED_ANDESITE:use==COOP||use==FISHERY?SPRUCE_LOG:DARK_OAK_LOG;
        String roof=switch(use){
            case TREASURY,BARRACKS,COURT,MANOR -> "deepslate";
            case STORE,TAILOR,LIBRARY,TOWNHOUSE -> "bricks";
            case FARMSTEAD,APOTHECARY,GRANARY -> "orange_terracotta";
            default -> "spruce_planks";
        };
        if(detailed){
            int style=site.variant();
            if(use==TOWNHOUSE||use==TAILOR||use==STORE||use==FARMSTEAD){
                wall=switch(style){
                    case 0 -> CALCITE;
                    case 1 -> PACKED_MUD;
                    case 2 -> BRICKS;
                    default -> SMOOTH_SANDSTONE;
                };
                post=style==1||style==2?SPRUCE_LOG:DARK_OAK_LOG;
                roof=switch(style){
                    case 0 -> "deepslate";
                    case 1 -> "spruce_planks";
                    case 2 -> "bricks";
                    default -> "orange_terracotta";
                };
            }
            if(use==TOWNHOUSE&&(style==0||style==3))eave=9;
            if(use==GRANARY||use==BREWERY||use==CARPENTER)eave++;
        }
        for(int u=-w-1;u<=w+1;u++)for(int v=-2;v<=d+1;v++){
            if(!m.inside(lot.X(u,v),lot.Z(u,v)))continue;
            if(Math.abs(u)>w||v<0||v>d){
                for(int h=1;h<=(detailed?18:16);h++)set(u,h,v,AIR);
                continue;
            }
            boolean end=v==start||v==d,edge=end||Math.abs(u)==w;
            if(open||v<start){
                base(u,v,open?GRASS_BLOCK:u==0?SPRUCE_PLANKS:COARSE_DIRT);
                continue;
            }
            base(u,v,civic||edge?STONE_BRICKS:SPRUCE_PLANKS);
            if(detailed&&use==MANOR){set(u,17,v,AIR);set(u,18,v,AIR);}
            for(int h=1;h<=eave;h++){
                if(h==eave||loft&&h==4){
                    set(u,h,v,edge?civic?CHISELED_STONE_BRICKS:DARK_OAK_PLANKS:SPRUCE_PLANKS);
                }else if(edge){
                    boolean column=end&&(Math.abs(u)==w||Math.abs(u)==1)||Math.abs(u)==w&&v==(d+start)/2;
                    boolean glass=end?Math.abs(u)==w-1:v==start+1||v==d-2;
                    if(column)set(u,h,v,post);
                    else if(h==1)set(u,h,v,COBBLESTONE);
                    else if(glass&&(h==2||h==3||h==6||h==7)){
                        var face=end?(v==d?front.getOpposite():front):m.direction(Integer.signum(u),0);
                        if(use==TREASURY||use==BARRACKS)set(u,h,v,IRON_BARS);
                        else set(u,h,v,Mason.palette("mcwwindows:spruce_window",GLASS,face));
                    }else set(u,h,v,wall);
                }
            }
        }
        if(open){grounds();return;}
        door(0,1,start);
        set(0,3,start,post);
        if(detailed)new Roofs(m,site,roof,post,wall,start,eave).build();
        else new Buildings(m,lot).gable(start,eave,roof,post,wall);
        lamp(0,loft?3:eave-1,d-2);
        if(civic||use==MANOR)portico();
        if(loft)upper();
        switch(use){
            case STORE -> {awning(WOOL.green());stack(-2,1,BARREL);set(-2,3,1,PUMPKIN);stack(2,2,BOOKSHELF);}
            case CARPENTER -> {logs();set(-2,1,2,CRAFTING_TABLE);set(2,1,2,m.workshopSeat(right.getOpposite()));}
            case TANNERY -> {
                for(int u:new int[]{-2,2}){basin(u,0);basin(u,1);}
                for(int h=1;h<=3;h++)for(int v=0;v<=1;v++)set(-3,h,v,h==3?DARK_OAK_PLANKS:SPRUCE_FENCE);
                set(-2,3,0,WOOL.brown());set(-2,3,1,WOOL.white());
            }
            case TAILOR -> {awning(WOOL.cyan());stack(-2,1,WOOL.red());stack(2,1,WOOL.blue());set(-2,1,2,WOOL.yellow());}
            case APOTHECARY -> {awning(WOOL.purple());shelf(-2,POTTED_ALLIUM);shelf(2,POTTED_FERN);basin(-2,2);}
            case JEWELER -> {awning(WOOL.yellow());shelf(-2,AMETHYST_CLUSTER);shelf(2,GLASS);set(0,4,0,CHISELED_STONE_BRICKS);}
            case BOOKSHOP -> {awning(WOOL.brown());shelves();set(1,1,2,BARREL);}
            case WAREHOUSE -> {
                for(int u:new int[]{-3,3})for(int v=1;v<d-3;v++)stack(u,v,BARREL);
                for(int u=-3;u<=3;u++)set(u,4,-1,SPRUCE_SLAB);
                stack(-2,-1,BARREL);stack(2,-1,SPRUCE_PLANKS);
            }
            case COOP -> birds();
            case GRANARY -> {
                for(int u:new int[]{-2,2}){
                    for(int v=1;v<=2;v++)stack(u,v,HAY_BLOCK);
                    set(u,3,1,HAY_BLOCK);set(u,1,-1,BARREL);
                }
                set(0,5,0,HAY_BLOCK);
            }
            case BREWERY -> {
                for(int v=1;v<=3;v++)stack(-2,v,BARREL);
                basin(2,1);basin(2,2);set(2,3,1,IRON_CHAIN);awning(WOOL.orange());
            }
            case FISHERY -> {
                for(int s:new int[]{-1,1}){
                    base(s*2,-1,SPRUCE_PLANKS);
                    for(int v=0;v<=2;v++)set(s*2,0,v,WATER);
                    for(int v=0;v<=2;v++)set(s,0,v,SPRUCE_PLANKS);
                    set(s*3,1,1,SPRUCE_LOG);set(s*3,2,1,LANTERN);
                }
                set(2,1,4,BARREL);
            }
            case WATERMILL -> wheel();
            case SAWMILL -> {logs();set(2,1,0,STONECUTTER);set(2,1,1,SPRUCE_LOG);set(-2,1,1,SPRUCE_LOG);}
            case COURT -> {
                for(int side:new int[]{-1,1})for(int u=m.aisleStart();u<w;u++)
                    for(int v:new int[]{2,4})set(side*u,1,v,m.rowSeat(front.getOpposite()));
                set(0,1,d-1,DARK_OAK_PLANKS);set(0,2,d-1,BOOKSHELF);
            }
            case BOUNTY -> {board(-2,-1);set(2,1,2,BOOKSHELF);set(2,2,2,LANTERN);}
            case TREASURY -> {
                for(int u=-2;u<=2;u++)if(u!=0)for(int h=1;h<=3;h++)set(u,h,2,IRON_BARS);
                stack(-2,3,BARREL);set(0,4,0,CHISELED_STONE_BRICKS);
            }
            case BARRACKS -> {
                for(int s:new int[]{-1,1}){bed(s*3,1,BED.red());bed(s*3,4,BED.red());set(s*3,1,3,BARREL);}
            }
            case LIBRARY -> {
                shelves();
                for(int u:new int[]{-3,3})for(int v=2;v<=5;v++)stack(u,v,BOOKSHELF);
                set(0,1,d-1,BOOKSHELF);set(0,2,d-1,LANTERN);
            }
            case MANOR -> {stack(-2,1,BOOKSHELF);stack(4,1,BOOKSHELF);for(int i=1;i<d;i++)set(0,1,i,CARPET.red());}
            case TOWNHOUSE -> {shelf(-2,POTTED_POPPY);set(-2,1,2,CRAFTING_TABLE);}
            case FARMSTEAD -> crops();
            default -> throw new IllegalArgumentException(use.name());
        }
        Block station=switch(use){
            case TAILOR -> LOOM;case CARPENTER,FARMSTEAD,TOWNHOUSE -> CRAFTING_TABLE;
            case APOTHECARY -> BREWING_STAND;case JEWELER -> POLISHED_ANDESITE;
            case BOOKSHOP,LIBRARY,COURT -> BOOKSHELF;case SAWMILL -> STONECUTTER;
            case MANOR,BOUNTY,TREASURY -> CARTOGRAPHY_TABLE;case COOP,GRANARY -> COMPOSTER;
            case WATERMILL -> GRINDSTONE;case TANNERY -> CAULDRON;default -> BARREL;
        };
        var state=station.defaultBlockState();
        if(state.hasProperty(HORIZONTAL_FACING))state=state.setValue(HORIZONTAL_FACING,right.getOpposite());
        set(2,1,d-2,state);
        if(detailed)new Streetscape(m,lot).district(site,start,eave);
        String title=switch(use){
            case STORE -> "General Store";case COOP -> "Hen House";case BOUNTY -> "Bounty Office";
            case COURT -> "Courthouse";case MANOR -> "Merchant";case FISHERY -> "Fishing Hut";
            default -> use.name().charAt(0)+use.name().substring(1).toLowerCase(java.util.Locale.ROOT);
        };
        String detail=use==MANOR?"Manor":"";
        if(m.plan.layout>=16&&!loft){
            var role=Resident.Trade.valueOf(use.name());
            title=Establishments.kind(role);
            detail=Hours.label(role);
            int u=civic?w-1:1;
            int v=civic?-2:start-1;
            int h=civic?5:3;
            if(civic)set(u,h,v+1,DARK_OAK_LOG);
            Signboard.shop(m,lot,role,u,h,v,front);
        }
        m.sign(lot.X(-1,start-1),lot.y()+2,lot.Z(-1,start-1),front,title,detail);
    }

    private void stack(int u,int v,Block b){set(u,1,v,b);set(u,2,v,b);}
    private void shelf(int u,Block item){set(u,1,1,BARREL);set(u,2,1,item);}
    private void shelves(){
        for(int u:new int[]{-2,2})for(int h=1;h<=3;h++)set(u,h,1,BOOKSHELF);
    }
    private void logs(){
        for(int u:new int[]{-3,-2,2,3}){
            base(u,-1,COARSE_DIRT);
            set(u,1,-1,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
            if(Math.abs(u)==3)set(u,2,-1,OAK_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
        }
    }
    private void upper(){
        for(int h=1;h<=4;h++){
            int v=h+1;
            for(int j=h+1;j<=h+3;j++)set(2,j,v,AIR);
            facing(2,h,v,SPRUCE_STAIRS,front.getOpposite());
        }
        for(int v=2;v<=5;v++)set(1,5,v,rail(SPRUCE_FENCE,front));
        lamp(0,7,d/2);
        set(-2,5,d-1,BOOKSHELF);
        set(-2,6,d-1,BOOKSHELF);
        set(-2,5,1,BARREL);
        set(-2,6,1,POTTED_FERN);
        for(int u=-w;u<=w;u++){
            var deck=use==MANOR?STONE_BRICKS:DARK_OAK_PLANKS;
            set(u,4,-1,deck);set(u,4,-2,deck);
            if(Math.abs(u)==w){
                set(u,5,-1,DARK_OAK_LOG);set(u,5,-2,DARK_OAK_LOG);set(u,6,-2,LANTERN);
            }else set(u,5,-2,rail(DARK_OAK_FENCE,right));
        }
        door(0,5,0);
    }
    private void door(int u,int h,int v){
        var door=SPRUCE_DOOR.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite());
        set(u,h,v,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER));
        set(u,h+1,v,door.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
    }
    private void awning(Block cloth){
        for(int u=-w;u<=w;u++){
            set(u,3,-1,u%2==0?cloth:WOOL.white());
            if(Math.abs(u)==w){
                base(u,-1,COBBLESTONE);stack(u,-1,SPRUCE_FENCE);
            }
        }
        if(!detailed)lamp(2,2,-1);
    }
    private void portico(){
        for(int u=-w;u<=w;u++){
            base(u,-1,STONE_BRICKS);
            if(Math.abs(u)==w||Math.abs(u)==2)
                for(int h=1;h<=3;h++)set(u,h,-1,h==1?CHISELED_STONE_BRICKS:QUARTZ_PILLAR);
            set(u,4,-1,STONE_BRICKS);
            set(u,4,-2,STONE_BRICK_SLAB);
        }
        for(int side:new int[]{-1,1}){
            lamp(side,3,-1);
            set(side,5,0,use==TREASURY?WOOL.yellow():WOOL.red());
        }
    }
    private void crops(){
        for(int s:new int[]{-1,1}){
            for(int i=1;i<=4;i++)for(int v=0;v<3;v++){
                if(i==3&&v==1){set(i*s,0,v,WATER);continue;}
                set(i*s,0,v,FARMLAND.defaultBlockState().setValue(MOISTURE,7));
                set(i*s,1,v,(s>0?WHEAT:CARROTS).defaultBlockState().setValue(AGE_7,7));
            }
            set(s*3,1,4,COMPOSTER);
        }
    }
    private void birds(){
        for(int side:new int[]{-1,1}){
            for(int u=1;u<=3;u++)for(int v=0;v<3;v++)
                if(u!=2||v==0)stack(u*side,v,SPRUCE_PLANKS);
            set(2*side,2,0,AIR);
            facing(2*side,1,0,SPRUCE_FENCE_GATE,front);
            set(side,2,0,LANTERN);
            m.hen(2*side,1);
        }
        set(0,1,d-1,HAY_BLOCK);
    }
    private void wheel(){
        for(int u=-5;u<=-1;u++){
            base(u,-2,COBBLESTONE);base(u,-1,STONE_BRICKS);
            if(u!= -5&&u!= -1)set(u,0,-1,WATER);
        }
        if(!m.rotor(-3,3,-1,true))for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++){
            int dist=a*a+b*b;
            if(dist>5)continue;
            set(a-3,b+3,-1,dist>=4?SPRUCE_PLANKS:a*b==0?DARK_OAK_LOG:AIR);
        }
        set(-3,3,-1,CHISELED_STONE_BRICKS);
        set(-3,3,0,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
        stack(3,1,HAY_BLOCK);
    }
    private void board(int u,int v){
        base(u,v,COBBLESTONE);
        stack(u,v,DARK_OAK_LOG);
        set(u,3,v,DARK_OAK_SLAB);
        set(u,2,v,OAK_PLANKS);
        m.sign(lot.X(u,v-1),lot.y()+2,lot.Z(u,v-1),front,"Wanted","Notices");
    }
    private BlockState rail(Block b,Direction dir){
        boolean alongX=dir.getAxis()==Direction.Axis.X;
        if(b==COBBLESTONE_WALL)return b.defaultBlockState()
            .setValue(alongX?EAST_WALL:NORTH_WALL,WallSide.LOW)
            .setValue(alongX?WEST_WALL:SOUTH_WALL,WallSide.LOW);
        return b.defaultBlockState().setValue(alongX?EAST:NORTH,true).setValue(alongX?WEST:SOUTH,true);
    }
    private void grounds(){
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            if((Math.abs(u)==w||v==d||v==0)&&!(v==0&&u==0)){
                boolean corner=Math.abs(u)==w&&(v==d||v==0);
                if(m.plan.layout>=16&&use==PLOT&&!corner){
                    int style=lot.style()%4;
                    if(style==0||style==2&&v!=0){
                        set(u,1,v,((3*u+v)%5==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES).defaultBlockState().setValue(PERSISTENT,true));
                    }else set(u,1,v,rail(style==1?COBBLESTONE_WALL:SPRUCE_FENCE,Math.abs(u)==w?front:right));
                }else if(corner)set(u,1,v,STONE_BRICKS);
                else set(u,1,v,rail(use==PLOT?SPRUCE_FENCE:COBBLESTONE_WALL,Math.abs(u)==w?front:right));
                if(corner&&(m.plan.layout<16||use!=PLOT||v==0))set(u,2,v,LANTERN);
            }
        }
        if(use==PLOT){
            if(m.plan.layout>=16){
                for(int u=-w;u<=w;u++)for(int v=-2;v<=-1;v++){
                    if(Math.abs(u)<=1)continue;
                    int patch=Math.floorMod(lot.style()+u*3+v,9);
                    base(u,v,patch==0?MOSS_BLOCK:GRASS_BLOCK);
                    if(v==-1&&patch<4)set(u,1,v,patch==0?CORNFLOWER:patch==1?POPPY:SHORT_GRASS);
                    if(v==-1&&u==1-w)set(u,1,v,FLOWERING_AZALEA);
                }
                set(0,0,0,COARSE_DIRT);
            }
            set(1,1,0,SPRUCE_LOG);
            set(1,2,0,SPRUCE_LOG);
            m.sign(lot.X(1,-1),lot.y()+2,lot.Z(1,-1),front,"Homestead","Open plot");
            return;
        }
        facing(0,1,0,SPRUCE_FENCE_GATE,front);
        for(int u:new int[]{-2,2})for(int v:new int[]{2,5}){
            set(u,1,v,STONE_BRICK_SLAB);
            set(u,1,v+1,CHISELED_STONE_BRICKS);
            set(u,2,v+1,STONE_BRICK_SLAB);
            set(u-Integer.signum(u),1,v,POPPY);
        }
        set(0,1,d-1,STONE_BRICKS);set(0,2,d-1,CHISELED_STONE_BRICKS);set(0,3,d-1,LANTERN);
    }
}
