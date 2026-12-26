package com.createrealism.content.kinetics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;

public class PillowBlockBearingItem extends BlockItem {
    public PillowBlockBearingItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos))
            return InteractionResult.PASS;

        BlockState shaft = level.getBlockState(pos);
        if (!AllBlocks.SHAFT.has(shaft) || shaft.getValue(AXIS) == Direction.Axis.Y) {
            if (level.isClientSide)
                player.displayClientMessage(Component.translatable("gui.createrealism.pillow_block_bearing.install"), true);
            return InteractionResult.PASS;
        }

        BlockState mounted = getBlock().defaultBlockState()
                .setValue(HORIZONTAL_AXIS, shaft.getValue(AXIS))
                .setValue(WATERLOGGED, shaft.getValue(WATERLOGGED));
        if (!level.isUnobstructed(mounted, pos, CollisionContext.of(player)))
            return InteractionResult.FAIL;
        if (!level.isClientSide) {
            KineticBlockEntity.switchToBlockState(level, pos, mounted);
            if (!level.getBlockState(pos).is(getBlock()))
                return InteractionResult.FAIL;
            context.getItemInHand().consume(1, player);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 0.9f);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // Block placers must not be able to create a free shaft.
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        return InteractionResult.FAIL;
    }
}
