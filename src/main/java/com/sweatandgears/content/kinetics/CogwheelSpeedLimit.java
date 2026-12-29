package com.sweatandgears.content.kinetics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import net.minecraft.world.level.block.Block;

/** Material limits are in addition to Create's server-wide speed limit. */
public final class CogwheelSpeedLimit {
    private static final int WOOD = 128;
    private static final int REINFORCED = 256;

    private CogwheelSpeedLimit() {}

    public static int forBlock(Block block) {
        if (!(block instanceof ICogWheel)) return 0;
        // A brass casing still contains a wooden gear.
        if (block == AllBlocks.COGWHEEL.get() || block == AllBlocks.ANDESITE_ENCASED_COGWHEEL.get()
                || block == AllBlocks.BRASS_ENCASED_COGWHEEL.get()) return WOOD;
        if (block instanceof BrassCogwheelBlock || block == AllBlocks.LARGE_COGWHEEL.get()
                || block == AllBlocks.ANDESITE_ENCASED_LARGE_COGWHEEL.get()
                || block == AllBlocks.BRASS_ENCASED_LARGE_COGWHEEL.get()) return REINFORCED;
        return 0;
    }

    public static boolean breakIfOverloaded(KineticBlockEntity gear, float rpm) {
        float speed = Math.abs(rpm);
        if (speed <= WOOD || gear.isVirtual()) return false;
        var level = gear.getLevel();
        if (level == null || level.isClientSide) return false;
        int limit = forBlock(gear.getBlockState().getBlock());
        if (limit == 0 || speed <= limit) return false;
        var pos = gear.getBlockPos();
        return level.isLoaded(pos) && level.getBlockEntity(pos) == gear && level.destroyBlock(pos, true);
    }
}
