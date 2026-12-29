package ages.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.Resident.Trade.*;

// Layout 15. Furniture, room assignments and staff positions are laid out
// together, so no further "generic" furnishings may overwrite their aisles.
final class Modern extends Frontage {
    private final Plan p;

    private Modern(Mason m,Plan p,Plan.Lot lot,Resident.Trade job){
        super(m,lot,job);
        this.p=p;
    }

    static boolean building(Mason m,Plan p,Plan.Lot lot,Resident.Trade job){
        if(job!=INNKEEPER&&!Architecture.residence(job))return false;
        var site=new Modern(m,p,lot,job);
        site.buildShell();
        if(site.inn)site.lodgings();
        else{
            site.privateEntrance(site.s);
            site.home();
            if(site.watch)site.watchHouse();
            else site.shop();
        }
        return true;
    }

    static void tavern(Mason m,Plan p,Plan.Lot lot){
        var site=new Modern(m,p,lot,TAVERN);
        site.buildShell();
        site.privateEntrance(site.s);
        if(site.workshopTavern)site.tavernHome();
        else site.home();
        if(p.layout>=16){
            new Taproom(site).furnish();
            site.resident(TAVERN,1-site.w,m.at(3,3),m.at(2,3));
            if(site.w==6)site.resident(TAVERN,-2,m.at(3,7),m.at(2,7));
        }else site.taproom();
    }

    private void lamp(int u,int h,int v){
        m.set(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));
    }
    private void bed(int u,int h,int v,Block block){
        var state=block.defaultBlockState().setValue(HORIZONTAL_FACING,back);
        m.set(u,h,v,state.setValue(AbstractBedBlock.PART,BedPart.FOOT));
        m.set(u,h,v+1,state.setValue(AbstractBedBlock.PART,BedPart.HEAD));
    }
    private BlockPos upstairs(int u,int v){return m.at(u,v).above(4);}

    private void resident(Resident.Trade trade,int bedU,BlockPos work,BlockPos station){
        var bed=upstairs(bedU,1);
        var home=upstairs(bedU,3);
        m.inhabit(p,trade,work,home,bed,work,station,m.at(0,-2),null);
    }

    // Workshop beds face the front window. Keep the foot at the NPC's saved
    // sleep target and leave the two rows behind it clear for waking and walking.
    private void tavernBed(int u,Block block){
        var state=block.defaultBlockState().setValue(HORIZONTAL_FACING,front);
        m.set(u,5,0,state.setValue(AbstractBedBlock.PART,BedPart.HEAD));
        m.set(u,5,1,state.setValue(AbstractBedBlock.PART,BedPart.FOOT));
    }
    void wallLight(int u,int h,int v,Direction face){
        var light=Mason.palette("walllanterns:wall_lantern",ages.Decor.state("wall_lantern",face).getBlock(),face);
        m.set(u,h,v,light.hasProperty(WATERLOGGED)?light.setValue(WATERLOGGED,false):light);
    }
    private void tavernHome(){
        tavernBed(1-w,BED.red());
        decor(2-w,5,0,"bedside_table",back);
        decor(2-w,6,0,"reading_lamp",d==8&&theme==0?right:back);
        m.set(3-w,5,0,BOOKSHELF);
        if(d==8)m.set(3-w,6,0,POTTED_FERN);
        if(w==6)tavernBed(-2,BED.brown());
        decor(w-1,5,1,"washstand",left);
        decor(w-1,5,2,"luggage_chest",left);
        decor(2,5,1,"room_divider",left);
        decor(1,5,1,"armchair",back);
        for(int v=0;v<=3;v++)decor(0,5,v,"blue_runner",front);
        if(d==8)compactLoft();
        else gallery();
    }

    private void compactLoft(){
        // A1/A2 extend the boards to the back wall. The passage at bay 5
        // runs behind the partition, all the way from the stairs to the bed.
        for(int u=1-w;u<w;u++)for(int v=5;v<d;v++)m.set(u,4,v,SPRUCE_PLANKS);
        for(int v=0;v<d;v++)beam(-1,8,v,front);
        boolean framed=theme!=0;
        for(int h=5;h<=7;h++){
            for(int v=0;v<4;v++){
                if(framed&&v==1)m.set(-1,h,v,wood);
                else if(framed&&v==2)decor(-1,h,v,"crossed_panel",right);
                else decor(-1,h,v,theme==1?"ochre_panel":stone?"fieldstone":"lime_plaster",right);
            }
            m.set(-1,h,4,wood);
        }
        for(int u=1-w;u<w;u++){
            if(u==-1)continue;
            Direction rug=back;
            if(u==0||theme==1&&(u<-2||u==1))rug=right;
            if(u==w-1||theme==0&&u==w-2)rug=left;
            decor(u,5,4,"blue_runner",rug);
            if(framed||u>=0)beam(u,8,4,right);
            if(!framed&&u>=0)beam(u,eave,4,right);
        }
        m.set(-1,8,4,wood);
        if(framed){
            decor(1-w,7,4,"knee_brace",right);
            decor(-2,7,4,"knee_brace",left);
        }
        decor(0,7,4,"knee_brace",right);
        decor(w-1,7,4,"knee_brace",left);
        decor(-1,7,5,"knee_brace",back);
        decor(-1,7,d-1,"knee_brace",front);
        if(theme==1)for(int u=1-w;u<=-1;u++)for(int v=5;v<d;v++)decor(u,5,v,"blue_runner",right);
        lamp(-3,8,theme==0?0:2);
        lamp(2,8,2);
        lamp(-3,8,6);
        if(theme==0){lamp(1,8,6);lamp(3,8,6);}
        else lamp(2,8,6);
    }

    private void gallery(){
        // B1: the screened gallery stops one bay sooner. The short return
        // around the landing protects the door without fencing in its approach.
        for(int v=0;v<=1;v++)decor(-1,5,v,"room_divider",right);
        for(int u=1-w;u<w;u++){
            beam(u,4,4,right);
            beam(u,8,4,right);
            if(u<2){
                m.set(u,4,5,AIR);
                decor(u,5,4,"room_divider",front);
            }
        }
        // Give the railing its full shape even across chunk boundaries.
        var rail=SPRUCE_FENCE.defaultBlockState();
        var turn=rail.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(back),true);
        m.set(2,5,4,turn);
        m.set(2,5,5,turn.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(front),true));
        var across=rail.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(right),true);
        for(int u=2;u<w;u++){
            beam(u,4,5,u==2?front:right);
            beam(u,4,6,u==2?front:right);
            m.set(u,5,6,across.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(u==2?front:left),true));
        }
        lamp(0,8,3);
        for(int side:new int[]{-1,1}){
            int u=side*(w-1);
            decor(u,7,4,"knee_brace",side<0?right:left);
            wallLight(side*(w-2),8,0,back);
            lamp(u,8,3);
        }
    }

    private void home(){
        // Real beds keep sleep, wake-up and room access tied to the assigned NPC.
        bed(1-w,5,1,watch?BED.gray():tavern?BED.red():BED.blue());
        decor(2-w,5,1,"bedside_table",front);
        decor(2-w,6,1,"reading_lamp",front);
        decor(w-1,5,1,"washstand",left);
        decor(w-1,5,2,"luggage_chest",left);
        for(int v=0;v<=3;v++)decor(0,5,v,"blue_runner",front);
        lamp(0,eave-1,3);
        if(tavern){
            if(p.layout<16||w==6)bed(-2,5,1,BED.brown());
            else{
                m.set(-2,5,1,BOOKSHELF);
                m.set(-2,6,1,POTTED_FERN);
            }
            decor(2,5,1,"room_divider",left);
            if(p.layout<16)decor(3,5,3,"armchair",front);
            else decor(1,5,1,"armchair",back);
            for(int u=1-w;u<w;u++){
                m.set(u,5,5,DARK_OAK_FENCE);
                beam(u,4,5,right);
            }
            // The gallery edge turns in one block at the keeper's door.
            m.set(w-1,5,5,AIR);
            beam(w-1,4,6,front);
            m.set(w-1,5,6,DARK_OAK_FENCE);
        }else{
            for(int u=1-w;u<w;u++)if(!joined||u<w-2){
                if(!joined&&d==6&&u==s*(w-1))continue; // interior landing
                if(u==0)m.set(u,5,d-1,CRAFTING_TABLE);
                else if(u<0){
                    m.set(u,5,d-1,BOOKSHELF);
                    if(u%2==0)m.set(u,6,d-1,POTTED_FERN);
                }else if(u==1)m.set(u,5,d-1,BARREL);
            }
            if(d>=8){
                decor(-1,5,d-3,"armchair",right);
                m.set(0,5,d-3,Mason.palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
                m.set(0,6,d-3,POTTED_RED_TULIP);
            }
        }
    }

    private void shop(){
        int line=d-3,edge=1-w;
        if(lot.wing()!=0){
            if(job==SMITH)m.smithy(front);
            else if(job==WEAVER)m.sideHall(front,wood,CALCITE,roof);
        }
        // Keep u=1 open all the way around the counter and leave a clear
        // service lane between its back and the stock against the rear wall.
        boolean wingDoor=job==WEAVER&&lot.wing()<0;
        for(int u=wingDoor?edge+1:edge;u<=0;u++)decor(u,1,line,u==edge?"corner_counter":"sales_counter",front);
        if(line>=4)decor(edge,1,line-1,wingDoor?"corner_counter":"sales_counter",right);
        decor(0,2,line,job==TREASURY?"coin_box":"merchant_scales",front);
        decor(edge,2,wingDoor?line-1:line,switch(job){
            case BAKER -> "pastry_case";
            case BOOKSHOP,BOUNTY -> "guest_ledger";
            case BREWERY -> "serving_tray";
            default -> "coin_box";
        },front);
        decor(0,3,2,"iron_chandelier",front);
        lamp(-1,3,d-1);

        if(job==BAKER||job==SMITH||job==BUTCHER){
            Block oven=job==BAKER?FURNACE:job==BUTCHER?SMOKER:BLAST_FURNACE;
            for(int u=-1;u<=1;u++){
                m.set(u,1,d-1,u==0?oven.defaultBlockState().setValue(HORIZONTAL_FACING,front):BRICKS.defaultBlockState());
                m.set(u,2,d-1,u==0?BRICK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,back)
                    .setValue(HALF,Half.TOP):BRICKS.defaultBlockState());
                m.set(u,3,d-1,BRICKS);
            }
            decor(edge,1,d-1,job==BAKER?"flour_sack":"firewood_stack",front);
            lamp(-1,3,line+1);
        }else{
            for(int u=edge;u<=1;u++){
                if(u==-1){
                    m.set(u,1,d-1,switch(job){
                        case WEAVER,TAILOR -> LOOM;
                        case CARPENTER -> CRAFTING_TABLE;
                        case BOOKSHOP,BOUNTY -> LECTERN;
                        default -> BARREL;
                    });
                }else stock(u,d-1,front,u-edge);
            }
        }
        // Face the window displays into the shop and leave access to the
        // street, the smithy passage and the private rear stair partition.
        stock(edge,1,right,0);
        int rightShelf=w-1;
        stock(rightShelf,1,left,1);
        if(lot.wing()<=0&&line>=3)stock(rightShelf,2,left,2);
        if(!joined&&lot.wing()<=0&&d>6)stock(rightShelf,3,left,3);
        if(!joined&&lot.wing()<=0)stock(rightShelf,d-1,front,4);
        if(job==SMITH&&lot.wing()==0){
            m.set(edge,1,d-2,ANVIL.defaultBlockState().setValue(HORIZONTAL_FACING,front));
            m.set(w-1,1,d-2,SMITHING_TABLE);
        }
        showroom(edge,line);
        var goods=Market.counters.get(job);
        if(goods!=null&&!goods.isEmpty())m.display(-1,3,1,back,goods.getFirst().good().item());
        resident(job,edge,m.at(-1,d-2),m.at(-1,line));
    }

    private void showroom(int edge,int line){
        // Display bays sit inside the solid triangular volume beneath the
        // private stair. Keep its lowest two treads and the staff lane enclosed.
        if(joined){
            int x=w-2;
            for(int v=d-6;v<=d-4;v++){
                m.set(x,1,v,AIR);
                m.set(x,2,v,AIR);
                beam(x,3,v,front);
                if(v==d-5){
                    m.set(x,1,v,BARREL);
                    m.set(x,2,v,job==BAKER?CAKE:POTTED_FERN);
                }else stock(x,v,left,v==d-6?1:2);
            }
            m.set(x,1,line,wood);
            m.set(x,2,line,wood);
            decor(x-1,2,line,job==BAKER?"wheat_banner":"forked_banner",left);
            decor(x-1,3,line-1,"oak_bracket",left);
            decor(x-1,3,d-6,"oak_bracket",left);
            decor(x-1,2,line+1,"wall_lantern",left);
        }
        for(int u=edge;u<w;u++){
            if(!joined||u<w-2)beam(u,4,line-1,right);
            if(u>=-1&&u<=1&&job!=SMITH){
                for(int v=2;v<line;v++){
                    if(v==2||u!=0||v==line-1)m.set(u,0,v,DARK_OAK_PLANKS);
                    else m.set(u,0,v,OAK_PLANKS);
                }
            }
            if(u<=1)m.set(u,0,line+1,u%2==0?STONE_BRICKS:ANDESITE);
        }
        if(line>=5){
            stock(edge,3,right,2);
            if(line>=6){
                m.set(edge,1,4,BARREL);
                m.set(edge,2,4,POTTED_RED_TULIP);
                decor(edge,3,4,"herb_rail",right);
            }
            decor(-1,3,line-1,"iron_chandelier",front);
            decor(edge,2,line-1,"wall_lantern",right);
        }
        if(job==BAKER){
            m.set(1,2,d-1,BRICK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,right).setValue(HALF,Half.TOP));
            decor(1,2,d-2,"herb_rail",front);
            if(w>=4)decor(edge+1,2,line,"pastry_case",front);
            if(line>=5)decor(edge,1,line-1,"flour_sack",front);
        }
        if(job==FLORIST||job==APOTHECARY)decor(-1,2,line,"flower_box",front);
    }

    private void stock(int u,int v,Direction face,int variant){
        String prop=switch(job){
            case BAKER -> variant==0?"flour_sack":variant==3?"pastry_case":"bread_rack";
            case SMITH -> variant%2==0?"weapon_rack":"armor_stand";
            case GROCER,STORE -> variant%3==1?"flour_sack":"produce_stand";
            case BUTCHER -> variant%2==0?"tapped_cask":"herb_rail";
            case FLORIST,APOTHECARY -> variant%3==0?"herb_rail":variant%3==1?"flower_box":"bottle_shelf";
            case WEAVER,TAILOR -> "cloth_shelf";
            case CARPENTER -> variant%2==0?"firewood_stack":"armchair";
            case BOOKSHOP,BOUNTY -> variant==0?"armchair":null;
            case JEWELER,TREASURY -> "luggage_chest";
            case BREWERY -> variant%2==0?"tapped_cask":"bottle_shelf";
            default -> null;
        };
        if(prop==null){
            m.set(u,1,v,job==BOOKSHOP||job==BOUNTY?BOOKSHELF:BARREL);
            m.set(u,2,v,variant%2==0?POTTED_FERN:job==BOOKSHOP?BOOKSHELF:BARREL);
        }else if(prop.equals("herb_rail")||prop.equals("bottle_shelf")||prop.equals("flower_box")){
            m.set(u,1,v,BARREL);
            decor(u,2,v,prop,face);
        }else decor(u,1,v,prop,face);
    }

    private void lodgings(){
        int side=lot.style()%2==0?1:-1;
        boolean spacious=w>=4&&d>=9;
        int desk=side*Math.max(1,w-3),staff=desk+side;
        Direction lobby=m.direction(-side,0);
        int end=spacious?4:3;
        for(int v=2;v<=end;v++)decor(desk,1,v,"reception_desk",lobby);
        decor(desk,2,2,"guest_ledger",lobby);
        decor(desk,2,end,"reading_lamp",lobby);
        if(w>3){
            decor(side*(w-1),2,3,"key_rack",lobby);
            decor(side*(w-1),1,3,"luggage_chest",lobby);
            decor(side*(w-1),2,4,"forked_banner",lobby);
            decor(side*(w-1),1,1,"armchair",back);
        }else decor(side*(w-1),2,1,"key_rack",lobby);
        for(int v=1;v<d-1;v++)decor(0,1,v,"blue_runner",front);
        decor(-side*(w-1),1,1,"armchair",back);
        m.set(-side*(w-1),1,2,BOOKSHELF);
        m.set(-side*(w-1),2,2,POTTED_FERN);
        lamp(0,3,2);
        lamp(0,3,d-2);
        if(spacious){
            int table=side*(w-2);
            m.set(table,1,d-3,Mason.palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
            decor(table,2,d-3,"serving_tray",lobby);
            m.set(table,1,d-4,m.chair("spruce_chair",back));
            m.set(table,1,d-2,m.chair("spruce_chair",front));
            greatRoom(side);
            int stair=-side*(w-1);
            int foot=Architecture.innStair(p,lot);
            if(foot==d){
                // In a shallow inn the final tread otherwise exits into the
                // owners' bedroom. Recess the lower landing into a rear bay.
                for(int u=stair-side;u!=stair+2*side;u+=side){
                    floor(u,d+1,STONE_BRICKS);
                    for(int h=1;h<=3;h++)m.set(u,h,d+1,u==stair&&h==2?GLASS:wood);
                    m.set(u,4,d+1,SPRUCE_SLAB);
                }
                for(int h=1;h<=3;h++)m.set(stair,h,d,AIR);
                m.set(stair,0,d,SPRUCE_PLANKS);
            }
            stairFlight(stair,foot);
            for(int v=foot-4;v<foot;v++)m.set(stair+side,5,v,SPRUCE_FENCE);
            if(p.layout<16)decor(stair,6,d-1,"forked_banner",front);
            else decor(stair,7,d-1,"forked_banner",front);
        }else privateEntrance(-side);
        guestWing(side);
        // The owners' beds face the projecting bay so the floor by their
        // door remains a continuous clear path to both bed feet.
        for(int h=5;h<eave;h++){
            for(int v=0;v<=2;v++)m.set(-side,h,v,v==2?wood:SPRUCE_PLANKS);
            for(int u=2;u<w;u++){
                if(p.layout<16&&spacious&&d==9&&u==w-1)continue;
                m.set(-side*u,h,3,SPRUCE_PLANKS);
            }
        }
        door(-side,5,2,lobby,SPRUCE_DOOR);
        for(int i=0;i<(spacious?2:1);i++){
            int u=-side*(2+i);
            var b=BED.brown().defaultBlockState().setValue(HORIZONTAL_FACING,front);
            m.set(u,5,1,b.setValue(AbstractBedBlock.PART,BedPart.FOOT));
            m.set(u,5,0,b.setValue(AbstractBedBlock.PART,BedPart.HEAD));
            var work=m.at(staff,3+i);
            m.inhabit(p,job,work,upstairs(u,2),upstairs(u,1),work,m.at(desk,3+i),m.at(0,-2),null);
        }
        lamp(-side*2,eave-1,2);
        if(spacious&&w>4)decor(-side*4,5,1,"washstand",m.direction(side,0));
    }

    private void greatRoom(int side){
        // A stone inglenook anchors the room at the end of the blue runner.
        // Its two wings stop short of the dining chairs and stair landing.
        for(int u=-1;u<=1;u++){
            for(int h=1;h<=2;h++)decor(u,h,d-1,"fieldstone",front);
            beam(u,3,d-1,right);
            m.set(u,0,d-2,STONE_BRICKS);
        }
        decor(0,1,d-1,"hearth",front);
        m.set(0,2,d-1,AIR);
        sign(side,2,d-2,front,"Dining room","06:00 - 22:00");
        decor(-side,2,d-2,"heron_banner",front);
        decor(side*(w-1),1,d-1,"firewood_stack",front);
        if(w>4&&p.layout<16)decor(-side*2,1,d-1,"tree_planter",front);
        for(int u=1-w;u<w;u++){
            beam(u,4,4,right);
            beam(u,4,d-3,right);
        }
        int alcove=-side*(w-2);
        Direction in=m.direction(side,0);
        if(p.layout>=16){
            // Group a reading chair, books and light against the wall in
            // front of the stairs. Reserve a two-tile turning space at its foot.
            int edge=-side*(w-1);
            for(int v=1;v<=2;v++){
                m.set(edge,1,v,AIR);
                m.set(edge,2,v,AIR);
            }
            decor(edge,1,1,"armchair",in);
            m.set(edge,1,2,BOOKSHELF);
            decor(edge,2,2,"reading_lamp",in);
            if(d>=10){
                m.set(edge,1,3,BOOKSHELF);
                m.set(edge,2,3,BOOKSHELF);
            }
            decor(edge,3,4,"oak_bracket",in);
            decor(0,3,5,"iron_chandelier",front);
            if(w>4){
                for(int v=2;v<=d-3;v++)for(int k:new int[]{-1,1})
                    m.set(k,1,v,v%4==0?CARPET.yellow():CARPET.blue());
                decor(side*(w-1),1,d-4,"tree_planter",front);
                decor(side*(w-1),2,d-3,"wall_lantern",in.getOpposite());
                // Two outward-facing seats against the stair stringer.
                int start=d-5;
                decor(alcove,1,start-1,"armchair",in);
                decor(alcove,1,start,"bedside_table",in);
                decor(alcove,2,start,"guest_ledger",in);
                decor(alcove,1,start+1,"armchair",in);
            }
            return;
        }
        for(int v=3;v<=d-4;v++){
            if(v==3){
                m.set(alcove,1,v,BOOKSHELF);
                m.set(alcove,2,v,BOOKSHELF);
            }else if(v==4){
                decor(alcove,1,v,"bedside_table",in);
                decor(alcove,2,v,"reading_lamp",in);
            }else if(v==5)decor(alcove,1,v,"armchair",in);
            else if(v==6){
                m.set(alcove,1,v,BARREL);
                m.set(alcove,2,v,POTTED_FERN);
            }
        }
        decor(alcove,2,d-3,"forked_banner",in);
        decor(alcove,3,4,"oak_bracket",in);
        decor(0,3,5,"iron_chandelier",front);
        if(w>4){
            for(int k:new int[]{-1,1})for(int v=2;v<=d-3;v++){
                m.set(k,1,v,v%4==0?CARPET.yellow():CARPET.blue());
            }
            decor(side*(w-1),1,d-4,"tree_planter",front);
            decor(-side*2,1,d-3,"armchair",in);
            decor(-side*2,1,d-4,"bedside_table",in);
            decor(-side*2,2,d-4,"guest_ledger",in);
            decor(side*(w-1),2,d-3,"wall_lantern",in.getOpposite());
        }
    }

    private void guestWing(int side){
        int split=d/2+1;
        Direction hall=m.direction(-side,0);
        // A short inn turns its first bed towards the street, so the head
        // never replaces a partition. Room foot and door positions are the
        // same ones the lease ledger uses on every orientation.
        int partition=split==4?1:2,wall=Architecture.roomWall(p,lot);
        for(int h=5;h<eave;h++){
            for(int v=partition;v<d;v++)m.set(side*wall,h,v,v==split?wood:SPRUCE_PLANKS);
            for(int v:new int[]{partition,split})for(int u=wall+1;u<w;u++)m.set(side*u,h,v,SPRUCE_PLANKS);
        }
        for(int v=1;v<d;v++)decor(0,5,v,"blue_runner",front);
        for(int v:new int[]{3,split+1}){
            if(v+1>=d)continue;
            boolean blue=v==3;
            door(side*wall,5,v,hall.getOpposite(),SPRUCE_DOOR);
            sign(side*(wall-1),7,v,hall,blue?"Blue room":"Green room","6 nickel");
            if(p.layout<16)decor(0,6,v-1,"room_plaque",hall);
            int u=side*(w-1);
            if(blue&&partition==1){
                var b=BED.blue().defaultBlockState().setValue(HORIZONTAL_FACING,front);
                m.set(u,5,v,b.setValue(AbstractBedBlock.PART,BedPart.FOOT));
                m.set(u,5,v-1,b.setValue(AbstractBedBlock.PART,BedPart.HEAD));
            }else bed(u,5,v,blue?BED.blue():BED.green());
            glass(side*w,6,v,hall.getOpposite());
            lamp(side*(wall+1),eave-1,v);
            if(w>3&&(!blue||v+1<split)){
                decor(u-side,5,v+1,"bedside_table",hall);
                decor(u-side,6,v+1,"reading_lamp",hall);
            }
            if(w>4){
                if(p.layout<16)decor(side*2,5,v+1,"luggage_chest",hall);
                else if(v+2<d&&(!blue||v+2<split))decor(side*(wall+1),5,v+2,"luggage_chest",hall);
                if(v+2<d&&(!blue||v+2<split))decor(u,5,v+2,"washstand",hall);
            }
        }
        lamp(0,eave-1,d/2);
    }

    private void taproom(){
        // A low, intimate booths-and-bar end opens into a double-height hall
        // with a musicians' dais and a great hearth at the far end.
        for(int v=2;v<=8;v++){
            decor(2,1,v,v==2?"bar_corner":"bar_counter",left);
            if(v%2==1&&v<8)decor(1,1,v,"bar_stool",right);
            if(v==4||v==7)decor(2,2,v,"copper_tankard",left);
            if(v==6)decor(2,2,v,"serving_tray",left);
            if(v%3==2)decor(4,1,v,"tapped_cask",left);
            else m.set(4,1,v,BARREL);
            decor(4,2,v,v==2||v==8?"town_banner":"bottle_shelf",left);
            if(v<6)beam(4,3,v,front);
        }
        for(int v:new int[]{3,6}){
            decor(-3,1,v,"games_table",front);
            m.set(-4,1,v,m.chair("spruce_chair",right));
            m.set(-2,1,v,m.chair("spruce_chair",left));
        }
        decor(-3,1,1,"bar_counter",back);
        decor(-3,2,1,"dice_tray",back);
        decor(-4,2,1,"town_banner",back);
        decor(-4,2,5,"wall_lantern",right);
        decor(-4,2,7,"town_banner",right);
        for(int u=-4;u<=-2;u++){
            for(int v=8;v<d;v++)m.set(u,1,v,DARK_OAK_PLANKS);
            m.set(u,1,8,SPRUCE_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,back));
        }
        decor(-4,2,9,"lute_stand",right);
        for(int u:new int[]{-4,-2}){
            decor(u,3,d-1,"town_banner",front);
            decor(u,5,d-1,"wall_lantern",front);
        }
        for(int h=1;h<eave;h++)for(int u=-1;u<=1;u++){
            if(h==3)beam(u,h,d-1,right);
            else if(h<4||u==0)decor(u,h,d-1,(u+h)%3==0?"stone_plinth":"fieldstone",front);
        }
        decor(0,1,d-1,"hearth",front);
        m.set(0,2,d-1,AIR);
        decor(0,4,d-2,"town_banner",front);
        // Heraldry, candlelight and a woven hearth rug distinguish the
        // performance end without filling the approaches to the game tables.
        for(int side:new int[]{-1,1}){
            decor(side,4,d-1,"reading_lamp",front);
            decor(side,5,6,"kettle_banner",back);
            decor(side*3,5,6,"town_banner",back);
        }
        for(int v=2;v<=9;v++){
            m.set(0,0,v,v%3==0?DARK_OAK_PLANKS:STRIPPED_SPRUCE_LOG);
            if(v>=8)for(int u=-1;u<=1;u++)m.set(u,1,v,CARPET.red());
        }
        decor(-4,1,4,"bar_counter",right);
        decor(-4,2,4,"copper_tankard",right);
        decor(-4,1,7,"firewood_stack",right);
        decor(4,1,9,"tree_planter",left);
        decor(2,1,d-1,"firewood_stack",front);
        decor(4,1,d-1,"tapped_cask",front);
        m.set(3,1,d-1,BARREL);
        m.set(3,2,d-1,LANTERN);
        for(int u=-4;u<=4;u++)beam(u,7,7,right);
        for(int u:new int[]{-4,4}){
            for(int h=4;h<=6;h++)m.set(u,h,7,wood);
            decor(u<0?-3:3,6,7,"knee_brace",u<0?right:left);
        }
        decor(0,6,7,"iron_chandelier",front);
        decor(-1,3,3,"iron_chandelier",front);
        lamp(3,3,2);
        lamp(3,3,5);
        resident(TAVERN,-4,m.at(3,3),m.at(2,3));
        resident(MUSICIAN,-2,m.at(-3,9).above(),m.at(-4,9).above());
    }

    private void watchHouse(){
        int cells=Architecture.cells(p,lot);
        for(int i=0;i<cells;i++){
            int side=Architecture.cellSide(lot,i);
            int v=Architecture.cellFront(lot,i);
            for(int h=1;h<4;h++){
                for(int u=1;u<w;u++)m.set(side*u,h,v+2,STONE_BRICKS);
                m.set(side,h,v,IRON_BARS);
                m.set(side,h,v+1,IRON_BARS);
            }
            door(side,1,v+1,m.direction(side,0),IRON_DOOR);
            bed(side*(w-1),1,v,STRAW_BED);
        }
        for(int v=2;v<d;v+=3)lamp(0,3,v);
        decor(-1,1,1,"sales_counter",front);
        decor(-1,2,1,"guest_ledger",front);
        decor(-2,2,1,"key_rack",back);
        if(w>3)decor(1-w,1,1,"armor_stand",right);
        if(cells==d/3){
            decor(1-w,1,d-1,"weapon_rack",right);
            decor(1-w,1,d-2,"armor_stand",right);
        }
        sign(0,2,d-1,front,"Town gaol",cells+" cells");
        resident(job,1-w,m.at(-1,2),m.at(-1,1));
    }
}
