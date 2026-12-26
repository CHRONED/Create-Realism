package com.createrealism;

import com.createrealism.content.kinetics.WaterDriveBlockEntity;
import com.createrealism.content.kinetics.WheelSpeedMultiplierBlockEntity;
import com.createrealism.content.kinetics.WheelSpeedMultiplierRenderer;
import com.createrealism.content.kinetics.WheelSpeedMultiplierVisual;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.transmission.SplitShaftRenderer;
import com.simibubi.create.content.kinetics.transmission.SplitShaftVisual;
import com.tterrag.registrate.util.entry.BlockEntityEntry;

public final class AllBlockEntityTypes {
    private AllBlockEntityTypes() {}

    // Create's standard visual selects the cog model only for create:cogwheel.
    public static final BlockEntityEntry<BracketedKineticBlockEntity> BRASS_COGWHEEL = CreateRealism.REGISTRATE
            .blockEntity("brass_cogwheel", BracketedKineticBlockEntity::new)
            .visual(() -> SingleAxisRotatingVisual.of(CreateRealismClient.BRASS_COGWHEEL), false)
            .validBlock(AllBlocks.BRASS_COGWHEEL)
            .renderer(() -> BracketedKineticBlockEntityRenderer::new)
            .register();

    public static final BlockEntityEntry<KineticBlockEntity> PILLOW_BLOCK_BEARING = CreateRealism.REGISTRATE
            .blockEntity("pillow_block_bearing", KineticBlockEntity::new)
            .visual(() -> SingleAxisRotatingVisual::shaft, false)
            .validBlock(AllBlocks.PILLOW_BLOCK_BEARING)
            .renderer(() -> ShaftRenderer::new)
            .register();

    public static final BlockEntityEntry<WaterDriveBlockEntity> WATER_DRIVE = CreateRealism.REGISTRATE
            .blockEntity("water_drive", WaterDriveBlockEntity::new)
            .visual(() -> SplitShaftVisual::new, false)
            .validBlock(AllBlocks.WATER_DRIVE)
            .renderer(() -> SplitShaftRenderer::new)
            .register();

    public static final BlockEntityEntry<WheelSpeedMultiplierBlockEntity> WHEEL_SPEED_MULTIPLIER = CreateRealism.REGISTRATE
            .blockEntity("wheel_speed_multiplier", WheelSpeedMultiplierBlockEntity::new)
            .visual(() -> WheelSpeedMultiplierVisual::new, false)
            .validBlock(AllBlocks.WHEEL_SPEED_MULTIPLIER)
            .renderer(() -> WheelSpeedMultiplierRenderer::new)
            .register();

    public static void register() {}
}
