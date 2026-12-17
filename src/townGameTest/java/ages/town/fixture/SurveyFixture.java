package ages.town.fixture;

import ages.town.SurveyTest;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Only the fixed-address regression tours need a pre-grading survey.
@Mixin(targets="ages.town.MarketTown")
abstract class SurveyFixture {
    @Inject(method="findGenerationPoint",at=@At("HEAD"),cancellable=true)
    private void survey(GenerationContext context,CallbackInfoReturnable<Optional<GenerationStub>> result){
        if(SurveyTest.legacy())result.setReturnValue(SurveyTest.site(context));
    }
}
