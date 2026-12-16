package ages.town;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.Blocks.*;

// Only build on a surveyed foundation. A changed site keeps the project's
// economic benefit without replacing blocks or trapping a resident.
final class Works {
    static final List<String> NAMES=List.of("granary","foundry","guildhall","wharf");
    static void advance(ServerLevel w,Town t){
        var b=Ledger.read(w,t);
        var sites=t.plan.district.projects;
        for(int i=0;i<sites.size();i++){
            var name=NAMES.get(i);
            if(!b.counts().containsKey("built."+name)||b.counts().containsKey("raised."+name))continue;
            var l=sites.get(i);
            if(!vacant(w,t,l))continue;
            var n=b.copy(b.day());
            n.counts().put("raised."+name,1);
            n.save(w,t);
            build(w,t,l,i);
            return;
        }
    }
    static boolean vacant(ServerLevel w,Town t,Plan.Lot l){
        for(int u=-2;u<=2;u++)for(int v=0;v<=4;v++){
            var pos=t.at(l,u,0,v);
            if(!w.hasChunkAt(pos)||!w.getBlockState(pos).is(Math.abs(u)==2||v==0||v==4?STONE_BRICKS:PACKED_MUD))return false;
            for(int h=1;h<=5;h++)if(!w.getBlockState(pos.above(h)).isAir())return false;
        }
        var box=new AABB(t.at(l,0,3,2)).inflate(2);
        return w.getEntities((net.minecraft.world.entity.Entity)null,box).isEmpty();
    }
    static void build(ServerLevel w,Town t,Plan.Lot l,int i){
        Block roof=List.of(SPRUCE_PLANKS,DEEPSLATE_TILES,BRICKS,DARK_OAK_PLANKS).get(i);
        Block goods=List.of(HAY_BLOCK,SMOOTH_STONE,BOOKSHELF,BARREL).get(i);
        for(int u=-2;u<=2;u++)for(int v=0;v<=4;v++){
            boolean side=Math.abs(u)==2;
            if(side&&(v==0||v==4))for(int y=1;y<=3;y++)w.setBlock(t.at(l,u,y,v),OAK_LOG.defaultBlockState(),2);
            if(v==4&&!side)w.setBlock(t.at(l,u,1,v),goods.defaultBlockState(),2);
            if(side&&v>0&&v<4)w.setBlock(t.at(l,u,1,v),STONE_BRICKS.defaultBlockState(),2);
            if(u!=0&&v==3)w.setBlock(t.at(l,u,2,v),side?LANTERN.defaultBlockState():OAK_SLAB.defaultBlockState(),2);
            w.setBlock(t.at(l,u,side?3:4,v),roof.defaultBlockState(),2);
            if(u==0)w.setBlock(t.at(l,0,5,v),SPRUCE_SLAB.defaultBlockState(),2);
        }
    }
}
