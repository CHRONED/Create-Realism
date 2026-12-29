package com.sweatandgears.content.kinetics;

import com.sweatandgears.AllBlockEntityTypes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.AbstractEncasedShaftBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class WaterDriveBlock extends AbstractEncasedShaftBlock implements IBE<WaterDriveBlockEntity> {
    public WaterDriveBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos))
            return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof WaterDriveBlockEntity drive)) return InteractionResult.FAIL;
        if (drive.isAssembled()) {
            drive.disassemble();
            IWrenchable.playRemoveSound(level, pos);
            player.displayClientMessage(WaterDriveBlockEntity.message("disassembled"), true);
            return InteractionResult.SUCCESS;
        }

        var selection = WheelAssembly.select(level, pos, state.getValue(AXIS));
        if (selection == null) {
            player.displayClientMessage(WaterDriveBlockEntity.message("no_bearing"), true);
            return super.onWrenched(state, context);
        }
        var selected = selection.axle();
        var result = selection.inspection();
        var check = result.status();
        if (check == WheelAssembly.Check.OVERLOAD) {
            BlockPos overloaded = result.overloadedBearing(pos, selected);
            if (!level.mayInteract(player, overloaded)) return InteractionResult.FAIL;
            drive.breakShaft(overloaded);
        }
        if (check != WheelAssembly.Check.READY) {
            player.displayClientMessage(WaterDriveBlockEntity.message(check.name().toLowerCase(java.util.Locale.ROOT)), true);
            return InteractionResult.SUCCESS;
        }
        if (!selection.occupiedEnds(level, pos).isEmpty()) {
            player.displayClientMessage(WaterDriveBlockEntity.message("occupied"), true);
            return InteractionResult.SUCCESS;
        }
        Direction.Axis axis = selected.side().getAxis();
        if (axis != state.getValue(AXIS))
            KineticBlockEntity.switchToBlockState(level, pos, state.setValue(AXIS, axis));
        drive.assemble(selected, result.wheels());
        IWrenchable.playRotateSound(level, pos);
        player.displayClientMessage(WaterDriveBlockEntity.message(drive.getOutputSpeed() == 0 ? "idle" : "running"), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WaterDriveBlockEntity drive)
            drive.validateAssembly();
    }

    @Override
    public Class<WaterDriveBlockEntity> getBlockEntityClass() {
        return WaterDriveBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WaterDriveBlockEntity> getBlockEntityType() {
        return AllBlockEntityTypes.WATER_DRIVE.get();
    }
}
