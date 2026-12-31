package ages.town;

import ages.Decor;
import ages.ServingTray;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

// Initial placement only. Staff and players use the live room after generation.
final class Taproom {
    private final Modern house;
    private final Mason m;
    private final Direction front,back,left,right;
    private final int theme,w,d;
    private final boolean revised,grandStone,workshopDetails,refittedAlehouse;
    private final Block carpet;
    private final String banner;
    Taproom(Modern house){
        this.house=house;
        m=house.m;
        w=house.w;d=house.d;theme=house.theme;
        revised=m.plan.layout>=Plan.TAPROOM_REVISION;
        grandStone=m.plan.grandStone(house.lot);
        workshopDetails=m.plan.layout>=Plan.WORKSHOP_REVISION;
        refittedAlehouse=m.plan.refittedAlehouse(house.lot);
        front=house.front;back=house.back;left=house.left;right=house.right;
        carpet=switch(theme){
            case 1->CARPET.blue();
            case 2->CARPET.gray();
            case 3->CARPET.purple();
            case 4->CARPET.green();
            default->CARPET.red();
        };
        banner=switch(theme){
            case 1->"heron_banner";
            case 2->"kettle_banner";
            case 3->"forked_banner";
            case 4->"wheat_banner";
            default->"town_banner";
        };
    }

    private void deco(int u,int h,int v,String name,Direction face){house.decor(u,h,v,name,face);}
    private void light(int u,int h,int v){m.set(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));}

    void furnish(){
        for(int v=1;v<d;v++)for(int u=1-w;u<w;u++){
            Block floor=switch(theme){
                case 1->Math.abs(u)<2?BIRCH_PLANKS:DARK_OAK_PLANKS;
                case 2->(u+v)%3==0?ANDESITE:STONE_BRICKS;
                case 3->(u+v)%2==0?SPRUCE_PLANKS:DARK_OAK_PLANKS;
                case 4->v>d-3?MOSS_BLOCK:OAK_PLANKS;
                default->Math.abs(u)==1?DARK_OAK_PLANKS:SPRUCE_PLANKS;
            };
            m.set(u,0,v,floor);
        }
        // Keep the public walk, counter service lane and staff turns free.
        for(int v=2;v<d-1;v++)m.set(0,1,v,v%4==0&&theme!=2?CARPET.yellow():carpet);
        bar();
        games();
        timbers();
        if(d>8){
            if(theme==4)garden();
            else hearth();
            if(grandStone){
                stoneDining();
            }else if(w==6){
                for(int s:new int[]{-1,1}){
                    if(refittedAlehouse&&s>0)continue; // C1's drinks return along the rear wall.
                    supper(3*s,12);
                    // Leave a circuit around both tables, including the back seats.
                    deco(5*s,1,9,theme==2?"firewood_stack":"tree_planter",front);
                }
            }else if(theme!=4){
                if(m.plan.longTrestle(house.lot)){
                    longTable(7);
                    deco(-4,1,10,"tree_planter",right);
                    deco(-2,1,10,"firewood_stack",front);
                }else if(theme==0){
                    // The full bench faces the trestle from the open aisle.
                    for(int u=-4;u<=-2;u++){
                        table(u,10);
                        deco(u,1,9,"street_bench",back);
                    }
                    deco(-3,2,10,"serving_tray",front);
                    deco(-4,2,10,"copper_tankard",front);
                }else if(theme==1){
                    supper(-3,9);
                    if(!workshopDetails)deco(-4,1,9,"room_divider",right);
                }else if(theme==2){
                    for(int u=-4;u<=-2;u++){
                        deco(u,1,10,"tapped_cask",front);
                        m.set(u,2,10,BARREL);
                    }
                    table(-3,8);
                    deco(-3,2,8,"copper_tankard",front);
                    deco(-4,1,8,"street_bench",right);
                    deco(-2,1,8,"street_bench",left);
                }else if(workshopDetails){
                    table(-3,9);
                    deco(-4,1,9,"street_bench",right);
                    deco(-2,1,9,"street_bench",left);
                }else{
                    // A broad gaming hall with a sideboard, open floor and
                    // a row of spectators looking towards the card tables.
                    for(int v=8;v<=10;v++)deco(-4,1,v,"street_bench",right);
                    deco(-2,1,10,"bar_counter",front);
                    deco(-2,2,10,"serving_tray",front);
                }
            }
            if(workshopDetails&&theme==4)GardenPatio.build(house);
        }
    }

    private void stoneDining(){
        // C3 moves the wood off the game aisle and seats three on either side.
        deco(-4,1,-1,"firewood_stack",front);
        deco(4,1,9,"firewood_stack",back);
        deco(5,1,9,"firewood_stack",front);
        table(-4,9,right);
        table(-3,9,left,right);
        table(-2,9,left);
        for(int u=-4;u<=-2;u++){
            seat(u,8,back);
            seat(u,10,front);
        }
        if(workshopDetails){
            // Both hearth piers are solid. Face two diners towards the wall
            // and let the end benches exit onto row 12, keeping row 11 clear.
            table(-4,13,right);
            table(-3,13,left);
            seat(-5,13,right);
            seat(-2,13,left);
            seat(-4,12,back);
            seat(-3,12,back);
        }else longTable(12);
        deco(-3,2,13,"copper_tankard",front);
        supper(3,12);
    }

    private void longTable(int start){
        for(int v=start;v<=start+1;v++){
            table(-3,v,v==start?back:front);
            deco(-4,1,v,"street_bench",right);
            deco(-2,1,v,"street_bench",left);
        }
    }

    // Both generation and service in existing worlds use the same counter.
    private record Pass(int u,int v,Direction face){
        BlockState tray(){return ServingTray.station(Decor.state("serving_tray",face),false);}
    }
    private static Pass pass(Plan plan,Plan.Lot lot){
        int theme=plan.pub(lot),d=lot.depth();
        if(plan.layout<Plan.WORKSHOP_REVISION||theme<0)return null;
        Direction back=lot.dx()>0?Direction.EAST:lot.dx()<0?Direction.WEST:lot.dz()>0?Direction.SOUTH:Direction.NORTH;
        Direction left=back.getClockWise();
        if(plan.refittedAlehouse(lot))return switch(d){
            case 8 -> new Pass(2,5,left.getOpposite());
            case 11 -> new Pass(2,7,left);
            default -> new Pass(2,12,back.getOpposite());
        };
        if(theme==4)return new Pass(1,2,back);
        if(theme==2&&d==11)return new Pass(lot.span()-1,9,left);
        if(theme==2||d==8&&theme!=0)return new Pass(1,d==8?6:8,back.getOpposite());
        return new Pass(2,d==8?2:theme==0?6:8,left);
    }
    static BlockPos trayStation(Town town,Plan.Lot lot){
        var pass=pass(town.plan,lot);
        return pass==null?null:town.at(lot,pass.u,2,pass.v);
    }
    static BlockState trayState(Town town,Plan.Lot lot){
        var pass=pass(town.plan,lot);
        return pass==null?null:pass.tray();
    }

    // The same positions guide initial placement and the search for a live tap.
    private record Tap(String drink,int u,int h,int v){
        String block(){return ages.Beverages.cask(drink);}
    }
    private static final List<Tap> A1=List.of(
        new Tap("milk",4,2,1),new Tap("ale",4,1,2),new Tap("cider",4,1,3),
        new Tap("mead",4,1,4),new Tap("apple_juice",4,2,6),new Tap("water",4,2,7));
    private static final List<Tap> B1=List.of(
        new Tap("milk",4,2,1),new Tap("ale",4,2,2),new Tap("cider",4,2,5),
        new Tap("mead",4,2,8),new Tap("apple_juice",4,2,9),new Tap("water",4,2,10));
    private static final List<Tap> C1=List.of(
        new Tap("ale",5,2,1),new Tap("ale",5,2,2),new Tap("mead",5,2,5),new Tap("cider",5,2,8),
        new Tap("milk",3,2,13),new Tap("apple_juice",4,2,13),new Tap("water",5,2,13));
    private static List<Tap> taps(Plan plan,Plan.Lot lot){
        if(plan.refittedAlehouse(lot))return switch(lot.depth()){
            case 8 -> A1;
            case 11 -> B1;
            default -> C1;
        };
        int style=plan.pub(lot);
        var taps=new java.util.ArrayList<Tap>();
        for(var drink:ages.Beverages.drinks(style)){
            if(ages.Beverages.glass(drink))continue;
            int row=switch(drink){
                case "ale" -> 2;
                case "wine" -> 5;
                case "mead" -> style==2?3:style==4?2:5;
                default -> lot.depth()<=8?4:8;
            };
            taps.add(new Tap(drink,4,1,row));
        }
        return taps;
    }
    static BlockPos cask(Town town,Plan.Lot lot,String drink){
        if(town.plan.pub(lot)>=0)for(var tap:taps(town.plan,lot))
            if(tap.drink.equals(drink))return town.at(lot,tap.u,tap.h,tap.v);
        return null;
    }

    private void bar(){
        if(refittedAlehouse)alehouseBar();
        else standardBar();
        for(int v:m.plan.stools(house.lot))deco(1,1,v,"bar_stool",right);
        var pass=pass(m.plan,house.lot);
        if(pass!=null)m.set(pass.u,2,pass.v,pass.tray());
        if(house.workshopTavern&&d>8){
            for(int v=2;v<=8;v++)house.beam(4,3,v,front);
            for(int v:new int[]{2,5,8})house.wallLight(3,3,v,left);
            for(int v:new int[]{3,7})deco(3,3,v,"kettle_banner",left);
            for(int v:new int[]{4,6})deco(3,3,v,"knee_brace",left);
        }else{
            light(3,3,2);
            light(3,3,refittedAlehouse?6:5);
            if(house.workshopTavern&&theme!=4&&!refittedAlehouse)m.set(w-1,1,7,BARREL);
        }
    }

    private void alehouseBar(){
        int end=d==8?6:d==11?8:9;
        for(int v=2;v<=end;v++){
            boolean glass=d==8&&(v==2||v==6)||d==11&&(v<=3||v>=7);
            deco(2,1,v,glass?"glass_counter":"bar_counter",left);
        }
        if(d==8){
            for(int v:new int[]{1,6,7})deco(4,1,v,"back_bar_cabinet",left);
            for(int v=2;v<=4;v++)deco(4,2,v,"bottle_shelf",left);
            deco(4,1,5,"bar_basin",left);
        }else if(d==11){
            for(int v=1;v<=10;v++)deco(4,1,v,"back_bar_cabinet",left);
            for(int v:new int[]{3,4,6,7})deco(4,2,v,"bottle_shelf",left);
            deco(2,1,10,"bar_basin",right);
        }else{
            // Wrap the back counters around the two-wide staff aisle. Row 11 stays open.
            deco(2,1,10,"bar_outside_corner",left);
            for(int h=2;h<=3;h++)m.set(2,h,10,SPRUCE_FENCE);
            for(int v:new int[]{1,2,5,8})deco(5,1,v,"back_bar_counter",left);
            for(int v:new int[]{3,4,6,7,9}){
                deco(5,1,v,"back_bar_cabinet",left);
                if(v!=9)deco(5,2,v,"bottle_shelf",left);
            }
            deco(5,1,10,"bar_basin",left);
            deco(2,1,12,"back_glass_counter",right);
            m.set(2,1,13,OAK_PLANKS);
            for(int u=3;u<=5;u++)deco(u,1,13,"back_glass_counter",front);
        }
        for(var tap:taps(m.plan,house.lot))deco(tap.u,tap.h,tap.v,tap.block(),tap.v==13?front:left);
    }

    private void standardBar(){
        boolean frontPass=theme==3||theme==4;
        boolean rearPass=theme==2||d<=8&&(theme==1||theme==3);
        int end=d<=8?(rearPass||theme==4?6:5):8;
        int wall=w-1;
        var taps=taps(m.plan,house.lot);
        var glasses=ages.Beverages.drinks(theme).stream().filter(ages.Beverages::glass).toList();
        for(int v=2;v<=end;v++){
            // Keep every stool opposite a serving window, even at the short bar.
            boolean pier=theme==2&&(v==2||v==end||!revised&&v==6);
            boolean post=theme==4&&(v==2||v==end);
            if(pier){
                deco(2,1,v,"stone_plinth",left);
                deco(2,2,v,"stone_plinth",left);
            }else{
                if(v==end&&rearPass)deco(2,1,v,"bar_corner",front);
                else if(v==5&&ages.Beverages.drinks(theme).contains("wine"))deco(2,1,v,"goblet_counter",left);
                else deco(2,1,v,v==2&&frontPass?"bar_corner":v==4&&workshopDetails?"glass_counter":"bar_counter",left);
                if(post)m.set(2,2,v,OAK_FENCE);
                else if(v==4&&workshopDetails)deco(2,2,v,"water_cistern",left);
                else if(v==4||v==8&&!house.workshopTavern)deco(2,2,v,"copper_tankard",left);
                else if(!workshopDetails&&v==6&&!rearPass)deco(2,2,v,"serving_tray",left);
            }
            String cask=null;
            for(var tap:taps)if(v==tap.v)cask=tap.block();
            if(cask!=null)deco(4,1,v,cask,left);
            if(wall!=4||cask==null){
                if(!workshopDetails&&v%3==2)deco(wall,1,v,"tapped_cask",left);
                else m.set(wall,1,v,BARREL);
            }
            if(workshopDetails&&v>=3&&v-2<glasses.size()){
                // Keep the coloured dispensers within reach of the service aisle.
                if(wall!=4&&cask==null)m.set(4,1,v,BARREL);
                deco(4,2,v,ages.Beverages.dispenser(glasses.get(v-2)),left);
                if(wall!=4)deco(wall,2,v,banner,left);
            }else deco(wall,2,v,v==2||v==end?banner:"bottle_shelf",left);
            if(v<6)house.beam(wall,3,v,front);
        }
        // Straight ends give the whole tray a solid surface. Only the elbow
        // should have a cutout, with its copper rail turning towards the stools.
        if(frontPass){
            deco(1,1,2,"bar_counter",back);
            if(theme==3)deco(1,2,2,"dice_tray",back);
            else if(!workshopDetails)deco(1,2,2,"copper_tankard",back);
        }
        if(workshopDetails&&d==11&&(theme==2||theme==3)){
            deco(wall,1,9,"bar_counter",left);
            if(theme==3)deco(wall,2,9,"serving_tray",left);
        }else if(rearPass){
            deco(1,1,end,"bar_counter",front);
            if(!workshopDetails)deco(1,2,end,"serving_tray",front);
        }
        // Keep the stone end piers. The taller rooms brace the open span in wood.
        if(theme==2){
            if(w==6)for(int v:new int[]{4,6})m.set(4,1,v,BARREL);
            for(int v=2;v<=end;v++){
                if(v==2||v==end||!revised&&v==6)m.set(2,3,v,CHISELED_STONE_BRICKS);
                else if(revised){
                    if(d>8&&(v==3||v==end-1))deco(2,3,v,"knee_brace",v==3?back:front);
                }else if(v%2==1)deco(2,3,v,"stone_arch",left);
                else m.set(2,3,v,STONE_BRICKS);
            }
            // Tie the tall part of the free-standing bar into the gallery.
            for(int v=2;v<=end;v++)house.beam(2,4,v,front);
        }else if(theme==4){
            // A vine-covered bar under an oak pergola, with a short pass
            // fronting the entrance and a pair of planters at the far end.
            for(int v=2;v<=end;v++){
                m.set(2,3,v,(v%2==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES)
                    .defaultBlockState().setValue(PERSISTENT,true));
                if(v>5)house.beam(2,4,v,front);
            }
        }
    }

    private void games(){
        for(int v:m.plan.boards(house.lot)){
            int u=m.plan.board(house.lot,v);
            deco(u,1,v,"games_table",revised||v==5?right:front);
            if(u==-4){
                table(-3,v);
                deco(-3,2,v,"copper_tankard",front);
                deco(-4,1,v-1,"armchair",back);
            }else seat(-4,v,right);
            seat(-2,v,left);
        }
        if(theme==1){
            for(int u=-4;u<=-2;u++)deco(u,1,4,"room_divider",front);
            if(revised&&d==14){
                // Continue the surface between the last two merchant boards.
                table(-3,7,back);
                table(-3,8,front);
            }
        }else if(theme==4){
            deco(1-w,1,4,"tree_planter",right);
            deco(1-w,1,1,"tree_planter",right);
        }else if(theme==2&&!grandStone){
            if(workshopDetails)table(1-w,4);
            else m.set(1-w,1,4,BARREL);
            deco(1-w,2,4,"copper_tankard",right);
            deco(1-w,1,5,"firewood_stack",right);
        }else if(theme==3){
            // A ribbon of marking squares separates the players and audience.
            for(int v=2;v<d-1;v++)m.set(-1,1,v,(v&1)==0?CARPET.black():CARPET.white());
        }
        deco(-3,1,1,"bar_counter",back);
        deco(-3,2,1,"dice_tray",back);
        deco(-2,2,1,banner,back);
        deco(1-w,3,2,"wall_lantern",right);
        if(house.workshopTavern){
            if(d==8){
                deco(-3,3,3,"iron_chandelier",right);
                deco(-3,3,6,"iron_chandelier",theme==0?front:right);
            }else chandelier(-3,3,3,"iron_small_chandelier");
        }else if(theme==2||theme==4)light(-2,3,3);
        else deco(-2,3,3,"iron_chandelier",front);
    }

    private void chandelier(int u,int h,int v,String model){
        m.set(u,h,v,Mason.palette("mcwlights:"+model,ages.Decor.state("iron_chandelier",front).getBlock(),front));
    }

    private void seat(int u,int v,Direction facing){
        if(theme==1)deco(u,1,v,"armchair",facing);
        else if(theme==2||theme==4)deco(u,1,v,"street_bench",facing);
        else{
            var chair=m.chair("spruce_chair",facing);
            if(chair.is(SPRUCE_STAIRS))deco(u,1,v,"armchair",facing);
            else m.set(u,1,v,chair);
        }
    }
    private void table(int u,int v,Direction... joins){
        var top=Mason.palette("mcwfurnitures:spruce_table",SPRUCE_PLANKS,front);
        for(var direction:joins){
            var joint=PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
            if(top.hasProperty(joint))top=top.setValue(joint,true);
        }
        m.set(u,1,v,top);
    }
    private void supper(int u,int v){
        table(u,v);
        if(!revised||w<6&&!workshopDetails)deco(u,2,v,"serving_tray",front);
        seat(u,v-1,back);
        seat(u,v+1,front);
        if(w==6){
            int side=Integer.signum(u);
            table(u+side,v);
            deco(u+side,2,v,"copper_tankard",front);
            seat(u+side,v-1,back);
            seat(u+side,v+1,front);
        }
    }
    private void timbers(){
        if(house.workshopTavern){
            if(d>8){
                if(workshopDetails&&theme==2)deco(0,3,-1,banner,front);
                deco(0,3,1,"kettle_banner",back);
                deco(1-w,3,4,"knee_brace",right);
                for(int v:new int[]{5,7})deco(1-w,3,v,"kettle_banner",right);
                house.wallLight(1-w,4,8,right);
                for(int h=5;h<house.eave;h++)m.set(0,h,7,IRON_CHAIN);
                chandelier(0,4,7,"iron_chandelier");
            }else{
                deco(1-w,3,4,"kettle_banner",right);
                if(theme==0){
                    deco(w-1,3,1,"kettle_banner",left);
                    deco(w-1,3,7,"kettle_banner",left);
                    deco(0,3,7,"kettle_banner",front);
                }else{
                    deco(0,3,1,"kettle_banner",back);
                    for(int v:new int[]{3,4})deco(3,3,v,"kettle_banner",left);
                    deco(-1,3,7,"kettle_banner",front);
                    deco(1,3,7,"wall_lantern",front);
                }
            }
        }else{
            for(int u:new int[]{-3,-1,1,3})deco(u,5,6,u<0?banner:"kettle_banner",back);
            int line=d<=8?6:7;
            for(int u=-w;u<=w;u++)house.beam(u,7,line,right);
            for(int s:new int[]{-1,1}){
                for(int h=3;h<=6;h++)m.set(s*w,h,line,house.wood);
                deco(s*(w-1),6,line,"knee_brace",s<0?right:left);
            }
            deco(0,6,line,"iron_chandelier",front);
        }
        if(d==14){
            int extent=house.workshopTavern?w-1:w;
            for(int u=-extent;u<=extent;u++)house.beam(u,revised?8:7,10,right);
            for(int u:new int[]{-3,3}){
                if(revised){
                    for(int h=6;h<=7;h++)m.set(u,h,10,IRON_CHAIN);
                    chandelier(u,5,10,"iron_chandelier");
                }else deco(u,6,10,"iron_chandelier",front);
            }
        }
        if(d<=8){
            for(int s:new int[]{-1,1}){
                if(!(revised&&theme==2&&s<0))deco(2*s,3,d-1,banner,front);
                if(!house.workshopTavern)deco(s,2,d-1,"wall_lantern",front);
            }
            if(theme==4){
                for(int s:new int[]{-1,1})deco(s*(w-1),1,d-1,"tree_planter",front);
                for(int u=-1;u<=1;u++){
                    house.glass(u,2,d,back);
                    house.glass(u,3,d,back);
                    deco(u,2,d+1,"flower_box",back);
                }
            }
        }
    }
    private void hearth(){
        // In the double-height room the flue rises to the ceiling.
        int v=d-1;
        for(int h=1;h<house.eave;h++)for(int u=-1;u<=1;u++){
            // The earlier C3 bench needs the recess beside the fireplace.
            if(grandStone&&!workshopDetails&&h<3&&u!=0)continue;
            if(house.workshopTavern&&h<=3)deco(u,h,v,h==2?"stone_plinth":"fieldstone",front);
            else if(h==3)house.beam(u,h,v,right);
            else if(h<4||u==0)deco(u,h,v,(u+h)%3==0?"stone_plinth":"fieldstone",front);
        }
        deco(0,1,v,"hearth",front);
        m.set(0,2,v,AIR);
        deco(0,4,v-1,house.workshopTavern?"kettle_banner":banner,front);
        for(int side:new int[]{-1,1}){
            deco(side,4,v,"reading_lamp",front);
            deco(3*side,5,v,banner,front);
            deco(2*side,3,v,"wall_lantern",front);
        }
        if(w==5&&!refittedAlehouse){
            deco(2,1,v,"firewood_stack",front);
            deco(4,1,v,theme==2?"tapped_cask":"tree_planter",left);
        }
    }
    private void garden(){
        // The gable ends early, leaving a planted, open-air rear patio.
        for(int u=-w;u<=w;u++){
            for(int v=d-2;v<=d;v++){
                if(Math.abs(u)==w||v==d){
                    m.set(u,1,v,(u%3==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES)
                        .defaultBlockState().setValue(PERSISTENT,true));
                }else if(Math.abs(u)<=1)m.set(u,0,v,PACKED_MUD);
            }
            if(u%3==0)light(u,3,d-3);
        }
        if(workshopDetails){
            if(w==5)deco(w-1,1,d-1,"tree_planter",front);
            return; // Covered patios are furnished after the grand side tables.
        }
        for(int side:new int[]{-1,1}){
            if(w==5){
                deco(side*(w-1),1,d-1,"tree_planter",front);
                table(side*3,d-1);
                deco(side*3,2,d-1,"copper_tankard",front);
                seat(side*2,d-1,side>0?right:left);
            }
        }
    }
}
