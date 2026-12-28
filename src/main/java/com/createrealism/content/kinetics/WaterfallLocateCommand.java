package com.createrealism.content.kinetics;

import com.createrealism.CreateRealism;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.reflowing.api.v1.Reflowing;
import dev.reflowing.api.v1.Waters;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber(modid = CreateRealism.ID)
public final class WaterfallLocateCommand {
    private static final int DEFAULT_RADIUS = 2048;
    private static final int MAX_RADIUS = 4096;
    private static final ArrayDeque<Search> SEARCHES = new ArrayDeque<>();

    private WaterfallLocateCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> branch() {
        return literal("locate").then(literal("waterfall")
                .executes(ctx -> locate(ctx.getSource(), DEFAULT_RADIUS))
                .then(argument("radius", IntegerArgumentType.integer(16, MAX_RADIUS))
                        .executes(ctx -> locate(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))));
    }

    private static int locate(CommandSourceStack src, int radius) {
        var api = Reflowing.api();
        if (!api.streamsCarved() || api.revision() < 6) {
            src.sendFailure(Component.literal("Для поиска водопадов нужен Streams Reflowing с API 6 или новее"));
            return 0;
        }
        var waters = api.waters(src.getLevel());
        if (waters == null) {
            src.sendFailure(Component.literal("В этом измерении нет готового планировщика Streams. Попробуй позже."));
            return 0;
        }
        SEARCHES.removeIf(job -> job.src.getEntity() == src.getEntity());
        SEARCHES.addLast(new Search(src, waters, radius));
        src.sendSystemMessage(Component.literal("S&G • Ищу крупный водопад в радиусе " + radius + " блоков…")
                .withStyle(ChatFormatting.AQUA));
        return 1;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (SEARCHES.isEmpty()) return;
        // Share the time budget between players. A waiting request never blocks the queue.
        long deadline = System.nanoTime() + 2_000_000L;
        int jobs = SEARCHES.size();
        while (jobs-- > 0) {
            Search job = SEARCHES.removeFirst();
            if (job.src.getServer() != event.getServer()) continue;
            var player = job.src.getPlayer();
            // A search may outlive the player's operator permissions.
            if (player != null && (player.isRemoved() || !player.hasPermissions(Commands.LEVEL_ADMINS))) continue;
            try {
                if (!job.step(deadline)) SEARCHES.addLast(job);
            } catch (RuntimeException e) {
                CreateRealism.LOGGER.warn("Waterfall search failed", e);
                job.src.sendFailure(Component.literal("Ошибка поиска водопада. Подробности в журнале сервера."));
            }
            if (System.nanoTime() >= deadline) break;
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SEARCHES.clear();
    }

    private static final class Search {
        final CommandSourceStack src;
        final Waters waters;
        final int radius;
        final WaterfallSearch search;
        CompletableFuture<Void> pending;
        long waitStarted;

        Search(CommandSourceStack src, Waters waters, int radius) {
            this.src = src;
            this.waters = waters;
            this.radius = radius;
            var origin = BlockPos.containing(src.getPosition());
            search = new WaterfallSearch(origin.getX(), origin.getZ(), radius);
        }

        boolean step(long deadline) {
            if (pending != null) {
                if (pending.isCompletedExceptionally() || System.nanoTime() - waitStarted > 120_000_000_000L) {
                    src.sendFailure(Component.literal("Streams не подготовил водосборы. Повтори поиск позже."));
                    return true;
                }
                if (!pending.isDone()) return false;
                pending = null;
            }
            var plates = waters.plates();
            var streams = waters.streams();
            var border = src.getLevel().getWorldBorder();
            for (int i = 0; i < 512 && System.nanoTime() < deadline; i++) {
                var chunk = search.next();
                if (chunk == null) {
                    report();
                    return true;
                }
                int x = chunk.x() << 4, z = chunk.z() << 4;
                // This API call can build networks inline unless every touching plate is ready.
                var area = plates.touchingBox(x, z, x + 15, z + 15);
                if (!plates.ready(area)) {
                    pending = plates.whenReady(area);
                    waitStarted = System.nanoTime();
                    return false;
                }
                for (var pool : streams.plungePoolsIn(chunk.x(), chunk.z())) {
                    if (border.isWithinBounds(new BlockPos(pool.x(), pool.waterY(), pool.z())))
                        search.consider(pool.x(), pool.waterY(), pool.z(), pool.drop());
                }
                search.advance();
            }
            return false;
        }

        void report() {
            var pool = search.best();
            if (pool == null) {
                String hint = radius < MAX_RADIUS ? " Попробуй /cr locate waterfall " + MAX_RADIUS + "."
                        : " Проверь, включён ли waterfallPools в настройках Streams.";
                src.sendFailure(Component.literal("В радиусе " + radius +
                        " блоков в плане Streams нет крупных водопадов с чашей." + hint));
                return;
            }
            long distance = Math.round(Math.sqrt(pool.distanceSq()));
            src.sendSystemMessage(Component.literal("S&G • Водопад по плану Streams • высота " + pool.drop()
                    + " бл. • расстояние " + distance + " бл.").withStyle(ChatFormatting.AQUA));
            String tp = "/tp @s " + pool.x() + " " + (pool.y() + 1) + " " + pool.z();
            var coords = Component.literal("[" + pool.x() + ", " + pool.y() + ", " + pool.z() + "]")
                    .withStyle(s -> s.withColor(ChatFormatting.GREEN).withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                    Component.literal("Подставить в чат " + tp))));
            src.sendSystemMessage(Component.literal("Чаша у подножия ").append(coords));
        }
    }
}
