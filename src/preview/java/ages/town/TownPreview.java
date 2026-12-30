package ages.town;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class TownPreview implements ModInitializer {
    static final Identifier ID=Identifier.fromNamespaceAndPath("crafttheages","market_town");
    static final StructureType<MarketTown> TYPE=()->MarketTown.CODEC;
    static final StructurePieceType PIECE=TownPiece::new;

    static final Identifier RESIDENT_ID=Identifier.fromNamespaceAndPath("crafttheages","resident");
    static final EntityType<Resident> RESIDENT=EntityType.Builder.of(Resident::new,MobCategory.MISC)
        .sized(0.6f,1.8f).eyeHeight(1.62f).clientTrackingRange(10).noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,RESIDENT_ID));

    static final Identifier VISITOR_ID=Identifier.parse("crafttheages:visitor");
    static final EntityType<Visitor> VISITOR=EntityType.Builder.of(Visitor::new,MobCategory.MISC)
        .sized(0.6f,1.8f).eyeHeight(1.62f).clientTrackingRange(10).noSave().noSummon().noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,VISITOR_ID));

    static final Identifier AGENT_ID=Identifier.parse("crafttheages:agent");
    static final EntityType<Agent> AGENT=EntityType.Builder.of(Agent::new,MobCategory.MISC)
        .sized(0.6f,1.8f).eyeHeight(1.62f).clientTrackingRange(10).noSave().noSummon().noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,AGENT_ID));

    static final Identifier SEAT_ID=Identifier.fromNamespaceAndPath("crafttheages","seat");
    static final EntityType<BenchSeat> SEAT=EntityType.Builder.of(BenchSeat::new,MobCategory.MISC)
        .sized(0.1f,0.1f).clientTrackingRange(10).noSummon().noLootTable()
        .build(ResourceKey.create(Registries.ENTITY_TYPE,SEAT_ID));

    static final net.minecraft.world.inventory.MenuType<net.minecraft.world.inventory.ChestMenu> MARKET=
        new net.minecraft.world.inventory.MenuType<>(TradeMenu::client,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);

    @Override public void onInitialize(){
        Registry.register(BuiltInRegistries.MENU,Identifier.parse("crafttheages:market"),MARKET);
        ages.forest.Forest.register();
        ages.CommerceAccess.register();
        Wildlife.register();
        Bandit.register();
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE,OutlawCamp.ID,OutlawCamp.TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE,OutlawCamp.ID,OutlawCamp.PIECE);
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE,Wayside.ID,Wayside.TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE,Wayside.ID,Wayside.PIECE);
        Law.register();
        Dining.register();
        Commerce.register();
        ages.update.VersionCheck.register();
        ages.Woodcraft.register();
        Design.register();
        DesignClock.register();
        BuilderSlots.register();
        Taverns.register();
        PatronGames.register();
        Council.register();
        Roads.register();
        Peddler.register();
        MillRotor.register();
        Households.register();
        ages.FarmGoods.register();
        ages.MusicDiscs.register();
        ages.Decor.register();
        ages.LuggageChest.register();
        GuestLedger.register();
        Signboard.register();
        Farm.register();
        Frontier.register();
        Haul.register();
        Registry.register(BuiltInRegistries.ENTITY_TYPE,VISITOR_ID,VISITOR);
        FabricDefaultAttributeRegistry.register(VISITOR,Mob.createMobAttributes()
            .add(Attributes.MOVEMENT_SPEED,0.26).add(Attributes.FOLLOW_RANGE,64).add(Attributes.MAX_HEALTH,20));
        Visitor.register();
        Registry.register(BuiltInRegistries.ENTITY_TYPE,AGENT_ID,AGENT);
        FabricDefaultAttributeRegistry.register(AGENT,Mob.createMobAttributes()
            .add(Attributes.MOVEMENT_SPEED,0.30).add(Attributes.FOLLOW_RANGE,64).add(Attributes.MAX_HEALTH,20));
        Registry.register(BuiltInRegistries.ENTITY_TYPE,SEAT_ID,SEAT);
        Registry.register(BuiltInRegistries.ENTITY_TYPE,RESIDENT_ID,RESIDENT);
        FabricDefaultAttributeRegistry.register(RESIDENT,Mob.createMobAttributes()
            .add(Attributes.MOVEMENT_SPEED,0.29).add(Attributes.FOLLOW_RANGE,64).add(Attributes.MAX_HEALTH,20));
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
