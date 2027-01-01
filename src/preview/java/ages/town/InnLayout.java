package ages.town;

import java.util.*;

/** Coordinates measured inwards from the street door. The builder and live survey use the same order. */
final class InnLayout {
    private InnLayout(){}
    record Room(int side,int h,int start,int end,int door,int bedU,int bedV){}
    record Chair(int u,int v,int du,int dv){}

    // The original and first restaurant surveys both had depth == 2 * span.
    static boolean tall(Plan.Lot l){return l.depth()==2*l.span()+4;}
    static int floor(Plan.Lot l){return tall(l)?6:4;}
    static int hearth(Plan.Lot l){return l.span()==11?7:5;}

    static List<Room> rooms(Plan.Lot l){
        var rooms=new ArrayList<Room>();
        int length=(l.depth()-4)/(l.span()==7?1:2);
        int first=floor(l)+1;
        for(int h=first;h<=first+(l.span()==11?4:0);h+=4){
            for(int start=0;start<l.depth()-4;start+=length){
                for(int side:new int[]{-1,1})
                    rooms.add(new Room(side,h,start,start+length,start+length/2,
                        side*(l.span()-2),start+2));
            }
        }
        return List.copyOf(rooms);
    }

    static List<Chair> seats(Plan.Lot l){
        int[] columns=switch(l.span()){
            case 7 -> new int[]{-3};
            case 9 -> new int[]{-6,-2};
            default -> new int[]{-7,-3};
        };
        int[] rows=tall(l)?switch(l.span()){
            case 7 -> new int[]{2,5,8};
            case 9 -> new int[]{3,6,9};
            default -> new int[]{2,4,7,10,13};
        }:switch(l.span()){
            case 7 -> new int[]{2,4,6};
            case 9 -> new int[]{3,5,7};
            default -> new int[]{2,4,7,9,12};
        };
        var seats=new ArrayList<Chair>();
        for(int u:columns)for(int v:rows)for(int side:new int[]{-1,1})
            seats.add(new Chair(u+side,v,-side,0));
        return List.copyOf(seats);
    }
}
