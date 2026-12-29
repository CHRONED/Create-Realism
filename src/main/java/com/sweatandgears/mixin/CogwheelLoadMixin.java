package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.CogwheelSpeedLimit;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class CogwheelLoadMixin {
    // Saved networks may restore their RPM without propagating a new source.
    @Inject(method = "initialize", at = @At("TAIL"))
    private void sweatandgears$checkRestoredSpeed(CallbackInfo ci) {
        var kinetic = (KineticBlockEntity) (Object) this;
        CogwheelSpeedLimit.breakIfOverloaded(kinetic, kinetic.getTheoreticalSpeed());
    }
}
