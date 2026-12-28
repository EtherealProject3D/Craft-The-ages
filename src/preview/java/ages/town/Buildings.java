package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

// All coordinates are relative to the street door, with v increasing into the lot.
// Preserve the centre aisle and the rear sleeping and working spaces in every shop.
final class Buildings {
    private final Mason m;
    private final Plan.Lot lot;
    private final int w,d;
    private final Direction front,right;
    Buildings(Mason mason,Plan.Lot plot){
        m=mason;lot=plot;w=lot.span();d=lot.depth();
        front=m.direction(0,-1);right=m.direction(1,0);
    }
    private void put(int u,int h,int v,Block block){m.set(u,h,v,block);}
    private void put(int u,int h,int v,BlockState state){m.set(u,h,v,state);}
    private void door(int u,int h,int v,Block block,Direction facing){
        var state=block.defaultBlockState().setValue(HORIZONTAL_FACING,facing);
        put(u,h,v,state.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER));
        put(u,h+1,v,state.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
    }
    private void lamp(int u,int h,int v){put(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));}

    // Windmills, stables and civic buildings keep their individual roofs.
    // Close off a staff room behind a proper door. A worker with a rented
    // loft uses it as a private office, without a second bed at work.
    void privateWing(Resident.Trade role,boolean office){
        int street=switch(role){
            case FARMER,GROOM,HERDER,SAWMILL,TANNERY -> 2;
            case FISHERY,FARMSTEAD,COOP -> 3;
            default -> 0;
        };
        for(int u=1-w;u<=-1;u++)for(int v=d-4;v<d;v++){
            if(v==d-4){
                // Very shallow stables have the street wall on this row.
                if(v>street)for(int h=1;h<=3;h++)put(u,h,v,h==3?DARK_OAK_LOG:SPRUCE_PLANKS);
                continue;
            }
            for(int h=1;h<=2;h++)put(u,h,v,u==-1?SPRUCE_PLANKS:AIR);
            put(u,3,v,u==-1?DARK_OAK_LOG:SPRUCE_PLANKS);
        }
        door(-1,1,d-3,SPRUCE_DOOR,right.getOpposite());
        put(-2,3,d-2,ages.Decor.state("wall_lantern",right.getOpposite()));
        if(office){
            put(-2,1,d-2,CRAFTING_TABLE);
            put(-2,2,d-2,ages.Decor.state("guest_ledger",right.getOpposite()));
        }
    }
    private void bed(int u,int h,int v,Block color){
        var state=color.defaultBlockState().setValue(HORIZONTAL_FACING,front.getOpposite());
        put(u,h,v,state.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.FOOT));
        put(u,h,v+1,state.setValue(net.minecraft.world.level.block.AbstractBedBlock.PART,BedPart.HEAD));
    }

    void guestRooms(int side,boolean labels){
        // Keep the reading nook, stair run and upper landing open.
        int split=d/2+1;
        for(int v=2;v<d;v++)for(int h=5;h<=7;h++){
            put(side,h,v,v==split?SPRUCE_LOG:SPRUCE_PLANKS);
            if(v==2||v==split)for(int i=2;i<w;i++)put(side*i,h,v,SPRUCE_PLANKS);
        }
        for(int v:new int[]{3,split+1}){
            if(v+1>=d)continue;
            door(side,5,v,SPRUCE_DOOR,m.direction(side,0));
            if(labels)m.sign(lot.X(0,v),lot.y()+7,lot.Z(0,v),m.direction(-side,0),v==3?"Blue room":"Green room","6 nickel");
            bed(side*(w-1),5,v,v==3?BED.blue():BED.green());
            put(side*2,7,v,LANTERN.defaultBlockState().setValue(HANGING,true));
            if(w>4)put(side*2,5,v+1,BARREL);
            put(side*w,6,v,Mason.palette("mcwwindows:spruce_window",GLASS,m.direction(side,0)));
        }
    }

    void bakery(int side){
        int oven=side*(w-1);
        for(int h=2;h<=3;h++)put(oven,h,d-2,BRICKS);
        put(oven-side,2,d-2,BRICK_STAIRS.defaultBlockState()
            .setValue(HORIZONTAL_FACING,m.direction(side,0)).setValue(HALF,Half.TOP));
        for(int u=-2;u<=2;u++)put(u,3,-1,u%2==0?WOOL.orange():WOOL.white());
        put(side*(w-1),1,1,BARREL);
        put(side*(w-1),2,1,CAKE);
        put(side*(w-2),1,1,HAY_BLOCK);
        put(-side*(w-1),2,0,STAINED_GLASS.yellow());
        put(0,3,0,BRICKS);
        for(int u=-2;u<=2;u++)put(u,4,0,BRICKS);
    }

    void build(Resident.Trade trade){
        boolean farm=trade==Resident.Trade.FARMER;
        boolean herd=trade==Resident.Trade.HERDER;
        boolean horses=trade==Resident.Trade.GROOM;
        int start=farm||herd||horses?2:0;
        int eave=switch(trade){
            case CLERK, SEXTON -> 6;
            case HERDER, GUARD -> 5;
            default -> 4;
        };
        Block wall=switch(trade){
            case HERDER -> DYED_TERRACOTTA.red();
            case GROOM -> SPRUCE_PLANKS;
            case GUARD -> STONE_BRICKS;
            case FARMER -> PACKED_MUD;
            case BUTCHER -> BRICKS;
            case CLERK -> SMOOTH_SANDSTONE;
            default -> CALCITE;
        };
        boolean stone=trade==Resident.Trade.GUARD||trade==Resident.Trade.SEXTON;
        Block post=stone?POLISHED_ANDESITE:DARK_OAK_LOG;
        var beam=post.defaultBlockState();
        if(beam.hasProperty(AXIS))beam=beam.setValue(AXIS,right.getAxis());
        for(int u=-w-1;u<=w+1;u++)for(int v=-2;v<=d+1;v++){
            int x=lot.X(u,v),z=lot.Z(u,v),a=Math.abs(u);
            if(!m.inside(x,z))continue;
            if(a>w||v<0||v>d){
                for(int h=1;h<=16;h++)put(u,h,v,AIR);
                continue;
            }
            boolean end=v==start||v==d,edge=end||a==w;
            m.foundation(x,lot.y(),z,v<start?COARSE_DIRT:edge||stone?STONE_BRICKS:SPRUCE_PLANKS,16);
            if(v<start)continue;
            if(edge)for(int h=1;h<=eave;h++){
                boolean upright=end&&(a==1||a==w)||a==w&&v==(start+d)/2;
                boolean window=end?a==w-1:v==start+1||v==d-2;
                if(h==eave)put(u,h,v,beam);
                else if(upright)put(u,h,v,post);
                else if(h==1)put(u,h,v,COBBLESTONE);
                else if(window&&h<=eave-1){
                    var face=end?(v==start?front:front.getOpposite()):m.direction(Integer.signum(u),0);
                    if(trade==Resident.Trade.SEXTON)put(u,h,v,h%2==0?STAINED_GLASS.blue():STAINED_GLASS.yellow());
                    else if(trade==Resident.Trade.GUARD)put(u,h,v,IRON_BARS);
                    else put(u,h,v,Mason.palette("mcwwindows:spruce_window",GLASS,face));
                }else put(u,h,v,wall);
            }
            else put(u,eave,v,SPRUCE_PLANKS);
        }
        door(0,1,start,SPRUCE_DOOR,front.getOpposite());
        put(0,3,start,beam);
        lamp(0,eave-1,d-2);
        if(trade!=Resident.Trade.MILLER&&trade!=Resident.Trade.GUARD){
            String roof=switch(trade){
                case CLERK,BUTCHER -> "bricks";
                case SEXTON,HERDER -> "deepslate";
                case FARMER -> "orange_terracotta";
                default -> "spruce_planks";
            };
            gable(start,eave,roof,post,wall);
        }
        switch(trade){
            case BUTCHER -> butcher();
            case CLERK -> hall();
            case SEXTON -> chapel();
            case MILLER -> windmill();
            case FARMER -> farmhouse();
            case GUARD -> guardhouse();
            case HERDER, GROOM -> stalls(horses);
            default -> throw new IllegalArgumentException("Unexpected building "+trade);
        }
    }

    void gable(int start,int eave,String roof,Block post,Block plaster){
        for(int v=start-1;v<=d+1;v++)for(int u=-w-1;u<=w+1;u++){
            int rise=w-Math.abs(u);
            if(v==start||v==d)for(int h=1;h<=rise;h++)
                put(u,eave+h,v,u==0||h==rise?post:plaster);
            if(u==0)put(u,eave+rise+1,v,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
            else put(u,eave+rise+1,v,Mason.palette("mcwroofs:"+roof+"_steep_roof",
                roof.equals("deepslate")?DEEPSLATE_TILE_STAIRS:roof.equals("bricks")?BRICK_STAIRS:SPRUCE_STAIRS,
                u<0?right:right.getOpposite()));
        }
    }

    private void butcher(){
        for(int u=-w;u<=w;u++)put(u,3,-1,u%2==0?WOOL.red():WOOL.white());
        for(int sign:new int[]{-1,1}){
            m.foundation(lot.X(sign*w,-1),lot.y(),lot.Z(sign*w,-1),COBBLESTONE,2);
            for(int h=1;h<=2;h++)put(sign*w,h,-1,SPRUCE_FENCE);
            put(sign*2,1,1,BARREL);
            put(sign*2,2,1,SMOOTH_STONE_SLAB);
            put(sign*2,3,2,IRON_CHAIN);
        }
        put(2,1,d-2,SMOKER.defaultBlockState().setValue(HORIZONTAL_FACING,right.getOpposite()));
        for(int h=2;h<=w+5;h++)put(2,h,d-2,BRICKS);
        put(2,w+6,d-2,BRICK_WALL);
        put(1,1,1,DARK_OAK_LOG);
        put(-2,1,2,WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3));
        put(0,5,0,CHISELED_STONE_BRICKS);
    }

    private void hall(){
        for(int u=-w;u<=w;u++){
            for(int v=-2;v<0;v++)
                m.foundation(lot.X(u,v),lot.y(),lot.Z(u,v),STONE_BRICKS,4);
            put(u,4,-1,SMOOTH_SANDSTONE);
            put(u,4,-2,STONE_BRICK_SLAB);
            if(Math.abs(u)==2||Math.abs(u)==w)for(int h=1;h<=3;h++)put(u,h,-1,POLISHED_ANDESITE);
            if(Math.abs(u)>0&&Math.abs(u)<w)put(u,5,-1,DARK_OAK_FENCE);
        }
        for(int sign:new int[]{-1,1}){
            put(sign*w,5,-1,STONE_BRICKS);
            put(sign*w,6,-1,LANTERN);
            for(int h=2;h<=5;h++)put(sign*2,h,0,h==2?WOOL.yellow():WOOL.blue());
            for(int h=1;h<=3;h++)put(sign*2,h,d-1,BOOKSHELF);
            put(sign*2,1,2,m.rowSeat(front.getOpposite()));
        }
        put(0,7,0,CHISELED_STONE_BRICKS);
        put(2,1,d-2,CARTOGRAPHY_TABLE);
        put(2,2,d-2,POTTED_FERN);
        put(0,1,d-1,BOOKSHELF);
        put(0,2,d-1,LANTERN);
        lamp(0,3,-1);
    }

    private void chapel(){
        for(int sign:new int[]{-1,1}){
            for(int v=2;v<=d-4;v+=2)for(int u=m.aisleStart();u<=w-1;u++)
                put(sign*u,1,v,m.rowSeat(front.getOpposite()));
            put(sign*(w-1),1,-1,STONE_BRICKS);
            put(sign*(w-1),2,-1,LANTERN);
        }
        put(0,1,d-1,SMOOTH_STONE);
        put(0,2,d-1,CANDLE);
        put(0,3,d,STAINED_GLASS.yellow());
        put(2,1,d-2,BOOKSHELF);
        // Square belfry straddles the entrance. A ladder from the nave
        // opens onto the ringing floor opposite the hanging bell.
        for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){
            boolean corner=u!=0&&v!=0;
            for(int h=5;h<=12;h++){
                if(h==9||h==12)put(u,h,v,SPRUCE_PLANKS);
                else if(corner)put(u,h,v,h<9?STONE_BRICKS:DARK_OAK_LOG);
                else if(h<9&&(v==-1||u!=0))put(u,h,v,h==7?STAINED_GLASS.lightBlue():CALCITE);
                else put(u,h,v,AIR);
            }
            put(u,14,v,DEEPSLATE_TILES);
        }
        for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++)put(u,13,v,DEEPSLATE_TILE_SLAB);
        // A ladder may drop if the section containing its support generates
        // later. At a chunk seam, build the support on the nave side instead.
        if(m.inside(lot.X(-1,1),lot.Z(-1,1))){
            boolean facade=m.inside(lot.X(-1,0),lot.Z(-1,0));
            var facing=facade?front.getOpposite():front;
            for(int h=1;h<=9;h++){
                put(-1,h,facade?0:2,STONE_BRICKS);
                put(-1,h,1,LADDER.defaultBlockState().setValue(HORIZONTAL_FACING,facing));
            }
        }
        // Leave headroom at the top of the ladder and a clear step onto the floor.
        for(int h=10;h<=11;h++)put(-1,h,1,AIR);
        put(0,11,0,BELL.defaultBlockState().setValue(BELL_ATTACHMENT,BellAttachType.CEILING)
            .setValue(HORIZONTAL_FACING,front));
        put(0,15,0,DEEPSLATE_TILE_WALL);
        put(0,16,0,LANTERN);
    }

    private void windmill(){
        // Stone skirt, narrower white upper storey, conical cap and four cloth sails.
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            int a=Math.max(Math.abs(u),Math.abs(v-3));
            if(a<=3)put(u,5,v,STONE_BRICKS);
            if(a<=2){
                for(int h=6;h<=10;h++){
                    if(a==2)put(u,h,v,h==10||Math.abs(u)==2&&Math.abs(v-3)==2?DARK_OAK_LOG:
                        h==8&&(u==0||v==3)?GLASS:CALCITE);
                }
            }
            if(a<=3)put(u,11,v,SPRUCE_PLANKS);
            if(a<=2)put(u,12,v,DARK_OAK_PLANKS);
            if(a<=1)put(u,13,v,SPRUCE_PLANKS);
            if(a==0)put(u,14,v,DARK_OAK_FENCE);
        }
        var axle=DARK_OAK_LOG.defaultBlockState().setValue(AXIS,front.getAxis());
        for(int v=-2;v<=1;v++)put(0,9,v,axle);
        // Rotate one sail through four quarter turns. Keep the cloth on
        // the same trailing edge, leaving a sky gap between neighbouring tips.
        if(!m.rotor(0,9,-2,false))for(int quarter=0;quarter<4;quarter++){
            for(int i=1;i<=4;i++)for(int j=0;j<=Math.min(i-1,2);j++){
                int u=i,h=i-j;
                for(int turn=0;turn<quarter;turn++){
                    int t=u;u=-h;h=t;
                }
                put(u,9+h,-2,j==0?axle:WOOL.white().defaultBlockState());
            }
        }
        put(0,9,-2,CHISELED_STONE_BRICKS);
        put(2,1,d-2,GRINDSTONE.defaultBlockState().setValue(HORIZONTAL_FACING,right.getOpposite()));
        for(int i=1;i<=2;i++){
            put(-2,1,i,HAY_BLOCK);
            put(2,1,i,BARREL);
        }
        put(-2,2,1,HAY_BLOCK);
    }

    private void guardhouse(){
        for(int u=-w;u<=w;u++)for(int v=0;v<=d;v++){
            if(Math.abs(u)!=w&&v!=0&&v!=d)continue;
            put(u,6,v,STONE_BRICKS);
            if((u+v)%2==0||Math.abs(u)==w&&(v==0||v==d))put(u,7,v,CHISELED_STONE_BRICKS);
        }
        for(int u=-w;u<=w;u++)put(u,4,-1,STONE_BRICK_SLAB);
        for(int sign:new int[]{-1,1}){
            put(sign,4,-1,STONE_BRICKS);
            lamp(sign,3,-1);
        }
        for(int h=1;h<5;h++){
            for(int v=1;v<=3;v++)put(1,h,v,IRON_BARS);
            for(int u=1;u<w;u++)put(u,h,3,IRON_BARS);
        }
        door(1,1,2,IRON_DOOR,right);
        put(1,2,1,STONE_BRICKS);
        put(0,2,1,LEVER.defaultBlockState().setValue(ATTACH_FACE,AttachFace.WALL)
            .setValue(HORIZONTAL_FACING,right.getOpposite()));
        bed(2,1,1,BED.black());
        put(2,1,d-2,BARREL);
        put(2,2,d-2,LANTERN);
    }

    private void farmhouse(){
        for(int sign:new int[]{-1,1}){
            for(int i=1;i<=w;i++)for(int v=0;v<=1;v++){
                int u=sign*i;
                if(i==2&&v==1){
                    put(u,0,v,WATER);
                    put(u,1,v,LILY_PAD);
                }else{
                    put(u,0,v,FARMLAND.defaultBlockState().setValue(MOISTURE,7));
                    put(u,1,v,WHEAT.defaultBlockState().setValue(AGE_7,7));
                }
            }
            if(d>6||sign>0){
                put(sign*(w-1),2,3,HAY_BLOCK);
                put(sign*(w-1),1,3,HAY_BLOCK);
            }
        }
        put(2,1,d-2,COMPOSTER);
        put(0,1,d-1,BARREL);
        put(0,2,d-1,POTTED_POPPY);
        put(0,0,0,SPRUCE_PLANKS);
        put(0,0,1,SPRUCE_PLANKS);
    }

    private void stalls(boolean horses){
        for(int sign:new int[]{-1,1}){
            for(int u=1;u<=w+1;u++){
                int x=sign*u;
                m.foundation(lot.X(x,-1),lot.y(),lot.Z(x,-1),COARSE_DIRT,4);
                put(x,1,-1,SPRUCE_FENCE_GATE.defaultBlockState().setValue(HORIZONTAL_FACING,front));
                for(int v=0;v<=1;v++){
                    if(u==w+1)m.foundation(lot.X(x,v),lot.y(),lot.Z(x,v),COARSE_DIRT,4);
                    if(u==1||u==w+1)put(x,1,v,SPRUCE_FENCE.defaultBlockState()
                        .setValue(front.getAxis()==Direction.Axis.X?EAST:NORTH,true)
                        .setValue(front.getAxis()==Direction.Axis.X?WEST:SOUTH,true));
                    else put(x,0,v,horses?COARSE_DIRT:GRASS_BLOCK);
                }
            }
            for(int h=1;h<=3;h++){
                put(sign*(w+1),h,-1,DARK_OAK_LOG);
                put(sign,h,-1,DARK_OAK_LOG);
            }
            put(sign*(w+1),1,2,DARK_OAK_LOG);
            m.livestock(horses?net.minecraft.world.entity.EntityTypes.HORSE:
                sign==1?net.minecraft.world.entity.EntityTypes.COW:net.minecraft.world.entity.EntityTypes.SHEEP,sign);
            if(horses)for(int v=-1;v<=1;v++)for(int i=1;i<=w+1;i++)
                put(sign*i,4,v,SPRUCE_SLAB);
            else for(int u=1;u<=w+1;u++)put(sign*u,4,-1,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,right.getAxis()));
            if(d>6||sign>0)put(sign*(w-1),1,3,HAY_BLOCK);
        }
        put(0,4,-1,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,right.getAxis()));
        lamp(0,3,-1);
        put(2,1,d-2,horses?WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,3):HAY_BLOCK.defaultBlockState());
        put(0,1,d-1,BARREL);
        if(!horses)put(0,6,2,HAY_BLOCK);
    }
}
