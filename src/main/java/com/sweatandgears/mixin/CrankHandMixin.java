package com.sweatandgears.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sweatandgears.content.kinetics.CrankControl;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class CrankHandMixin {
    // Stay inside vanilla's per-hand pose, so neither the offhand nor the camera moves.
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
    private void sweatandgears$gesture(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                      float swing, ItemStack stack, float equip, PoseStack pose, MultiBufferSource buffer,
                                      int light, CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND) CrankControl.offsetHand(pose, partialTick);
    }
}
