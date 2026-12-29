package com.sweatandgears.content.kinetics;

import dev.reflowing.api.v1.PlateRef;
import dev.reflowing.api.v1.Plates;
import dev.reflowing.api.v1.StreamPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** One read-only measurement. Never retained by a block entity. */
final class WheelDebug {
    final List<String> details = new ArrayList<>();
    final Set<String> reasons = new LinkedHashSet<>();
    String result;
    String firstFailure;
    String channel;
    String bladeDepth;
    int wet, checked, accepted;
    int compared, withinChannels, atChannels, flowChecks, moving;
    private boolean contacts = true;
    private boolean waterlogged;
    private double positive, negative;
    private double nearest = Double.POSITIVE_INFINITY;

    static String fmt(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }

    void line(String pattern, Object... args) {
        details.add(fmt(pattern, args));
    }

    void block(ServerLevel level, BlockPos pos) {
        if (contacts) checked++;
        if (!level.isLoaded(pos)) {
            line("  %s — не загружено", pos.toShortString());
            return;
        }
        var state = level.getBlockState(pos);
        var fluid = state.getFluidState();
        boolean water = WheelFlow.isWater(level, pos, state);
        if (contacts && water) wet++;
        if (contacts && fluid.is(FluidTags.WATER) && !water) waterlogged = true;
        String what = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!fluid.isEmpty()) {
            what += fmt(" / %s %d%s%s", BuiltInRegistries.FLUID.getKey(fluid.getType()),
                    fluid.getAmount(), fluid.isSource() ? " источник" : "",
                    water ? "" : " (не подходит)");
        }
        line("  %s — %s", pos.toShortString(), what);
    }

    void plates(Plates plates, PlateRef[] area, boolean ready) {
        contacts = false;
        line("Водосборов %d, готовы: %s", area.length, ready ? "да" : "нет");
        for (var plate : area) {
            line("  [%d,%d] %s", plate.cx(), plate.cz(),
                    ready || plates.ready(new PlateRef[]{plate}) ? "готов" : "ожидание");
        }
    }

    void depth(int depth, int required, int limit) {
        String value = depth + (depth >= limit ? "+" : "");
        if (bladeDepth == null) bladeDepth = value;
        else if (!bladeDepth.equals(value)) bladeDepth = "1–" + limit + "+";
        line("  Глубина у лопасти %s • требуется %d", value, required);
    }

    void plan(PlateRef owner, StreamPlan p) {
        String info = fmt("План • ширина %.2f, глубина %d, Y %d…%d, поток X/Z %+.2f/%+.2f",
                2 * p.width(), p.waterSurfaceY() - p.bedY(), p.bedY() + 1,
                p.waterSurfaceY(), p.flowDirX(), p.flowDirZ());
        if (p.distance() < nearest) {
            channel = info;
            nearest = p.distance();
        }
        line("  %s", info);
        line("  Водосбор [%d,%d], до центра %.2f%s%s", owner.cx(), owner.cz(), p.distance(),
                p.source() ? ", исток" : "", p.terminal() ? ", устье" : "");
    }

    void comparePlans(StreamPlan within, StreamPlan at) {
        compared++;
        if (within != null && !within.none() && within.inChannel()) withinChannels++;
        if (!at.none() && at.inChannel()) atChannels++;
        line("  planWithin=%s • planAt=%s", describe(within), describe(at));
    }

    private static String describe(StreamPlan p) {
        if (p == null || p.none()) return "none";
        return fmt("%s (Y %d…%d, ширина %.2f, X/Z %+.3f/%+.3f)",
                p.inChannel() ? "русло" : "вне русла", p.bedY() + 1, p.waterSurfaceY(),
                2 * p.width(), p.flowDirX(), p.flowDirZ());
    }

    void stop(String why) {
        result = why;
        line("Остановка: %s", why);
    }

    void reject(String reason, String pattern, Object... args) {
        reasons.add(reason);
        String message = reason + " — " + fmt(pattern, args);
        if (firstFailure == null) firstFailure = message;
        line("  × %s", message);
    }

    private void addTorque(double contribution) {
        accepted++;
        if (contribution > 0) positive += contribution;
        else negative += contribution;
    }

    void acceptCurrent(double alignment, double contribution) {
        addTorque(contribution);
        line("  Проекция %+.3f, вклад течения %+.3f", alignment, contribution);
    }

    void accept(double alignment, int drop, double contribution) {
        addTorque(contribution);
        line("  Проекция %+.3f, перепад %d, вклад %+.3f", alignment, drop, contribution);
    }

    void total(double torque, int size, WheelFlow.Drive drive) {
        line("Вклад %+.4f и %+.4f, сумма %+.4f, полный контакт %.4f",
                positive, negative, torque, WheelFlow.fullContact(size));
        if (drive.direction() != 0) result = "Есть тяга";
        else if (wet == 0) result = waterlogged
                ? "У лопастей только вода внутри неподходящих блоков"
                : "На проверяемых позициях лопастей нет воды";
        else if (accepted == 0) result = firstFailure;
        else if (positive > 0 && negative < 0) result = "Встречные усилия гасят вращение";
        else result = "Итоговая тяга ниже 5%";
    }
}
