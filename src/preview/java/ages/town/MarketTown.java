package ages.town;

import java.util.*;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;

final class MarketTown extends Structure {
    private static final Map<net.minecraft.world.level.levelgen.RandomState,ChunkPos> origins=
        Collections.synchronizedMap(new WeakHashMap<>());
    static final MapCodec<MarketTown> CODEC=simpleCodec(MarketTown::new);
    MarketTown(StructureSettings settings){super(settings);}
    @Override public StructureType<?> type(){return TownPreview.TYPE;}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var generator=c.chunkGenerator();
        ChunkPos origin=origins.computeIfAbsent(c.randomState(),generator::getOrigin);
        long dx=c.chunkPos().getMiddleBlockX()-(long)origin.getMiddleBlockX();
        long dz=c.chunkPos().getMiddleBlockZ()-(long)origin.getMiddleBlockZ();
        if(dx*dx+dz*dz<1600L*1600||!c.couldValidBiomeExistOnTopOfChunkCenter())return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(), z=c.chunkPos().getMiddleBlockZ();
        int sea=generator.getSeaLevel();
        int[] heights=new int[Plan.SIZE*Plan.SIZE];
        for(int j=0;j<Plan.SIZE;j++)for(int i=0;i<Plan.SIZE;i++){
            int y=generator.getBaseHeight(x+i*Plan.STEP-Plan.R,z+j*Plan.STEP-Plan.R,
                Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState())-1;
            heights[j*Plan.SIZE+i]=y;
        }
        var plan=new Plan(heights,c.random().nextLong(),sea);
        if(plan.lots.size()<6)return Optional.empty();
        var center=new BlockPos(x,plan.base,z);
        return Optional.of(new GenerationStub(center,b->b.addPiece(new TownPiece(center,plan))));
    }
}
