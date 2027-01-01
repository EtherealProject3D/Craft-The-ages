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
        for(int h=5;h<=(w==11?9:5);h+=4){
            hall(h);
            stairs(h-4);
        }
        for(int side:new int[]{-1,1}){
            int u=side*(w-2),row=side<0?3:4;
            var post=m.at(w-3,row);
            // Stagger the home positions so the two shifts receive distinct resident names.
            int home=side<0?u:u+1;
            m.inhabit(m.plan,INNKEEPER,post,m.at(home,d-3).above(4),m.at(u,d-2).above(4),
                post,m.at(w-4,row),m.at(0,-2),null);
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
        light(w-3,3,4);
        for(int v=3;v<d-4;v+=5)decor(0,3,v,"iron_chandelier",front);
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
            light(w-2,3,row);
        }else{
            decor(6,1,7,"armchair",left);
            lampTable(6,1,8,left);
            decor(6,1,9,"armchair",left);
        }
        // A brass direction plaque at the foot of the stairs.
        decor(w-1,1,d-2,"tree_planter",left);
        sign(w-1,2,d-3,left,"Guest rooms","Upstairs");
        light(3,3,d-3);
    }

    private void diningRoom(){
        int mid=d/2;
        for(int v=mid-1;v<=mid+1;v++){
            decor(1-w,1,v,"fieldstone",right);
            decor(1-w,2,v,"fieldstone",right);
            beam(1-w,3,v,back);
            m.set(2-w,0,v,STONE_BRICKS);
        }
        decor(1-w,1,mid,"hearth",right);
        m.set(1-w,2,mid,AIR);
        for(var seat:InnLayout.seats(lot)){
            var view=m.direction(seat.du(),seat.dv());
            m.set(seat.u(),1,seat.v(),m.chair("spruce_chair",view));
            if(seat.du()>0){
                int u=seat.u()+1;
                m.set(u,1,seat.v(),Mason.palette("mcwfurnitures:spruce_table",CRAFTING_TABLE,front));
                if(seat.v()%2==0)light(u,3,seat.v());
            }
        }
        if(w>7){
            decor(1-w,1,1,"tree_planter",back);
            decor(1-w,1,mid+2,"firewood_stack",right);
            decor(-w+2,3,mid-4,"iron_chandelier",front);
            lampTable(-w+2,1,d-6,front);
        }
    }

    private void kitchen(){
        int wall=d-5;
        for(int u=1-w;u<=-1;u++){
            if(u==-3||u==-2){beam(u,3,wall,right);continue;}
            panel(u,1,wall,u==-4||u==-1);
        }
        sign(-4,2,wall-1,front,"Kitchen","06:00 - 22:00");
        for(int u=1-w;u<-1;u++){
            for(int v=wall+1;v<d;v++)m.set(u,0,v,STONE_BRICKS);
            decor(u,1,d-1,u==-3?"bar_basin":"back_bar_cabinet",front);
        }
        decor(-2,2,d-1,"bread_rack",front);
        decor(-4,2,d-1,"serving_tray",front);
        if(w>7){
            decor(-5,2,d-1,"water_cistern",front);
            m.set(-6,2,d-1,POTTED_FERN);
            m.set(-6,1,wall+2,CRAFTING_TABLE);
            decor(-5,1,wall+2,"back_bar_cabinet",back);
        }
        m.set(1-w,1,wall+1,BARREL);
        m.set(1-w,1,wall+2,SMOKER.defaultBlockState().setValue(HORIZONTAL_FACING,right));
        m.set(1-w,1,wall+3,FURNACE.defaultBlockState().setValue(HORIZONTAL_FACING,right));
        light(-3,3,d-3);
        if(w>7)light(3-w,3,d-2);
    }

    private void bar(){
        String[] taps={"wine_cask","cider_cask","mead_cask","water_cistern","grape_juice_dispenser"};
        for(int v=9;v<=15;v++){
            decor(7,1,v,v<=10?"goblet_counter":v<=13?"bar_counter":"glass_counter",left);
            if(v%2==1)decor(6,1,v,"bar_stool",right);
            decor(10,1,v,v==14?"bar_basin":"back_bar_cabinet",left);
            if(v<14)decor(10,2,v,taps[v-9],left);
        }
        decor(10,2,15,"serving_tray",left);
        for(int v:new int[]{9,12,15})light(8,3,v);
        for(int v=10;v<=14;v++)m.set(4,1,v,CARPET.blue());
        var post=m.at(8,11);
        m.inhabit(m.plan,TAVERN,post,m.at(6,d-3).above(4),m.at(6,d-2).above(4),
            post,m.at(7,11),m.at(8,14),null);
    }

    private void guestRoom(InnLayout.Room r,int number){
        int side=r.side(),h=r.h(),end=r.end(),door=r.door(),bed=r.bedU();
        var inward=m.direction(side,0);
        var hall=inward.getOpposite();
        for(int v=r.start()+1;v<=end;v++)panel(side*3,h,v,v==end||Math.abs(v-door)==1);
        for(int u=4;u<w;u++)panel(side*u,h,end,u==w-1);
        door(side*3,h,door,inward,SPRUCE_DOOR);
        sign(side*2,h+1,door-1,hall,"Room "+number,"6 nickel");
        boolean suite=h==9;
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
            // Service rooms behind the public wing are separate from rentable beds.
            for(int v=d-3;v<d;v++)panel(side*4,h,v,v==d-1);
            door(side*4,h,d-3,in.getOpposite(),SPRUCE_DOOR);
            if(h==5){
                bed(side*(w-2),h,d-2,BED.brown(),back);
                if(w==11&&side==1)bed(6,h,d-2,BED.brown(),back);
            }else{
                for(int u=5;u<w-1;u++)decor(side*u,h,d-1,u%2==0?"cloth_shelf":"back_bar_cabinet",front);
                decor(side*(w-1),h,d-2,"washstand",in);
            }
            light(side*(w-2),h+2,d-3);
            light(side*3,h+2,d-2);
        }
    }

    private void stairs(int h){
        // Ascend from east to west. The grand inn repeats the flight directly above.
        for(int u=-1;u<=2;u++){
            int step=3-u;
            for(int v=d-2;v<d;v++){
                if(h==1)for(int j=1;j<step;j++)m.set(u,j,v,SPRUCE_PLANKS);
                for(int j=step+1;j<=4;j++)m.set(u,h+j-1,v,AIR);
                m.set(u,h+step-1,v,OAK_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING,left));
            }
            m.set(u,h+4,d-3,SPRUCE_FENCE.defaultBlockState()
                .setValue(EAST,u<2).setValue(WEST,u>-1));
        }
        if(h==5||w<11){
            for(int v=d-2;v<d;v++)m.set(3,h+4,v,SPRUCE_FENCE.defaultBlockState()
                .setValue(NORTH,v==d-1).setValue(SOUTH,true));
        }
    }
}
