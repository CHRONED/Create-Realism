package com.sweatandgears.content.kinetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.sweatandgears.SweatAndGears;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SweatAndGears.ID, value = Dist.CLIENT)
public final class CrankControl {
    private static final Component TURN_HINT = Component.translatable("gui.sweatandgears.crank.turn");
    private static final CrankGesture GESTURE = new CrankGesture();
    private static HandCrankBlockEntity requested, crank;
    private static double mouseX, mouseY;
    private static float lastX, lastY, handX, handY;
    private static boolean waitForRelease;
    private static int ticks;
    private static int slot;
    private static float lastAngle, travel;

    private CrankControl() {}

    public static void grab(Player player, HandCrankBlockEntity target) {
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || waitForRelease || crank != null) return;
        // A use packet is only a request. Another player may already own the grip.
        requested = target;
        waitForRelease = mc.options.keyUse.isDown();
        slot = player.getInventory().selected;
        ticks = 0;
    }

    @SubscribeEvent
    public static void showHint(RenderGuiLayerEvent.Pre event) {
        if (crank == null || !event.getName().equals(VanillaGuiLayers.CROSSHAIR)) return;
        event.setCanceled(true);
        if (travel >= 180) return;
        var g = event.getGuiGraphics();
        var mc = Minecraft.getInstance();
        var font = mc.font;
        var exit = Component.translatable("gui.sweatandgears.crank.release", mc.options.keyUse.getTranslatedKeyMessage());
        int center = g.guiWidth() / 2;
        int halfWidth = Math.max(font.width(TURN_HINT), font.width(exit)) / 2 + 6;
        int y = g.guiHeight() / 6;
        g.fill(center - halfWidth, y - 4, center + halfWidth, y + 2 * font.lineHeight + 5, 0xB0201713);
        g.drawCenteredString(font, TURN_HINT, center, y, 0xFFFFCF78);
        g.drawCenteredString(font, exit, center, y + font.lineHeight + 2, 0xFFE0D9CD);
    }

    static float offsetX(float partialTick) {
        return Mth.lerp(partialTick, lastX, handX);
    }

    static float offsetY(float partialTick) {
        return Mth.lerp(partialTick, lastY, handY);
    }

    public static void offsetHand(PoseStack pose, float partialTick) {
        float x = offsetX(partialTick);
        float y = offsetY(partialTick);
        if (x != 0 || y != 0) pose.translate(x, y, 0);
    }

    private static void updateHand() {
        lastX = handX;
        lastY = handY;
        if (mouseX == 0 && mouseY == 0 && handX == 0 && handY == 0) return;
        // Soft limit keeps the same small gesture even on a high-DPI mouse.
        double scale = .022 / Math.sqrt(256 + mouseX * mouseX + mouseY * mouseY);
        handX = Mth.lerp(.58f, handX, (float) (mouseX * scale));
        handY = Mth.lerp(.58f, handY, (float) (-mouseY * scale));
        if (Math.abs(handX) < .0001f) handX = 0;
        if (Math.abs(handY) < .0001f) handY = 0;
        mouseX = mouseY = 0;
    }

    public static boolean moveMouse(double dx, double dy) {
        if (crank == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !mc.isWindowActive()) return false;
        GESTURE.move(dx, dy);
        mouseX += dx;
        mouseY += dy;
        return true;
    }

    // A click can start and finish between ticks. Consume the queued press, never the hold repeat.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void checkRelease(ClientTickEvent.Pre event) {
        if (crank == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.keyUse.consumeClick()) release(mc);
    }

    private static void release(Minecraft mc) {
        boolean sameWorld = mc.player != null && mc.level == crank.getLevel();
        if (sameWorld && mc.getConnection() != null)
            PacketDistributor.sendToServer(new CrankInput(crank.getBlockPos(), CrankInput.RELEASE));
        crank = null;
        CrankGuide.clear();
        waitForRelease = sameWorld && mc.options.keyUse.isDown();
    }

    @SubscribeEvent
    public static void preventRepeat(InputEvent.InteractionKeyMappingTriggered event) {
        if ((event.isUseItem() && (crank != null || waitForRelease)) || (event.isAttack() && crank != null)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        updateHand();
        if (waitForRelease && !mc.options.keyUse.isDown()) waitForRelease = false;
        if (requested == null && crank == null) return;
        var player = mc.player;
        var held = player == null ? null : CrankDrive.heldBy(player);
        if (requested != null) {
            if (player == null || mc.level != requested.getLevel() || requested.isRemoved() || ++ticks > 30) {
                requested = null;
                return;
            }
            if (!requested.getBlockPos().equals(held)) return;
            crank = requested;
            requested = null;
            ticks = 0;
            lastAngle = crank.getIndependentAngle(0);
            travel = 0;
            GESTURE.reset();
        }
        var pos = crank.getBlockPos();
        if (player == null || mc.level != crank.getLevel() || !pos.equals(held)
                || mc.screen != null || !mc.isWindowActive() || !mc.mouseHandler.isMouseGrabbed()
                || mc.getCameraEntity() != player || !CrankDrive.canWork(player) || crank.isRemoved()
                || !player.canInteractWithBlock(pos, 0) || player.getInventory().selected != slot) {
            release(mc);
            return;
        }

        CrankGuide.tick(mc, crank);
        if (travel < 180) {
            float angle = crank.getIndependentAngle(0);
            if (crank.getGeneratedSpeed() != 0) travel += Math.abs(Mth.wrapDegrees(angle - lastAngle));
            lastAngle = angle;
        }
        int arc = Math.clamp(Math.round(GESTURE.drainDegrees() * 10), -120, 120);
        if (arc != 0 || ticks % 5 == 0)
            PacketDistributor.sendToServer(new CrankInput(pos, (byte) arc));
        ticks++;
    }
}
