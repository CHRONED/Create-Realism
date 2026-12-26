package com.createrealism.content.kinetics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.world.level.block.Block;

/** Material limits are in addition to Create's server-wide speed limit. */
public final class CogwheelSpeedLimit {
    private static final int WOOD = 128;
    private static final int REINFORCED = 256;

    private CogwheelSpeedLimit() {}

    public static int forBlock(Block block) {
        // A casing is cosmetic. Both encased variants contain Create's wooden gear.
        if (block == AllBlocks.COGWHEEL.get() || block == AllBlocks.ANDESITE_ENCASED_COGWHEEL.get()
                || block == AllBlocks.BRASS_ENCASED_COGWHEEL.get()) return WOOD;
        if (block instanceof BrassCogwheelBlock || block == AllBlocks.LARGE_COGWHEEL.get()
                || block == AllBlocks.ANDESITE_ENCASED_LARGE_COGWHEEL.get()
                || block == AllBlocks.BRASS_ENCASED_LARGE_COGWHEEL.get()) return REINFORCED;
        return 0;
    }

    public static boolean breakIfOverloaded(KineticBlockEntity gear, float rpm) {
        float speed = Math.abs(rpm);
        if (speed <= WOOD) return false;
        int limit = forBlock(gear.getBlockState().getBlock());
        if (limit == 0 || speed <= limit || gear.isVirtual()) return false;
        var level = gear.getLevel();
        var pos = gear.getBlockPos();
        return level != null && !level.isClientSide && level.isLoaded(pos) && level.getBlockEntity(pos) == gear
                && level.destroyBlock(pos, true);
    }
}
