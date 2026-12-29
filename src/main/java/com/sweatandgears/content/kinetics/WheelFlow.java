package com.sweatandgears.content.kinetics;

import com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlock;
import dev.reflowing.api.v1.PlateRef;
import dev.reflowing.api.v1.Reflowing;
import dev.reflowing.api.v1.StreamPlan;
import dev.reflowing.api.v1.Streams;
import dev.reflowing.api.v1.Waters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

public final class WheelFlow {

    private WheelFlow() {}

    private static final int REACH = 4;
    private static final double MIN_WIDTH = 3.0;
    private static final double SMALL_STREAM_WIDTH = 2.0;
    private static final int FULL_WIDTH = 10;
    private static final int FULL_DEPTH = 2;
    private static final double FULL_DROP = 2.0;
    private static final double FULL_CURRENT = 1.0;

    public record Drive(boolean ready, int direction, float multiplier, int waterfallHeight) {
        public WaterfallBonus bonus() {
            return WaterfallBonus.forHeight(waterfallHeight);
        }

        Drive withWaterfall(int height) {
            return ready && direction != 0 && height >= Waterfall.MIN_DROP
                    ? new Drive(true, direction, multiplier, height) : this;
        }
    }

    private static final Drive STOPPED = new Drive(true, 0, 0, 0);
    private static final Drive PENDING = new Drive(false, 0, 0, 0);

    // The total determines rotation. Only the strongest blade in that direction
    // can trigger a waterfall bonus, with position breaking ties between blades.
    private static final class Torque {
        double sum;
        double positive, negative;
        Waterfall.Flow forward, reverse;

        void add(double amount, BlockPos surface, double dx, double dz) {
            sum += amount;
            if (amount > 0 && (forward == null || amount > positive
                    || amount == positive && surface.compareTo(forward.surface()) < 0)) {
                positive = amount;
                forward = new Waterfall.Flow(surface, dx, dz);
            } else if (amount < 0 && (reverse == null || amount < negative
                    || amount == negative && surface.compareTo(reverse.surface()) < 0)) {
                negative = amount;
                reverse = new Waterfall.Flow(surface, dx, dz);
            }
        }
    }

    public static Drive measure(ServerLevel level, BlockPos hub, Axis axis, int size,
                                Iterable<BlockPos> offsets) {
        return measure(level, hub, axis, size, offsets, null);
    }

    static Drive measure(ServerLevel level, BlockPos hub, Axis axis, int size,
                         Iterable<BlockPos> offsets, WheelDebug debug) {
        if (debug != null) {
            debug.line("Ширина от %.1f в плане, от %.1f без плана • глубина от %d • проверка ±%d",
                    minStreamWidth(size), MIN_WIDTH, size, REACH);
            debug.line("Полное сечение %d × %d • перепад для усиления %.0f", FULL_WIDTH, FULL_DEPTH, FULL_DROP);
            for (BlockPos offset : offsets) debug.block(level, hub.offset(offset));
        }
        var api = Reflowing.api();
        boolean carved = api.streamsCarved();
        if (debug != null) debug.line("Reflowing API rev. %d • streamsCarved=%s", api.revision(), carved);
        if (!carved) {
            if (debug != null) debug.stop("Reflowing: streamsCarved=false");
            return STOPPED;
        }
        var waters = api.waters(level);
        if (debug != null) debug.line("waters(level)=%s", waters == null ? "null" : "OK");
        if (waters == null) {
            if (debug != null) debug.stop("Нет планировщика для измерения (waters=null)");
            return PENDING;
        }

        int r = size + REACH + 1;
        var plates = waters.plates();
        var area = plates.touchingBox(hub.getX() - r, hub.getZ() - r,
                hub.getX() + r, hub.getZ() + r);
        boolean ready = plates.ready(area);
        if (debug != null) debug.plates(plates, area, ready);
        if (!ready) {
            if (debug == null) plates.whenReady(area);
            else debug.stop("Водосборы ещё не готовы. Повтори команду позже");
            return PENDING;
        }

        var river = new River(level, waters.streams(), area, debug);
        var torque = new Torque();
        Predicate<BlockPos> water = q -> isWater(level, q);
        Predicate<BlockPos> sourceWater = q -> {
            var sample = level.getBlockState(q);
            return sample.getFluidState().isSource() && isWater(level, q, sample);
        };
        for (BlockPos offset : offsets) {
            BlockPos pos = hub.offset(offset);
            if (!level.isLoaded(pos)) {
                if (debug != null) debug.stop("Не загружена точка " + pos.toShortString());
                return PENDING;
            }
            var state = level.getBlockState(pos);
            if (!isWater(level, pos, state)) continue;
            if (debug != null) debug.line("Лопасть %s", pos.toShortString());
            StreamPlan p = river.plan(pos.getX(), pos.getZ(), true);
            if (river.isLake(pos.getX(), pos.getZ())) continue;
            if (p != null && !river.inChannel(p, pos.getX(), pos.getZ())) continue;
            int surface = p == null ? level.getSeaLevel() - 1 : p.waterSurfaceY();
            if (p != null) {
                int maxY = surface + (size == 1 ? ShallowStream.MAX_RISE : 0);
                if (pos.getY() <= p.bedY() || pos.getY() > maxY) {
                    if (debug != null) debug.reject("Вода вне высоты русла", "Y=%d, допустимо %d…%d",
                            pos.getY(), p.bedY() + 1, maxY);
                    continue;
                }
                if (debug != null && pos.getY() > surface)
                    debug.line("  Вода выше плана на %d • проверяем спуск в русло", pos.getY() - surface);
            }
            int depth = bladeDepth(pos, surface, size, p == null ? sourceWater : water, debug);
            if (depth == 0) continue;
            if (p == null) {
                measureCurrent(level, hub, pos, axis, offset, surface, state.getFluidState(), torque, debug);
                continue;
            }
            double width = 2 * p.width();
            if (width < minStreamWidth(size)) {
                if (debug != null) debug.reject("Узкое русло", "%.2f < %.2f", width, minStreamWidth(size));
                continue;
            }

            double alignment = tangent(axis, offset, p.flowDirX(), p.flowDirZ());
            if (Math.abs(alignment) < 0.05) {
                if (debug != null) debug.reject("Поток не крутит лопасть", "проекция %+.3f", alignment);
                continue;
            }
            int drop;
            if (size == 1 && (depth == 1 || width < MIN_WIDTH || pos.getY() > surface)) {
                drop = ShallowStream.drop(pos, p.flowDirX(), p.flowDirZ(), REACH, surface,
                        q -> level.isLoaded(q) && isWater(level, q),
                        q -> level.getFluidState(q).isSource(), debug);
                if (drop < 0) continue;
            } else {
                Reach up = river.trace(pos, p, -1);
                Reach down = river.trace(pos, p, 1);
                if (up == null || down == null) {
                    if (debug != null) debug.stop("Не загружен участок течения");
                    return PENDING;
                }
                if (!up.connected || !down.connected) continue;
                drop = up.surface - down.surface;
            }
            depth = Math.min(depth, surface - p.bedY());
            double riverStrength = strength(width, depth, drop, size);
            double contribution = alignment * riverStrength;
            if (debug != null) {
                debug.line("  С учётом сечения и перепада %.1f%%", riverStrength * 100);
                if (drop < 0) debug.reject("Обратный уклон", "перепад %d", drop);
                else debug.accept(alignment, drop, contribution);
            }
            torque.add(contribution, pos.atY(Math.max(pos.getY(), surface)), p.flowDirX(), p.flowDirZ());
        }
        Drive result = drive(torque.sum, size);
        if (result.direction() != 0) {
            var best = result.direction() > 0 ? torque.forward : torque.reverse;
            if (best != null) result = result.withWaterfall(waterfallHeight(level, waters, hub, best, debug));
        }
        if (debug != null) debug.total(torque.sum, size, result);
        return result;
    }

    private static int waterfallHeight(ServerLevel level, Waters waters, BlockPos hub, Waterfall.Flow flow, WheelDebug debug) {
        BlockPos start = flow.surface();
        int x0 = (start.getX() - Waterfall.RANGE) >> 4, x1 = (start.getX() + Waterfall.RANGE) >> 4;
        int z0 = (start.getZ() - Waterfall.RANGE) >> 4, z1 = (start.getZ() + Waterfall.RANGE) >> 4;
        // plungePoolsIn can build a missing network. Guard the entire queried chunks
        // independently of the shorter reach used for normal generation.
        var plates = waters.plates();
        var area = plates.touchingBox(x0 << 4, z0 << 4, (x1 << 4) + 15, (z1 << 4) + 15);
        if (!plates.ready(area)) {
            if (debug == null) plates.whenReady(area);
            else debug.line("Водопад • соседние водосборы ещё не готовы");
            return 0;
        }
        var streams = waters.streams();
        // A submerged contact still uses the water surface for the waterfall drop.
        Predicate<BlockPos> wet = pos -> level.isLoaded(pos) && (level.getFluidState(pos).is(FluidTags.WATER)
                || pos.getY() == start.getY() && underRim(level, hub, pos));
        if (debug != null) debug.line("Поиск водопада от %s • до %d блоков, перепад от %d",
                start.toShortString(), Waterfall.RANGE, Waterfall.MIN_DROP);
        int highest = 0;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                for (var pool : streams.plungePoolsIn(cx, cz)) {
                    if (debug == null && (pool.drop() <= highest || pool.drop() < Waterfall.MIN_DROP
                            || pool.waterY() != start.getY())) continue;
                    var center = new BlockPos(pool.x(), pool.waterY(), pool.z());
                    if (debug != null && Math.hypot(center.getX() - start.getX(), center.getZ() - start.getZ()) <= Waterfall.RANGE)
                        debug.line("  Чаша %s • перепад %d, вверх по течению X/Z %+.2f/%+.2f",
                                center.toShortString(), pool.drop(), pool.backX(), pool.backZ());
                    if (Waterfall.belowPool(flow, center, pool.backX(), pool.backZ(), pool.drop(), wet)) {
                        if (debug != null) debug.line("  Колесо ниже чаши Streams по течению");
                        highest = Math.max(highest, pool.drop());
                    }
                }
            }
        }
        if (highest > 0) return highest;
        var river = new River(level, streams, area, null);
        if (debug != null) debug.line("  Подходящей чаши нет, проверяем перепады в русле");
        return Waterfall.traceHeight(flow, wet, pos -> {
            var p = river.plan(pos.getX(), pos.getZ(), false);
            if (p == null || !p.inChannel()) return null;
            return new Waterfall.Flow(pos.atY(p.waterSurfaceY()), p.flowDirX(), p.flowDirZ());
        }, debug);
    }

    static double minStreamWidth(int size) {
        return size == 1 ? SMALL_STREAM_WIDTH : MIN_WIDTH;
    }

    static double strength(double width, int depth, int drop, int size) {
        if (drop < 0 || width < minStreamWidth(size)) return 0;
        // Only a partially filled channel benefits from a steeper slope.
        double area = channelFraction(width, depth);
        double slope = Math.min(1, drop / FULL_DROP);
        return area + (Math.sqrt(area) - area) * slope;
    }

    private static double channelFraction(double width, int depth) {
        if (width <= 0 || depth <= 0) return 0;
        return Math.min(1, width / FULL_WIDTH) * Math.min(1, (double) depth / FULL_DEPTH);
    }

    static double tangent(Axis axis, BlockPos offset, double fx, double fz) {
        double x = offset.getX(), y = offset.getY(), z = offset.getZ();
        double length = Math.sqrt((x * x + y * y + z * z) * (fx * fx + fz * fz));
        if (length < 1e-8) return 0;
        return switch (axis) {
            case X -> y * fz / length;
            case Y -> (z * fx - x * fz) / length;
            case Z -> -y * fx / length;
        };
    }

    static double fullContact(int size) {
        return size == 1 ? 1 : 1 + 4 / Math.sqrt(5);
    }

    static Drive drive(double torque, int size) {
        double factor = Math.min(1, Math.abs(torque) / fullContact(size));
        if (factor < 0.05) return STOPPED;
        return new Drive(true, torque > 0 ? 1 : -1, (float) factor, 0);
    }

    static boolean isWater(ServerLevel level, BlockPos pos) {
        return isWater(level, pos, level.getBlockState(pos));
    }

    static boolean isWater(ServerLevel level, BlockPos pos, BlockState state) {
        var fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER)) return false;
        if (state.getBlock() instanceof LiquidBlock) return true;
        // Seagrass and kelp hold source water but are not LiquidBlocks. A
        // waterlogged slab or fence must still interrupt the current.
        return state.getBlock() instanceof LiquidBlockContainer && fluid.isSource()
                && !state.hasProperty(BlockStateProperties.WATERLOGGED)
                && state.getCollisionShape(level, pos).isEmpty();
    }

    // Measure connected water at the blade independently of the planned bed.
    static int bladeDepth(BlockPos pos, int surface, int size, Predicate<BlockPos> wet, WheelDebug debug) {
        int depth = 1;
        for (int y = pos.getY() + 1; y <= surface && depth < FULL_DEPTH && wet.test(pos.atY(y)); y++) depth++;
        for (int y = pos.getY() - 1; depth < FULL_DEPTH && wet.test(pos.atY(y)); y--) depth++;
        if (debug != null) debug.depth(depth, size, FULL_DEPTH);
        if (depth >= size) return depth;
        if (debug != null) debug.reject("Слишком мелко для большого колеса", "%s, глубина %d, нужно %d",
                pos.toShortString(), depth, size);
        return 0;
    }

    private static boolean riverSource(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        var state = level.getBlockState(pos);
        var water = state.getFluidState();
        return water.isSource() && water.is(FluidTags.WATER)
                && !state.hasProperty(BlockStateProperties.WATERLOGGED);
    }

    // Create replaces three surface sources with the lower rim of a large wheel.
    // Follow this wheel's structure only, and check for real water out to an exposed edge.
    private static boolean underRim(ServerLevel level, BlockPos hub, BlockPos top) {
        if (top.getY() != hub.getY() - 1 || !hub.equals(WheelAssembly.hubAt(level, top))
                || !riverSource(level, top.below())) return false;
        var state = level.getBlockState(hub);
        if (!(state.getBlock() instanceof LargeWaterWheelBlock wheel)) return false;
        Axis axis = wheel.getRotationAxis(state);
        if (axis.isVertical()) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side.getAxis() == axis) continue;
            for (int step = 1; step <= 3; step++) {
                var next = top.relative(side, step);
                if (!riverSource(level, next.below())) break;
                if (riverSource(level, next)) return true;
                if (!hub.equals(WheelAssembly.hubAt(level, next))) break;
            }
        }
        return false;
    }

    private static void measureCurrent(ServerLevel level, BlockPos hub, BlockPos pos, Axis axis, BlockPos offset, int surface,
                                       FluidState fluid, Torque torque, WheelDebug debug) {
        if (pos.getY() > surface || !fluid.isSource()) {
            if (debug != null) debug.reject("Нужен речной источник", "Y=%d, поверхность Y=%d", pos.getY(), surface);
            return;
        }
        BlockPos top = pos.atY(surface);
        if (!level.isAreaLoaded(top, 2)) {
            if (debug != null) debug.reject("Соседний чанк не загружен", "%s", top.toShortString());
            return;
        }
        boolean covered = pos.getY() + 1 == surface && underRim(level, hub, top);
        if (covered && debug != null)
            debug.line("  На Y=%d обод этого колеса • вода под ним связана с поверхностью", surface);
        // A bearing pile can act as a bank only if water flows around it.
        Predicate<BlockPos> sidePile = covered && pos.equals(hub.below(2)) ? sample -> {
            if (sample.get(axis) == pos.get(axis) || !WheelAssembly.isBearingPile(level, sample, axis)) return false;
            Direction along = axis == Axis.X ? Direction.NORTH : Direction.EAST;
            if (!riverSource(level, sample.relative(along)) || !riverSource(level, sample.relative(along.getOpposite())))
                return false;
            if (debug != null) debug.line("  Вода обтекает сваю подшипника у %s", sample.toShortString());
            return true;
        } : null;
        Vec3 flow = fluid.getFlow(level, pos);
        double contribution = currentTorque(pos, axis, offset, flow, covered ? pos.getY() : surface,
                sample -> riverSource(level, sample), sample -> {
            if (!level.isLoaded(sample)) return false;
            var state = level.getBlockState(sample);
            return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(level, sample);
        }, sidePile, debug);
        torque.add(contribution, top, flow.x, flow.z);
    }

    static double currentTorque(BlockPos pos, Axis axis, BlockPos offset, Vec3 flow, int surface,
                                Predicate<BlockPos> source, Predicate<BlockPos> solid,
                                Predicate<BlockPos> sidePile, WheelDebug debug) {
        double speed = Math.hypot(flow.x, flow.z);
        if (!Double.isFinite(speed) || speed < 1e-5) {
            if (debug != null) debug.reject("Нет горизонтального течения", "getFlow X/Z %.5f/%.5f", flow.x, flow.z);
            return 0;
        }
        double alignment = tangent(axis, offset, flow.x, flow.z);
        if (Math.abs(alignment) < 0.05) {
            if (debug != null) debug.reject("Поток не крутит лопасть", "проекция %+.3f", alignment);
            return 0;
        }
        for (int y = pos.getY(); y <= surface; y++) {
            if (!source.test(pos.atY(y))) {
                if (debug != null) debug.reject("Нет связи с поверхностью реки", "разрыв на Y=%d", y);
                return 0;
            }
        }
        double step = Math.max(Math.abs(flow.x), Math.abs(flow.z));
        double dx = flow.x / step, dz = flow.z / step;
        // The command can show a larger cross section. Normal ticks stop at the capacity caps.
        int widthLimit = debug == null ? FULL_WIDTH : 64;
        int depthLimit = debug == null ? FULL_DEPTH : 32;
        Section section = section(pos, dx, dz, widthLimit, source, sidePile);
        // A pier can cover the surface. In that case require a complete section one
        // block below, with no gaps, flowing water or air in the layer above it.
        if (section.width < MIN_WIDTH && source.test(pos.below())) {
            Section lower = section(pos, dx, dz, widthLimit,
                    q -> source.test(q.below()) && (source.test(q) || solid.test(q)), null);
            if (lower.width >= MIN_WIDTH) {
                section = lower;
                if (debug != null) debug.line("  Под опорой есть непрерывная вода на Y=%d", pos.getY() - 1);
            }
        }
        int width = section.width;
        if (width < MIN_WIDTH) {
            if (debug != null) {
                if (section.gap != null) debug.reject("Разрыв речной воды", "%s", section.gap.toShortString());
                else debug.reject("Узкая река", "%d < %.0f", width, MIN_WIDTH);
            }
            return 0;
        }
        int depth = surface - pos.getY() + 1;
        while (depth < depthLimit && source.test(pos.atY(surface - depth))) depth++;
        // Limit the useful component before applying blade leverage. A faster
        // current cannot compensate for missing blades or a shallow channel.
        double across = switch (axis) {
            case X -> Math.abs(flow.z);
            case Z -> Math.abs(flow.x);
            case Y -> Math.abs(alignment) * speed;
        };
        double projected = alignment * speed / Math.max(FULL_CURRENT, across);
        double sectionFactor = Math.sqrt(channelFraction(width, depth));
        double contribution = projected * sectionFactor;
        if (debug != null) {
            String info = WheelDebug.fmt("Река по getFlow • ширина ≈%d%s, глубина %d%s, |XZ| %.4f",
                    width, width >= widthLimit ? "+" : "", depth, depth >= depthLimit ? "+" : "", speed);
            if (debug.channel == null) debug.channel = info;
            debug.line("  %s", info);
            debug.line("  Полезная составляющая %.4f • полная тяга при %.2f • сечение %.1f%%",
                    across, FULL_CURRENT, sectionFactor * 100);
            debug.acceptCurrent(alignment, contribution);
        }
        return contribution;
    }

    private record Section(int width, BlockPos gap) {}

    private static Section section(BlockPos pos, double dx, double dz, int limit, Predicate<BlockPos> wet,
                                   Predicate<BlockPos> sidePile) {
        // Vanilla edge flow can move a source next to a lower water level.
        // Require surrounding sources, or a solid cover over the lower section.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(side);
            if (!wet.test(neighbor) && (sidePile == null || !sidePile.test(neighbor))) return new Section(0, neighbor);
        }
        for (int i = -REACH; i <= REACH; i++) {
            if (i == 0) continue;
            BlockPos sample = along(pos, dx, dz, i);
            if (!wet.test(sample)) return new Section(0, sample);
        }
        int width = 1;
        for (int sign = -1; sign <= 1; sign += 2)
            for (int i = 1; width < limit && wet.test(along(pos, -dz, dx, sign * i)); i++)
                width++;
        return new Section(width, null);
    }

    private static BlockPos along(BlockPos pos, double dx, double dz, int steps) {
        return pos.offset((int) Math.round(dx * steps), 0, (int) Math.round(dz * steps));
    }

    private record Reach(boolean connected, int surface) {}

    private static final Reach GAP = new Reach(false, 0);

    private record River(ServerLevel level, Streams streams, PlateRef[] area, WheelDebug debug) {
        // null means every plate returned none. Never treat a known bank as an unplanned river.
        StreamPlan plan(int x, int z, boolean contact) {
            StreamPlan best = null;
            StreamPlan nearby = null;
            PlateRef owner = null;
            for (var plate : area) {
                var p = streams.planWithin(plate, x, z);
                if (p.none()) continue;
                if (nearby == null || p.distance() < nearby.distance()) nearby = p;
                if (p.inChannel() && (best == null || p.distance() < best.distance())) {
                    best = p;
                    owner = plate;
                }
            }
            StreamPlan result = best != null ? best : nearby;
            if (debug != null && contact) {
                debug.comparePlans(result, streams.planAt(x, z));
                if (best != null) {
                    debug.plan(owner, best);
                } else {
                    // This is a nearby segment, never evidence of water at the blade.
                    double[] dir = new double[2];
                    for (var plate : area) {
                        boolean found = streams.directionNear(plate, x, z, REACH, dir);
                        if (found) debug.line("  directionNear [%d,%d] в радиусе %d • X/Z %+.3f/%+.3f",
                                plate.cx(), plate.cz(), REACH, dir[0], dir[1]);
                        else debug.line("  directionNear [%d,%d] • нет сегмента в радиусе %d",
                                plate.cx(), plate.cz(), REACH);
                    }
                }
            }
            return result;
        }

        boolean inChannel(StreamPlan p, int x, int z) {
            if (p != null && p.inChannel()) return true;
            if (debug != null) {
                if (p == null) debug.reject("Конец русла", "X/Z %d %d", x, z);
                else debug.reject("Вне русла", "X/Z %d %d, до центра %.2f, полуширина %.2f",
                        x, z, p.distance(), p.width());
            }
            return false;
        }

        boolean isLake(int x, int z) {
            var lake = streams.lakeAt(area, x, z);
            if (lake == null) return false;
            if (debug != null) debug.reject("Озеро", "X/Z %d %d, поверхность Y=%d", x, z, lake.level());
            return true;
        }

        Reach trace(BlockPos start, StreamPlan p, int sign) {
            double x = start.getX(), z = start.getZ();
            int belowSurface = p.waterSurfaceY() - start.getY();
            boolean source = false;
            if (debug != null) debug.line("  %s", sign < 0 ? "Против течения" : "По течению");
            for (int i = 0; i < REACH; i++) {
                double dx = p.flowDirX(), dz = p.flowDirZ();
                double step = Math.max(Math.abs(dx), Math.abs(dz));
                if (step < 1e-8) {
                    if (debug != null) debug.reject("Нет направления", "шаг %d", i + 1);
                    return GAP;
                }
                x += sign * dx / step;
                z += sign * dz / step;
                int bx = (int) Math.round(x), bz = (int) Math.round(z);
                p = plan(bx, bz, false);
                if (!inChannel(p, bx, bz) || isLake(bx, bz)) return GAP;
                if (dx * p.flowDirX() + dz * p.flowDirZ() <= 0) {
                    if (debug != null) debug.reject("Резкий поворот потока", "X/Z %d %d", bx, bz);
                    return GAP;
                }
                var pos = new BlockPos(bx, Math.max(p.bedY() + 1, p.waterSurfaceY() - belowSurface), bz);
                if (debug != null) debug.block(level, pos);
                if (!level.isLoaded(pos)) return null;
                var state = level.getBlockState(pos);
                if (!isWater(level, pos, state)) {
                    if (debug != null) debug.reject("Разрыв воды", "шаг %d, %s, блок %s",
                            i + 1, pos.toShortString(), state.getBlock());
                    return GAP;
                }
                if (!source) source = state.getFluidState().isSource();
            }
            if (!source && debug != null) debug.reject("Нет источника", "за %d блока", REACH);
            return source ? new Reach(true, p.waterSurfaceY()) : GAP;
        }
    }
}
