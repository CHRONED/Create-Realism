package com.sweatandgears.content.kinetics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.sweatandgears.content.kinetics.WheelAssembly.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class WheelAssemblyPreview {
    record Part(BlockPos pos, BlockState state) {}

    final List<Part> missing = new ArrayList<>();
    final Set<BlockPos> conflicts = new HashSet<>();
    boolean ready;

    static WheelAssemblyPreview plan(Level level, BlockPos drive, Direction aim, boolean large) {
        var preview = new WheelAssemblyPreview();
        var selection = select(level, drive, level.getBlockState(drive).getValue(AXIS));
        if (selection != null) {
            var result = selection.inspection();
            if (result.status() == Check.UNLOADED) return preview;
            if (result.status() == Check.READY) {
                preview.conflicts.addAll(selection.occupiedEnds(level, drive));
                preview.ready = preview.conflicts.isEmpty();
                return preview;
            }
            if (result.status() == Check.SECTION_LIMIT) {
                preview.conflicts.add(selection.axle().wheel(drive, MAX_WHEELS));
                return preview;
            }
            aim = selection.axle().side();
        }

        int shafts = firstWheel(level, drive, aim);
        // A wheel may already be in the river while the shore bearing is still missing.
        if (selection == null && shafts < 0) {
            shafts = firstWheel(level, drive, aim.getOpposite());
            if (shafts >= 0) aim = aim.getOpposite();
        }
        if (shafts < 0) {
            shafts = 0;
            while (shafts < MAX_SHAFTS) {
                BlockPos pos = drive.relative(aim, shafts + 2);
                if (!level.isLoaded(pos) || !isShaft(level.getBlockState(pos))) break;
                shafts++;
            }
        }
        preview.trace(level, drive, new Axle(aim, shafts), large);
        return preview;
    }

    // Infer the intended extension even when one of the shafts is absent or misaligned.
    private static int firstWheel(Level level, BlockPos drive, Direction side) {
        var pos = drive.mutable().move(side, 2);
        for (int i = 0; i <= MAX_SHAFTS; i++, pos.move(side)) {
            if (!level.isLoaded(pos)) break;
            BlockState state = level.getBlockState(pos);
            if (isWheel(state)) return i;
            if (state.getBlock() instanceof PillowBlockBearingBlock) break;
        }
        return -1;
    }

    private void trace(Level level, BlockPos drive, Axle axle, boolean large) {
        Direction side = axle.side();
        Direction.Axis axis = side.getAxis();
        BlockState shaft = AllBlocks.SHAFT.getDefaultState().setValue(AXIS, axis);
        BlockState bearing = com.sweatandgears.AllBlocks.PILLOW_BLOCK_BEARING.getDefaultState()
                .setValue(HORIZONTAL_AXIS, axis);
        support(level, drive, false, side);
        for (int i = 0; i < axle.shafts(); i++) {
            BlockPos pos = drive.relative(side, 2 + i);
            if (!level.isLoaded(pos)) return;
            BlockState state = level.getBlockState(pos);
            if (!isShaft(state, axis)) suggest(pos, state, shaft);
        }

        for (int section = 0; section < MAX_SECTIONS; section++) {
            BlockPos seat = axle.bearing(drive, section);
            BlockPos first = axle.wheel(drive, section * WHEELS_PER_SECTION);
            if (!level.isLoaded(seat) || !level.isLoaded(first)) return;
            BlockState existing = level.getBlockState(seat);
            // A fourth wheel belongs beyond a new bearing. A spare end bearing is optional.
            if (section > 0 && !isWheel(existing) && !isWheel(level.getBlockState(first))) return;
            if (!isBearing(existing, axis)) {
                if (!AllBlocks.SHAFT.has(existing) || existing.getValue(AXIS) != axis) suggest(seat, existing, shaft);
                missing.add(new Part(seat, bearing));
            }
            support(level, seat, true, section == 0 ? side.getOpposite() : null);

            int count = 1;
            if (isWheel(existing)) large = existing.getBlock() instanceof LargeWaterWheelBlock;
            for (int i = 0; i < WHEELS_PER_SECTION; i++) {
                BlockPos hub = first.relative(side, i);
                if (!level.isLoaded(hub)) return;
                BlockState state = level.getBlockState(hub);
                if (isWheel(state)) {
                    count = i + 1;
                    large = state.getBlock() instanceof LargeWaterWheelBlock;
                } else if (state.getBlock() instanceof PillowBlockBearingBlock
                        && level.isLoaded(hub.relative(side)) && isWheel(level.getBlockState(hub.relative(side)))) {
                    // A premature separator has to move beyond the third wheel.
                    count = WHEELS_PER_SECTION;
                }
            }
            for (int i = 0; i < count; i++) {
                BlockPos hub = first.relative(side, i);
                BlockState state = level.getBlockState(hub);
                if (aligned(state, axis)) continue;
                suggest(hub, state, large ? AllBlocks.LARGE_WATER_WHEEL.getDefaultState().setValue(AXIS, axis)
                        : AllBlocks.WATER_WHEEL.getDefaultState().setValue(FACING, side));
                if (large) checkClearance(level, hub, side);
            }
            if (count < WHEELS_PER_SECTION) return;
        }
    }

    private void checkClearance(Level level, BlockPos hub, Direction side) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                if (x == 0 && y == 0) continue;
                BlockPos pos = hub.above(y).relative(side.getClockWise(), x);
                if (level.isLoaded(pos) && !level.getBlockState(pos).canBeReplaced()) conflicts.add(pos);
            }
        }
    }

    private void support(Level level, BlockPos top, boolean pile, Direction otherSupport) {
        if (!level.isLoaded(top)) return;
        BlockState material = (pile ? Blocks.STRIPPED_OAK_LOG : Blocks.STONE_BRICKS).defaultBlockState();
        // Bound translucent geometry even when looking at a drive above the void.
        for (int depth = 1; depth <= 48; depth++) {
            BlockPos pos = top.below(depth);
            if (level.isOutsideBuildHeight(pos)) return;
            BlockState state = level.getBlockState(pos);
            if (!sturdy(level, pos, state) || pile && depth == 1 && !isPile(state))
                suggest(pos, state, material);
            else if (isRiverbed(level, pos, state, otherSupport)) return;
        }
    }

    private void suggest(BlockPos pos, BlockState existing, BlockState replacement) {
        if (!existing.canBeReplaced()) conflicts.add(pos);
        missing.add(new Part(pos, replacement));
    }
}
