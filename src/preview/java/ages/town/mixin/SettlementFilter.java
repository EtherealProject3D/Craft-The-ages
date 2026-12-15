package ages.town.mixin;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ChunkGeneratorStructureState.class)
abstract class SettlementFilter {
    // Filter the generation and locate indexes together, without deleting registry
    // entries needed for advancements, loot, tags and decoding saved structures.
    @ModifyVariable(method="<init>",at=@At("HEAD"),argsOnly=true)
    private static List<Holder<StructureSet>> excludeVanilla(List<Holder<StructureSet>> sets){
        return sets.stream().filter(set->set.value().structures().stream().noneMatch(entry->
            entry.structure().unwrapKey().map(key->key.identifier().getNamespace().equals("minecraft"))
                .orElse(false))).toList();
    }
}
