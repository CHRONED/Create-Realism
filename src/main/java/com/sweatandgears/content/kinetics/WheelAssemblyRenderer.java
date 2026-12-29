package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllPartialModels;
import net.createmod.catnip.ghostblock.GhostBlockParams;
import net.createmod.catnip.ghostblock.GhostBlockRenderer;
import net.createmod.catnip.ghostblock.GhostBlocks;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

@EventBusSubscriber(modid = SweatAndGears.ID, value = Dist.CLIENT)
public final class WheelAssemblyRenderer extends GhostBlockRenderer {
    private static final Object GHOST = new Object();
    private static final Object READY = new Object();
    private static final Object CONFLICTS = new Object();
    // Local to the viewer. Keep the actual drive so a replacement at the same position starts hidden.
    private record Pin(WaterDriveBlockEntity drive, Direction aim, boolean large) {}
    private static Pin pin;
    private static boolean waitingForRelease;
    private final WheelAssemblyPreview preview;

    WheelAssemblyRenderer(WheelAssemblyPreview preview) {
        this.preview = preview;
    }

    static boolean isPinned(WaterDriveBlockEntity drive) {
        return pin != null && pin.drive() == drive;
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || mc.player.isSpectator()
                || !mc.player.getMainHandItem().isEmpty() || mc.player.isHolding(AllItems.WRENCH.get())
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        var pos = hit.getBlockPos();
        if (!(mc.level.getBlockEntity(pos) instanceof WaterDriveBlockEntity drive) || drive.isAssembled()) return;

        // Minecraft repeats use while the button is down. Consume those repeats without toggling.
        event.setCanceled(true);
        if (waitingForRelease) {
            event.setSwingHand(false);
            return;
        }
        waitingForRelease = true;
        boolean hide = isPinned(drive);
        clearPin();
        if (hide) {
            mc.player.displayClientMessage(WaterDriveBlockEntity.message("preview_off"), true);
            return;
        }

        var axis = drive.getBlockState().getValue(AXIS);
        if (axis.isVertical()) axis = mc.player.getDirection().getAxis();
        // Pick the input once, so orbiting the build cannot flip the preview.
        Direction aim = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        if (hit.getLocation().subtract(pos.getCenter()).get(axis) < 0) aim = aim.getOpposite();
        pin = new Pin(drive, aim, mc.player.isHolding(AllBlocks.LARGE_WATER_WHEEL.asItem()));
        mc.player.displayClientMessage(WaterDriveBlockEntity.message("preview_on"), true);
    }

    private static void clearPin() {
        pin = null;
        Outliner.getInstance().remove(READY);
        Outliner.getInstance().remove(CONFLICTS);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (pin == null && !waitingForRelease) return;
        Minecraft mc = Minecraft.getInstance();
        if (waitingForRelease && !mc.options.keyUse.isDown()) waitingForRelease = false;
        if (pin == null) return;
        var drive = pin.drive();
        var pos = drive.getBlockPos();
        if (mc.level == null || mc.player == null || mc.level != drive.getLevel() || drive.isRemoved()
                || !mc.level.isLoaded(pos) || mc.level.getBlockEntity(pos) != drive || drive.isAssembled()) {
            clearPin();
            return;
        }
        if (mc.screen != null || mc.options.hideGui) return;

        var plan = WheelAssemblyPreview.plan(mc.level, pos, pin.aim(), pin.large());
        var outliner = Outliner.getInstance();
        if (plan.ready)
            outliner.showAABB(READY, new AABB(pos)).colored(0x71E98A).lineWidth(1 / 24f);
        if (!plan.conflicts.isEmpty())
            outliner.showCluster(CONFLICTS, plan.conflicts).colored(0xFF5745).lineWidth(1 / 20f);
        if (!plan.missing.isEmpty())
            GhostBlocks.getInstance().showGhost(GHOST, new WheelAssemblyRenderer(plan), GhostBlockParams.of(drive.getBlockState()), 1);
    }

    @Override
    public void render(PoseStack pose, SuperRenderTypeBuffer buffers, Vec3 camera, GhostBlockParams params) {
        var vertices = buffers.getEarlyBuffer(RenderType.translucent());
        int alpha = (int) (100 + 100 * GhostBlocks.getBreathingAlpha());
        for (var part : preview.missing) {
            var pos = part.pos();
            var state = part.state();
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            if (preview.conflicts.contains(pos)) {
                // Keep replacement faces just outside the original block to avoid flicker.
                pose.translate(-.004, -.004, -.004);
                pose.scale(1.008f, 1.008f, 1.008f);
            }
            if (AllBlocks.LARGE_WATER_WHEEL.has(state)) {
                var side = Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(AXIS));
                draw(CachedBuffers.partialFacingVertical(AllPartialModels.LARGE_WATER_WHEEL, state, side), pose, vertices, alpha);
            } else {
                draw(CachedBuffers.block(state), pose, vertices, alpha);
                if (AllBlocks.WATER_WHEEL.has(state)) {
                    draw(CachedBuffers.partialFacingVertical(AllPartialModels.WATER_WHEEL, state, state.getValue(FACING)),
                            pose, vertices, alpha);
                }
            }
            pose.popPose();
        }
    }

    private static void draw(SuperByteBuffer model, PoseStack pose, VertexConsumer vertices, int alpha) {
        model.color(155, 242, 255, alpha).light(LightTexture.FULL_BRIGHT).renderInto(pose, vertices);
    }
}
