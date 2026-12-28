package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.District.Use.*;

// Door-relative details stay inside the survey's reserved front and side margins.
// Keep the door, approach, stairs, work and sleeping spaces clear.
final class Streetscape {
    private final Mason m;
    private final Plan.Lot lot;
    private final int w,d;
    private final Direction front,right;

    Streetscape(Mason m,Plan.Lot lot){
        this.m=m;this.lot=lot;w=lot.span();d=lot.depth();
        front=m.direction(0,-1);right=m.direction(1,0);
    }
    private void label(int u,int v,String name){
        m.sign(lot.X(u,v),lot.y()+2,lot.Z(u,v),front,name,"");
    }
    private void footing(int u,int v){
        m.foundation(lot.X(u,v),lot.y(),lot.Z(u,v),COBBLESTONE,0);
    }
    private void light(int u,int h,int v){
        var state=Mason.palette("mcwlights:tavern_wall_lantern",LANTERN,front);
        if(state.is(LANTERN))state=state.setValue(HANGING,true);
        m.set(u,h,v,state);
    }
    private void planter(int u,int h,int v,Block flower){
        m.set(u,h,v,SPRUCE_SLAB.defaultBlockState().setValue(SLAB_TYPE,SlabType.TOP));
        m.set(u,h+1,v,flower);
    }
    private void shutter(int u,int h,int v,Block wood){
        m.set(u,h,v,wood.defaultBlockState().setValue(OPEN,true).setValue(HORIZONTAL_FACING,front));
    }
    private void shelf(int u,int v,Block sample){
        footing(u,v);
        m.set(u,1,v,BARREL);
        m.set(u,2,v,sample);
    }
    private void brace(int u,int h,int v,Block block){
        m.set(u,h,v,block.defaultBlockState().setValue(HALF,Half.TOP).setValue(HORIZONTAL_FACING,front.getOpposite()));
    }
    void market(int n){
        // Shop signs are mounted beside the entrance, clear of porch posts.
        int sign=n==4?(lot.style()%2==0?-1:1):-1;
        label(sign,-1,switch(n){
            case 0 -> "The Hart";case 1 -> "Smithy";case 2 -> "Produce";
            case 3 -> "Weaver";case 4 -> "Florist";default -> "Bakery";
        });
        switch(n){
            case 0 -> {
                for(int s:new int[]{-1,1}){
                    brace(s*2,3,-2,DARK_OAK_STAIRS);
                    shutter(s,6,-2,SPRUCE_TRAPDOOR);
                    shutter(s,7,-2,SPRUCE_TRAPDOOR);
                }
                light(1,2,-1);
            }
            case 1 -> {
                for(int s:new int[]{-1,1})brace(s*(w-1),3,-1,STONE_BRICK_STAIRS);
            }
            case 2 -> shelf(1-w,-1,MELON);
            case 3 -> {
                for(int s:new int[]{-1,1}){
                    m.set(s*w,2,-1,s<0?WOOL.cyan():WOOL.blue());
                    m.set(s*w,3,-1,WOOL.white());
                }
            }
            case 4 -> {
                for(int s:new int[]{-1,1})planter(s*w,1,-1,s<0?POTTED_ALLIUM:POTTED_RED_TULIP);
                planter(sign*2,1,-1,POTTED_FERN);
            }
            case 5 -> {
                shelf(w,-1,PUMPKIN);
                shelf(-w,-1,HAY_BLOCK);
            }
        }
    }
    void landmark(Resident.Trade trade){
        int start=switch(trade){case FARMER,GROOM,HERDER -> 2;default -> 0;};
        if(m.plan.layout>=16){
            int u=trade==Resident.Trade.MILLER?w:1;
            int h=trade==Resident.Trade.MILLER?2:3;
            Signboard.shop(m,lot,trade,u,h,start-1,front);
            if(trade!=Resident.Trade.MILLER)
                m.sign(lot.X(-1,start-1),lot.y()+2,lot.Z(-1,start-1),front,Establishments.kind(trade),Hours.label(trade));
        }
        // Keep the bell ladder support and the windmill sails free.
        if(m.plan.layout<16&&trade!=Resident.Trade.MILLER)label(-1,start-1,switch(trade){
            case FARMER -> "Farmhouse";case GROOM -> "Stables";case HERDER -> "Barn";
            case CLERK -> "Town Hall";case GUARD -> "Guardhouse";case SEXTON -> "Chapel";
            default -> "Butcher";
        });
        switch(trade){
            case FARMER -> {
                m.set(0,6,start,STAINED_GLASS.yellow());
                for(int s:new int[]{-1,1})shutter(s,6,start-1,SPRUCE_TRAPDOOR);
            }
            case GROOM,HERDER -> {
                m.set(0,7,start,trade==Resident.Trade.GROOM?SPRUCE_PLANKS:HAY_BLOCK);
                for(int s:new int[]{-1,1})m.set(s*2,3,-1,DARK_OAK_SLAB.defaultBlockState().setValue(SLAB_TYPE,SlabType.TOP));
            }
            case BUTCHER -> {
                m.set(0,6,0,STAINED_GLASS.red());
                for(int s:new int[]{-1,1})brace(s*2,2,-1,SPRUCE_STAIRS);
            }
            case CLERK -> {
                m.set(0,8,0,STAINED_GLASS.blue());
                for(int s:new int[]{-1,1})m.set(s,7,0,STAINED_GLASS.yellow());
            }
            case SEXTON -> {
                for(int s:new int[]{-1,1})for(int h=1;h<=5;h++)
                    m.set(s*w,h,-1,h==5?STONE_BRICK_SLAB:STONE_BRICKS);
                for(int s:new int[]{-1,1})footing(s*w,-1);
            }
            case GUARD -> {
                for(int s:new int[]{-1,1}){m.set(s*w,7,0,CHISELED_STONE_BRICKS);m.set(s*w,8,0,LANTERN);}
            }
            default -> {}
        }
    }
    void district(District.Site site,int start,int eave){
        var use=site.use();
        int style=site.variant();
        if(use==MANOR||use==TOWNHOUSE){
            for(int s:new int[]{-1,1}){
                if(use==TOWNHOUSE){
                    brace(s*(w-1),3,-1,DARK_OAK_STAIRS);
                    brace(s*(w-1),3,-2,SPRUCE_STAIRS);
                    shutter(s*w,2,-1,style%2==0?SPRUCE_TRAPDOOR:DARK_OAK_TRAPDOOR);
                    planter(s*(w-1),1,-1,s<0?POTTED_FERN:POTTED_RED_TULIP);
                }
                for(int h=6;h<=7;h++)shutter(s,h,-1,style%2==0?DARK_OAK_TRAPDOOR:SPRUCE_TRAPDOOR);
                m.set(s*(w-1),5,-2,SPRUCE_PLANKS);
                m.set(s*(w-1),6,-2,s<0?POTTED_FERN:POTTED_ALLIUM);
            }
            // Keep stairs at u=2 and the entire loft landing clear.
            m.set(-2,5,2,Mason.palette("mcwfurnitures:spruce_desk",CRAFTING_TABLE,right));
            m.set(-2,5,3,m.chair("spruce_chair",front));
            m.set(-2,5,4,Mason.palette("mcwfurnitures:spruce_bookshelf",BOOKSHELF,right));
            m.set(-1,5,3,CARPET.red());
            if(use==TOWNHOUSE)light(1,3,-1);
            return;
        }
        if(use==BARRACKS||use==LIBRARY||use==COURT||use==TREASURY){
            for(int s:new int[]{-1,1}){
                m.set(s*w,3,-1,CHISELED_STONE_BRICKS);
                m.set(s,5,0,switch(use){
                    case LIBRARY -> STAINED_GLASS.blue();
                    case TREASURY -> STAINED_GLASS.yellow();
                    case COURT -> STAINED_GLASS.red();
                    default -> IRON_BARS;
                });
                if(use==LIBRARY||use==COURT)for(int h=2;h<=5;h++)
                    m.set(s*(w-1),h,0,h==5?STAINED_GLASS.yellow():STAINED_GLASS.lightBlue());
                brace(s*2,4,-2,STONE_BRICK_STAIRS);
            }
            m.set(0,5,0,CHISELED_STONE_BRICKS);
            return;
        }
        if(use!=WATERMILL&&use!=GRANARY&&use!=WAREHOUSE&&use!=COOP&&use!=FISHERY&&use!=FARMSTEAD){
            // All wall lamps have a bracket for a hanging vanilla lantern.
            if(use!=STORE&&use!=TAILOR&&use!=APOTHECARY&&use!=JEWELER&&use!=BOOKSHOP&&use!=BREWERY)
                m.set(1,3,start-1,DARK_OAK_PLANKS);
            light(1,2,start-1);
        }
        switch(use){
            case STORE -> {shelf(-2,-1,MELON);shelf(2,-1,PUMPKIN);}
            case TAILOR -> {shelf(-2,-1,WOOL.cyan());shelf(2,-1,WOOL.blue());}
            case BOOKSHOP -> {
                for(int s:new int[]{-1,1}){
                    footing(s*2,-1);
                    m.set(s*2,1,-1,BOOKSHELF);
                    m.set(s*2,2,-1,s>0?POTTED_FERN:CANDLE);
                }
            }
            case APOTHECARY -> {
                planter(-2,1,-1,POTTED_ALLIUM);planter(2,1,-1,POTTED_FERN);
                for(int s:new int[]{-1,1})m.set(s*2,2,0,STAINED_GLASS.purple());
            }
            case JEWELER -> {
                for(int s:new int[]{-1,1}){
                    shelf(s*2,-1,AMETHYST_CLUSTER);
                    m.set(s*2,2,0,STAINED_GLASS.yellow());
                }
            }
            case CARPENTER,SAWMILL -> {
                for(int s:new int[]{-1,1}){
                    m.set(s*2,3,start-1,SPRUCE_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
                    brace(s*2,2,start-1,DARK_OAK_STAIRS);
                }
            }
            case FISHERY -> {
                for(int s:new int[]{-1,1})shutter(s*3,2,2,SPRUCE_TRAPDOOR);
                m.set(0,3,2,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
            }
            case FARMSTEAD -> {
                for(int s:new int[]{-1,1}){
                    for(int h=2;h<=3;h++)shutter(s*w,h,2,SPRUCE_TRAPDOOR);
                    m.set(s*2,1,4,s>0?HAY_BLOCK:BARREL);
                }
            }
            case COOP -> m.set(0,6,start,HAY_BLOCK);
            case BREWERY -> {
                for(int s:new int[]{-1,1}){
                    footing(s*2,-1);
                    m.set(s*2,1,-1,BARREL.defaultBlockState().setValue(FACING,front));
                }
            }
            case GRANARY,WAREHOUSE -> {
                m.set(0,eave-1,0,SPRUCE_PLANKS);
                m.set(0,eave-2,0,SPRUCE_PLANKS);
                for(int v=-2;v<=0;v++)m.set(0,eave,v,DARK_OAK_LOG.defaultBlockState().setValue(AXIS,front.getAxis()));
                m.set(0,eave-1,-2,IRON_CHAIN);
                m.set(0,eave-2,-2,IRON_CHAIN);
                for(int s:new int[]{-1,1})brace(s*2,3,-1,DARK_OAK_STAIRS);
            }
            case WATERMILL -> {shelf(2,-1,HAY_BLOCK);brace(2,3,-1,DARK_OAK_STAIRS);}
            case BOUNTY -> shelf(2,-1,LANTERN);
            default -> {}
        }
    }
}
