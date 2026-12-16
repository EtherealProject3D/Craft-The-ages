package ages.town;

import java.util.Optional;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;

final class OutlawCamp extends Structure {
    static final Identifier ID=Identifier.parse("crafttheages:outlaw_camp");
    static final MapCodec<OutlawCamp> CODEC=simpleCodec(OutlawCamp::new);
    static final StructureType<OutlawCamp> TYPE=()->CODEC;
    static final StructurePieceType PIECE=Shelter::new;
    OutlawCamp(StructureSettings settings){super(settings);}
    @Override public StructureType<?> type(){return TYPE;}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var gen=c.chunkGenerator();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        var origin=MarketTown.origin(c);
        long dx=(long)x-origin.getMiddleBlockX(),dz=(long)z-origin.getMiddleBlockZ();
        if(dx*dx+dz*dz<640L*640||!c.couldValidBiomeExistOnTopOfChunkCenter())return Optional.empty();
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(int u=-5;u<=5;u+=5)for(int v=-5;v<=5;v+=5){
            int h=gen.getBaseHeight(x+u,z+v,Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
            if(h<=gen.getSeaLevel())return Optional.empty();
            low=Math.min(low,h);
            high=Math.max(high,h);
            if(high-low>2)return Optional.empty();
        }
        var center=new BlockPos(x,(high+low)/2,z);
        return Optional.of(new GenerationStub(center,b->b.addPiece(new Shelter(center))));
    }

    static final class Shelter extends StructurePiece {
        Shelter(BlockPos p){
            super(PIECE,0,new BoundingBox(p.getX()-5,p.getY()-3,p.getZ()-5,p.getX()+5,p.getY()+6,p.getZ()+5));
        }
        Shelter(StructurePieceSerializationContext context,CompoundTag tag){super(PIECE,tag);}
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){}
        @Override public void postProcess(WorldGenLevel w,StructureManager structures,ChunkGenerator gen,
                RandomSource rng,BoundingBox clip,ChunkPos chunk,BlockPos anchor){
            // Entire shelter and both occupants belong to just one chunk.
            BlockPos c=new BlockPos(boundingBox.minX()+5,boundingBox.minY()+3,boundingBox.minZ()+5);
            if(!clip.isInside(c))return;
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                if(x*x+z*z>29&&!(z<0&&Math.abs(x)<=4))continue;
                var p=c.offset(x,0,z);
                for(int y=-3;y<-1;y++)if(!w.getBlockState(p.above(y)).isSolidRender())
                    w.setBlock(p.above(y),DIRT.defaultBlockState(),2);
                Block soil=rng.nextInt(3)==0?COARSE_DIRT:x*x+z*z>20?GRASS_BLOCK:DIRT;
                w.setBlock(p.below(),soil.defaultBlockState(),2);
                for(int y=0;y<=6;y++)w.setBlock(p.above(y),AIR.defaultBlockState(),2);
            }
            // Canvas stretched over a ridge pole with two bedrolls and supplies.
            Block canvas=rng.nextBoolean()?WOOL.brown():WOOL.lightGray();
            for(int x=-4;x<=4;x++)for(int z=-5;z<=0;z++){
                int h=5-Math.abs(x);
                w.setBlock(c.offset(x,h,z),(x==0?SPRUCE_WOOD:z==0||z==-5?WOOL.gray():canvas).defaultBlockState(),2);
                if(z==-4||z==-1)for(int y=0;y<h;y++)if(x==0||z==-4)
                    w.setBlock(c.offset(x,y,z),(x==0?SPRUCE_LOG:SPRUCE_PLANKS).defaultBlockState(),2);
            }
            for(int side:new int[]{-1,1}){
                for(int z=-3;z<=-1;z++)w.setBlock(c.offset(side*2,0,z),
                    (z==-3?CARPET.lightGray():CARPET.red()).defaultBlockState(),2);
                w.setBlock(c.offset(side*3,0,2),SPRUCE_SLAB.defaultBlockState(),2);
                w.setBlock(c.offset(side*3,0,3),SPRUCE_SLAB.defaultBlockState(),2);
            }
            w.setBlock(c.offset(3,0,-3),BARREL.defaultBlockState(),2);
            w.setBlock(c.offset(-3,0,-3),HAY_BLOCK.defaultBlockState(),2);
            w.setBlock(c.offset(0,0,2),CAMPFIRE.defaultBlockState().setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT,true),2);
            if(!Bandit.enabled(w.getLevel()))return;
            for(int side:new int[]{-1,1}){
                var npc=Bandit.TYPE.create(w.getLevel(),EntitySpawnReason.STRUCTURE);
                if(npc==null)continue;
                npc.guard(c,side==1);
                npc.snapTo(c.offset(2*side,0,1),side*40,0);
                w.addFreshEntity(npc);
            }
        }
    }
}
