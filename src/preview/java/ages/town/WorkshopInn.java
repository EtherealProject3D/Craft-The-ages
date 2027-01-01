package ages.town;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static ages.town.Resident.Trade.*;

/** Workshop interiors only. The surveyed street door is at (0,0). */
final class WorkshopInn extends Frontage {
    WorkshopInn(Mason m,Plan.Lot lot){super(m,lot,INNKEEPER);}

    void furnish(){
        lobby();
        diningRoom();
        kitchen();
        if(w==11)bar();
        int number=1;
        for(var room:InnLayout.rooms(lot))guestRoom(room,number++);
        int first=InnLayout.floor(lot)+1;
        for(int h=first;h<=first+(w==11?4:0);h+=4){
            hall(h);
            stairs(h==first?1:first);
        }
    }

    private void light(int u,int h,int v){
        m.set(u,h,v,LANTERN.defaultBlockState().setValue(HANGING,true));
    }
    private void lampTable(int u,int h,int v,Direction face){
        decor(u,h,v,"bedside_table",face);
        decor(u,h+1,v,"reading_lamp",face);
    }
    private void bed(int u,int h,int v,Block block,Direction dir){
        var b=block.defaultBlockState().setValue(HORIZONTAL_FACING,dir);
        m.set(u,h,v,b.setValue(AbstractBedBlock.PART,BedPart.FOOT));
        m.set(u,h,v+(dir==front?-1:1),b.setValue(AbstractBedBlock.PART,BedPart.HEAD));
    }
    private void panel(int u,int h,int v,boolean post){
        for(int i=0;i<3;i++)m.set(u,h+i,v,post?DARK_OAK_LOG:i==0?DARK_OAK_PLANKS:SPRUCE_PLANKS);
    }
    private void lobby(){
        int desk=w-4;
        for(int v=1;v<d-4;v++){
            decor(0,1,v,"blue_runner",front);
            if(w==11)for(int u:new int[]{-1,1})m.set(u,1,v,v%5==0?CARPET.yellow():CARPET.blue());
        }
        for(int v=2;v<=5;v++)decor(desk,1,v,"reception_desk",left);
        decor(desk,2,2,"reading_lamp",left);
        decor(desk,2,3,"guest_ledger",left);
        decor(desk,2,5,"reading_lamp",left);
        decor(w-1,1,3,"luggage_chest",left);
        decor(w-1,2,3,"key_rack",left);
        m.set(w-1,1,4,BOOKSHELF);
        m.set(w-1,2,4,POTTED_FERN);
        decor(w-1,1,1,"armchair",left);
        light(w-3,5,4);
        for(int v=3;v<d-6;v+=5){
            for(int u=1-w;u<w;u++)beam(u,5,v,right);
            decor(0,4,v,"iron_chandelier",front);
            for(int side:new int[]{-1,1})decor(side*(w-1),4,v,"knee_brace",side<0?right:left);
        }
        if(w>7){
            decor(2,1,1,"tree_planter",back);
            decor(3,1,1,"armchair",back);
            lampTable(4,1,1,back);
            decor(5,1,1,"armchair",back);
            int row=w==11?7:9;
            for(int u=3;u<=w-2;u++)m.set(u,1,row,CARPET.blue());
            decor(3,1,row-1,"armchair",back);
            lampTable(4,1,row-1,back);
            decor(5,1,row-1,"armchair",back);
            decor(3,1,row+1,"armchair",front);
            decor(5,1,row+1,"armchair",front);
            m.set(w-1,1,row,BOOKSHELF);
            m.set(w-1,2,row,BOOKSHELF);
            decor(w-1,1,row-1,"tree_planter",left);
            light(w-2,row%5==3?4:5,row);
        }else{
            decor(6,1,7,"armchair",left);
            lampTable(6,1,8,left);
        }
        // Quiet reading nook along the wall where the free-standing taps used to be.
        for(int v=d-8;v<=d-5;v++){
            decor(w-1,1,v,v==d-7?"bedside_table":v==d-5?"tree_planter":"armchair",left);
            if(v==d-7)decor(w-1,2,v,"reading_lamp",left);
            m.set(w-2,1,v,CARPET.blue());
        }
        // A brass direction plaque at the foot of the stairs.
        decor(w-1,1,d-2,"tree_planter",left);
        sign(w-1,2,d-3,left,"Guest rooms","Upstairs");
        light(3,5,d-3);
    }

    private void diningRoom(){
        // Recess the fire in the west wall. Keep its mantel clear of both
        // the serving opening and the aisle beside the dining chairs.
        int mid=InnLayout.hearth(lot);
        for(int v=mid-1;v<=mid+1;v++){
            for(int h=1;h<=4;h++)decor(-w,h,v,"fieldstone",right);
            beam(-w,5,v,back);
            m.set(1-w,0,v,STONE_BRICKS);
        }
        decor(-w,1,mid,"hearth",right);
        m.set(-w,2,mid,AIR);
        decor(1-w,1,mid+2,"firewood_stack",right);
        for(var seat:InnLayout.seats(lot)){
            var view=m.direction(seat.du(),seat.dv());
            m.set(seat.u(),1,seat.v(),m.chair("spruce_chair",view));
            if(seat.du()>0){
                int u=seat.u()+1;
                m.set(u,1,seat.v(),Mason.palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
                if(seat.v()%5==3)light(u,4,seat.v());
                else if(seat.v()%2==0)light(u,5,seat.v());
            }
        }
        if(w>7){
            decor(1-w,1,1,"tree_planter",back);
            decor(-w+2,4,3,"iron_chandelier",front);
        }
    }

    private void kitchen(){
        int wall=d-6;
        // A clear aisle at -1 connects the pass and the wash station to the main hall.
        for(int u=1-w;u<=-1;u++){
            for(int v=wall+1;v<d;v++)m.set(u,0,v,STONE_BRICKS);
            beam(u,4,wall,right);
            beam(u,5,wall,right);
            if(u==-1)continue;
            if(u==1-w||w==11&&u==-9)panel(u,1,wall,u==1-w);
            else decor(u,1,wall,"back_bar_cabinet",front);
        }
        sign(-(w+1)/2,4,wall-1,front,"Kitchen",Hours.kitchenLabel());
        for(int u:w==7?new int[]{-3}:w==9?new int[]{-6,-3}:new int[]{-7,-4}){
            decor(u,1,wall,"kitchen_serving_counter",back);
            m.set(u+1,2,wall,ages.ServingTray.station(ages.Decor.state("serving_tray",front),false));
            light(u,5,wall+1);
        }
        // Fitted oak run along the back and west walls, open to the cook.
        for(int u=2-w;u<-1;u++)decor(u,1,d-1,"back_bar_cabinet",front);
        for(int row=wall+1;row<d-1;row++)decor(1-w,1,row,"back_bar_cabinet",right);
        decor(1-w,1,d-1,w>7?"back_plate_corner":"back_bar_corner",right);
        decor(-5,1,d-1,"back_plate_counter",front);
        if(w>7)decor(1-w,1,wall+3,"back_plate_counter",right);
        decor(1-w,2,wall+2,"bread_rack",right);
        m.set(1-w,2,wall+1,POTTED_FERN);
        for(int u:w==11?new int[]{-4,-7}:new int[]{-4}){
            for(int h=1;h<=5;h++){
                m.set(u,h,d,STONE_BRICKS);
                m.set(u+1,h,d,STONE_BRICKS);
            }
            decor(u,1,d-1,"stone_hearth_oven",front);
            decor(u,2,d-1,"stone_oven_hood",front);
            for(int h=3;h<=5;h++)m.set(u,h,d-1,STONE_BRICKS);
            decor(u+1,1,d-1,"kitchen_prep_counter",front);
            decor(u+1,2,d-1,"copper_pan_rack",front);
            light(u,5,d-3);
        }
        decor(-2,1,d-1,"bar_basin",front);
        light(-2,5,d-2);

        // Turn the taps in along the west wall, right at the end of the pass.
        // Staff can fill a drink and pick up a tray without crossing the lobby.
        var drinks=InnService.drinks(m.plan);
        int first=wall-drinks.size();
        for(int i=0;i<drinks.size();i++){
            var key=drinks.get(i);
            var glass=ages.Beverages.glass(key);
            int v=first+i;
            decor(1-w,1,v,glass?"back_glass_counter":key.equals("wine")?"back_goblet_counter":"back_bar_counter",right);
            decor(1-w,2,v,glass?ages.Beverages.dispenser(key):ages.Beverages.cask(key),right);
            if(i%3==0)light(2-w,v%5==3?4:5,v);
        }
    }

    private void bar(){
        String[] taps={"wine_cask","cider_cask","mead_cask","water_cistern","grape_juice_dispenser"};
        for(int v=9;v<=15;v++){
            decor(7,1,v,v<=10?"goblet_counter":v<=13?"bar_counter":"glass_counter",left);
            if(v%2==1)decor(6,1,v,"bar_stool",right);
            decor(10,1,v,v==14?"bar_basin":"back_bar_cabinet",left);
            if(v<14)decor(10,2,v,taps[v-9],left);
        }
        decor(10,2,15,"bread_rack",left);
        for(int v:new int[]{9,12,15})light(8,5,v);
        for(int v=10;v<=14;v++)m.set(4,1,v,CARPET.blue());
    }

    private void guestRoom(InnLayout.Room r,int number){
        int side=r.side(),h=r.h(),end=r.end(),door=r.door(),bed=r.bedU();
        var inward=m.direction(side,0);
        var hall=inward.getOpposite();
        for(int v=r.start()+1;v<=end;v++)panel(side*3,h,v,v==end||Math.abs(v-door)==1);
        for(int u=4;u<w;u++)panel(side*u,h,end,u==w-1);
        door(side*3,h,door,inward,SPRUCE_DOOR);
        sign(side*2,h+1,door-1,hall,"Room "+number,"6 nickel");
        boolean suite=h>InnLayout.floor(lot)+1;
        bed(bed,h,r.bedV(),suite?BED.red():side<0?BED.blue():BED.green(),front);
        lampTable(bed-side,h,r.bedV()-1,back);
        decor(side*4,h,end-1,"luggage_chest",front);
        decor(bed,h,end-1,"washstand",front);
        light(side*4,h+2,door);
        // A clear line runs from the door to the window, even in the narrow A1 rooms.
        for(int u=4;u<w;u++)m.set(side*u,h,door,u==4||u==w-1?CARPET.yellow():CARPET.blue());
        if(w>7){
            m.set(side*4,h,r.start()+1,BOOKSHELF);
            m.set(side*4,h+1,r.start()+1,POTTED_FERN);
            decor(side*(w-1),h,end-2,"armchair",hall);
            lampTable(side*(w-2),h,end-2,front);
            light(side*(w-2),h+2,r.start()+2);
        }
        if(w==11){
            decor(side*6,h,end-1,"armchair",front);
            lampTable(side*7,h,end-1,front);
            if(suite){
                for(int v=r.start()+1;v<=r.start()+3;v++)decor(side*6,h,v,"room_divider",inward);
                m.set(side*5,h,r.start()+1,BOOKSHELF);
                decor(side*4,h,r.start()+2,"armchair",back);
                decor(side*8,h,end-1,"armchair",front);
                decor(side*(w-1),h,r.start()+1,"tree_planter",back);
            }
        }
    }

    private void hall(int h){
        for(int v=1;v<d-3;v++)decor(0,h,v,"blue_runner",front);
        for(int v=2;v<=d-4;v+=5)decor(0,h+2,v,"iron_chandelier",front);
        for(int side:new int[]{-1,1}){
            var in=m.direction(-side,0);
            lampTable(side*2,h,1,in);
            // Recess the last corner to let staff turn past the stair guard.
            // Both walls of the adjoining room still meet diagonally.
            m.set(side*3,h,d-4,AIR);
            m.set(side*3,h+1,d-4,AIR);
            // Keep the linen rooms clear of the stair landing.
            for(int v=d-3;v<d;v++)panel(side*4,h,v,v==d-1);
            door(side*4,h,d-3,in.getOpposite(),SPRUCE_DOOR);
            if(h==InnLayout.floor(lot)+1){
                // Public linen and luggage alcoves where the employees used to sleep.
                for(int u=5;u<w;u++)decor(side*u,h,d-1,u==5?"luggage_chest":"cloth_shelf",front);
                lampTable(side*(w-1),h,d-2,in);
            }else{
                for(int u=5;u<w-1;u++)decor(side*u,h,d-1,u%2==0?"cloth_shelf":"back_bar_cabinet",front);
                decor(side*(w-1),h,d-2,"washstand",in);
            }
            light(side*(w-2),h+2,d-3);
            light(side*3,h+2,d-2);
        }
    }

    private void stairs(int h){
        // The first two treads of the longer lower flight fit below the
        // landing. Keep its floor intact under the linen room doorway.
        int rise=h==1?InnLayout.floor(lot):4;
        for(int u=-1;u<=rise-2;u++){
            int step=rise-1-u;
            for(int v=d-2;v<d;v++){
                if(h==1)for(int j=1;j<step;j++)m.set(u,j,v,SPRUCE_PLANKS);
                for(int j=step+1;j<=(u>2?rise-1:rise);j++)m.set(u,h+j-1,v,AIR);
                m.set(u,h+step-1,v,OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,left));
            }
            if(u<=2)m.set(u,h+rise,d-3,SPRUCE_FENCE.defaultBlockState()
                .setValue(EAST,u<2).setValue(WEST,u>-1));
        }
        if(h!=1||w<11){
            for(int v=d-2;v<d;v++)m.set(3,h+rise,v,SPRUCE_FENCE.defaultBlockState()
                .setValue(NORTH,v==d-1).setValue(SOUTH,true));
        }
    }
}
