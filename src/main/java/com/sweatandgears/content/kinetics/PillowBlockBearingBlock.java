package com.sweatandgears.content.kinetics;

import com.sweatandgears.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllShapes;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

public class PillowBlockBearingBlock extends HorizontalAxisKineticBlock
        implements IBE<KineticBlockEntity>, ProperWaterloggedBlock, SpecialBlockItemRequirement {
    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontalAxis(Shapes.or(
            box(0, 0, 0, 16, 2, 16),
            box(2, 2, 2, 4, 3, 4), box(12, 2, 2, 14, 3, 4),
            box(2, 2, 12, 4, 3, 14), box(12, 2, 12, 14, 3, 14),
            box(5, 2, 3, 11, 3, 13), box(5.5, 3, 3.5, 10.5, 4, 12.5),
            box(6, 4, 4, 10, 12, 12),
            AllShapes.SIX_VOXEL_POLE.get(Direction.Axis.X)), Direction.Axis.X);

    public PillowBlockBearingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(WATERLOGGED));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(getRotationAxis(state));
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return fluidState(state);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        updateWater(level, state, pos);
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (level.isClientSide) return;
        Direction.Axis axis = getRotationAxis(state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side.getAxis() != axis) continue;
            BlockPos neighbor = pos.relative(side);
            if (level.isLoaded(neighbor) && level.getBlockEntity(neighbor) instanceof WaterDriveBlockEntity drive)
                drive.validateAssembly();
        }
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos))
            return InteractionResult.FAIL;
        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        var event = new BlockEvent.BreakEvent(level, pos, state, player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled() || level.getBlockState(pos) != state)
            return InteractionResult.FAIL;

        BlockState shaft = AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS, getRotationAxis(state))
                .setValue(WATERLOGGED, state.getValue(WATERLOGGED));
        KineticBlockEntity.switchToBlockState(level, pos, shaft);
        if (!AllBlocks.SHAFT.has(level.getBlockState(pos)))
            return InteractionResult.FAIL;
        if (!player.hasInfiniteMaterials())
            player.getInventory().placeItemBackInInventory(asItem().getDefaultInstance());
        IWrenchable.playRemoveSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, BlockEntity be) {
        return ItemRequirement.of(AllBlocks.SHAFT.getDefaultState(), be)
                .union(new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, asItem()));
    }

    @Override
    public Class<KineticBlockEntity> getBlockEntityClass() {
        return KineticBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends KineticBlockEntity> getBlockEntityType() {
        return AllBlockEntityTypes.PILLOW_BLOCK_BEARING.get();
    }
}
