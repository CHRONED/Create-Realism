package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = SweatAndGears.ID, value = Dist.CLIENT)
public final class CrankFatigueEffects {
    private static final ResourceLocation INHALE = SweatAndGears.asResource("crank.inhale");
    private static final ResourceLocation EXHALE = SweatAndGears.asResource("crank.exhale");
    private static final int FATIGUE_START = 45;
    private static final int SEGMENTS = 48;
    private static final int BANDS = 10;
    private static final float[] UNIT_X = new float[SEGMENTS];
    private static final float[] UNIT_Y = new float[SEGMENTS];

    static {
        for (int i = 0; i < SEGMENTS; i++) {
            float angle = Mth.TWO_PI * (i + 1) / SEGMENTS;
            UNIT_X[i] = Mth.cos(angle);
            UNIT_Y[i] = Mth.sin(angle);
        }
    }

    private static LocalPlayer owner;
    private static SoundInstance breath;
    private static float lastFade, fade;
    private static float lastEffort, effort;
    private static float phase, phaseStep;

    private CrankFatigueEffects() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null && (!player.isAlive() || player.isCreative() || player.isSpectator())) player = null;
        if (owner != player) {
            if (breath != null) mc.getSoundManager().stop(breath);
            breath = null;
            owner = player;
            lastFade = fade = lastEffort = effort = phase = phaseStep = 0;
        }
        if (player == null || mc.isPaused()) return;
        CrankStamina stamina = CrankStamina.get(player);
        if (stamina == null && lastFade == 0 && fade == 0 && lastEffort == 0 && effort == 0) return;
        float previousPhase = phase;
        advance(stamina != null, stamina == null ? 100 : stamina.percent());
        if (effort < 0.05f || mc.getCameraEntity() != player || player.isSleeping() || player.isUnderWater()) return;

        // The camera starts rising at the first turning point and falling at the second.
        if (previousPhase < Mth.HALF_PI && phase >= Mth.HALF_PI)
            playBreath(mc, INHALE, 0.39f);
        else if (previousPhase < 3 * Mth.HALF_PI && phase >= 3 * Mth.HALF_PI)
            playBreath(mc, EXHALE, 0.54f);
    }

    private static void playBreath(Minecraft mc, ResourceLocation sound, float volume) {
        float pitch = 0.90f + 0.07f * effort + owner.getRandom().nextFloat() * 0.05f;
        breath = new SimpleSoundInstance(sound, SoundSource.PLAYERS, volume * effort, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(breath);
    }

    private static void advance(boolean active, int percent) {
        lastFade = fade;
        fade = active ? Math.min(1, fade + 1f / 6) : Math.max(0, fade - 1f / 10);

        lastEffort = effort;
        float target = (float) Mth.smoothstep(Math.max(0, 1 - percent / (double) FATIGUE_START));
        effort = Mth.approach(effort, target, 0.06f);
        // Keep the breath continuous even as the player's breathing rate changes.
        phase = (phase + phaseStep) % Mth.TWO_PI;
        phaseStep = effort == 0 ? 0 : (0.32f + 0.38f * effort) * Mth.TWO_PI / 20;
    }

    static float opacity(float partial) {
        return (float) Mth.smoothstep(Mth.lerp(partial, lastFade, fade));
    }

    private static float strength(Minecraft mc, float partial) {
        if (lastEffort == 0 && effort == 0) return 0;
        if (owner == null || owner != mc.player || mc.getCameraEntity() != owner || mc.options.hideGui
                || !mc.options.getCameraType().isFirstPerson() || owner.isSleeping() || owner.isScoping()) return 0;
        return Mth.lerp(partial, lastEffort, effort) * mc.options.screenEffectScale().get().floatValue();
    }

    @SubscribeEvent
    public static void breathe(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.bobView().get() || event.getCamera().getEntity() != owner) return;
        float partial = (float) event.getPartialTick();
        float amount = strength(mc, partial);
        if (amount <= 0) return;
        float angle = phase + phaseStep * partial;
        event.setPitch(event.getPitch() + 0.42f * amount * Mth.sin(angle));
        event.setRoll(event.getRoll() + 0.12f * amount * Mth.cos(angle));
    }

    static void vignette(GuiGraphics graphics, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float amount = strength(Minecraft.getInstance(), partial);
        if (amount <= 0) return;
        float darkness = amount * (0.88f + 0.07f * Mth.sin(phase + phaseStep * partial));
        drawVignette(graphics, darkness);
    }

    private static void drawVignette(GuiGraphics g, float darkness) {
        // Radius 1 reaches the middle of each screen edge, sqrt(2) reaches the corners.
        float cx = g.guiWidth() * 0.5f, cy = g.guiHeight() * 0.5f;
        var buffer = g.bufferSource().getBuffer(RenderType.gui());
        var pose = g.pose().last().pose();
        float inner = 0.40f;
        int innerAlpha = 0;
        for (int ring = 1; ring <= BANDS; ring++) {
            float t = (float) ring / BANDS;
            float outer = ring == BANDS ? 1.45f : 0.40f + 0.86f * t;
            int outerAlpha = Math.round(255 * darkness * (float) Mth.smoothstep(t));
            float x = cx, y = 0;
            for (int i = 0; i < SEGMENTS; i++) {
                float nextX = cx * UNIT_X[i], nextY = cy * UNIT_Y[i];
                buffer.addVertex(pose, cx + inner * x, cy + inner * y, -90).setColor(0, 0, 0, innerAlpha);
                buffer.addVertex(pose, cx + inner * nextX, cy + inner * nextY, -90).setColor(0, 0, 0, innerAlpha);
                buffer.addVertex(pose, cx + outer * nextX, cy + outer * nextY, -90).setColor(0, 0, 0, outerAlpha);
                buffer.addVertex(pose, cx + outer * x, cy + outer * y, -90).setColor(0, 0, 0, outerAlpha);
                x = nextX;
                y = nextY;
            }
            inner = outer;
            innerAlpha = outerAlpha;
        }
        g.flush();
    }
}
