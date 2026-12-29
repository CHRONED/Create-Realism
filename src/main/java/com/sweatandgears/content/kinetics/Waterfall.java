package com.sweatandgears.content.kinetics;

import net.minecraft.core.BlockPos;

import java.util.function.Function;
import java.util.function.Predicate;

/** Only checks an already driving current. Never creates torque from a waterfall. */
final class Waterfall {
    static final int RANGE = 8;
    static final int MIN_DROP = 3;

    private Waterfall() {}

    record Flow(BlockPos surface, double dx, double dz) {}

    static boolean belowPool(Flow flow, BlockPos center, double backX, double backZ,
                             int drop, Predicate<BlockPos> wet) {
        BlockPos start = flow.surface;
        if (drop < MIN_DROP || start.getY() != center.getY()) return false;
        int x = start.getX() - center.getX(), z = start.getZ() - center.getZ();
        double distance = Math.hypot(x, z);
        if (distance == 0 || distance > RANGE) return false;
        // back points upstream. Both the outlet and the measured current must
        // point from the basin towards the wheel, within 45 degrees.
        double forward = distance / Math.sqrt(2);
        if (-(x * backX + z * backZ) < forward
                || x * flow.dx + z * flow.dz < forward * Math.hypot(flow.dx, flow.dz)
                || flow.dx * backX + flow.dz * backZ >= 0) return false;
        int steps = Math.max(Math.abs(x), Math.abs(z));
        for (int i = 0; i <= steps; i++) {
            BlockPos pos = center.offset((int) Math.round((double) x * i / steps), 0,
                    (int) Math.round((double) z * i / steps));
            if (!wet.test(pos)) return false;
        }
        return true;
    }

    // Small falls have no PlungePool. Walk against the current from the lower
    // reach, allowing a flat stretch of vanilla water before a planned tributary.
    static int traceHeight(Flow flow, Predicate<BlockPos> wet, Function<BlockPos, Flow> channel,
                           WheelDebug debug) {
        BlockPos start = flow.surface;
        if (!wet.test(start)) return gap(debug, start);
        double x = start.getX(), z = start.getZ();
        for (int i = 1; i <= RANGE; i++) {
            double step = Math.max(Math.abs(flow.dx), Math.abs(flow.dz));
            if (step < 1e-8) return 0;
            x -= flow.dx / step;
            z -= flow.dz / step;
            var lower = flow.surface;
            var next = new BlockPos((int) Math.round(x), lower.getY(), (int) Math.round(z));
            if (Math.hypot(next.getX() - start.getX(), next.getZ() - start.getZ()) > RANGE) break;
            Flow upstream = channel.apply(next);
            if (upstream == null) {
                if (!wet.test(next)) return gap(debug, next);
                flow = new Flow(next, flow.dx, flow.dz);
                continue;
            }
            BlockPos upper = upstream.surface;
            int rise = upper.getY() - lower.getY();
            if (debug != null) debug.line("  Выше по руслу %s • ΔY %d", upper.toShortString(), rise);
            if (rise < 0 || flow.dx * upstream.dx + flow.dz * upstream.dz <= 0) {
                if (debug != null) debug.line("  Поиск прерван • смена направления или спуск против течения");
                return 0;
            }
            if (!wet.test(upper)) return gap(debug, upper);
            // A vertical step in the plan must still have a wet face in the world.
            if (rise > 0 && !column(next, upper.getY() - 1, wet)
                    && !column(lower.above(), upper.getY(), wet)) {
                if (debug != null) debug.line("  Нет непрерывной воды на уступе");
                return 0;
            }
            if (rise >= MIN_DROP) {
                if (debug != null) debug.line("Водопад в русле Streams • %s → %s, перепад %d",
                        upper.toShortString(), lower.toShortString(), rise);
                return rise;
            }
            flow = upstream;
        }
        if (debug != null) debug.line("  В плане нет уступа высотой от %d блоков на этом участке", MIN_DROP);
        return 0;
    }

    private static int gap(WheelDebug debug, BlockPos pos) {
        if (debug != null) debug.line("  Нет воды или чанк не загружен • %s", pos.toShortString());
        return 0;
    }

    private static boolean column(BlockPos bottom, int topY, Predicate<BlockPos> wet) {
        for (int y = bottom.getY(); y <= topY; y++)
            if (!wet.test(bottom.atY(y))) return false;
        return true;
    }
}
