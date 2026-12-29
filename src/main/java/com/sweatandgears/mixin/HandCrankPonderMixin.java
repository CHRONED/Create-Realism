package com.sweatandgears.mixin;

import com.simibubi.create.infrastructure.ponder.scenes.KineticsScenes;
import com.sweatandgears.content.kinetics.HandCrankLimits;
import net.createmod.ponder.api.element.InputElementBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = KineticsScenes.class, remap = false)
public abstract class HandCrankPonderMixin {
    @ModifyArg(method = "handCrank", index = 1, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/ponder/CreateSceneBuilder$WorldInstructions;"
                    + "setKineticSpeed(Lnet/createmod/ponder/api/scene/Selection;F)V"))
    private static float sweatandgears$showCrankSpeed(float rpm) {
        return HandCrankLimits.limitSpeed(rpm);
    }

    @Redirect(method = "handCrank", at = @At(value = "INVOKE",
            target = "Lnet/createmod/ponder/api/element/InputElementBuilder;"
                    + "whileSneaking()Lnet/createmod/ponder/api/element/InputElementBuilder;"))
    private static InputElementBuilder sweatandgears$omitSneakPrompt(InputElementBuilder controls) {
        return controls;
    }
}
