package com.sweatandgears.content.kinetics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.function.Predicate;

/** Follow actual water through the steps and bends of a planned stream. */
final class ShallowStream {
    private ShallowStream() {}

    static final int MAX_RISE = 2;
    private static final Direction[] DIRECTIONS = Direction.values();

    static int drop(BlockPos start, double dx, double dz, int reach, int plannedY,
                    Predicate<BlockPos> water, Predicate<BlockPos> source, WheelDebug debug) {
        BlockPos up = follow(start, -dx, -dz, reach, true, plannedY, water, source, debug);
        if (up == null) return -1;
        BlockPos down = follow(start, dx, dz, reach, false, plannedY, water, source, debug);
        if (down == null) return -1;
        return up.getY() - down.getY();
    }

    private static BlockPos follow(BlockPos start, double dx, double dz, int reach, boolean upstream, int plannedY,
                                   Predicate<BlockPos> water, Predicate<BlockPos> source, WheelDebug debug) {
        // Vertical movement is one-way, so a pool cannot bypass a dry gap under a bridge.
        // Index only the reachable layers by their absolute distance from the start.
        int width = 2 * reach + 1;
        int center = reach * (width + 1);
        var seen = new BitSet(width * width * (reach + 1));
        seen.set(center);
        var queue = new ArrayDeque<BlockPos>();
        queue.add(start);
        int sources = 0;
        BlockPos end = null;
        boolean drains = start.getY() <= plannedY;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            int x = pos.getX() - start.getX(), y = pos.getY() - start.getY(), z = pos.getZ() - start.getZ();
            double distance = x * dx + z * dz;
            if (upstream && distance > 0 && source.test(pos)) sources++;
            // Continue past the first surface sample if the stream runs above
            // its plan. A connected lower layer can meet the channel grade.
            if (distance >= reach - 0.5) {
                if (end == null) end = pos;
                if (!upstream && pos.getY() <= plannedY) drains = true;
            }
            if (end != null && (upstream ? sources >= 2 : drains)) {
                if (debug != null) debug.line("  %s • вода связана до %s",
                        upstream ? "Против течения" : "По течению", end.toShortString());
                return end;
            }
            for (var side : DIRECTIONS) {
                if (side.getStepY() == (upstream ? -1 : 1)) continue;
                int nx = x + side.getStepX(), ny = Math.abs(y + side.getStepY()), nz = z + side.getStepZ();
                if (Math.abs(nx) > reach || Math.abs(nz) > reach || ny > reach
                        || nx * dx + nz * dz < 0 || Math.abs(nx * dz - nz * dx) > 2) continue;
                int index = center + nx + width * (nz + width * ny);
                if (seen.get(index)) continue;
                seen.set(index);
                BlockPos next = pos.relative(side);
                if (water.test(next)) queue.addLast(next);
            }
        }
        if (debug != null) {
            if (end == null) debug.reject("Нет связного участка ручья", "%s, проверка %d бл.",
                    upstream ? "выше колеса" : "ниже колеса", reach);
            else if (upstream) debug.reject("Не хватает источников выше колеса", "найдено %d, нужно 2", sources);
            else debug.reject("Вода выше русла", "поток не спускается до Y=%d", plannedY);
        }
        return null;
    }
}
