package com.sweatandgears.content.kinetics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import net.minecraft.world.level.block.Block;

public final class HandCrankLimits {
    public static final int RPM = 8;
    public static final double CAPACITY_PER_RPM = 64.0 / RPM;

    private HandCrankLimits() {}

    public static boolean appliesTo(Block block) {
        return block instanceof HandCrankBlock && block == AllBlocks.HAND_CRANK.get();
    }

    public static float limitSpeed(float rpm) {
        return Math.clamp(rpm, -RPM, RPM);
    }
}
