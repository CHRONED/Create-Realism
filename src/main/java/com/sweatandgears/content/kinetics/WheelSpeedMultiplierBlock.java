package com.sweatandgears.content.kinetics;

import com.sweatandgears.AllBlockEntityTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class WheelSpeedMultiplierBlock extends WaterDriveBlock {
    public WheelSpeedMultiplierBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<WheelSpeedMultiplierBlockEntity> getBlockEntityType() {
        return AllBlockEntityTypes.WHEEL_SPEED_MULTIPLIER.get();
    }
}
