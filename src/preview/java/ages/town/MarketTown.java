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

    static ChunkPos origin(GenerationContext c){
        return origins.computeIfAbsent(c.randomState(),c.chunkGenerator()::getOrigin);
    }
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var generator=c.chunkGenerator();
        ChunkPos origin=origin(c);
        long dx=c.chunkPos().getMiddleBlockX()-(long)origin.getMiddleBlockX();
        long dz=c.chunkPos().getMiddleBlockZ()-(long)origin.getMiddleBlockZ();
        if(dx*dx+dz*dz<1600L*1600||!c.couldValidBiomeExistOnTopOfChunkCenter())return Optional.empty();
        int x=c.chunkPos().getMiddleBlockX(), z=c.chunkPos().getMiddleBlockZ();
        int sea=generator.getSeaLevel();
        long seed=c.random().nextLong();
        var size=District.Size.choose(dx*dx+dz*dz,seed);
        int stride=2*size.radius/Plan.STEP+1;
        int[] heights=new int[stride*stride];
        for(int j=0;j<stride;j++)for(int i=0;i<stride;i++){
            int y=generator.getBaseHeight(x+i*Plan.STEP-size.radius,z+j*Plan.STEP-size.radius,
                Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState())-1;
            heights[j*stride+i]=y;
        }
        var plan=new Plan(heights,seed,sea,12,size);
        if(plan.lots.size()<6||!plan.district.viable())return Optional.empty();
        var center=new BlockPos(x,plan.base,z);
        return Optional.of(new GenerationStub(center,b->b.addPiece(new TownPiece(center,plan))));
    }
}
