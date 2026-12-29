package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.CrankDrive;
import com.sweatandgears.content.kinetics.HandCrankLimits;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HandCrankBlockEntity.class, remap = false)
public abstract class HandCrankBlockEntityMixin extends GeneratingKineticBlockEntity implements CrankDrive.Handle {
    @Shadow public int inUse;
    @Unique private CrankDrive sweatandgears$drive;

    protected HandCrankBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public CrankDrive sweatandgears$drive() {
        return sweatandgears$drive;
    }

    @Override
    public void sweatandgears$setDrive(CrankDrive drive) {
        sweatandgears$drive = drive;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void sweatandgears$crankTick(CallbackInfo ci) {
        // Create syncs changes of rotation, not each turn. Keep the last active tick for
        // goggles until the server explicitly sends InUse=0, including on an externally driven shaft.
        if (inUse == 1 && level != null && level.isClientSide && HandCrankLimits.appliesTo(getBlockState().getBlock()))
            inUse = 2;
        if (sweatandgears$drive != null)
            sweatandgears$drive.tick(stress, capacity, isOverStressed());
    }

    // Create also uses the block's rotation speed to charge hunger per interaction.
    @ModifyReturnValue(method = "getGeneratedSpeed", at = @At("RETURN"))
    private float sweatandgears$limitCrankSpeed(float rpm) {
        return HandCrankLimits.appliesTo(getBlockState().getBlock()) ? HandCrankLimits.limitSpeed(rpm) : rpm;
    }
}
