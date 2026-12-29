package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.CrankControl;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class CrankMouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    // MouseHandler still drains the deltas after this method, including on release.
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void sweatandgears$turnCrank(double movementTime, CallbackInfo ci) {
        if (CrankControl.moveMouse(accumulatedDX, accumulatedDY)) ci.cancel();
    }
}
