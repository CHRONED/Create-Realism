package com.createrealism.content.kinetics;

import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class WheelSpeedMultiplierBlockEntity extends WaterDriveBlockEntity {
    public WheelSpeedMultiplierBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected float activeRatio(float inputRpm) {
        return WheelTransmission.ratio(inputRpm, AllConfigs.server().kinetics.maxRotationSpeed.get());
    }
}
