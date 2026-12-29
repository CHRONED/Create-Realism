package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.HandCrankLimits;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.api.stress.BlockStressValues;
import com.tterrag.registrate.util.nullness.NonNullConsumer;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockStressValues.class, remap = false)
public abstract class HandCrankStressMixin {
    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private static double sweatandgears$limitCrankCapacity(double capacity, Block block) {
        return HandCrankLimits.appliesTo(block) ? Math.min(capacity, HandCrankLimits.CAPACITY_PER_RPM) : capacity;
    }

    // Create registers a separate fixed RPM for the inventory tooltip.
    @ModifyReturnValue(method = "setGeneratorSpeed(I)Lcom/tterrag/registrate/util/nullness/NonNullConsumer;",
            at = @At("RETURN"))
    private static NonNullConsumer<Block> sweatandgears$crankTooltip(NonNullConsumer<Block> register) {
        return block -> {
            if (HandCrankLimits.appliesTo(block))
                BlockStressValues.RPM.register(block, new BlockStressValues.GeneratedRpm(HandCrankLimits.RPM, false));
            else
                register.accept(block);
        };
    }
}
