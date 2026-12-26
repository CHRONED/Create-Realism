package com.createrealism.content.kinetics;

import com.createrealism.AllBlockEntityTypes;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class BrassCogwheelBlock extends CogWheelBlock {
    public BrassCogwheelBlock(Properties properties) {
        super(false, properties);
    }

    @Override
    public BlockEntityType<BracketedKineticBlockEntity> getBlockEntityType() {
        return AllBlockEntityTypes.BRASS_COGWHEEL.get();
    }
}
