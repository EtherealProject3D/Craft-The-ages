package ages.town;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class TownPreview implements ModInitializer {
    static final Identifier ID=Identifier.fromNamespaceAndPath("crafttheages","market_town");
    static final StructureType<MarketTown> TYPE=()->MarketTown.CODEC;
    static final StructurePieceType PIECE=TownPiece::new;

    @Override public void onInitialize(){
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE,ID,TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE,ID,PIECE);
        ServerChunkEvents.CHUNK_LOAD.register((level,chunk,newlyGenerated)->{
            if(newlyGenerated&&chunk.getAllReferences().keySet().stream().anyMatch(MarketTown.class::isInstance))
                Mason.clearLateFoliage(chunk,level.getSeaLevel());
        });
        BiomeModifications.create(ID).add(ModificationPhase.REMOVALS,BiomeSelectors.all(),context->{
            // These landmarks are placed features, outside the structure registry.
            for(String name:new String[]{"monster_room","monster_room_deep","desert_well","fossil_lower","fossil_upper",
                    "end_spike","end_gateway_return","end_platform"})
                context.getGenerationSettings().removeFeature(ResourceKey.create(Registries.PLACED_FEATURE,Identifier.withDefaultNamespace(name)));
        });
    }
}
