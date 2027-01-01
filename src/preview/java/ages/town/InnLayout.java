package ages.town;

import java.util.*;

/** Coordinates measured inwards from the street door. The builder and live survey use the same order. */
final class InnLayout {
    private InnLayout(){}
    record Room(int side,int h,int start,int end,int door,int bedU,int bedV){}
    record Chair(int u,int v,int du,int dv){}

    static List<Room> rooms(Plan.Lot l){
        var rooms=new ArrayList<Room>();
        int length=(l.depth()-4)/(l.span()==7?1:2);
        for(int h=5;h<=(l.span()==11?9:5);h+=4){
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
        int[] rows=switch(l.span()){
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
