package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import static com.sweatandgears.content.kinetics.WheelDebug.fmt;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber(modid = SweatAndGears.ID)
public final class WheelDebugCommand {
    private WheelDebugCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("cr")
                .requires(src -> src.hasPermission(Commands.LEVEL_ADMINS))
                .then(WaterfallLocateCommand.branch())
                .then(literal("debug").then(literal("wheel")
                .executes(ctx -> inspect(ctx.getSource(), null, false))
                .then(literal("full").executes(ctx -> inspect(ctx.getSource(), null, true)))
                .then(argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> inspect(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), false))
                        .then(literal("full").executes(ctx ->
                                inspect(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), true)))))));
    }

    private static String biomeAt(ServerLevel level, BlockPos pos) {
        if (!level.isAreaLoaded(pos, 2)) return "?";
        return level.getBiome(pos).unwrapKey().map(k -> k.location().toString()).orElse("?");
    }

    private static int inspect(CommandSourceStack src, BlockPos pos, boolean full) throws CommandSyntaxException {
        var level = src.getLevel();
        if (pos == null) {
            var hit = src.getPlayerOrException().pick(16, 1.0f, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK)
                return fail(src, "Наведи прицел на водяное колесо или укажи /cr debug wheel X Y Z");
            pos = block.getBlockPos();
        }
        pos = WheelAssembly.hubAt(level, pos);
        if (!level.isLoaded(pos)) return fail(src, "Чанк колеса не загружен");
        if (!(level.getBlockEntity(pos) instanceof WaterWheelBlockEntity wheel))
            return fail(src, "Здесь нет водяного колеса Create: " + pos.toShortString());

        var state = wheel.getBlockState();
        var axis = ((IRotate) state.getBlock()).getRotationAxis(state);
        boolean large = wheel instanceof LargeWaterWheelBlockEntity;
        boolean assembled = WheelAssembly.isAssembled(level, pos, axis);
        int size = large ? 2 : 1;
        var offsets = (large ? WaterWheelBlockEntity.LARGE_OFFSETS : WaterWheelBlockEntity.SMALL_OFFSETS)
                .get(axis).stream().sorted().toList();
        var report = new WheelDebug();
        var drive = WheelFlow.measure(level, pos, axis, size, offsets, report);
        var waterBiomes = new LinkedHashMap<String, Integer>();
        // Inspect exactly what Create reads, independently of the stream generation plan.
        for (var offset : offsets) {
            var sample = pos.offset(offset);
            if (!level.isLoaded(sample) || !WheelFlow.isWater(level, sample)) continue;
            String biome = biomeAt(level, sample);
            waterBiomes.merge(biome, 1, Integer::sum);
            if (!level.isLoaded(sample.east()) || !level.isLoaded(sample.west())
                    || !level.isLoaded(sample.north()) || !level.isLoaded(sample.south())) {
                report.line("Create %s: соседний чанк не загружен", sample.toShortString());
                continue;
            }
            var v = wheel.getFlowVectorAtPosition(sample);
            report.flowChecks++;
            if (v.x * v.x + v.z * v.z > 1e-10) report.moving++;
            report.line("Create %s • %s • getFlow X/Y/Z %+.5f / %+.5f / %+.5f",
                    sample.toShortString(), biome, v.x, v.y, v.z);
        }
        var saved = wheel.saveCustomOnly(level.registryAccess());
        float factor = saved.getFloat("sweatandgears:river_factor");
        double base = BlockStressValues.getCapacity(state.getBlock());
        double nominalRpm = 8.0 / size;
        double nominalCapacity = base * nominalRpm;
        int savedHeight = saved.getInt("sweatandgears:waterfall_height");
        var bonus = drive.bonus();
        double rpm = drive.direction() * nominalRpm * bonus.rpm;
        var lines = new ArrayList<String>();
        lines.add(fmt("S&G • %s колесо [%s] • ось %s", large ? "Большое" : "Малое", pos.toShortString(), axis));
        lines.add(assembled ? "Мультиблок собран" : "Мультиблок не собран. ПКМ ключом по приводу или мультипликатору");
        lines.add(level.dimension().location() + " • у ступицы " + biomeAt(level, pos));
        if (!waterBiomes.isEmpty()) {
            var counts = new ArrayList<String>();
            waterBiomes.forEach((name, count) -> counts.add(name + " ×" + count));
            lines.add("Биомы у лопастей • " + String.join(", ", counts));
        }
        lines.add(fmt("Вода %d/%d • лопастей с тягой %d", report.wet, report.checked, report.accepted));
        if (report.compared > 0) lines.add(fmt("План Streams: planWithin %d/%d • planAt %d/%d",
                report.withinChannels, report.compared, report.atChannels, report.compared));
        if (report.flowChecks > 0) lines.add(fmt("Create видит течение по X/Z: %d/%d", report.moving, report.flowChecks));
        if (report.channel != null) lines.add(report.channel);
        if (report.bladeDepth != null) lines.add(fmt("Глубина у лопастей %s • минимум %d", report.bladeDepth, size));
        lines.add(fmt("Номинал Create • %.1f SU/RPM × %.0f RPM = %.1f SU", base, nominalRpm, nominalCapacity));
        if (drive.direction() != 0) lines.add(drive.waterfallHeight() > 0
                ? fmt("Водопад %d бл. • RPM ×%s • SU ×%s", drive.waterfallHeight(),
                        bonus.rpm, bonus.capacity)
                : fmt("Водопад • без бонуса в пределах %d блоков", Waterfall.RANGE));
        if (saved.contains("sweatandgears:river_factor")) {
            float generated = wheel.getGeneratedSpeed();
            lines.add(fmt("Create: вал %.1f RPM, генератор %+.1f RPM, %.1f SU (тяга %.1f%%)",
                    wheel.getSpeed(), generated, Math.abs(generated) * base * factor
                            * WaterfallBonus.forHeight(savedHeight).perRpm(), factor * 100));
        } else lines.add("Mixin колеса не обнаружен в данных Create");
        lines.add(fmt("Потенциал потока: %+.1f RPM, %.1f SU (тяга %.1f%%)", rpm,
                nominalCapacity * drive.multiplier() * bonus.capacity, drive.multiplier() * 100));
        if (wheel.isOverStressed()) lines.add("Сеть Create перегружена");
        if (assembled && drive.ready() && (wheel.flowScore != drive.direction() || Math.abs(factor - drive.multiplier()) > 0.0001
                || savedHeight != drive.waterfallHeight()))
            lines.add("Состояние и расчёт различаются. Проверь ещё раз через 3 с");
        if (report.reasons.size() > 1) lines.add("Отказы: " + String.join(", ", report.reasons));
        lines.add((drive.ready() ? "Поток: " : "Ожидание: ") + report.result);
        if (!assembled) lines.add("Генерация отключена до сборки мультиблока");
        send(src, lines, report.details, full, assembled && drive.direction() != 0);
        return 1;
    }

    private static void send(CommandSourceStack src, List<String> lines, List<String> details,
                             boolean full, boolean active) {
        if (full) for (String line : details)
            src.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < lines.size(); i++) {
            var color = i == 0 ? ChatFormatting.AQUA : i < lines.size() - 1 ? ChatFormatting.WHITE
                    : active ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
            src.sendSystemMessage(Component.literal(lines.get(i)).withStyle(color));
        }
        if (src.getPlayer() != null) {
            String report = String.join("\n", lines) + "\n" + String.join("\n", details);
            src.sendSystemMessage(Component.literal("[Скопировать полный отчёт]").withStyle(s -> s
                    .withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Все точки, параметры русла и причины отказов")))
                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, report))));
        }
    }

    private static int fail(CommandSourceStack src, String reason) {
        src.sendFailure(Component.literal(reason));
        return 0;
    }
}
