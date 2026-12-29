package ages.town;

import static net.minecraft.world.level.block.Blocks.*;

/** Covered rear dining bays for the standard and grand Garden Taverns. */
final class GardenPatio {
    private GardenPatio(){}

    static void build(Modern house){
        var m=house.m;
        int w=house.w,edge=house.d-1;
        boolean grand=w==6;

        // Keep a continuous roof over both end beams as the house rotates.
        var roof=Mason.palette("mcwroofs:oak_upper_lower_roof",OAK_STAIRS,house.front);
        for(int u=-w;u<=w;u++){
            m.set(u,5,edge-1,roof);
            if(Math.abs(u)<w)house.decor(u,4,edge,"green_awning",house.back);
        }
        for(int u:new int[]{-w,w}){
            house.beam(u,4,edge-1,house.back);
            house.beam(u,4,edge,house.back);
            if(grand){
                // Open the lower bay beneath the hanging lanterns.
                m.set(u,2,edge-2,AIR);
                m.set(u,2,edge,OAK_FENCE);
                m.set(u,3,edge,OAK_FENCE);
            }else house.decor(u,3,edge-1,"corbel",house.back);
        }

        if(grand){
            // The existing two side tables flank a new pair of diners.
            m.set(0,1,edge-2,AIR);
            pair(house,0,edge-1);
        }else{
            house.beam(1-w,4,edge-2,house.right);
            pair(house,-3,edge);
            pair(house,0,edge);
        }
        int counter=grand?9:edge;
        var face=grand?house.left:house.front;
        house.decor(2,1,counter,"bar_counter",face);
        house.decor(2,2,counter,"serving_tray",face);
    }

    private static void pair(Modern house,int u,int v){
        house.m.set(u,1,v,Mason.palette("mcwfurnitures:spruce_table",SPRUCE_PLANKS,house.front));
        house.decor(u-1,1,v,"street_bench",house.right);
        house.decor(u+1,1,v,"street_bench",house.left);
    }
}
