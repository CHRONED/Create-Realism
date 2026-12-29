package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.CrankControl;
import com.sweatandgears.content.kinetics.CrankDrive;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.sweatandgears.content.kinetics.HandCrankLimits;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HandCrankBlock.class, remap = false)
public abstract class HandCrankBlockMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void sweatandgears$startCranking(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (player.isSpectator() || !HandCrankLimits.appliesTo(state.getBlock())) return;
        if (hand == InteractionHand.MAIN_HAND && CrankDrive.canWork(player)
                && level.getBlockEntity(pos) instanceof HandCrankBlockEntity crank) {
            if (level.isClientSide) CrankControl.grab(player, crank);
            else CrankDrive.grab(player, crank);
        }
        cir.setReturnValue(ItemInteractionResult.CONSUME);
    }
}
