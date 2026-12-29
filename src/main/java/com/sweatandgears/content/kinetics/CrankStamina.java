package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class CrankStamina {
    public static final int RESUME_PERCENT = 30;
    private static final int REST_DELAY = 40;
    private static final int RECOVERY_TICKS = 300;
    private static final int[] SECONDS_BY_QUARTER_LOAD = {180, 100, 60, 45, 35};
    private static final int OVERLOADED_SECONDS = 15;

    private static final Codec<CrankStamina> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, 100).fieldOf("remaining").forGetter(s -> s.remaining),
            Codec.intRange(0, REST_DELAY).fieldOf("delay").forGetter(s -> s.delay),
            Codec.BOOL.fieldOf("exhausted").forGetter(s -> s.exhausted)
    ).apply(instance, CrankStamina::new));

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SweatAndGears.ID);
    static final Supplier<AttachmentType<BlockPos>> GRIP = ATTACHMENTS.register("crank_grip", () ->
            AttachmentType.builder(() -> BlockPos.ZERO).sync(BlockPos.STREAM_CODEC).build());
    private static final Supplier<AttachmentType<CrankStamina>> TYPE = ATTACHMENTS.register("crank_stamina", () ->
            AttachmentType.builder(() -> new CrankStamina(100, 0, false))
                    .serialize(CODEC).copyOnDeath()
                    .sync((holder, player) -> holder == player, StreamCodec.composite(
                            ByteBufCodecs.VAR_INT, CrankStamina::percent,
                            ByteBufCodecs.BOOL, CrankStamina::exhausted,
                            (percent, locked) -> new CrankStamina(percent, 0, locked)))
                    .build());

    private double remaining;
    private int delay;
    private boolean exhausted;

    private CrankStamina(double remaining, int delay, boolean exhausted) {
        this.remaining = remaining;
        this.delay = delay;
        this.exhausted = exhausted;
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(CrankStamina::recover);
        NeoForge.EVENT_BUS.addListener(CrankDrive::checkGrip);
        modBus.addListener(CrankInput::register);
    }

    @Nullable
    public static CrankStamina get(Player player) {
        return player.getExistingDataOrNull(TYPE);
    }

    public int percent() {
        return Math.clamp(Math.round(remaining), exhausted ? 0 : 1, exhausted ? RESUME_PERCENT - 1 : 100);
    }

    public boolean exhausted() {
        return exhausted;
    }

    // One crank tick costs a share of the time the player can sustain this load.
    public static boolean work(Player player, float stress, float capacity, boolean overloaded) {
        CrankStamina stamina = player.getData(TYPE);
        if (stamina.exhausted) return false;
        int previous = stamina.percent();
        double seconds = overloaded ? OVERLOADED_SECONDS : secondsAtLoad(stress, capacity);
        stamina.remaining -= 100.0 / (20 * seconds);
        stamina.delay = REST_DELAY;
        if (stamina.remaining < 1e-8) {
            stamina.remaining = 0;
            stamina.exhausted = true;
        }
        if (previous != stamina.percent()) player.syncData(TYPE);
        return !stamina.exhausted;
    }

    private static double secondsAtLoad(float stress, float capacity) {
        double load = capacity > 0 ? Math.clamp(stress / capacity, 0f, 1f) : 0;
        double quarter = load * 4;
        int index = Math.min((int) quarter, 3);
        return Mth.lerp(quarter - index, SECONDS_BY_QUARTER_LOAD[index], SECONDS_BY_QUARTER_LOAD[index + 1]);
    }

    private static void recover(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        CrankStamina stamina = get(player);
        if (stamina == null) return;
        if (stamina.delay > 0) {
            stamina.delay--;
            return;
        }

        int previous = stamina.percent();
        double rate = player.getFoodData().getFoodLevel() <= 6 ? 0.5 : 1;
        stamina.remaining += 100.0 * rate / RECOVERY_TICKS;
        if (stamina.remaining >= 100 - 1e-8) {
            player.removeData(TYPE);
            return;
        }
        if (stamina.remaining >= RESUME_PERCENT - 1e-8) stamina.exhausted = false;
        if (previous != stamina.percent()) player.syncData(TYPE);
    }

}
