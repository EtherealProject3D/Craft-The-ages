package ages;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/** A world can keep its ordinary generator even with ReTerraForged installed. */
public final class TerrainProfile {
    private static final ResourceKey<Registry<Object>> PRESETS =
        ResourceKey.createRegistryKey(Identifier.parse("reterraforged:worldgen/preset"));
    private static final Identifier ACTIVE = Identifier.parse("reterraforged:preset");

    public static boolean active(RegistryAccess registries){
        return registries.lookup(PRESETS).map(registry->registry.containsKey(ACTIVE)).orElse(false);
    }

    private TerrainProfile(){}
}
