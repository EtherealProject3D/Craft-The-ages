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

    /** Only advertise fixed destinations for the verified 0.0.39 data packs. */
    static String tour(net.minecraft.server.MinecraftServer server){
        if(server.overworld().getSeed()!=777777L)return "";
        var key=Identifier.parse("reterraforged:reterraforged/worldgen/preset/preset.json");
        var resource=server.getResourceManager().getResource(key);
        if(resource.isEmpty())return "";
        try(var in=resource.get().open()){
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            byte[] data=in.readNBytes(65537);
            if(data.length>65536)return "";
            return switch(java.util.HexFormat.of().formatHex(digest.digest(data))){
                case "964370f94cd3f070a44466632953cd7f74a04eceee96a0568209b4f7ad51fd34" -> "Default";
                case "2359c32a3038cead93b35b6d066494b1c11b90d1204b60c9ddc0a24f158023b0" -> "Medieval Realms";
                default -> "";
            };
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException e){return "";}
    }

    private TerrainProfile(){}
}
