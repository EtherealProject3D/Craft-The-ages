package ages.town;

import java.util.*;
import net.minecraft.core.BlockPos;
import static ages.town.Resident.Trade.*;

// Keep spatial contracts shared by the masons, access checks and jail assignments.
final class Architecture {
    private Architecture(){}

    static boolean residence(Resident.Trade job){
        return switch(job){
            case SMITH,GROCER,WEAVER,FLORIST,BAKER,BUTCHER,GUARD,BARRACKS,
                 STORE,CARPENTER,TAILOR,APOTHECARY,JEWELER,BOOKSHOP,WAREHOUSE,
                 BREWERY,BOUNTY,TREASURY,TAVERN -> true;
            default -> false;
        };
    }

    static int innStair(Plan p,Plan.Lot lot){
        return p.layout>=16&&lot.depth()==9?9:lot.depth()-1;
    }
    static int roomWall(Plan p,Plan.Lot lot){return p.layout>=16&&lot.span()>=5?2:1;}
    static int stairSide(Plan.Lot lot){return lot.wing()>0?-1:1;}

    static boolean annex(Resident.Trade job){
        return switch(job){
            case CLERK,SEXTON,MILLER,FARMER,HERDER,GROOM,TANNERY,COOP,GRANARY,FISHERY,
                 WATERMILL,SAWMILL,COURT,LIBRARY,FARMSTEAD -> true;
            default -> false;
        };
    }

    // Each townhouse has one spare loft. Allocate it once, independent of
    // chunk generation order. Keep long-distance workers in their own wing.
    static Map<Plan.Lot,Plan.Lot> lodging(Plan p){
        var jobs=new ArrayList<Plan.Lot>();
        var hosts=new ArrayList<Plan.Lot>();
        for(int i=0;i<Math.min(Plan.BUILDINGS,p.lots.size());i++)
            if(annex(Resident.Trade.values()[i]))jobs.add(p.lots.get(i));
        for(var site:p.district.sites)switch(site.use()){
            case MANOR,TOWNHOUSE -> hosts.add(site.lot());
            case PLOT,CEMETERY -> {}
            default -> {
                if(annex(Resident.Trade.valueOf(site.use().name())))jobs.add(site.lot());
            }
        }
        var map=new HashMap<Plan.Lot,Plan.Lot>();
        for(var host:hosts){
            int best=42*42;
            Plan.Lot nearest=null;
            for(var work:jobs)if(!map.containsKey(work)){
                int dx=work.x()-host.x(),dz=work.z()-host.z();
                int distance=dx*dx+dz*dz;
                if(distance<best){best=distance;nearest=work;}
            }
            if(nearest!=null)map.put(nearest,host);
        }
        return map;
    }

    // One free bay beside the entrance is the watch desk. In small markets
    // there is space for a second row of armour stands opposite the cells.
    static int cells(Plan p,Plan.Lot l){
        int bays=l.depth()/3;
        return p.size.ordinal()>=District.Size.BOROUGH.ordinal()?2*bays-1:bays;
    }
    static int cellSide(Plan.Lot l,int index){return index<l.depth()/3?1:-1;}
    static int cellFront(Plan.Lot l,int index){
        return 1+3*(cellSide(l,index)>0?index:index-l.depth()/3+1);
    }
    static BlockPos cell(Town t,int index){
        if(index<0)return null;
        if(t.plan.lots.size()>GUARD.ordinal()){
            var l=t.plan.lots.get(GUARD.ordinal());
            if(index<cells(t.plan,l))return cell(t,l,index);
            index-=cells(t.plan,l);
        }
        for(var site:t.plan.district.sites)if(site.use()==District.Use.BARRACKS){
            var l=site.lot();
            if(index<cells(t.plan,l))return cell(t,l,index);
            index-=cells(t.plan,l);
        }
        return null;
    }
    private static BlockPos cell(Town t,Plan.Lot l,int index){
        return t.at(l,cellSide(l,index)*(l.span()-1),1,cellFront(l,index));
    }
}
