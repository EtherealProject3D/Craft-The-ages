package ages.town;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;

final class TownPiece extends StructurePiece {
    final Plan plan;
    private Town town;
    Town town(){
        if(town==null)town=new Town(plan,boundingBox.minX()+plan.radius,boundingBox.minZ()+plan.radius);
        return town;
    }
    private java.util.List<Seat> seats;

    // Resolve from the saved survey so existing towns need no block or resident migration.
    java.util.List<Seat> seats(){
        if(seats==null)seats=Seat.layout(plan,boundingBox.minX()+plan.radius,boundingBox.minZ()+plan.radius);
        return seats;
    }

    TownPiece(BlockPos p,Plan plan){
        this(p,plan,-64,319);
    }
    TownPiece(BlockPos p,Plan plan,int minY,int maxY){
        super(TownPreview.PIECE,0,new BoundingBox(p.getX()-plan.radius,minY,p.getZ()-plan.radius,p.getX()+plan.radius,maxY,p.getZ()+plan.radius));
        this.plan=plan;
    }
    TownPiece(StructurePieceSerializationContext context,CompoundTag tag){
        super(TownPreview.PIECE,tag);
        plan=new Plan(tag.getIntArray("Survey").orElseThrow(),tag.getLongOr("TownSeed",0),tag.getIntOr("Sea",63),tag.getIntOr("Layout",2),
            District.Size.valueOf(tag.getStringOr("Settlement","LEGACY")));
    }
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){
        tag.putIntArray("Survey",plan.heights);
        tag.putLong("TownSeed",plan.seed);
        tag.putInt("Sea",plan.sea);
        tag.putInt("Layout",plan.layout);
        tag.putString("Settlement",plan.size.name());
    }
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
            RandomSource random,BoundingBox clip,ChunkPos chunk,BlockPos anchor){
        new Mason(level,clip,boundingBox.minX()+plan.radius,boundingBox.minZ()+plan.radius).build(plan);
    }
}
