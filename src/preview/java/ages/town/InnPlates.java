package ages.town;

import ages.KitchenBlocks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Each place on a ticket names its shelf. The cook takes the actual plate
 * on arrival. Two cooks can share a cabinet without promising its last plate twice. */
final class InnPlates {
    private InnPlates(){}
    record Source(BlockPos shelf,BlockPos stand){}

    private static int free(ServerLevel w,BlockPos pos){
        int stock=KitchenBlocks.plates(w.getBlockState(pos));
        return stock>0?stock-InnCooking.reserved(w,pos):0;
    }

    static List<Source> plan(ServerLevel w,BarLayout layout,BlockPos pass,int count){
        var sources=new ArrayList<Source>(count);
        BlockPos pos=pass;
        while(sources.size()<count){
            if(pos==null)return null;
            var shelf=new Source(pos,layout.plateStand(pos));
            if(shelf.stand==null)return null;
            int n=Math.min(count-sources.size(),free(w,pos));
            for(int i=0;i<n;i++)sources.add(shelf);
            if(sources.size()==count)break;
            pos=layout.nearest((p,s)->p.getY()==pass.getY()&&KitchenBlocks.plates(s)>0
                &&!p.equals(pass)&&sources.stream().noneMatch(a->a.shelf.equals(p))
                &&free(w,p)>0&&layout.plateStand(p)!=null,pass);
        }
        return List.copyOf(sources);
    }

    static BlockPos putAway(BarLayout layout,BlockPos from){
        return layout.nearest((p,s)->KitchenBlocks.plates(s)>=0&&KitchenBlocks.plates(s)<6
            &&layout.plateStand(p)!=null,from);
    }
}
