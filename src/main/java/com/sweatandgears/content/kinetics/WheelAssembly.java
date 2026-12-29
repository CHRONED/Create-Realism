package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlock;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlock;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelStructuralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

public final class WheelAssembly {
    static final int WHEELS_PER_SECTION = 3;
    static final int MAX_SECTIONS = 8;
    public static final int MAX_WHEELS = WHEELS_PER_SECTION * MAX_SECTIONS;
    static final int MAX_SHAFTS = 8;
    private static final TagKey<Block> PILES = TagKey.create(Registries.BLOCK,
            SweatAndGears.asResource("water_drive_piles"));
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK,
            SweatAndGears.asResource("water_drive_ground"));

    private WheelAssembly() {}

    enum Check {
        READY, UNLOADED, NO_BEARING, BEARING_AXIS, TOO_LONG, SHAFT_AXIS, NO_WHEEL, WHEEL_AXIS,
        PILE, FOUNDATION, BOTTOM, SECTION_LENGTH, SECTION_LIMIT, OVERLOAD
    }

    /** Only the first bearing can have a shaft extension. Subsequent bearings separate triples. */
    record Axle(Direction side, int shafts) {
        BlockPos bearing(BlockPos drive, int section) {
            return drive.relative(side, 1 + section * (WHEELS_PER_SECTION + 1) + (section == 0 ? 0 : shafts));
        }

        BlockPos wheel(BlockPos drive, int index) {
            return drive.relative(side, shafts + 2 + index + index / WHEELS_PER_SECTION);
        }
    }

    /** Count only the supported prefix. An overload disconnects the entire offending section. */
    record Inspection(Check status, int wheels) {
        BlockPos overloadedBearing(BlockPos drive, Axle axle) {
            return axle.bearing(drive, wheels / WHEELS_PER_SECTION);
        }
    }

    record Selection(Axle axle, Inspection inspection) {
        List<BlockPos> occupiedEnds(Level level, BlockPos drive) {
            Direction.Axis axis = axle.side().getAxis();
            BlockPos first = axle.wheel(drive, 0);
            boolean taken = isAssembled(level, first, axis);
            if (inspection.wheels() > 1) {
                BlockPos last = axle.wheel(drive, inspection.wheels() - 1);
                if (isAssembled(level, last, axis)) return taken ? List.of(first, last) : List.of(last);
            }
            return taken ? List.of(first) : List.of();
        }
    }

    // Both the wrench and the preview must use the same bearing when several are nearby.
    static Selection select(Level level, BlockPos drive, Direction.Axis axis) {
        Selection selected = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean preferred = side.getAxis() == axis;
            if (selected != null && !preferred) continue;
            BlockPos neighbor = drive.relative(side);
            if (!level.isLoaded(neighbor)
                    || !(level.getBlockState(neighbor).getBlock() instanceof PillowBlockBearingBlock)) continue;
            Axle axle = findAxle(level, drive, side);
            selected = new Selection(axle, inspect(level, drive, axle));
            if (preferred && selected.inspection().status() == Check.READY) break;
        }
        return selected;
    }

    static boolean isShaft(BlockState state) {
        return AllBlocks.SHAFT.has(state) || AllBlocks.ANDESITE_ENCASED_SHAFT.has(state)
                || AllBlocks.BRASS_ENCASED_SHAFT.has(state);
    }

    static boolean isShaft(BlockState state, Direction.Axis axis) {
        return isShaft(state) && state.getValue(BlockStateProperties.AXIS) == axis;
    }

    // Leave the cursor on the next part, reading one extra shaft to detect an overlong axle.
    private static int skipShafts(Level level, BlockPos.MutableBlockPos cursor, Direction side) {
        int count = 0;
        while (count <= MAX_SHAFTS && level.isLoaded(cursor) && isShaft(level.getBlockState(cursor), side.getAxis())) {
            count++;
            cursor.move(side);
        }
        return count;
    }

    static Axle findAxle(Level level, BlockPos drive, Direction side) {
        return new Axle(side, skipShafts(level, drive.mutable().move(side, 2), side));
    }

    static boolean isBearing(BlockState state, Direction.Axis axis) {
        return state.getBlock() instanceof PillowBlockBearingBlock
                && state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == axis;
    }

    static Inspection inspect(Level level, BlockPos drive, Axle axle) {
        Direction side = axle.side();
        int wheels = 0;
        for (int section = 0; section < MAX_SECTIONS; section++) {
            BlockPos bearing = axle.bearing(drive, section);
            if (!level.isLoaded(bearing)) return new Inspection(Check.UNLOADED, wheels);
            var seat = level.getBlockState(bearing);
            if (!(seat.getBlock() instanceof PillowBlockBearingBlock))
                return new Inspection(section == 0 ? Check.NO_BEARING : Check.READY, wheels);
            if (axle.shafts() > MAX_SHAFTS) return new Inspection(Check.TOO_LONG, 0);
            BlockPos hub = axle.wheel(drive, wheels);
            if (!level.isLoaded(hub)) return new Inspection(Check.UNLOADED, wheels);
            BlockState first = level.getBlockState(hub);
            // A spare bearing at the end does not yet support a new section.
            boolean hasWheel = isWheel(first);
            if (section > 0 && !hasWheel) return new Inspection(Check.READY, wheels);
            if (seat.getValue(BlockStateProperties.HORIZONTAL_AXIS) != side.getAxis())
                return new Inspection(Check.BEARING_AXIS, wheels);
            if (!hasWheel) return new Inspection(isShaft(first) ? Check.SHAFT_AXIS : Check.NO_WHEEL, wheels);
            if (!aligned(first, side.getAxis())) return new Inspection(Check.WHEEL_AXIS, wheels);

            int count = 1;
            var next = hub.mutable().move(side);
            while (level.isLoaded(next) && aligned(level.getBlockState(next), side.getAxis())) {
                if (++count > WHEELS_PER_SECTION) return new Inspection(Check.OVERLOAD, wheels);
                next.move(side);
            }
            if (!isPile(level.getBlockState(bearing.below()))) return new Inspection(Check.PILE, wheels);
            if (section == 0 && !sturdy(level, drive.below())) return new Inspection(Check.FOUNDATION, 0);
            if (!grounded(level, bearing, section == 0 ? side.getOpposite() : null)
                    || section == 0 && !grounded(level, drive, side)) return new Inspection(Check.BOTTOM, wheels);
            wheels += count;
            // The next iteration checks for a loaded bearing after a full section.
            if (count == WHEELS_PER_SECTION && section < MAX_SECTIONS - 1) continue;
            if (!level.isLoaded(next)) return new Inspection(Check.UNLOADED, wheels);
            if (!(level.getBlockState(next).getBlock() instanceof PillowBlockBearingBlock))
                return new Inspection(Check.READY, wheels);
            BlockPos beyond = next.relative(side);
            if (!level.isLoaded(beyond)) return new Inspection(Check.UNLOADED, wheels);
            if (!isWheel(level.getBlockState(beyond))) return new Inspection(Check.READY, wheels);
            return new Inspection(count < WHEELS_PER_SECTION ? Check.SECTION_LENGTH : Check.SECTION_LIMIT, wheels);
        }
        return new Inspection(Check.READY, wheels);
    }

    static boolean isWheel(BlockState state) {
        return state.getBlock() instanceof WaterWheelBlock || state.getBlock() instanceof LargeWaterWheelBlock;
    }

    // A corner of a large wheel points through one more structure block to the hub.
    static BlockPos hubAt(Level level, BlockPos pos) {
        for (int step = 0; step < 2 && level.isLoaded(pos); step++) {
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof WaterWheelStructuralBlock)) break;
            pos = pos.relative(state.getValue(WaterWheelStructuralBlock.FACING));
        }
        return pos;
    }

    static boolean isBearingPile(Level level, BlockPos pos, Direction.Axis axis) {
        if (!level.isLoaded(pos)) return false;
        var seat = level.getBlockState(pos.above(2));
        return isBearing(seat, axis) && isPile(level.getBlockState(pos.above())) && sturdy(level, pos);
    }

    static boolean isPile(BlockState state) {
        return state.is(PILES);
    }

    private static boolean sturdy(Level level, BlockPos pos) {
        return sturdy(level, pos, level.getBlockState(pos));
    }

    static boolean sturdy(Level level, BlockPos pos, BlockState state) {
        return state.isFaceSturdy(level, pos, Direction.UP) && state.isFaceSturdy(level, pos, Direction.DOWN);
    }

    // Stop at the riverbed so a deeper cave does not invalidate the supports.
    private static boolean grounded(Level level, BlockPos top, Direction otherSupport) {
        BlockPos.MutableBlockPos pos = top.mutable();
        while (pos.getY() > level.getMinBuildHeight()) {
            pos.move(Direction.DOWN);
            BlockState state = level.getBlockState(pos);
            if (!sturdy(level, pos, state)) return false;
            if (isRiverbed(level, pos, state, otherSupport)) return true;
        }
        return false;
    }

    static boolean isRiverbed(Level level, BlockPos pos, Direction otherSupport) {
        return isRiverbed(level, pos, level.getBlockState(pos), otherSupport);
    }

    static boolean isRiverbed(Level level, BlockPos pos, BlockState state, Direction otherSupport) {
        if (pos.getY() == level.getMinBuildHeight()) return true;
        if (!state.is(GROUND) || !sturdy(level, pos.below())) return false;
        // A pair of suspended stone posts cannot count each other as the riverbed.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side == otherSupport) continue;
            BlockPos adjacent = pos.relative(side);
            if (level.isLoaded(adjacent) && level.getBlockState(adjacent).is(GROUND)) return true;
        }
        return false;
    }

    static boolean aligned(BlockState state, Direction.Axis axis) {
        return isWheel(state) && ((IRotate) state.getBlock()).getRotationAxis(state) == axis;
    }

    public static boolean isAssembled(Level level, BlockPos hub, Direction.Axis axis) {
        if (axis.isVertical()) return false;
        Direction side = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        return hasDrive(level, hub, side) || hasDrive(level, hub, side.getOpposite());
    }

    private static boolean hasDrive(Level level, BlockPos hub, Direction towardDrive) {
        // Walk back over the local partial group, then only complete groups of three.
        var cursor = hub.mutable();
        Direction.Axis axis = towardDrive.getAxis();
        int wheels = 0;
        for (int section = 0; section < MAX_SECTIONS; section++) {
            int group = 0;
            BlockState state;
            do {
                if (++group > WHEELS_PER_SECTION) return false;
                cursor.move(towardDrive);
                if (!level.isLoaded(cursor)) return false;
                state = level.getBlockState(cursor);
            } while (aligned(state, axis));
            if (wheels != 0 && group != WHEELS_PER_SECTION) return false;
            wheels += group;
            int shafts = 0;
            if (isShaft(state, axis)) {
                shafts = skipShafts(level, cursor, towardDrive);
                if (shafts > MAX_SHAFTS || !level.isLoaded(cursor)) return false;
                state = level.getBlockState(cursor);
            }
            if (!isBearing(state, axis)) return false;
            cursor.move(towardDrive);
            if (!level.isLoaded(cursor)) return false;
            if (shafts == 0 && aligned(level.getBlockState(cursor), axis)) continue;
            return level.getBlockEntity(cursor) instanceof WaterDriveBlockEntity drive
                    && drive.matchesAxle(towardDrive.getOpposite(), shafts) && drive.wheelCount() >= wheels;
        }
        return false;
    }
}
