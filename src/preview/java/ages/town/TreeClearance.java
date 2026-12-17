package ages.town;

import ages.forest.TreeForm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.WorldGenLevel;

/** The town survey is available even before the neighbouring roof chunk is built. */
public final class TreeClearance {
    public static boolean fits(WorldGenLevel world,BlockPos root,TreeForm tree){
        if(world instanceof WorldGenRegion region){
            var chunk=region.getCenter();
            var manager=region.getLevel().structureManager().forWorldGenRegion(region);
            for(var start:manager.startsForStructure(chunk.x(),chunk.z(),s->s instanceof MarketTown)){
                for(var piece:start.getPieces())if(piece instanceof TownPiece town){
                    var bounds=town.getBoundingBox();
                    int x=root.getX()-bounds.minX()-town.plan.radius;
                    int z=root.getZ()-bounds.minZ()-town.plan.radius;
                    if(!outside(town.plan,x,z,tree))return false;
                }
            }
        }else if(world instanceof ServerLevel server){
            var town=Town.find(server,root);
            if(town!=null){
                for(var plot:town.plots)if(plot.column(root)){
                    for(var p:tree.parts.keySet())if(!plot.column(root.offset(p.x(),0,p.z())))return false;
                    return true;
                }
                return outside(town.plan,root.getX()-town.x,root.getZ()-town.z,tree);
            }
        }
        return true;
    }
    static boolean outside(Plan plan,int x,int z,TreeForm tree){
        for(var p:tree.parts.keySet()){
            var col=new Plan.Point(x+p.x(),z+p.z());
            if(plan.clearance.contains(col)||plan.paving.containsKey(col))return false;
        }
        return true;
    }
    private TreeClearance(){}
}
