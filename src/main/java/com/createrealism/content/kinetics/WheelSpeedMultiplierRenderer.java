package com.createrealism.content.kinetics;

import com.createrealism.CreateRealismClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/** Fallback for clients without Flywheel instancing. */
public class WheelSpeedMultiplierRenderer extends KineticBlockEntityRenderer<WheelSpeedMultiplierBlockEntity> {
    public WheelSpeedMultiplierRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(WheelSpeedMultiplierBlockEntity be, float partialTicks, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel())) return;

        Direction positive = Direction.get(Direction.AxisDirection.POSITIVE, getRotationAxisOf(be));
        Direction negative = positive.getOpposite();
        float time = AnimationTickHolder.getRenderTime(be.getLevel());
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutoutMipped());
        draw(be, CreateRealismClient.MULTIPLIER_SHAFT_HALF, positive,
                be.getSpeed() * be.getRotationSpeedModifier(positive), time, light, pose, buffer);
        draw(be, CreateRealismClient.MULTIPLIER_SHAFT_HALF, negative,
                be.getSpeed() * be.getRotationSpeedModifier(negative), time, light, pose, buffer);
        draw(be, CreateRealismClient.MULTIPLIER_COG, positive, be.getOutputSpeed(), time, light, pose, buffer);
    }

    private static void draw(WheelSpeedMultiplierBlockEntity be, PartialModel model, Direction facing,
                             float rpm, float time, int light, PoseStack pose, VertexConsumer buffer) {
        Direction.Axis axis = facing.getAxis();
        float offset = getRotationOffsetForPosition(be, be.getBlockPos(), axis);
        // Apply the ratio before wrapping the angle, including fractional waterfall ratios.
        float angle = (float) Math.toRadians((time * 0.3d * rpm + offset) % 360);
        var part = CachedBuffers.partialFacing(model, be.getBlockState(), facing);
        kineticRotationTransform(part, be, axis, angle, light).renderInto(pose, buffer);
    }
}
