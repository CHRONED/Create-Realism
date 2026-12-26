package com.createrealism.mixin;

import com.createrealism.content.kinetics.CogwheelSpeedLimit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RotationPropagator.class, remap = false)
public abstract class CogwheelRotationMixin {
    // A gear placed against a running network can itself be the current node.
    @Inject(method = "propagateNewSource", at = @At("HEAD"), cancellable = true)
    private static void createrealism$checkCurrent(KineticBlockEntity current, CallbackInfo ci) {
        if (CogwheelSpeedLimit.breakIfOverloaded(current, current.getTheoreticalSpeed())) ci.cancel();
    }

    // Check an outgoing branch before Create's global overspeed check can break the driving gear.
    // Create also probes the reverse direction, even if the first probe just removed the receiver.
    @WrapOperation(method = "propagateNewSource", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/RotationPropagator;getConveyedSpeed("
                    + "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;"
                    + "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;)F"))
    private static float createrealism$checkDrivenGear(KineticBlockEntity from, KineticBlockEntity to,
                                                   Operation<Float> original, KineticBlockEntity current) {
        if (from.isRemoved() || to.isRemoved()) return 0;
        float speed = original.call(from, to);
        if (from == current && CogwheelSpeedLimit.breakIfOverloaded(to, speed)) return 0;
        return speed;
    }
}
