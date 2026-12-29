package com.sweatandgears.content.kinetics;

import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A full turn of the assembled blocks about the centre of the first block in front of the bearing. */
public final class WindmillRotor {
    public enum Status { CLEAR, NO_SUPPORT, UNGROUNDED, SHELTERED, OBSTRUCTED, UNLOADED }

    public record Check(Status status, BlockPos obstacle) {
        public static final Check CLEAR = new Check(Status.CLEAR, null);
        public static final Check NO_SUPPORT = new Check(Status.NO_SUPPORT, null);
        public static final Check UNGROUNDED = new Check(Status.UNGROUNDED, null);
        public static final Check SHELTERED = new Check(Status.SHELTERED, null);
        public static final Check UNLOADED = new Check(Status.UNLOADED, null);
    }

    private final BearingContraption rotor;
    private final int blockCount;
    private final Axis axis;
    private final WindmillSupport support;
    private final Vec3 centre;
    private final List<BladePath> paths = new ArrayList<>();
    private final List<WindProbe> probes = new ArrayList<>();
    private final List<WindProbe> shaded = new ArrayList<>();

    public static float capacityFactor(Level level, int y) {
        // Sea level gives half of Create's rating. A tower 64 blocks taller reaches full output.
        return Mth.clamp(.5f + (y - level.getSeaLevel()) / 128f, .25f, 1f);
    }

    public WindmillRotor(BearingContraption rotor, BlockPos bearing) {
        this.rotor = rotor;
        var blocks = rotor.getBlocks();
        blockCount = blocks.size();
        Direction facing = rotor.getFacing();
        axis = facing.getAxis();
        support = new WindmillSupport(bearing);
        BlockPos hub = bearing.relative(facing);
        centre = Vec3.atCenterOf(hub);
        var world = rotor.getContraptionWorld();
        var parts = new ArrayList<Sweep>();
        blocks.forEach((pos, info) -> {
            for (AABB box : info.state().getCollisionShape(world, pos).toAabbs())
                parts.add(project(box.move(pos.getX() - .5, pos.getY() - .5, pos.getZ() - .5)));
        });

        // Adjacent sails usually form a single disk. Preserve holes and separate planes
        // (e.g. a long narrow axle leading out from the tower to the blades).
        parts.sort(Comparator.comparingDouble(Sweep::start).thenComparingDouble(Sweep::end)
                .thenComparingDouble(Sweep::innerSq));
        var sweeps = new ArrayList<Sweep>();
        for (Sweep next : parts) {
            if (!sweeps.isEmpty()) {
                Sweep last = sweeps.getLast();
                if (last.start == next.start && last.end == next.end && next.innerSq <= last.outerSq) {
                    sweeps.set(sweeps.size() - 1, new Sweep(last.start, last.end, last.innerSq,
                            Math.max(last.outerSq, next.outerSq)));
                    continue;
                }
            }
            sweeps.add(next);
        }
        Sweep blades = sweeps.isEmpty() ? new Sweep(-.5, .5, 0, 1) : sweeps.getFirst();
        for (Sweep sweep : sweeps) {
            paths.add(new BladePath(sweep, bounds(sweep)));
            if (sweep.outerSq > blades.outerSq) blades = sweep;
        }
        BlockPos windCentre = hub.relative(axis, (int) Math.round((blades.start + blades.end) / 2));
        int radius = Math.max(1, Mth.floor(Math.sqrt(blades.outerSq)));
        // Parallel paths across a diameter keep a single skylight from feeding an entire rotor.
        probes.add(new WindProbe(windCentre, axis));
        for (int d = -radius; d <= radius; d++) {
            if (d == 0) continue;
            if (axis != Axis.X) probes.add(new WindProbe(windCentre.offset(d, 0, 0), Axis.Z));
            if (axis != Axis.Z) probes.add(new WindProbe(windCentre.offset(0, 0, d), Axis.X));
        }
    }

    public boolean matches(BearingContraption current) {
        return rotor == current && blockCount == current.getBlocks().size();
    }

    public Check inspect(ServerLevel level) {
        Check foundation = support.inspect(level);
        if (foundation.status() != Status.CLEAR) return foundation;
        for (BladePath path : paths) {
            if (!path.loaded(level)) return Check.UNLOADED;
            var collisions = new BlockCollisions<BlockPos>(level, null, path.bounds, false, (pos, shape) -> {
                for (AABB part : shape.toAabbs()) {
                    Sweep obstacle = project(part.move(-centre.x, -centre.y, -centre.z));
                    if (path.sweep.overlaps(obstacle)) return pos.immutable();
                }
                return null;
            });
            while (collisions.hasNext()) {
                BlockPos pos = collisions.next();
                if (pos != null) return new Check(Status.OBSTRUCTED, pos);
            }
        }
        return exposed(level) ? Check.CLEAR : Check.SHELTERED;
    }

    private record BladePath(Sweep sweep, AABB bounds) {
        // Never load chunks just to check an outlying blade.
        boolean loaded(ServerLevel level) {
            int maxX = SectionPos.blockToSectionCoord(Mth.ceil(bounds.maxX) - 1);
            int minZ = SectionPos.blockToSectionCoord(Mth.floor(bounds.minZ));
            int maxZ = SectionPos.blockToSectionCoord(Mth.ceil(bounds.maxZ) - 1);
            for (int x = SectionPos.blockToSectionCoord(Mth.floor(bounds.minX)); x <= maxX; x++)
                for (int z = minZ; z <= maxZ; z++)
                    if (!level.getChunkSource().hasChunk(x, z)) return false;
            return true;
        }
    }

    private record WindProbe(BlockPos pos, Axis along) {}

    private boolean exposed(ServerLevel level) {
        int required = probes.size() / 2 + 1;
        shaded.clear();
        for (WindProbe probe : probes) {
            if (!level.isLoaded(probe.pos)) continue;
            if (!seesSky(level, probe.pos)) shaded.add(probe);
            else if (--required == 0) return true;
        }
        // Stop once even all remaining side paths cannot supply a majority.
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; shaded.size() - i >= required; i++) {
            WindProbe probe = shaded.get(i);
            if (sideWind(level, probe.pos, probe.along, cursor) && --required == 0) return true;
        }
        return false;
    }

    private static boolean sideWind(ServerLevel level, BlockPos pos, Axis along, BlockPos.MutableBlockPos cursor) {
        if (!clearAir(level, pos)) return false;
        // At the centre of a horizontal rotor either diameter can catch wind.
        if (along != Axis.Z && (openSide(level, cursor.set(pos), Direction.EAST)
                || openSide(level, cursor.set(pos), Direction.WEST)))
            return true;
        return along != Axis.X && (openSide(level, cursor.set(pos), Direction.NORTH)
                || openSide(level, cursor.set(pos), Direction.SOUTH));
    }

    private static boolean openSide(ServerLevel level, BlockPos.MutableBlockPos cursor, Direction side) {
        // Look past a nearby beam at hub height. A wider overhang needs more headroom
        // to count as outdoors. Check every intervening cell, including the vertical steps.
        for (int distance = 1; distance <= 12; distance++) {
            if (distance > 4) {
                for (int rise = 0; rise < 3; rise++)
                    if (!clearAir(level, cursor.move(Direction.UP))) return false;
            }
            if (!clearAir(level, cursor.move(side))) return false;
            if (seesSky(level, cursor)) return true;
        }
        return false;
    }

    private static boolean clearAir(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        var state = level.getBlockState(pos);
        return state.isAir() || (state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty());
    }

    private static boolean seesSky(ServerLevel level, BlockPos pos) {
        // The motion-blocking heightmap includes water and transparent solid roofs.
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY();
    }

    // Rotation preserves depth and distance to the axis. The radii occupied by a
    // cuboid form a continuous interval, so this also catches obstacles between ticks.
    private record Sweep(double start, double end, double innerSq, double outerSq) {
        boolean overlaps(Sweep other) {
            return start < other.end && end > other.start && innerSq < other.outerSq && outerSq > other.innerSq;
        }
    }

    private Sweep project(AABB box) {
        Axis u = axis == Axis.X ? Axis.Z : Axis.X;
        Axis v = axis == Axis.Y ? Axis.Z : Axis.Y;
        return new Sweep(box.min(axis), box.max(axis),
                nearSq(box, u) + nearSq(box, v), farSq(box, u) + farSq(box, v));
    }

    private static double nearSq(AABB box, Axis axis) {
        return Mth.square(Math.max(0, Math.max(box.min(axis), -box.max(axis))));
    }

    private static double farSq(AABB box, Axis axis) {
        return Mth.square(Math.max(box.max(axis), -box.min(axis)));
    }

    private AABB bounds(Sweep sweep) {
        double r = Math.sqrt(sweep.outerSq);
        AABB local = switch (axis) {
            case X -> new AABB(sweep.start, -r, -r, sweep.end, r, r);
            case Y -> new AABB(-r, sweep.start, -r, r, sweep.end, r);
            case Z -> new AABB(-r, -r, sweep.start, r, r, sweep.end);
        };
        return local.move(centre);
    }
}
