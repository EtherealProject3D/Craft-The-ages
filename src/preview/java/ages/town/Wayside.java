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
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;

final class Wayside extends Structure {
    static final Identifier ID=Identifier.parse("crafttheages:wayside");
    static final MapCodec<Wayside> CODEC=simpleCodec(Wayside::new);
    static final StructureType<Wayside> TYPE=()->CODEC;
    static final StructurePieceType PIECE=Shelter::new;
    Wayside(StructureSettings settings){super(settings);}
    @Override public StructureType<?> type(){return TYPE;}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        var gen=c.chunkGenerator();
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        var origin=MarketTown.origin(c);
        long dx=(long)x-origin.getMiddleBlockX(),dz=(long)z-origin.getMiddleBlockZ();
        if(dx*dx+dz*dz<800L*800||!c.couldValidBiomeExistOnTopOfChunkCenter())return Optional.empty();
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
            super(PIECE,0,new BoundingBox(p.getX()-5,p.getY()-5,p.getZ()-5,p.getX()+5,p.getY()+6,p.getZ()+5));
        }
        Shelter(StructurePieceSerializationContext context,CompoundTag tag){super(PIECE,tag);}
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){}
        @Override public void postProcess(WorldGenLevel w,StructureManager structures,ChunkGenerator gen,
                RandomSource rng,BoundingBox clip,ChunkPos chunk,BlockPos anchor){
            var c=new BlockPos(boundingBox.minX()+5,boundingBox.minY()+5,boundingBox.minZ()+5);
            int kind=Math.floorMod(c.getX()/16*31+c.getZ()/16,7);
            boolean ruin=kind==4,farm=kind==3,mine=kind==5,camp=kind==6;
            int width=kind==0?4:3;
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
                if(x*x+z*z>43)continue;
                var p=c.offset(x,0,z);
                for(int y=-4;y<=-2;y++)if(!w.getBlockState(p.above(y)).isSolidRender())
                    set(w,p.above(y),DIRT);
                set(w,p.below(),Math.abs(x)<width&&z>=-3&&z<2&&!camp?SPRUCE_PLANKS:GRASS_BLOCK);
                for(int y=0;y<=6;y++)set(w,p.above(y),AIR);
            }
            if(camp){
                for(int x=-3;x<=3;x++)for(int z=-4;z<=0;z++)
                    set(w,c.offset(x,3-Math.abs(x),z),x==0?SPRUCE_WOOD:WOOL.green());
                for(int x:new int[]{-1,1})for(int z=-3;z<=-2;z++)set(w,c.offset(x,0,z),CARPET.brown());
            }else{
                for(int x=-width;x<=width;x++)for(int z=-4;z<=2;z++){
                    if(Math.abs(x)!=width&&z!=-4&&z!=2||x==0&&z==2)continue;
                    int height=ruin?rng.nextInt(4):4;
                    boolean post=Math.abs(x)==width&&(z==-4||z==2);
                    for(int y=0;y<height;y++){
                        var p=c.offset(x,y,z);
                        if(ruin)set(w,p,rng.nextBoolean()?MOSSY_COBBLESTONE:STONE_BRICKS);
                        else if(post||y==3)set(w,p,kind==2?BIRCH_LOG:DARK_OAK_LOG);
                        else if(y==1&&(z==-1||Math.abs(x)==2)){
                            var dir=Math.abs(x)==width?(x>0?Direction.EAST:Direction.WEST):(z==2?Direction.SOUTH:Direction.NORTH);
                            w.setBlock(p,Mason.palette("mcwwindows:spruce_window",GLASS,dir),2);
                        }else set(w,p,y==0?COBBLESTONE:kind==0?CALCITE:SPRUCE_PLANKS);
                    }
                }
                if(!ruin){
                    for(int x=-width-1;x<=width+1;x++)for(int z=-5;z<=3;z++){
                        int y=6-(Math.abs(x)+1)/2;
                        set(w,c.offset(x,y,z),x==0?DARK_OAK_WOOD:kind==1?BRICKS:DEEPSLATE_TILES);
                        for(int h=4;h<y&&(z==-4||z==2);h++)set(w,c.offset(x,h,z),SPRUCE_PLANKS);
                    }
                    set(w,c.offset(0,3,2),DARK_OAK_LOG);
                    for(int side:new int[]{-1,1}){
                        set(w,c.offset(side*2,0,0),SPRUCE_SLAB);
                        set(w,c.offset(side*2,0,-1),SPRUCE_SLAB);
                    }
                    set(w,c.offset(-2,0,-3),kind==1?SMOKER:kind==2?BOOKSHELF:CRAFTING_TABLE);
                    set(w,c.offset(2,0,-3),BARREL);
                    set(w,c.offset(2,1,-3),LANTERN);
                }
                if(kind==0)for(int x=-2;x<3;x++)set(w,c.offset(x,0,-2),OAK_SLAB);
                if(farm)for(int x=-4;x<=4;x++)if(x!=0)for(int z=3;z<=5;z++){
                    set(w,c.offset(x,-1,z),COARSE_DIRT);
                    if(rng.nextBoolean())set(w,c.offset(x,0,z),DEAD_BUSH);
                }
                if(mine)for(int n=0;n<4;n++){
                    var p=c.offset(0,-n,-n);
                    for(int h=0;h<=2;h++)set(w,p.above(h),AIR);
                    set(w,p.below(),STONE);
                    if(n>0)for(int side:new int[]{-1,1})set(w,p.offset(side,0,0),OAK_LOG);
                    if(n==3)set(w,p.north(),COPPER_ORE);
                }
            }
            if(kind==0||kind==1||camp)set(w,c.offset(2,0,4),CAMPFIRE);
            set(w,c.offset(-2,0,4),SPRUCE_LOG);
            set(w,c.offset(-2,1,4),LANTERN);
        }
        private void set(WorldGenLevel w,BlockPos p,Block block){w.setBlock(p,block.defaultBlockState(),2);}
    }
}
