package com.sweatandgears.content.kinetics;

import com.sweatandgears.content.kinetics.WindmillRotor.Check;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;

/** Trace the load from the bearing across a roof and down through walls or posts. */
final class WindmillSupport {
    private static final Direction[] SIDES = Direction.values();
    private static final int SEARCH_LIMIT = 8192;
    private static final Comparator<Step> LOWEST_FIRST = Comparator
            .comparingInt((Step step) -> step.pos.getY()).thenComparingInt(Step::distance);

    private record Step(BlockPos pos, Step previous, Direction direction, int distance) {}

    private final BlockPos base;
    private Step foundation;
    private long retryAt;
    private Check lastFailure;

    WindmillSupport(BlockPos bearing) {
        base = bearing.below();
    }

    Check inspect(ServerLevel level) {
        if (!level.getBlockState(base).isFaceSturdy(level, base, Direction.UP)) {
            foundation = null;
            retryAt = 0;
            return Check.NO_SUPPORT;
        }
        if (foundation != null && intact(level)) return Check.CLEAR;
        foundation = null;
        if (level.getGameTime() < retryAt) return lastFailure;
        return findPath(level);
    }

    // Only recheck the successful route. If it breaks, try the other walls before stopping.
    private boolean intact(ServerLevel level) {
        Step step = foundation;
        if (!level.isLoaded(step.pos) || !isGround(level, step.pos)) return false;
        VoxelShape below = shape(level, step.pos);
        while (step.previous != null) {
            BlockPos pos = step.previous.pos;
            // Vertical steps of a validated path stay in the same loaded chunk.
            if (step.direction.getAxis().isHorizontal() && !level.isLoaded(pos)) return false;
            VoxelShape above = shape(level, pos);
            if (!touch(above, step.direction, below)) return false;
            below = above;
            step = step.previous;
        }
        return true;
    }

    private Check findPath(ServerLevel level) {
        var queue = new PriorityQueue<>(LOWEST_FIRST);
        var visited = new HashSet<BlockPos>();
        queue.add(new Step(base, null, null, 0));
        visited.add(base);
        var cursor = new BlockPos.MutableBlockPos();
        boolean unloaded = false;
        while (!queue.isEmpty() && visited.size() <= SEARCH_LIMIT) {
            Step current = queue.remove();
            if (isGround(level, current.pos)) {
                foundation = current;
                return Check.CLEAR;
            }
            VoxelShape from = shape(level, current.pos);
            for (Direction side : SIDES) {
                cursor.setWithOffset(current.pos, side);
                if (cursor.getY() > base.getY() || visited.contains(cursor)) continue;
                if (!level.isLoaded(cursor)) {
                    unloaded = true;
                    continue;
                }
                if (!touch(from, side, shape(level, cursor))) continue;
                BlockPos next = cursor.immutable();
                visited.add(next);
                queue.add(new Step(next, current, side, current.distance + 1));
            }
        }
        // Throttle repeated searches on large suspended builds, without delaying small repairs.
        if (visited.size() > 512) retryAt = level.getGameTime() + 20;
        lastFailure = unloaded ? Check.UNLOADED : Check.UNGROUNDED;
        return lastFailure;
    }

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        // A stone roof can look just like terrain. Follow solid blocks around caves
        // down to the world floor. The End has natural islands instead of a floor.
        return pos.getY() == level.getMinBuildHeight() || level.getBlockState(pos).is(Blocks.BEDROCK)
                || level.dimension() == Level.END && WheelAssembly.isRiverbed(level, pos, null);
    }

    private static VoxelShape shape(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.isAir() || state.is(BlockTags.LEAVES)) return Shapes.empty();
        return state.getBlockSupportShape(level, pos);
    }

    private static boolean touch(VoxelShape a, Direction side, VoxelShape b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a == Shapes.block() && b == Shapes.block()) return true;
        // Two slabs can occupy adjacent cells without touching across their shared face.
        return Shapes.joinIsNotEmpty(a.getFaceShape(side), b.getFaceShape(side.getOpposite()), BooleanOp.AND);
    }
}
