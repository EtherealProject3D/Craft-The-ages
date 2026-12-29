package ages.town;

import ages.Decor;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.Resident.Trade.*;

// Coordinates look into the street door. The upper timber frame projects
// one block over the display windows. Joined premises share a blind party
// wall and confine their eaves to their own plot.
class Frontage {
    final Mason m;
    final Plan.Lot lot;
    final Resident.Trade job;
    final int w,d,s,eave,theme;
    final Direction front,back,right,left;
    final boolean joined,watch,inn,tavern,stone;
    final Block wood;
    final String roof;
    private final Block shingle;
    private final int style;
    private final boolean crosswise;
    final boolean workshopTavern;

    Frontage(Mason m,Plan.Lot lot,Resident.Trade job){
        this.m=m;this.lot=lot;this.job=job;
        w=lot.span();d=lot.depth();s=Architecture.stairSide(lot);
        front=m.direction(0,-1);back=front.getOpposite();
        right=m.direction(1,0);left=right.getOpposite();
        style=lot.style();joined=lot.joined();watch=job==GUARD||job==BARRACKS;
        inn=job==INNKEEPER;tavern=job==TAVERN;
        workshopTavern=tavern&&m.plan.layout>=Plan.TAVERN_REVISION;
        theme=tavern?m.plan.pub(lot):-1;
        stone=watch||job==TREASURY||theme==2;
        eave=inn||tavern||style%5==1?9:8;
        wood=switch(theme){
            case 1->STRIPPED_DARK_OAK_LOG;
            case 2->SPRUCE_LOG;
            case 4->OAK_LOG;
            default->style%3==0?SPRUCE_LOG:DARK_OAK_LOG;
        };
        crosswise=!joined&&(watch||job==SMITH||theme==1||theme==3||!inn&&!tavern&&style%4==2);
        roof=theme==0?"bricks":theme==3?"orange_terracotta":theme==4?"spruce_planks":
            stone||job==SMITH||tavern?"deepslate":switch(style%5){
            case 0,1 -> "bricks";
            case 2 -> "spruce_planks";
            case 3 -> "orange_terracotta";
            default -> "deepslate";
        };
        shingle=switch(roof){
            case "deepslate" -> DEEPSLATE_TILE_STAIRS;
            case "bricks" -> BRICK_STAIRS;
            case "orange_terracotta" -> RED_SANDSTONE_STAIRS;
            default -> SPRUCE_STAIRS;
        };
    }

    void decor(int u,int h,int v,String id,Direction face){m.set(u,h,v,Decor.state(id,face));}
    void sign(int u,int h,int v,Direction face,String name,String detail){
        m.sign(lot.X(u,v),lot.y()+h,lot.Z(u,v),face,name,detail);
    }
    void door(int u,int h,int v,Direction inward,Block block){
        var state=block.defaultBlockState().setValue(HORIZONTAL_FACING,inward);
        m.set(u,h,v,state.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER));
        m.set(u,h+1,v,state.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
    }
    void beam(int u,int h,int v,Direction axis){
        m.set(u,h,v,wood.defaultBlockState().setValue(AXIS,axis.getAxis()));
    }
    void glass(int u,int h,int v,Direction face){
        m.set(u,h,v,Mason.palette("mcwwindows:spruce_window",GLASS,face));
    }
    void floor(int u,int v,Block surface){
        m.foundation(lot.X(u,v),lot.y(),lot.Z(u,v),surface,eave+6);
    }

    void buildShell(){
        int verge=joined?w:w+1;
        for(int u=-verge;u<=verge;u++)for(int v=-2;v<=d+1;v++){
            if(!m.inside(lot.X(u,v),lot.Z(u,v)))continue;
            int a=Math.abs(u);
            if(a<=w&&v>=0&&v<=d){
                boolean boundary=a==w||v==0||v==d;
                floor(u,v,boundary?STONE_BRICKS:stone||job==SMITH?
                    ((u+v)%4==0?ANDESITE:STONE_BRICKS):SPRUCE_PLANKS);
            }else if(v<0&&(v==-1||a>1)){
                floor(u,v,(u+style)%4==0?ANDESITE:COBBLESTONE);
            }else{
                for(int h=2;h<=eave+6;h++)m.set(u,h,v,AIR);
            }
            if(a>w||v< -1||v>d)continue;
            if(theme==4&&d>=11&&v>d-3)continue;
            for(int h=1;h<=eave;h++){
                int edge=h>=4?-1:0;
                if(v<edge)continue;
                boolean patio=theme==4&&d>=11&&v==d-3;
                if(patio&&a<w&&h<4)continue;
                boolean end=v==edge||v==d||patio,side=a==w;
                if(!side&&!end){
                    if(h==eave||h==4&&(!tavern||v<=5))m.set(u,h,v,SPRUCE_PLANKS);
                    continue;
                }
                var face=end?(v==d?back:front):(u>0?right:left);
                int bay=end?a:v;
                boolean frame=side&&end||end&&(a==1||w==5&&a==4)||side&&v%4==0;
                if(h==4||h==eave){
                    if(stone)m.set(u,h,v,CHISELED_STONE_BRICKS);
                    else beam(u,h,v,end?right:front);
                }else if(frame){
                    m.set(u,h,v,stone||h==1?STONE_BRICKS:wood);
                }else if(h==1||stone||h<4&&job==SMITH){
                    // Workshop walls have a flush stone skirt. Reserve projecting
                    // plinths for the actual piers of the bar and the hearth.
                    decor(u,h,v,!workshopTavern&&(u*17+v+h)%4==0?"stone_plinth":"fieldstone",face);
                }else{
                    boolean accent=h==5||h==eave-1;
                    String panel=accent&&bay%3==2?"braced_panel":h==5&&bay%3==0?"crossed_panel":
                        style%7==1?"ochre_panel":"lime_plaster";
                    decor(u,h,v,panel,face);
                }
            }
            if(a==w&&!joined&&v>0&&v<d&&v%4==2){
                var face=u>0?right:left;
                if(!watch)for(int h=2;h<=3;h++)glass(u,h,v,face);
                else m.set(u,2,v,IRON_BARS);
                for(int h=6;h<=7;h++)glass(u,h,v,face);
            }
        }
        windows();
        if(workshopTavern&&!joined)tavernBays();
        roofline();
        doorway();
    }

    private void windows(){
        for(int side:new int[]{-1,1}){
            int bay=side*(w==5?3:2);
            for(int h=2;h<=3;h++){
                if(watch)m.set(bay,h,0,IRON_BARS);
                else{
                    glass(bay,h,0,front);
                    if(w>3)glass(bay+(w==5?-side:side),h,0,front);
                }
                if(watch)m.set(bay,h,d,IRON_BARS);
                else if(theme!=4||d<11)glass(bay,h,d,back);
                glass(bay,h+4,-1,front);
                glass(bay,h+4,theme==4&&d>=11?d-3:d,back);
                if(w==5)glass(bay-side,h+4,-1,front);
            }
            if(!stone){
                decor(bay,5,-2,"flower_box",front);
                if(w==5)decor(bay-side,5,-2,"flower_box",front);
                if(w>=4)decor(bay+side,6,-2,"shop_shutters",front);
            }
            decor(side*w,3,-1,stone?"stone_arch":"corbel",front);
        }
        if(inn||tavern||w>=4&&style%2==1){
            glass(0,6,-1,front);
            glass(0,7,-1,front);
        }else decor(0,6,-1,"crossed_panel",front);
    }

    // The keeper's landing is at bay 5. Frame its doorway independently of
    // the inside beams so the opposite wall can keep both panes of glass.
    private void tavernBays(){
        int stair=s*w;
        Direction outside=m.direction(s,0);
        if(d<=8){
            for(int h=3;h<=7;h++)m.set(stair,h,6,stone?STONE_BRICKS:wood);
            if(theme==1){
                for(int h=4;h<=7;h++)m.set(-stair,h,6,wood);
            }else if(theme==0){
                beam(stair,7,6,right);
                m.set(-stair,4,6,wood);
                m.set(stair,1,d-1,STONE_BRICKS);
                decor(-stair,5,5,"crossed_panel",outside.getOpposite());
                decor(-stair,8,5,"lime_plaster",outside.getOpposite());
                for(int h:new int[]{5,8})decor(-stair,h,6,"braced_panel",outside);
            }
        }else{
            // Shift the upper casement behind the newel. A single low light
            // remains below it over the casks on the serving side.
            if(stone)m.set(stair,3,6,STONE_BRICKS);
            else decor(stair,3,6,theme==1?"ochre_panel":"lime_plaster",outside);
            for(int h=5;h<=7;h++)m.set(stair,h,6,stone?STONE_BRICKS:wood);
            for(int h=6;h<=7;h++)glass(stair,h,7,outside);
            if(theme==0){
                m.set(-stair,4,7,wood);
                for(int h:new int[]{3,6,7})decor(-stair,h,7,"lime_plaster",outside);
                decor(-stair,5,7,"braced_panel",outside);
                decor(stair,5,7,"lime_plaster",outside.getOpposite());
            }
        }
    }

    private void doorway(){
        door(0,1,0,back,SPRUCE_DOOR);
        if(stone)decor(0,3,0,"stone_arch",front);
        else beam(0,3,0,right);
        sign(-1,2,-1,front,tavern?Signboard.TAVERN_HOURS:watch?"Town watch":job.title,Hours.label(job));
        decor(1,2,-1,"wall_lantern",front);
        boolean canopy=switch(job){
            case GROCER,FLORIST,BAKER,STORE,WEAVER,TAILOR,APOTHECARY,BUTCHER,JEWELER -> true;
            default -> false;
        };
        if(canopy){
            String fabric=switch(job){
                case FLORIST,GROCER,APOTHECARY -> "green_awning";
                case TAILOR,JEWELER,WEAVER -> "blue_awning";
                case BAKER -> "striped_awning";
                default -> "red_awning";
            };
            for(int u=-w+1;u<w;u++){
                if(style%3==0&&Math.abs(u)<2)continue;
                decor(u,3,-1,fabric,front);
            }
            for(int side:new int[]{-1,1}){
                int u=side*(w-1);
                switch(job){
                    case FLORIST -> decor(u,1,-1,"flower_box",front);
                    case BAKER -> decor(u,1,-1,side<0?"flour_sack":"produce_stand",front);
                    case GROCER,STORE -> decor(u,1,-1,"produce_stand",front);
                    default -> {
                        m.set(u,1,-1,BARREL);
                        m.set(u,2,-1,side>0?POTTED_FERN:POTTED_RED_TULIP);
                    }
                }
            }
        }else{
            for(int side:new int[]{-1,1})decor(side,3,-1,"knee_brace",front);
            if(!watch)decor(-w+1,1,-1,inn?"rain_barrel":"firewood_stack",front);
        }
        String emblem=switch(job){
            case BAKER -> "bakery_sign";
            case TAVERN,BREWERY -> "tavern_sign";
            case SMITH -> "smithy_sign";
            case INNKEEPER -> "forked_banner";
            default -> "town_banner";
        };
        if(inn||tavern||stone){
            for(int side:new int[]{-1,1})decor(side*w,6,-2,inn?"forked_banner":"town_banner",front);
        }
        if(m.plan.layout>=16){
            // Keep clear of the neighbouring mason's shared wall and of the awning.
            Signboard.shop(m,lot,job,joined?1-w:-w,4,-2,front);
            if(theme==1||theme==4)for(int u=-2;u<=2;u++)
                decor(u,3,-1,theme==4?"green_awning":"blue_awning",front);
            if(theme==4)for(int u:new int[]{1-w,w-1})decor(u,1,-1,"tree_planter",front);
        }else if(job==BAKER||job==SMITH||tavern||job==BREWERY)
            decor(-w,4,-2,emblem,front);
        else if(!inn&&!stone)decor(-w,5,-2,emblem,front);
    }

    private void roofline(){
        int d=theme==4&&this.d>=11?this.d-3:this.d;
        int verge=joined?w:w+1;
        for(int u=-verge;u<=verge;u++)for(int v=-2;v<=d+1;v++){
            if(!m.inside(lot.X(u,v),lot.Z(u,v)))continue;
            int rise=crosswise?Math.min(v+1,d-v):w-Math.abs(u);
            boolean peak=crosswise?rise==(d+1)/2:u==0;
            boolean gable=crosswise?Math.abs(u)==w:v==-1||v==d;
            boolean fascia=crosswise?Math.abs(u)==verge:v==-2||v==d+1;
            Direction out=crosswise?(u>0?right:left):(v==d?back:front);
            if(gable)for(int j=1;j<=rise;j++){
                int h=eave+j;
                if(peak&&j==2&&rise>=3)glass(u,h,v,out);
                else if(peak||j==rise)m.set(u,h,v,wood);
                else if(j==1&&rise>=2)decor(u,h,v,"crossed_panel",out);
                else decor(u,h,v,style%7==1?"ochre_panel":"lime_plaster",out);
            }
            int y=eave+rise+1;
            if(peak){
                beam(u,y,v,crosswise?right:front);
                if(fascia)m.set(u,y+1,v,DARK_OAK_SLAB);
            }else{
                Direction up=crosswise?(v<d/2?back:front):(u<0?right:left);
                if(fascia){
                    m.set(u,y,v,DARK_OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,up));
                    if(rise>0)m.set(u,y-1,v,DARK_OAK_STAIRS.defaultBlockState()
                        .setValue(HORIZONTAL_FACING,up.getOpposite()).setValue(HALF,Half.TOP));
                }else tile(u,y,v,up);
            }
        }
        if(crosswise){
            if(w>=4&&style%2==0){
                dormer(0,-1,-2);
                dormer(0,-1,2);
            }else dormer(0,-1,0);
        }else if(!joined&&(inn||tavern||style%3==0)){
            for(int side:new int[]{-1,1}){
                if(d>=10){
                    dormer(side,0,2);
                    dormer(side,0,d-3);
                }else dormer(side,0,d/2);
            }
        }
        // A stepped stack emerges directly out of the back pitch. Avoid a
        // detached pot floating over the stair-shaped shingle.
        if(!watch){
            int u=-w+2,v=d-1;
            int y=eave+(crosswise?2:3);
            for(int h=y;h<eave+5;h++)m.set(u,h,v,h==eave+4?STONE_BRICKS:BRICKS);
            m.set(u,eave+5,v,BRICK_WALL);
            if(tavern||inn){
                // Both pots meet the same course on a transverse pitch.
                for(int h=workshopTavern&&crosswise?y:y+1;h<eave+5;h++)
                    m.set(u+1,h,v,h==eave+4?STONE_BRICKS:BRICKS);
                m.set(u+1,eave+5,v,BRICK_WALL);
            }
        }
    }

    private void tile(int u,int y,int v,Direction up){
        m.set(u,y,v,Mason.palette("mcwroofs:"+roof+"_steep_roof",shingle,up));
    }

    // The mini gable is cut into the shingle, leaving the main ridge intact.
    private void dormer(int du,int dv,int center){
        Direction face=m.direction(du,dv);
        for(int j=-2;j<=2;j++)for(int inset=-1;inset<=2;inset++){
            int u=du==0?center+j:du*(w-inset);
            int v=dv==0?center+j:-1+inset;
            int top=eave+3-Math.abs(j);
            if(top<eave+1+inset)continue;
            if(inset==0)for(int h=eave+1;h<top;h++){
                if(j==0)glass(u,h,v,face);
                else m.set(u,h,v,wood);
            }
            if(j==0){
                // Remove the old slope behind the dormer glazing.
                if(workshopTavern&&inset==1)m.set(u,top-1,v,AIR);
                beam(u,top,v,face);
            }else{
                var pitch=du==0?(j<0?right:left):(j<0?back:front);
                if(workshopTavern&&top==eave+1+inset){
                    // Both roof systems use the stair property. Set the valley
                    // explicitly since its neighbours may be in another chunk.
                    var up=face.getOpposite();
                    var state=Mason.palette("mcwroofs:"+roof+"_steep_roof",shingle,up);
                    if(state.hasProperty(STAIRS_SHAPE))state=state.setValue(STAIRS_SHAPE,
                        pitch==up.getClockWise()?StairsShape.INNER_RIGHT:StairsShape.INNER_LEFT);
                    m.set(u,top,v,state);
                }else tile(u,top,v,pitch);
            }
        }
    }

    // The shell is already roofed. Clearing to the full foundation height
    // here would punch six holes in the eaves directly over the stairs.
    private void stairBase(int u,int v,Block surface){
        if(workshopTavern)m.foundation(lot.X(u,v),lot.y(),lot.Z(u,v),surface,eave-1);
        else floor(u,v,surface);
    }

    // Rear court entries are enclosed by a continuous timber party wall.
    // Freestanding stairs start in the street and have a flat top landing.
    void privateEntrance(int side){
        if(joined){
            int u=w-1;
            for(int v=d-1;v>=d-6;v--)for(int h=1;h<=4;h++){
                m.set(u-1,h,v,h==4?wood:SPRUCE_PLANKS);
                if(v==d-6)m.set(u,h,v,SPRUCE_PLANKS);
            }
            door(u,1,d,front,SPRUCE_DOOR);
            stairBase(u,d+1,STONE_BRICKS);
            decor(u-1,2,d+1,"wall_lantern",back);
            stairFlight(u,d-1);
            for(int v=d-4;v<=d-1;v++)m.set(u-1,5,v,DARK_OAK_FENCE);
        }else{
            int u=side*(w+1);
            for(int v=0;v<=5;v++){
                stairBase(u,v,v==0?STONE_BRICKS:COBBLESTONE);
                for(int h=1;h<v;h++){
                    if(v==5)m.set(u,h,v,h==1?STONE_BRICKS:wood);
                    else m.set(u,h,v,h<=2?STONE_BRICKS:SPRUCE_PLANKS);
                }
                if(v>0&&v<5)m.set(u,v,v,(v<3?STONE_BRICK_STAIRS:SPRUCE_STAIRS)
                    .defaultBlockState().setValue(HORIZONTAL_FACING,back));
            }
            door(side*w,5,5,m.direction(-side,0),SPRUCE_DOOR);
            decor(u,7,5,"wall_lantern",m.direction(side,0));
        }
    }

    // Four treads, with an unobstructed landing at each end. The ceiling
    // is removed over the full run, including the bottom step.
    void stairFlight(int u,int foot){
        for(int h=1;h<=4;h++){
            int v=foot-h;
            for(int j=1;j<h;j++)m.set(u,j,v,SPRUCE_PLANKS);
            m.set(u,h,v,OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,front));
            for(int j=1;j<=3;j++)m.set(u,h+j,v,AIR);
        }
    }
}
