package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import net.createmod.catnip.gui.UIRenderHelper;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

public final class CrankStaminaHud {
    private static final int WIDTH = 160;
    private static final int HEIGHT = 22;
    private static final ItemStack CRANK = AllBlocks.HAND_CRANK.asStack();

    private CrankStaminaHud() {}

    public static void register(RegisterGuiLayersEvent event) {
        NeoForge.EVENT_BUS.addListener(CrankStaminaHud::avoidChatOverlap);
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, SweatAndGears.asResource("crank_vignette"),
                CrankFatigueEffects::vignette);
        event.registerBelow(VanillaGuiLayers.SELECTED_ITEM_NAME, SweatAndGears.asResource("crank_stamina"),
                CrankStaminaHud::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.options.hideGui || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        float alpha = CrankFatigueEffects.opacity(delta.getGameTimeDeltaPartialTick(false));
        if (alpha <= 0) return;
        CrankStamina stamina = CrankStamina.get(player);

        int base = Math.max(mc.gui.leftHeight, mc.gui.rightHeight);
        mc.gui.leftHeight = mc.gui.rightHeight = base + Math.round((HEIGHT + 2) * alpha);
        drawFaded(graphics, (graphics.guiWidth() - WIDTH) / 2, graphics.guiHeight() - base - HEIGHT + 8,
                stamina == null ? 100 : stamina.percent(), stamina != null && stamina.exhausted(), alpha);
    }

    private static void avoidChatOverlap(CustomizeGuiOverlayEvent.Chat event) {
        float alpha = CrankFatigueEffects.opacity(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (alpha <= 0) return;
        var gui = Minecraft.getInstance().gui;
        var chat = gui.getChat();
        int left = (event.getGuiGraphics().guiWidth() - WIDTH) / 2;
        if (event.getPosX() + chat.getWidth() + 8 <= left || event.getPosX() >= left + WIDTH) return;

        // NeoForge applies this offset in scaled chat coordinates.
        int top = event.getGuiGraphics().guiHeight() - Math.max(gui.leftHeight, gui.rightHeight) + 8;
        int overlap = event.getPosY() - top;
        if (overlap > 0) event.setPosY(event.getPosY() - (int) Math.ceil(overlap * chat.getScale()));
    }

    private static void drawFaded(GuiGraphics g, int x, int y, int percent, boolean locked, float alpha) {
        // Composite the frame, text and 3D item together so opaque item layers fade too.
        var target = UIRenderHelper.framebuffer;
        if (alpha >= 1 || target == null) {
            draw(g, x, y, percent, locked);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        g.flush();
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            draw(g, x, y, percent, locked);
            g.flush();
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
        }

        float scale = (float) mc.getWindow().getGuiScale();
        float u0 = x * scale / target.width, u1 = (x + WIDTH) * scale / target.width;
        float v0 = 1 - y * scale / target.height, v1 = 1 - (y + HEIGHT) * scale / target.height;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        g.setColor(1, 1, 1, alpha);
        try {
            var pose = g.pose().last().pose();
            var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            quad.addVertex(pose, x, y, 0).setUv(u0, v0);
            quad.addVertex(pose, x, y + HEIGHT, 0).setUv(u0, v1);
            quad.addVertex(pose, x + WIDTH, y + HEIGHT, 0).setUv(u1, v1);
            quad.addVertex(pose, x + WIDTH, y, 0).setUv(u1, v0);
            BufferUploader.drawWithShader(quad.buildOrThrow());
        } finally {
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    private static void draw(GuiGraphics g, int x, int y, int percent, boolean locked) {
        g.fillGradient(x + 2, y + 2, x + WIDTH - 2, y + HEIGHT - 2, 0xff51424a, 0xff292432);
        frame(g, x, y);
        if (locked) AllIcons.I_CONFIG_LOCKED.render(g, x + 4, y + 3);
        else g.renderItem(CRANK, x + 4, y + 3);

        int bar = x + 24;
        int color = locked || percent <= 15 ? 0xffff6954 : percent <= 30 ? 0xffffa442
                : percent <= 50 ? 0xffffd964 : 0xff76e5ac;
        g.fill(bar - 1, y + 16, bar + 101, y + 17, 0xff796359);
        g.fill(bar - 1, y + 5, bar + 101, y + 16, 0xff191721);
        if (percent < 100) g.fill(bar + percent, y + 6, bar + 100, y + 15, 0xff352e39);
        if (percent > 0) {
            g.fill(bar, y + 6, bar + percent, y + 15, color);
            g.fill(bar, y + 6, bar + percent, y + 8, 0x55ffffff);
            g.fill(bar, y + 13, bar + percent, y + 15, 0x550f0d26);
        }
        for (int tick = 10; tick < 100; tick += 10)
            g.fill(bar + tick - 1, y + 6, bar + tick, y + 15, 0x99201a25);

        if (locked) {
            int target = bar + CrankStamina.RESUME_PERCENT;
            g.fill(target - 1, y + 6, target, y + 15, 0xffffde82);
            g.fill(target - 2, y + 15, target + 1, y + 17, 0xffffde82);
        }
        g.drawCenteredString(Minecraft.getInstance().font, percent + "%", x + 141, y + 7, color);
    }

    private static void frame(GuiGraphics g, int x, int y) {
        AllGuiTextures.BRASS_FRAME_TL.render(g, x, y);
        AllGuiTextures.BRASS_FRAME_TR.render(g, x + WIDTH - 4, y);
        AllGuiTextures.BRASS_FRAME_BL.render(g, x, y + HEIGHT - 4);
        AllGuiTextures.BRASS_FRAME_BR.render(g, x + WIDTH - 4, y + HEIGHT - 4);
        UIRenderHelper.drawStretched(g, x, y + 4, 3, HEIGHT - 8, 0, AllGuiTextures.BRASS_FRAME_LEFT);
        UIRenderHelper.drawStretched(g, x + WIDTH - 3, y + 4, 3, HEIGHT - 8, 0, AllGuiTextures.BRASS_FRAME_RIGHT);
        UIRenderHelper.drawCropped(g, x + 4, y, WIDTH - 8, 3, 0, AllGuiTextures.BRASS_FRAME_TOP);
        UIRenderHelper.drawCropped(g, x + 4, y + HEIGHT - 3, WIDTH - 8, 3, 0, AllGuiTextures.BRASS_FRAME_BOTTOM);
    }
}
